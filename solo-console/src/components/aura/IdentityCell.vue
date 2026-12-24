<script setup lang="ts">
import BaseIcon from './BaseIcon.vue'

defineProps<{
  icon: string
  title: string
  subtitle?: string
  tone?: 'sky' | 'indigo' | 'violet'
}>()
</script>

<template>
  <div class="identity-cell">
    <span class="identity-cell__icon" :class="'tone-' + (tone || 'indigo')">
      <BaseIcon :name="icon" :size="17" />
    </span>
    <div class="identity-cell__text">
      <strong>{{ title }}</strong>
      <span v-if="subtitle">{{ subtitle }}</span>
    </div>
  </div>
</template>

<style scoped>
.identity-cell {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.identity-cell__icon {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-sm);
  flex-shrink: 0;
  color: var(--tone);
  background: var(--tone-soft);
}

.identity-cell__text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.4;
}

.identity-cell__text strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text-1);
  white-space: nowrap;
}

.identity-cell__text span {
  margin-top: 1px;
  font-size: 12px;
  color: var(--text-3);
  white-space: nowrap;
}
</style>
