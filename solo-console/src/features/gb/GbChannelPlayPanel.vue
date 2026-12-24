<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import {
  startCloudRecordApi,
  startGbPlayApi,
  stopCloudRecordApi,
  stopGbPlayApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbDeviceChannel, GbPlayResult } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import GbPlayer from '@/features/gb/GbPlayer.vue'
import GbMonitorDialog from '@/features/gb/GbMonitorDialog.vue'
import GbPlaybackDialog from '@/features/gb/GbPlaybackDialog.vue'

const props = defineProps<{ channel: GbDeviceChannel }>()
const emit = defineEmits<{
  recordChanged: [id: string, streamId: string | undefined, status: GbDeviceChannel['recordStatus']]
}>()

const toast = useToastStore()

const playLoading = ref(false)
const playUrl = ref('')
const playError = ref('')
const transport = ref<'UDP' | 'TCP-passive' | 'TCP-active'>('TCP-passive')
let playSession: GbPlayResult | null = null

const toWss = (url?: string) =>
  url && window.location.protocol === 'https:' ? url.replace(/^ws:\/\//, 'wss://') : url

const urls = computed(() => {
  const u = playSession
  if (!u || playError.value) return []
  return [
    { label: 'WS-FLV', url: toWss(u.wsFlvUrl) },
    { label: 'HTTP-FLV', url: u.flvUrl },
    { label: 'HLS', url: u.hlsUrl },
    { label: 'WebRTC', url: u.rtcUrl },
  ].filter((x): x is { label: string; url: string } => !!x.url)
})

const canStartRecording = computed(
  () => !!props.channel.deviceId && props.channel.parental !== 1 && props.channel.status === 'ON',
)

async function startPlay() {
  if (props.channel.parental === 1 || playLoading.value) return
  playLoading.value = true
  playError.value = ''
  try {
    const { data } = await startGbPlayApi({
      deviceId: props.channel.deviceId ?? '',
      channelId: props.channel.channelId,
      transport: transport.value,
    })
    playSession = data
    const url = toWss(data.wsFlvUrl) || data.flvUrl
    if (!url) {
      playError.value = '后端未返回播放地址'
      return
    }
    playUrl.value = url
  } catch (e) {
    playError.value = e instanceof Error ? e.message : '点播失败'
  } finally {
    playLoading.value = false
  }
}

function stopPlay() {
  const session = playSession
  playSession = null
  playUrl.value = ''
  playError.value = ''
  if (session) stopGbPlayApi({ streamId: session.streamId }).catch(() => {})
}

function onSwitchTransport(value: 'UDP' | 'TCP-passive' | 'TCP-active') {
  transport.value = value
  if (playSession) {
    const session = playSession
    playSession = null
    stopGbPlayApi({ streamId: session.streamId })
      .catch(() => {})
      .then(() => startPlay())
  }
}

function onPlayerError(message: string) {
  playError.value = message
}

function onPlayerTimeout() {
  playError.value = '拉流超时，已尝试重连；若持续失败请检查设备或改用 TCP'
}

function onStreamEnd() {
  playUrl.value = ''
  playSession = null
}

/* ---------------- 云端录制 ---------------- */
const recordLoading = ref(false)
const recordConfirm = ref(false)

function askStopRecord() {
  recordConfirm.value = true
}

async function confirmStopRecord() {
  const streamId = props.channel.recordStreamId
  if (!streamId || recordLoading.value) return
  recordLoading.value = true
  try {
    await stopCloudRecordApi(streamId)
    emit('recordChanged', props.channel.id, undefined, undefined)
    toast.success('已停止云端录制')
    recordConfirm.value = false
  } catch {
    // 请求层已统一提示
  } finally {
    recordLoading.value = false
  }
}

async function onToggleRecord() {
  if (recordLoading.value) return
  if (props.channel.recordStreamId) {
    askStopRecord()
    return
  }
  if (!canStartRecording.value) return
  recordLoading.value = true
  try {
    const { data } = await startCloudRecordApi({
      deviceId: props.channel.deviceId || '',
      channelId: props.channel.channelId,
    })
    emit('recordChanged', props.channel.id, data, 'INVITING')
    toast.success('已发起云端录制')
  } catch {
    // 请求层已统一提示
  } finally {
    recordLoading.value = false
  }
}

/* ---------------- 大窗口监控 / 回放 ---------------- */
const monitorOpen = ref(false)
const playbackOpen = ref(false)

onBeforeUnmount(stopPlay)
</script>

<template>
  <div class="channel-play-panel">
    <div v-if="channel.parental !== 1" class="channel-play-panel__stage">
      <GbPlayer
        v-if="playUrl"
        :src="playUrl"
        :video-buffer="0.2"
        :show-transport="true"
        :transport="transport"
        :show-zoom="false"
        :show-fullscreen-btn="false"
        :show-screenshot-btn="false"
        :show-mute-btn="false"
        :show-info-btn="false"
        @error="onPlayerError"
        @stream-end="onStreamEnd"
        @timeout="onPlayerTimeout"
        @switch-transport="onSwitchTransport"
      >
        <template #toolbar-extra>
          <el-button text :title="'回放'" @click="playbackOpen = true">
            <BaseIcon name="clock" :size="15" />
          </el-button>
          <el-button text :title="'大窗口监控'" @click="monitorOpen = true">
            <BaseIcon name="maximize" :size="15" />
          </el-button>
        </template>
      </GbPlayer>
      <template v-else>
        <button
          type="button"
          class="channel-play-panel__play"
          :disabled="playLoading"
          aria-label="播放"
          @click="startPlay"
        >
          <BaseIcon v-if="playLoading" name="refresh" :size="22" class="is-spin" />
          <BaseIcon v-else name="play" :size="22" />
        </button>
        <el-button text class="channel-play-panel__float" @click="playbackOpen = true">
          <BaseIcon name="clock" :size="15" />
          回放
        </el-button>
        <el-button text class="channel-play-panel__float channel-play-panel__float--right" @click="monitorOpen = true">
          <BaseIcon name="maximize" :size="15" />
          大窗口监控
        </el-button>
      </template>
    </div>
    <p v-if="playError" class="channel-play-panel__error">{{ playError }}</p>

    <div v-if="urls.length" class="channel-play-panel__urls">
      <div v-for="item in urls" :key="item.label" class="channel-play-url">
        <span class="channel-play-url__label">{{ item.label }}</span>
        <code class="channel-play-url__value" :title="item.url">{{ item.url }}</code>
      </div>
    </div>

    <div v-if="channel.parental !== 1" class="channel-play-panel__record">
      <div class="channel-play-panel__record-meta">
        <strong>云端录制</strong>
        <span>{{ channel.recordStatus === 'INVITING' ? '连接中' : channel.recordStreamId ? '录制中' : '未录制' }}</span>
      </div>
      <el-button
        plain
        :type="channel.recordStreamId ? 'danger' : 'primary'"
        :loading="recordLoading"
        :disabled="!channel.recordStreamId && !canStartRecording"
        @click="onToggleRecord"
      >
        <template #icon><BaseIcon :name="channel.recordStreamId ? 'pause' : 'play'" :size="15" /></template>
        {{ channel.recordStreamId ? '停止录制' : '开启录制' }}
      </el-button>
    </div>

    <GbMonitorDialog
      v-if="channel.parental !== 1"
      v-model:open="monitorOpen"
      :channel="channel"
      :reuse-stream="!!playUrl"
    />
    <GbPlaybackDialog
      v-if="channel.parental !== 1"
      v-model:open="playbackOpen"
      :channel="channel"
    />
    <ConfirmDialog
      v-model="recordConfirm"
      title="停止云端录制"
      message="确定停止该通道的云端录制吗？已生成的录像文件会保留。"
      confirm-text="确认停止"
      tone="danger"
      icon="pause"
      :loading="recordLoading"
      @confirm="confirmStopRecord"
    />
  </div>
</template>

<style scoped>
.channel-play-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.channel-play-panel__stage {
  position: relative;
  aspect-ratio: 16 / 9;
  overflow: hidden;
  border-radius: var(--radius-sm);
  background: #000;
}

.channel-play-panel__play {
  position: absolute;
  inset: 0;
  margin: auto;
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.5);
  color: rgba(255, 255, 255, 0.85);
  cursor: pointer;
}

.channel-play-panel__play:hover {
  background: rgba(0, 0, 0, 0.7);
}

.channel-play-panel__float {
  position: absolute;
  bottom: 8px;
  right: 56px;
  color: rgba(255, 255, 255, 0.8);
}

.channel-play-panel__float--right {
  right: 8px;
}

.channel-play-panel__error {
  margin: 0;
  font-size: 12px;
  color: var(--danger);
}

.channel-play-panel__urls {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.channel-play-url {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px;
  border: 1px solid var(--border-soft);
  border-radius: var(--radius-xs);
  background: var(--surface-2);
}

.channel-play-url__label {
  flex-shrink: 0;
  width: 60px;
  font-size: 11.5px;
  color: var(--text-3);
}

.channel-play-url__value {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--text-1);
}

.channel-play-panel__record {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border: 1px solid var(--border-soft);
  border-radius: var(--radius-sm);
}

.channel-play-panel__record-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 13px;
  color: var(--text-1);
}

.channel-play-panel__record-meta span {
  font-size: 12px;
  color: var(--text-3);
}

.is-spin {
  animation: channel-spin 1s linear infinite;
}

@keyframes channel-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
