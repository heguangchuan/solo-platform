<script setup lang="ts">
import { ref } from 'vue'
import { useToastStore } from '@/stores/toast'
import BaseIcon from '@/components/aura/BaseIcon.vue'

const props = defineProps<{ label: string; value: string }>()

const toast = useToastStore()
const copied = ref(false)

async function onCopy() {
  try {
    await navigator.clipboard.writeText(props.value)
    copied.value = true
    setTimeout(() => (copied.value = false), 1500)
  } catch {
    toast.error('复制失败', '请手动选择并复制。')
  }
}
</script>

<template>
  <div class="secret-row">
    <span v-if="label" class="secret-row__label">{{ label }}</span>
    <code class="secret-row__value" :title="value">{{ value }}</code>
    <el-button
      class="secret-row__copy"
      plain
      size="small"
      :title="copied ? '已复制' : '复制'"
      :aria-label="copied ? '已复制' : `复制 ${label}`"
      @click="onCopy"
    >
      <template #icon><BaseIcon :name="copied ? 'check' : 'copy'" :size="14" /></template>
    </el-button>
  </div>
</template>

<style scoped>
.secret-row {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.secret-row__label {
  flex-shrink: 0;
  width: 88px;
  font-size: 12.5px;
  color: var(--text-3);
}

.secret-row__value {
  flex: 1;
  min-width: 0;
  padding: 5px 8px;
  border-radius: var(--radius-xs);
  border: 1px solid var(--border-soft);
  background: var(--surface-2);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--text-1);
  word-break: break-all;
}

.secret-row__copy {
  flex-shrink: 0;
}
</style>
