<script setup lang="ts">
import BaseIcon from './BaseIcon.vue'

withDefaults(
  defineProps<{
    title?: string
    description?: string
    icon?: string
  }>(),
  { title: '暂无数据', description: '', icon: 'inbox' },
)
</script>

<template>
  <div class="empty">
    <span class="empty__icon">
      <BaseIcon :name="icon" :size="26" />
    </span>
    <h4 class="empty__title">{{ title }}</h4>
    <p v-if="description" class="empty__desc">{{ description }}</p>
    <div v-if="$slots.default" class="empty__action">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 48px 20px 52px;
  text-align: center;
}

.empty__icon {
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  margin-bottom: 12px;
  border-radius: var(--radius-lg);
  color: var(--primary);
  background: var(--primary-soft);
}

.empty__title {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-1);
}

.empty__desc {
  max-width: 380px;
  margin-top: 6px;
  font-size: 13px;
  color: var(--text-3);
  line-height: 1.65;
}

.empty__action {
  margin-top: 14px;
}
</style>
