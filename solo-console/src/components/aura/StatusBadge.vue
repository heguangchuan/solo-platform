<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    status?: string
    type?: string
  }>(),
  { status: 'active', type: 'user' },
)

const MAP: Record<string, Record<string, { label: string; tone: string }>> = {
  user: {
    active: { label: '正常', tone: 'success' },
    disabled: { label: '已停用', tone: 'muted' },
    pending: { label: '待激活', tone: 'warning' },
  },
  role: {
    active: { label: '已启用', tone: 'success' },
    disabled: { label: '已停用', tone: 'muted' },
  },
}

const meta = computed(() => MAP[props.type]?.[props.status] || { label: props.status, tone: 'muted' })
</script>

<template>
  <span class="badge" :class="`badge--${meta.tone}`">
    <i class="badge__dot" />
    {{ meta.label }}
  </span>
</template>

<style scoped>
.badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 8px;
  border-radius: var(--radius-xs);
  font-size: 12px;
  font-weight: 500;
  line-height: 1;
  white-space: nowrap;
}

.badge__dot {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background: currentColor;
}

.badge--success {
  color: var(--success);
  background: var(--success-soft);
}

.badge--warning {
  color: var(--warning);
  background: var(--warning-soft);
}

.badge--muted {
  color: var(--text-2);
  background: var(--surface-3);
}

.badge--muted .badge__dot {
  background: var(--text-3);
}
</style>
