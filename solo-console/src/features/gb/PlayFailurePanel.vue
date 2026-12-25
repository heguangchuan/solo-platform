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
  close: []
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
  push('链路 ID', t.requestId)
  push('返回码', t.sipStatus)
  push('失败类型', props.diagnosis.category)
  push('SIP Call-ID', t.callId)
  push('设备编码', t.deviceId)
  push('通道编码', t.channelId)
  push('流 ID', t.streamId)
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
    toast.success('链路信息已复制')
  } catch {
    toast.warning('复制失败，请手动选择文本')
  }
}
</script>

<template>
  <div class="backdrop">
    <section class="failure" role="alert">
      <header>
        <span class="warning"><BaseIcon name="alert" :size="20" /></span>
        <h3>{{ diagnosis.title }}</h3>
      </header>
      <p v-if="diagnosis.detail">{{ diagnosis.detail }}</p>
      <p>{{ diagnosis.advice }}</p>
      <button v-if="diagnosis.trace?.requestId" class="trace" title="复制链路信息" @click="copyTrace">
        <span>链路 ID</span>
        <code>{{ diagnosis.trace.requestId }}</code>
        <BaseIcon name="copy" :size="14" />
      </button>
      <footer>
        <el-button @click="emit('close')">
          <template #icon><BaseIcon name="close" :size="14" /></template>
          关闭
        </el-button>
        <el-button type="primary" @click="emit('retry')">
          <template #icon><BaseIcon name="refresh" :size="14" /></template>
          重试
        </el-button>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.backdrop {
  position: absolute;
  inset: 0 0 36px;
  display: flex;
  overflow: auto;
  padding: 16px;
  background: var(--surface-2);
}
.failure {
  margin: auto;
  width: min(100%, 420px);
  box-sizing: border-box;
  padding: 20px;
  border: 1px solid var(--border-soft);
  border-radius: var(--radius-md);
  background: var(--surface);
  color: var(--text-1);
  box-shadow: var(--shadow-md);
  font-size: 13px;
  line-height: 1.65;
  text-align: left;
}
header, .trace, footer { display: flex; align-items: center; }
header { gap: 10px; margin-bottom: 12px; }
.warning {
  display: grid;
  place-items: center;
  flex: none;
  width: 34px;
  height: 34px;
  color: var(--warning);
  background: var(--warning-soft);
  border-radius: 50%;
}
h3 { margin: 0; font-size: 16px; }
p { margin: 3px 0; color: var(--text-2); }
.trace {
  width: 100%;
  gap: 8px;
  margin-top: 14px;
  padding: 8px 10px;
  border: none;
  border-radius: var(--radius-xs);
  color: var(--text-3);
  background: var(--surface-2);
  cursor: pointer;
  font-size: 12px;
}
.trace:hover { color: var(--primary); background: var(--surface-hover); }
.trace span { white-space: nowrap; }
code { overflow-wrap: anywhere; margin-right: auto; }
footer { justify-content: flex-end; margin-top: 18px; }
</style>
