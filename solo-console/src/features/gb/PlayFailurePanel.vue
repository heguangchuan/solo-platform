<script setup lang="ts">
/**
 * 点播失败诊断面板：替代笼统的「暂无播放」，展示精确原因、下级平台标识、排查建议与可复制的链路 ID。
 * 诊断来源有两类：后端点播阶段返回的 PlayDiagnosis，以及前端播放器拉流失败时按会话信息构造的诊断。
 */
import { computed } from 'vue'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import { useToastStore } from '@/stores/toast'
import type { PlayDiagnosis } from '@/types/api'

const props = defineProps<{
  diagnosis: PlayDiagnosis
}>()

const emit = defineEmits<{
  retry: []
}>()

const toast = useToastStore()

/** 链路 ID 行：只展示有值的项，指定顺序便于按排查习惯阅读 */
const traceItems = computed(() => {
  const t = props.diagnosis.trace
  if (!t) return []
  const rows: Array<{ label: string; value: string }> = []
  const push = (label: string, value?: string | number | null) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      rows.push({ label, value: String(value) })
    }
  }
  push('设备编码', t.deviceId)
  push('通道编码', t.channelId)
  push('流 ID', t.streamId)
  push('Call-ID', t.callId)
  push('SSRC', t.ssrc)
  push('RTP 端口', t.rtpPort)
  push('流媒体节点', t.mediaServerId)
  push('传输模式', t.transport)
  push('码流', t.streamNumber)
  return rows
})

const traceText = computed(() => traceItems.value.map((r) => `${r.label}: ${r.value}`).join('\n'))

async function copyTrace() {
  if (!traceText.value) return
  try {
    await navigator.clipboard.writeText(traceText.value)
    toast.success('链路 ID 已复制')
  } catch {
    toast.warning('复制失败，请手动选择文本')
  }
}
</script>

<template>
  <div class="play-failure">
    <div class="play-failure__head">
      <span class="play-failure__icon">
        <BaseIcon name="alert" :size="18" />
      </span>
      <div class="play-failure__titles">
        <div class="play-failure__title">
          {{ diagnosis.title }}
          <span v-if="diagnosis.lowerPlatform" class="play-failure__badge">下级平台</span>
        </div>
        <div v-if="diagnosis.lowerPlatformName" class="play-failure__platform">
          下级平台：{{ diagnosis.lowerPlatformName }}
        </div>
      </div>
    </div>

    <p v-if="diagnosis.detail" class="play-failure__detail">{{ diagnosis.detail }}</p>

    <div v-if="diagnosis.advice?.length" class="play-failure__section">
      <div class="play-failure__section-title">排查建议</div>
      <ol class="play-failure__advice">
        <li v-for="(item, i) in diagnosis.advice" :key="i">{{ item }}</li>
      </ol>
    </div>

    <div v-if="traceItems.length" class="play-failure__section">
      <div class="play-failure__section-title">
        链路 ID
        <el-button text size="small" @click="copyTrace">
          <template #icon><BaseIcon name="copy" :size="13" /></template>
          复制
        </el-button>
      </div>
      <div class="play-failure__trace">
        <div v-for="row in traceItems" :key="row.label" class="play-failure__trace-row">
          <span class="play-failure__trace-label">{{ row.label }}</span>
          <span class="play-failure__trace-value">{{ row.value }}</span>
        </div>
      </div>
    </div>

    <div class="play-failure__actions">
      <el-button plain type="primary" size="small" @click="emit('retry')">
        <template #icon><BaseIcon name="refresh" :size="14" /></template>
        重新点播
      </el-button>
    </div>
  </div>
</template>

<style scoped>
.play-failure {
  position: absolute;
  inset: 0 0 36px;
  overflow-y: auto;
  padding: 20px 24px;
  color: var(--text-1);
  background: rgba(12, 14, 20, 0.92);
}

.play-failure__head {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.play-failure__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  color: var(--danger, #f87171);
  background: rgba(248, 113, 113, 0.14);
}

.play-failure__titles {
  min-width: 0;
}

.play-failure__title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
}

.play-failure__badge {
  display: inline-flex;
  align-items: center;
  padding: 1px 7px;
  border-radius: 4px;
  font-size: 11px;
  font-weight: 500;
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.15);
  border: 1px solid rgba(251, 191, 36, 0.3);
}

.play-failure__platform {
  margin-top: 3px;
  font-size: 12px;
  color: var(--text-2);
}

.play-failure__detail {
  margin: 12px 0 0;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--text-2);
}

.play-failure__section {
  margin-top: 16px;
}

.play-failure__section-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-3);
}

.play-failure__advice {
  margin: 0;
  padding-left: 20px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-2);
}

.play-failure__advice li + li {
  margin-top: 2px;
}

.play-failure__trace {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px 16px;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  background: rgba(255, 255, 255, 0.03);
}

.play-failure__trace-row {
  display: flex;
  gap: 6px;
  min-width: 0;
  font-size: 11.5px;
  line-height: 1.5;
}

.play-failure__trace-label {
  flex: none;
  color: var(--text-3);
}

.play-failure__trace-value {
  min-width: 0;
  color: var(--text-1);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.play-failure__actions {
  margin-top: 16px;
}
</style>
