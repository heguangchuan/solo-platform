<script setup lang="ts">
/**
 * 语音播报 / 语音对讲：网页麦克风实时喊话，单设备单通道，支持单向播报与双向对讲。
 *
 * 链路：getUserMedia 采集 → RTCPeerConnection（强制 PCMA/PCMU 优先）→ offer SDP 经后端
 * 代理给 ZLM /index/api/webrtc(type=push) → ZLM startSendRtp(use_ps) → GB 设备放音。
 *
 * 设备协商（Broadcast 通知 / 反向 INVITE / ACK）全在后端 start 接口里同步等完，
 * 前端拿到结果后只需把麦克风推上去，真正的音频腿就通了。
 */
import { computed, onBeforeUnmount, ref } from 'vue'
import { useToastStore } from '@/stores/toast'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import GbDeviceSelect from '@/features/gb/GbDeviceSelect.vue'
import GbChannelSelect from '@/features/gb/GbChannelSelect.vue'
import {
  startBroadcastApi,
  stopBroadcastApi,
  exchangeBroadcastSdpApi,
  exchangeTalkPlaySdpApi,
} from '@/api/gb28181'

const toast = useToastStore()

const deviceId = ref<string | undefined>(undefined)
const channelId = ref<string | undefined>(undefined)
/** broadcast=单向喊话，talk=双向对讲（多一条设备音频播放腿），由点击的按钮决定 */
const mode = ref<'broadcast' | 'talk'>('broadcast')

/** idle=未开始 starting=通知/协商中 live=播报/通话中 stopping=停止中 */
const phase = ref<'idle' | 'starting' | 'live' | 'stopping'>('idle')
/** WebRTC/ICE 层面的连接状态，仅用于展示 */
const connState = ref('')
/** 麦克风电平 0~1，驱动音量条 */
const level = ref(0)
/** 后端返回的流ID，stop / SDP 交换都用它 */
const streamId = ref('')
/** 对讲播放腿是否已听到设备音频 */
const listening = ref(false)

let pc: RTCPeerConnection | null = null
let playPc: RTCPeerConnection | null = null
let playAudio: HTMLAudioElement | null = null
let localStream: MediaStream | null = null
let audioCtx: AudioContext | null = null
let levelRaf = 0
let abortController: AbortController | null = null

const busy = computed(() => phase.value === 'starting' || phase.value === 'stopping')
const canStart = computed(() => !!deviceId.value && !!channelId.value && !busy.value)

const featureName = computed(() => (mode.value === 'talk' ? '语音对讲' : '语音播报'))
const liveText = computed(() => (mode.value === 'talk' ? '通话中' : '播报中'))

/** 把 G.711（PCMA=8 / PCMU=0）排到协商列表最前。GB 设备普遍只吃 G.711。 */
const preferG711 = (sender: RTCRtpSender) => {
  const caps = RTCRtpSender.getCapabilities?.('audio')
  if (!caps) return
  const ordered = [...caps.codecs].sort((a, b) => {
    const score = (m: string) => {
      if (m.includes('PCMA') || m.includes('pcma')) return 0
      if (m.includes('PCMU') || m.includes('pcmu')) return 1
      return 2
    }
    return score(a.mimeType) - score(b.mimeType)
  })
  try {
    ;(sender as RTCRtpSender & {
      setCodecPreferences?: (codecs: { mimeType: string }[]) => void
    }).setCodecPreferences?.(ordered)
  } catch {
    // 个别浏览器不支持或对 SDP 修改敏感，失败就用默认协商
  }
}

/** 用 AnalyserNode 算个粗略音量，让音量条动起来 */
const startLevelMeter = () => {
  if (!localStream) return
  audioCtx = new AudioContext()
  const source = audioCtx.createMediaStreamSource(localStream)
  const analyser = audioCtx.createAnalyser()
  analyser.fftSize = 512
  source.connect(analyser)
  const buf = new Uint8Array(analyser.fftSize)
  const tick = () => {
    analyser.getByteTimeDomainData(buf)
    let peak = 0
    for (const v of buf) {
      const d = Math.abs(v - 128) / 128
      if (d > peak) peak = d
    }
    level.value = Math.min(1, peak * 1.6)
    levelRaf = requestAnimationFrame(tick)
  }
  tick()
}

const stopLevelMeter = () => {
  cancelAnimationFrame(levelRaf)
  levelRaf = 0
  level.value = 0
  audioCtx?.close().catch(() => {})
  audioCtx = null
}

/** 对讲播放腿：只收不发，offer 里带 recvonly，经 talk-play 代理换 answer */
const startPlayLeg = async (id: string, controller: AbortController) => {
  const peer = new RTCPeerConnection()
  playPc = peer
  peer.addTransceiver('audio', { direction: 'recvonly' })
  const offer = await peer.createOffer()
  await peer.setLocalDescription(offer)
  const { data: answerSdp } = await exchangeTalkPlaySdpApi({ streamId: id, sdp: offer.sdp ?? '' })
  if (controller.signal.aborted || playPc !== peer) return
  await peer.setRemoteDescription({ type: 'answer', sdp: answerSdp })

  const remote = new MediaStream()
  peer.ontrack = (ev) => {
    ev.streams[0]?.getTracks().forEach((t) => remote.addTrack(t))
    if (!ev.streams[0]) remote.addTrack(ev.track)
    if (!playAudio) {
      playAudio = new Audio()
      playAudio.autoplay = true
      playAudio.srcObject = remote
    }
    playAudio.play().catch(() => {
      // 自动播放被拦时等用户在页面上任意交互后浏览器会放行
    })
    listening.value = true
  }
  peer.onconnectionstatechange = () => {
    if (peer.connectionState === 'failed') listening.value = false
  }
}

/** 关掉本地媒体与 PeerConnection（纯前端，不通知后端） */
const closePeer = () => {
  stopLevelMeter()
  localStream?.getTracks().forEach((t) => t.stop())
  localStream = null
  if (pc) {
    pc.onconnectionstatechange = null
    pc.oniceconnectionstatechange = null
    pc.close()
    pc = null
  }
  if (playPc) {
    playPc.ontrack = null
    playPc.onconnectionstatechange = null
    playPc.close()
    playPc = null
  }
  if (playAudio) {
    playAudio.pause()
    playAudio.srcObject = null
    playAudio = null
  }
  listening.value = false
  connState.value = ''
}

const start = async (m: 'broadcast' | 'talk') => {
  if (!deviceId.value || !channelId.value) {
    toast.warning('请先选择设备', '语音播报需要指定设备与通道。')
    return
  }
  mode.value = m
  phase.value = 'starting'
  const controller = new AbortController()
  abortController = controller
  let media: MediaStream | null = null
  try {
    media = await navigator.mediaDevices.getUserMedia({
      audio: { echoCancellation: true, noiseSuppression: true },
      video: false,
    })
    if (controller.signal.aborted) {
      media.getTracks().forEach((t) => t.stop())
      return
    }
    localStream = media

    const { data } = await startBroadcastApi(
      { deviceId: deviceId.value, channelId: channelId.value, mode: mode.value },
      controller.signal,
    )
    if (controller.signal.aborted) return
    streamId.value = data.streamId

    const peer = new RTCPeerConnection()
    pc = peer
    peer.onconnectionstatechange = () => {
      connState.value = peer.connectionState
      if (peer.connectionState === 'failed' || peer.connectionState === 'closed') {
        toast.error('语音连接已断开', '与流媒体节点的 WebRTC 连接已关闭。')
      }
    }
    peer.oniceconnectionstatechange = () => {
      connState.value = peer.iceConnectionState
    }
    media.getAudioTracks().forEach((track) => peer.addTrack(track, media!))
    const audioSender =
      peer.getTransceivers().find((t) => t.mid === null || t.sender.track?.kind === 'audio')
        ?.sender ?? peer.getSenders().find((s) => s.track?.kind === 'audio')
    if (audioSender) preferG711(audioSender)

    const offer = await peer.createOffer({ offerToReceiveAudio: false })
    await peer.setLocalDescription(offer)
    const { data: answerSdp } = await exchangeBroadcastSdpApi({
      streamId: data.streamId,
      sdp: offer.sdp ?? '',
    })
    if (controller.signal.aborted || pc !== peer) return
    await peer.setRemoteDescription({ type: 'answer', sdp: answerSdp })

    startLevelMeter()
    phase.value = 'live'
    toast.success(
      mode.value === 'talk' ? '已接通，可双向通话' : '已开始语音播报',
      mode.value === 'talk' ? '正在与设备双向通话。' : '麦克风音频正在推送到设备。',
    )

    if (mode.value === 'talk') {
      startPlayLeg(data.streamId, controller).catch((err) => {
        if (controller.signal.aborted) return
        const msg: string = err?.message ?? '未知错误'
        if (msg.includes('不支持上行音频')) {
          toast.warning('该设备不支持语音回传', '已按语音播报工作。')
        } else {
          toast.error('设备音频接听失败', msg)
        }
      })
    }
  } catch (e) {
    if (controller.signal.aborted || (e instanceof Error && e.name === 'CanceledError')) {
      closePeer()
      phase.value = 'idle'
      return
    }
    if (e instanceof DOMException && e.name === 'NotAllowedError') {
      toast.error('麦克风权限被拒绝', `无法开始${featureName.value}，请在浏览器设置中允许使用麦克风。`)
    }
    await rollback()
    phase.value = 'idle'
  } finally {
    if (abortController === controller) abortController = null
  }
}

/** start 失败/取消：通知后端停掉可能已建立的广播，再关本地腿 */
const rollback = async () => {
  const id = streamId.value
  closePeer()
  if (id) {
    await stopBroadcastApi({ streamId: id }).catch(() => {})
    streamId.value = ''
  }
}

const stop = async () => {
  phase.value = 'stopping'
  const id = streamId.value
  abortController?.abort()
  abortController = null
  closePeer()
  streamId.value = ''
  if (id) {
    try {
      await stopBroadcastApi({ streamId: id })
      toast.success(mode.value === 'talk' ? '已结束对讲' : '已停止播报', '设备已退出语音会话。')
    } catch {
      // 拦截器已提示
    }
  }
  phase.value = 'idle'
}

onBeforeUnmount(() => {
  const id = streamId.value
  abortController?.abort()
  closePeer()
  streamId.value = ''
  if (id) stopBroadcastApi({ streamId: id }).catch(() => {})
})
</script>

<template>
  <div class="page broadcast-page">
    <section class="card broadcast-card">
      <header class="broadcast-head">
        <span class="broadcast-head__icon"><BaseIcon name="send" :size="18" /></span>
        <div class="broadcast-head__text">
          <h3>{{ phase === 'idle' ? '语音播报 / 语音对讲' : featureName }}</h3>
          <p>
            {{
              mode === 'talk'
                ? '网页麦克风双向通话，单设备单通道'
                : '网页麦克风实时播报，单设备单通道'
            }}
          </p>
        </div>
      </header>

      <div class="broadcast-body">
        <!-- 目标选择 -->
        <div class="broadcast-target">
          <div class="target-field">
            <span class="target-field__label">设备</span>
            <div class="target-field__control">
              <GbDeviceSelect v-model="deviceId" />
            </div>
          </div>
          <div class="target-field">
            <span class="target-field__label">通道</span>
            <div class="target-field__control">
              <GbChannelSelect v-model="channelId" :device-id="deviceId" />
            </div>
          </div>
        </div>

        <!-- 喊话状态区 -->
        <div class="broadcast-stage" :class="{ 'is-live': phase === 'live' }">
          <div class="stage-mic" :class="{ 'is-live': phase === 'live' }">
            <span v-if="phase === 'live'" class="stage-mic__pulse" />
            <span class="stage-mic__core">
              <BaseIcon :name="phase === 'live' ? 'activity' : 'phone'" :size="24" />
            </span>
          </div>

          <div class="stage-info">
            <div class="stage-status">
              <template v-if="phase === 'idle'">未开始</template>
              <template v-else-if="phase === 'starting'">正在通知设备…</template>
              <template v-else-if="phase === 'stopping'">正在停止…</template>
              <template v-else>{{ liveText }}</template>

              <span
                v-if="mode === 'talk' && phase === 'live'"
                class="stage-tag"
                :class="listening ? 'is-on' : 'is-wait'"
              >
                <i />
                {{ listening ? '正在收听设备音频' : '等待设备音频…' }}
              </span>
              <span v-else-if="phase === 'live' && connState" class="stage-conn">
                （{{ connState }}）
              </span>
            </div>

            <div class="stage-meter">
              <div class="stage-meter__fill" :style="{ width: `${Math.round(level * 100)}%` }" />
            </div>

            <p class="stage-hint">
              点击开始后浏览器会请求麦克风权限，设备接通后即可{{
                mode === 'talk' ? '双向通话' : '播报'
              }}；关闭页面会自动停止。
            </p>
          </div>

          <div class="stage-actions">
            <template v-if="phase === 'idle'">
              <el-button type="primary" :disabled="!canStart" @click="start('broadcast')">
                <template #icon><BaseIcon name="send" :size="15" /></template>
                播报
              </el-button>
              <el-button plain type="primary" :disabled="!canStart" @click="start('talk')">
                <template #icon><BaseIcon name="phone" :size="15" /></template>
                对讲
              </el-button>
            </template>
            <el-button v-else-if="phase === 'starting'" plain loading disabled>
              <template #icon><BaseIcon name="refresh" :size="15" /></template>
              连接中
            </el-button>
            <el-button
              v-else
              type="danger"
              :loading="phase === 'stopping'"
              @click="stop"
            >
              <template #icon><BaseIcon name="circle" :size="13" /></template>
              停止
            </el-button>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.broadcast-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 460px;
}

.broadcast-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.broadcast-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--border-soft);
}

.broadcast-head__icon {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 8px;
  color: var(--primary);
  background: var(--primary-soft);
}

.broadcast-head__text h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-1);
}

.broadcast-head__text p {
  margin: 2px 0 0;
  font-size: 12.5px;
  color: var(--text-3);
}

.broadcast-body {
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding: 20px;
}

.broadcast-target {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.target-field {
  display: flex;
  align-items: center;
  gap: 8px;
}

.target-field__label {
  min-width: 4em;
  font-size: 13.5px;
  color: var(--text-2);
}

.target-field__control {
  display: flex;
  align-items: center;
  width: 200px;
  height: 32px;
  padding: 0 4px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  background: var(--surface);
}

.target-field__control :deep(button) {
  width: 100%;
  height: 28px;
}

.broadcast-stage {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 24px 20px;
  border-radius: var(--radius-md);
  border: 1px dashed var(--border-strong);
  background: var(--surface-2);
  transition: border-color 0.2s ease, background-color 0.2s ease;
}

.broadcast-stage.is-live {
  border-color: rgba(var(--success-rgb), 0.55);
  background: var(--success-soft);
}

.stage-mic {
  position: relative;
  display: grid;
  place-items: center;
  width: 64px;
  height: 64px;
  flex-shrink: 0;
}

.stage-mic__pulse {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  background: rgba(var(--success-rgb), 0.25);
  animation: stage-ping 1.4s cubic-bezier(0, 0, 0.2, 1) infinite;
}

.stage-mic__core {
  position: relative;
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  border-radius: 50%;
  color: var(--text-3);
  background: var(--surface-3);
}

.stage-mic.is-live .stage-mic__core {
  color: #fff;
  background: var(--success);
}

@keyframes stage-ping {
  75%,
  100% {
    transform: scale(1.35);
    opacity: 0;
  }
}

.stage-info {
  flex: 1;
  min-width: 0;
}

.stage-status {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-1);
}

.stage-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 500;
}

.stage-tag i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

.stage-tag.is-on {
  color: var(--success);
}

.stage-tag.is-on i {
  background: var(--success);
}

.stage-tag.is-wait {
  color: var(--warning);
}

.stage-tag.is-wait i {
  background: var(--warning);
  animation: stage-blink 1.2s ease-in-out infinite;
}

@keyframes stage-blink {
  50% {
    opacity: 0.35;
  }
}

.stage-conn {
  font-size: 12px;
  font-weight: 400;
  color: var(--text-3);
}

.stage-meter {
  width: 100%;
  max-width: 360px;
  height: 8px;
  margin-top: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--surface-3);
}

.stage-meter__fill {
  height: 100%;
  border-radius: 999px;
  background: var(--success);
  transition: width 75ms linear;
}

.stage-hint {
  margin: 10px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--text-3);
}

.stage-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
</style>
