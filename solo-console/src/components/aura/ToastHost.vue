<script setup lang="ts">
import { useToastStore, type ToastType } from '@/stores/toast'
import BaseIcon from './BaseIcon.vue'

const toast = useToastStore()

const META: Record<ToastType, { icon: string; tone: string }> = {
  success: { icon: 'check-circle', tone: 'teal' },
  info: { icon: 'info', tone: 'indigo' },
  warning: { icon: 'alert', tone: 'amber' },
  error: { icon: 'x-circle', tone: 'rose' },
}
</script>

<template>
  <Teleport to="body">
    <div class="toast-host" aria-live="polite" aria-atomic="false">
      <TransitionGroup name="toast">
        <div
          v-for="item in toast.items"
          :key="item.id"
          class="toast-item"
          :class="[`tone-${META[item.type].tone}`, { 'is-clickable': item.onClick }]"
          @click="item.onClick?.()"
        >
          <span class="toast-item__icon">
            <BaseIcon :name="META[item.type].icon" :size="19" />
          </span>
          <div class="toast-item__body">
            <strong class="toast-item__title">{{ item.title }}</strong>
            <p v-if="item.message" class="toast-item__message">{{ item.message }}</p>
          </div>
          <button type="button" class="toast-item__close" aria-label="关闭提示" @click.stop="toast.remove(item.id)">
            <BaseIcon name="close" :size="15" />
          </button>
        </div>
      </TransitionGroup>
    </div>
  </Teleport>
</template>

<style scoped>
.toast-host {
  position: fixed;
  top: 20px;
  right: 22px;
  z-index: 4000;
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: min(360px, calc(100vw - 32px));
  pointer-events: none;
}

.toast-item {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 12px 12px 12px 14px;
  border-radius: var(--radius-md);
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-lg);
  pointer-events: auto;
  position: relative;
  overflow: hidden;
}

.toast-item.is-clickable {
  cursor: pointer;
}

.toast-item.is-clickable:hover {
  border-color: var(--border-strong);
}

.toast-item::before {
  content: '';
  position: absolute;
  left: 0;
  top: 14px;
  bottom: 14px;
  width: 3px;
  border-radius: 0 4px 4px 0;
  background: var(--tone);
}

.toast-item__icon {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-sm);
  flex-shrink: 0;
  color: var(--tone);
  background: var(--tone-soft);
}

.toast-item__body {
  flex: 1;
  min-width: 0;
  padding-top: 1px;
}

.toast-item__title {
  display: block;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text-1);
  line-height: 1.45;
}

.toast-item__message {
  margin-top: 2px;
  font-size: 12.5px;
  color: var(--text-2);
  line-height: 1.55;
  word-break: break-word;
}

.toast-item__close {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: var(--radius-xs);
  color: var(--text-3);
  flex-shrink: 0;
  transition: background-color 0.16s ease, color 0.16s ease;
}

.toast-item__close:hover {
  color: var(--text-1);
  background: var(--surface-3);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.26s ease, transform 0.32s var(--ease);
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateX(12px);
}

.toast-move {
  transition: transform 0.26s var(--ease);
}
</style>
