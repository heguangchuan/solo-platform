<script setup lang="ts">
import { computed, ref } from 'vue'
import { startCloudRecordApi, stopCloudRecordApi } from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbDeviceChannel } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'

const props = defineProps<{ channel: GbDeviceChannel }>()
const emit = defineEmits<{
  recordChanged: [id: string, streamId: string | undefined, status: GbDeviceChannel['recordStatus']]
}>()

const toast = useToastStore()
const recordLoading = ref(false)
const recordConfirm = ref(false)

const canStartRecording = computed(
  () => !!props.channel.deviceId && props.channel.parental !== 1 && props.channel.status === 'ON',
)

const statusText = computed(() =>
  props.channel.recordStatus === 'INVITING'
    ? '连接中'
    : props.channel.recordStreamId
      ? '录制中'
      : '未录制',
)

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
    recordConfirm.value = true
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
</script>

<template>
  <div class="channel-record-panel">
    <div class="channel-record-panel__meta">
      <strong>云端录制</strong>
      <span>{{ statusText }}</span>
    </div>
    <p class="channel-record-panel__desc">
      录制通道实时视频并保存为云端录像文件，可在「云端录像」页面回放与下载。
    </p>
    <div class="channel-record-panel__actions">
      <el-button
        plain
        :type="channel.recordStreamId ? 'danger' : 'primary'"
        :loading="recordLoading"
        :disabled="!channel.recordStreamId && !canStartRecording"
        @click="onToggleRecord"
      >
        <template #icon>
          <BaseIcon :name="channel.recordStreamId ? 'pause' : 'circle'" :size="15" />
        </template>
        {{ channel.recordStreamId ? '停止录制' : '开启录制' }}
      </el-button>
    </div>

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
.channel-record-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.channel-record-panel__meta {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 14px;
  color: var(--text-1);
}

.channel-record-panel__meta span {
  font-size: 12px;
  color: var(--text-3);
}

.channel-record-panel__desc {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--text-2);
}

.channel-record-panel__actions {
  display: flex;
  justify-content: flex-end;
}
</style>
