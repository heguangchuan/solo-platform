<script setup lang="ts">
/**
 * 国标监控大窗口（基础能力）。
 * - 播放器能力全部交给 GbPlayer（工具栏、PTZ、电子放大、信息面板、截图、全屏等）
 * - 本组件只管：点播生命周期、弹窗骨架、通道信息
 * - 仅提供单路基础监控；多路分屏等组合由业务方基于本组件自行实现。
 */
import { computed, ref, watch } from 'vue'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import GbPlayer from '@/features/gb/GbPlayer.vue'
import PlayFailurePanel from '@/features/gb/PlayFailurePanel.vue'
import { DiagnosedError } from '@/api/request'
import type { PlayDiagnosis } from '@/types/api'
import {
  startGbPlayApi,
  stopGbPlayApi,
  ptzControlApi,
  ptzFocusApi,
  ptzIrisApi,
  ptzWiperApi,
  ptzDragZoomApi,
  ptzHomePositionApi,
  listPtzPresetApi,
  savePtzPresetApi,
  deletePtzPresetApi,
  callPtzPresetApi,
  syncPtzPresetApi,
  listPtzCruiseApi,
  getPtzCruiseApi,
  savePtzCruiseApi,
  updatePtzCruiseApi,
  deletePtzCruiseApi,
  addPtzCruisePointApi,
  removePtzCruisePointApi,
  startPtzCruiseApi,
  stopPtzCruiseApi,
} from '@/api/gb28181'
import type {
  GbDeviceChannel,
  GbDragZoomRequest,
  GbHomePositionRequest,
  GbPtzCommand,
  GbPtzCruise,
  GbPtzCruisePoint,
  GbPtzPreset,
} from '@/types/api'

const props = defineProps<{
  channel?: GbDeviceChannel
}>()
const open = defineModel<boolean>('open', { default: false })

/* ---------------- 码流档位 ---------------- */

const STREAMS = [
  { label: '主码流', value: 'stream:0' },
  { label: '子码流', value: 'stream:1' },
  { label: '主码流-2022', value: 'streamnumber:0' },
  { label: '子码流-2022', value: 'streamnumber:1' },
  { label: '主码流-大华', value: 'streamprofile:0' },
  { label: '子码流-大华', value: 'streamprofile:1' }, 
  { label: '主码流-水星/TP-LINK', value: 'streamMode:main' },
  { label: '子码流-水星/TP-LINK', value: 'streamMode:sub' },
]

/* ---------------- 点播状态 ---------------- */

const playerRef = ref<InstanceType<typeof GbPlayer> | null>(null)
const playUrl = ref('')
const loading = ref(false)
const isPlaying = ref(false)
/** 点播失败诊断（后端点播阶段 / 前端播放器拉流阶段） */
const failure = ref<PlayDiagnosis | null>(null)
const currentStream = ref('streamnumber:1')
const transport = ref<'UDP' | 'TCP-passive' | 'TCP-active'>('TCP-passive')
let session: {
  streamId: string
  callId?: string
  ssrc?: string
  rtpPort?: number
  mediaServerId?: string
  transport?: string
  streamNumber?: string
} | null = null
/** 进行中的点播请求，用于「停止」时中断 */
let requestId = ''
let abortController: AbortController | null = null

/** 播放器拉流失败时，用已获取的会话信息构造链路诊断 */
function buildPlayerFailure(
  reason: string,
  title: string,
  advice: string,
  s: typeof session = session,
): PlayDiagnosis {
  const c = props.channel
  return {
    category: 'PLAYER_STREAM',
    title,
    detail: reason,
    advice,
    lowerPlatform: false,
    lowerPlatformName: null,
    trace: {
      requestId,
      deviceId: c?.deviceId,
      channelId: c?.channelId,
      streamId: s?.streamId,
      callId: s?.callId,
      ssrc: s?.ssrc,
      rtpPort: s?.rtpPort,
      mediaServerId: s?.mediaServerId,
      transport: s?.transport,
      streamNumber: s?.streamNumber,
    },
  }
}

/* ---------------- 预置位 ---------------- */

const presets = ref<GbPtzPreset[]>([])

const fetchPresets = async () => {
  if (!props.channel?.id) {
    presets.value = []
    return
  }
  try {
    const { data } = await listPtzPresetApi(props.channel.id)
    presets.value = data ?? []
  } catch {
    presets.value = []
  }
}

const channelName = computed(
  () => props.channel?.name || props.channel?.reportName || props.channel?.channelId || '',
)
const showPtz = computed(() => props.channel?.ptzType !== 3)

/**
 * 恢复到空闲界面（纯本地）：中断未完成请求、清空播放地址与状态，
 * 不调用流媒体停止接口，工具栏始终可用。出错/超时/流结束/手动停止都走这里。
 */
const resetToIdle = () => {
  abortController?.abort()
  abortController = null
  session = null
  playUrl.value = ''
  loading.value = false
  isPlaying.value = false
  failure.value = null
}

const start = async () => {
  if (!open.value || !props.channel || loading.value) return
  loading.value = true
  failure.value = null
  abortController?.abort()
  const controller = new AbortController()
  abortController = controller
  try {
    requestId = Array.from(crypto.getRandomValues(new Uint8Array(16)), b => b.toString(16).padStart(2, '0')).join('')
    const { data } = await startGbPlayApi(
      {
        deviceId: props.channel.deviceId ?? '',
        channelId: props.channel.channelId,
        transport: transport.value,
        streamNumber: currentStream.value || undefined,
      },
      requestId,
      controller.signal,
    )
    // 请求返回期间已被中断（手动停止/关闭弹窗）：丢弃结果
    if (abortController !== controller) return
    const url = data.wsFlvUrl || data.flvUrl
    if (!url) {
      resetToIdle()
      failure.value = buildPlayerFailure(
        '视频暂时没有准备好。',
        '视频暂不可用',
        '请稍后重试。',
        data,
      )
      return
    }
    session = data
    // 地址变化交给 :src 监听内部切换；地址未变（如刷新）则命令式强制重拉
    if (url === playUrl.value) playerRef.value?.play?.(url)
    else playUrl.value = url
  } catch (e) {
    // 主动中断：不处理
    if (abortController !== controller) return
    if (e instanceof Error && e.name === 'CanceledError') return
    const diagnosis = e instanceof DiagnosedError ? e.diagnosis : undefined
    resetToIdle()
    if (diagnosis) {
      failure.value = { ...diagnosis, trace: { requestId, ...diagnosis.trace } }
    } else if (e instanceof Error && 'code' in e && (e.code === 'ECONNABORTED' || e.code === 'ETIMEDOUT')) {
      failure.value = buildPlayerFailure(
        '平台未在规定时间内返回播放结果。',
        '等待播放结果超时',
        '请确认设备或下级平台在线后重试。',
      )
    } else {
      failure.value = buildPlayerFailure(
        '暂时未能获取播放结果。',
        '无法开始播放',
        '请稍后重试，若仍失败请向管理员提供链路 ID。',
      )
    }
  } finally {
    // 仅当本次请求仍是当前请求时清理，避免覆盖中断后的状态
    if (abortController === controller) {
      loading.value = false
      abortController = null
    }
  }
}

/** 关闭弹窗：本地复位并通知后端停止点播 */
const teardown = () => {
  const s = session
  resetToIdle()
  if (s) stopGbPlayApi({ streamId: s.streamId }).catch(() => {})
}

/** 工具栏「停止」：仅恢复到空闲界面，不调用流媒体停止接口 */
const onStop = () => resetToIdle()

const restart = async () => {
  if (loading.value) return
  const s = session
  session = null
  isPlaying.value = false
  if (s) await stopGbPlayApi({ streamId: s.streamId }).catch(() => {})
  // 不置空 playUrl：保持 GbPlayer 挂载，切码流/收流时不退出全屏；新地址返回后由 src 监听内部切换
  await start()
}


/* ---------------- 播放器事件 ---------------- */
/* 后端已返回播放地址但浏览器拉流失败/超时/断流：会话信息仍可用于链路排查 */

const onPlayerError = () => {
  if (!session && !playUrl.value) return
  const s = session
  resetToIdle()
  failure.value = buildPlayerFailure(
    '视频连接异常或浏览器不支持当前视频格式。',
    '视频无法播放',
    '请检查网络或切换清晰度后重试。',
    s,
  )
}
const onPlayerTimeout = () => {
  if (!session && !playUrl.value) return
  const s = session
  resetToIdle()
  failure.value = buildPlayerFailure(
    '等待时间过长，仍未显示画面。',
    '播放器加载超时',
    '请检查网络连接后重试。',
    s,
  )
}
const onStreamEnd = () => {
  if (!session && !playUrl.value) return
  const s = session
  resetToIdle()
  failure.value = buildPlayerFailure(
    '视频传输已停止。',
    '播放已中断',
    '请确认设备在线后重试。',
    s,
  )
}

/* ---------------- 码流 / 收流切换 ---------------- */

const onSwitchStream = (value: string) => {
  currentStream.value = value
  void restart()
}
const onSwitchTransport = (value: 'UDP' | 'TCP-passive' | 'TCP-active') => {
  transport.value = value
  void restart()
}

/* ---------------- PTZ ---------------- */

const ptzSpeeds = ref({ move: 100, zoom: 5, focus: 5, iris: 5 })
const deviceId = computed(() => props.channel?.deviceId ?? '')
const channelId = computed(() => props.channel?.channelId ?? '')

// 方向命令映射（GbPlayer 内部用连字符格式，转成后端命令）
const CMD_MAP: Record<string, GbPtzCommand> = {
  up: 'up',
  down: 'down',
  left: 'left',
  right: 'right',
  'up-left': 'upleft',
  'up-right': 'upright',
  'down-left': 'downleft',
  'down-right': 'downright',
  'zoom-in': 'zoomin',
  'zoom-out': 'zoomout',
  stop: 'stop',
}

const onPtz = async (direction: string, pressing: boolean) => {
  if (!deviceId.value || !channelId.value) return
  const cmd: GbPtzCommand = pressing ? (CMD_MAP[direction] ?? 'stop') : 'stop'
  try {
    await ptzControlApi(
      deviceId.value,
      channelId.value,
      cmd,
      ptzSpeeds.value.move,
      ptzSpeeds.value.zoom,
    )
  } catch {
    /* 忽略 */
  }
}

const onFocus = async (direction: 'near' | 'far' | 'stop', _speed: number) => {
  if (!deviceId.value || !channelId.value) return
  try {
    await ptzFocusApi(deviceId.value, channelId.value, direction, ptzSpeeds.value.focus)
  } catch {
    /* 忽略 */
  }
}

const onIris = async (direction: 'open' | 'close' | 'stop', _speed: number) => {
  if (!deviceId.value || !channelId.value) return
  try {
    await ptzIrisApi(deviceId.value, channelId.value, direction, ptzSpeeds.value.iris)
  } catch {
    /* 忽略 */
  }
}

const onWiper = async (action: 'on' | 'off') => {
  if (!deviceId.value || !channelId.value) return
  try {
    await ptzWiperApi(deviceId.value, channelId.value, action)
  } catch {
    /* 忽略 */
  }
}

const onSpeedChange = (speeds: { move: number; zoom: number; focus: number; iris: number }) => {
  ptzSpeeds.value = speeds
}

const onDragZoom = async (data: GbDragZoomRequest) => {
  if (!deviceId.value || !channelId.value) return
  try {
    await ptzDragZoomApi(deviceId.value, channelId.value, data)
  } catch {
    /* 忽略 */
  }
}

const onHomePositionSet = async (data: GbHomePositionRequest) => {
  if (!deviceId.value || !channelId.value) return
  try {
    await ptzHomePositionApi(deviceId.value, channelId.value, data)
  } catch {
    /* 忽略 */
  }
}

/* ---------------- 预置位 ---------------- */

const onPresetSave = async (presetId: number) => {
  if (!props.channel?.id) return
  try {
    await savePtzPresetApi({ channelDbId: props.channel.id, presetId })
    await fetchPresets()
  } catch {
    /* 忽略 */
  }
}

const onPresetCall = async (id: string) => {
  try {
    await callPtzPresetApi(id)
  } catch {
    /* 忽略 */
  }
}

const onPresetDelete = async (id: string) => {
  try {
    await deletePtzPresetApi(id)
    await fetchPresets()
  } catch {
    /* presetId 仅用于前端按钮定位，删除按 id 即可 */
  }
}

const onPresetSync = async () => {
  if (!props.channel?.id) return
  try {
    await syncPtzPresetApi(props.channel.id)
    // 同步是异步的，等 2 秒后刷新列表（设备响应一般 1~2 秒内回）
    setTimeout(async () => {
      await fetchPresets()
    }, 2000)
  } catch {
    /* 忽略 */
  }
}

/* ---------------- 巡航 ---------------- */

const cruises = ref<GbPtzCruise[]>([])
const cruisePoints = ref<GbPtzCruisePoint[]>([])

const fetchCruises = async () => {
  if (!props.channel?.id) {
    cruises.value = []
    return
  }
  try {
    const { data } = await listPtzCruiseApi(props.channel.id)
    cruises.value = data ?? []
  } catch {
    cruises.value = []
  }
}

const fetchCruisePoints = async (id: string) => {
  try {
    const { data } = await getPtzCruiseApi(id)
    cruisePoints.value = data?.points ?? []
  } catch {
    cruisePoints.value = []
  }
}

const onCruiseSelect = (id: string) => {
  void fetchCruisePoints(id)
}

const onCruiseSave = async (data: {
  name: string
  speed: number
  staySeconds: number
  points: Array<{ presetId: number; staySeconds?: number | null }>
}) => {
  if (!props.channel?.id) return
  try {
    await savePtzCruiseApi({ ...data, channelDbId: props.channel.id })
    await fetchCruises()
  } catch {
    /* 忽略 */
  }
}

const onCruiseUpdate = async (id: string, data: Partial<GbPtzCruise>) => {
  try {
    await updatePtzCruiseApi({ id, ...data })
    await fetchCruises()
  } catch {
    /* 忽略 */
  }
}

const onCruiseDelete = async (id: string) => {
  cruisePoints.value = []
  try {
    await deletePtzCruiseApi(id)
    await fetchCruises()
  } catch {
    /* 忽略 */
  }
}

const onCruiseAddPoint = async (cruiseId: string, presetId: number, staySeconds?: number | null) => {
  try {
    await addPtzCruisePointApi(cruiseId, { presetId, staySeconds })
    await fetchCruisePoints(cruiseId)
  } catch {
    /* 忽略 */
  }
}

const onCruiseRemovePoint = async (cruiseId: string, presetId: number) => {
  try {
    await removePtzCruisePointApi(cruiseId, presetId)
    await fetchCruisePoints(cruiseId)
  } catch {
    /* 忽略 */
  }
}

const onCruiseStart = async (id: string) => {
  try {
    await startPtzCruiseApi(id)
  } catch {
    /* 忽略 */
  }
}

const onCruiseStop = async (id: string) => {
  try {
    await stopPtzCruiseApi(id)
  } catch {
    /* 忽略 */
  }
}

/* ---------------- 录制 ---------------- */
/* 文件由 Jessibuca 在停止录制时自动下载到浏览器默认下载目录 */
watch([open, () => props.channel?.id], ([visible, id]) => {
  teardown()
  presets.value = []
  cruises.value = []
  cruisePoints.value = []
  if (!visible || id == null) return
  void start()
  void fetchPresets()
  void fetchCruises()
}, { immediate: true })
</script>

<template>
  <BaseModal
    v-model="open"
    :title="`监控：${channelName}`"
    :subtitle="isPlaying ? '实时拉流中' : ''"
    width="min(1100px, calc(100vw - 32px))"
  >
      <!-- 主体 -->
      <div class="monitor-body">
        <div class="monitor-stage">
          <GbPlayer
            ref="playerRef"
            :src="playUrl"
            :video-buffer="0.2"
            :streams="STREAMS"
            :current-stream="currentStream"
            :show-transport="true"
            :transport="transport"
            :show-ptz="showPtz"
            :presets="presets"
            :show-presets="showPtz"
            :cruises="cruises"
            :cruise-points="cruisePoints"
            :show-cruises="showPtz"
            :show-refresh-btn="true"
            :show-stop-btn="true"
            :show-record-btn="true"
            @playing="isPlaying = true"
            @pause="isPlaying = false"
            @error="onPlayerError"
            @stream-end="onStreamEnd"
            @timeout="onPlayerTimeout"
            @switch-stream="onSwitchStream"
            @switch-transport="onSwitchTransport"
            @refresh="restart"
            @stop="onStop"
            @ptz="onPtz"
            @focus="onFocus"
            @iris="onIris"
            @wiper="onWiper"
            @speed-change="onSpeedChange"
            @drag-zoom="onDragZoom"
            @home-position-set="onHomePositionSet"
            @preset-save="onPresetSave"
            @preset-delete="onPresetDelete"
            @preset-call="onPresetCall"
            @preset-sync="onPresetSync"
            @cruise-select="onCruiseSelect"
            @cruise-save="onCruiseSave"
            @cruise-update="onCruiseUpdate"
            @cruise-delete="onCruiseDelete"
            @cruise-add-point="onCruiseAddPoint"
            @cruise-remove-point="onCruiseRemovePoint"
            @cruise-start="onCruiseStart"
            @cruise-stop="onCruiseStop"
          />

          <!-- 加载态（底部留出工具栏区域，且不拦截工具栏交互） -->
          <div v-if="loading" class="monitor-overlay">
            <BaseIcon name="refresh" :size="16" class="monitor-spin" />
            正在拉流…
          </div>

          <!-- 点播失败诊断：精确原因 + 排查建议 + 链路 ID，可交互，底部留出工具栏区域 -->
          <PlayFailurePanel
            v-else-if="failure"
            :diagnosis="failure"
            @retry="restart"
            @close="open = false"
          />

          <!-- 空闲态：不遮挡工具栏，可用刷新按钮重新点播 -->
          <div v-else-if="!playUrl" class="monitor-overlay">
            暂无播放
          </div>
        </div>
      </div>
  </BaseModal>
</template>

<style scoped>
.monitor-body {
  padding: 16px;
}

.monitor-stage {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  overflow: hidden;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  background: #000;
}

.monitor-overlay {
  position: absolute;
  inset: 0 0 36px;
  display: grid;
  place-items: center;
  gap: 8px;
  pointer-events: none;
  font-size: 12px;
  color: var(--text-3);
  background: rgba(0, 0, 0, 0.6);
}

.monitor-spin {
  animation: monitor-spin 1s linear infinite;
}

@keyframes monitor-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
