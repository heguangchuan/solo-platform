<script setup lang="ts">
import BaseIcon from './BaseIcon.vue'

withDefaults(
  defineProps<{
    modelValue?: boolean
    title?: string
    subtitle?: string
    width?: string
    closeOnBackdrop?: boolean
    closeOnEsc?: boolean
    showClose?: boolean
  }>(),
  {
    modelValue: false,
    title: '',
    subtitle: '',
    width: '560px',
    closeOnBackdrop: false,
    closeOnEsc: true,
    showClose: true,
  },
)

const emit = defineEmits<{ 'update:modelValue': [value: boolean] }>()

function close() {
  emit('update:modelValue', false)
}

function onUpdate(value: boolean) {
  emit('update:modelValue', value)
}
</script>

<template>
  <el-dialog
    v-if="modelValue"
    :model-value="modelValue"
    :width="width"
    class="modal-panel aura-dialog"
    :show-close="false"
    :close-on-click-modal="closeOnBackdrop"
    :close-on-press-escape="closeOnEsc"
    align-center
    append-to-body
    @update:model-value="onUpdate"
  >
    <template #header>
      <header class="modal-head">
        <div class="modal-head__text">
          <h3 class="modal-head__title">{{ title }}</h3>
          <p v-if="subtitle" class="modal-head__subtitle">{{ subtitle }}</p>
        </div>
        <button v-if="showClose" type="button" class="modal-head__close" aria-label="关闭弹窗" @click="close">
          <BaseIcon name="close" :size="16" />
        </button>
      </header>
    </template>

    <div class="modal-body">
      <slot />
    </div>

    <template v-if="$slots.footer" #footer>
      <footer class="modal-foot">
        <slot name="footer" />
      </footer>
    </template>
  </el-dialog>
</template>

<style scoped>
.modal-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 20px 12px;
}

.modal-head__title {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-1);
  line-height: 1.4;
}

.modal-head__subtitle {
  margin-top: 3px;
  font-size: 13px;
  color: var(--text-3);
  line-height: 1.5;
}

.modal-head__close {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  margin: -2px -6px 0 0;
  border-radius: var(--radius-xs);
  color: var(--text-3);
  flex-shrink: 0;
  transition: color 0.16s ease, background-color 0.16s ease;
}

.modal-head__close:hover {
  color: var(--text-1);
  background: var(--surface-3);
}

.modal-body {
  min-height: 0;
}

.modal-foot {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding: 12px 20px;
  border-top: 1px solid var(--border-soft);
}

@media (max-width: 640px) {
  .modal-head {
    padding: 14px 16px 10px;
  }

  .modal-foot {
    padding: 10px 16px;
  }
}
</style>
