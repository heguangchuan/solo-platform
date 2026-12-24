<script setup lang="ts">
import { computed } from 'vue'
import BaseModal from './BaseModal.vue'
import BaseIcon from './BaseIcon.vue'

const props = withDefaults(
  defineProps<{
    modelValue?: boolean
    title?: string
    message?: string
    confirmText?: string
    cancelText?: string
    tone?: string
    icon?: string
    loading?: boolean
  }>(),
  {
    modelValue: false,
    title: '确认操作',
    message: '',
    confirmText: '确认',
    cancelText: '取消',
    tone: 'danger',
    icon: 'alert',
    loading: false,
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  confirm: []
}>()

const iconTone = computed(() => (props.tone === 'danger' ? 'rose' : props.tone === 'warning' ? 'amber' : 'indigo'))
const confirmType = computed(() => (props.tone === 'danger' ? 'danger' : 'primary'))

function close() {
  if (props.loading) return
  emit('update:modelValue', false)
}
</script>

<template>
  <BaseModal
    :model-value="modelValue"
    :title="title"
    width="440px"
    :close-on-esc="!loading"
    :show-close="!loading"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="confirm" :class="`tone-${iconTone}`">
      <span class="confirm__icon">
        <BaseIcon :name="icon" :size="20" />
      </span>
      <div class="confirm__text">
        <p v-if="message" class="confirm__message">{{ message }}</p>
        <slot />
      </div>
    </div>

    <template #footer>
      <el-button plain :disabled="loading" @click="close">
        <template #icon><BaseIcon name="close" :size="15" /></template>
        {{ cancelText }}
      </el-button>
      <el-button plain :type="confirmType" :loading="loading" @click="emit('confirm')">
        <template #icon><BaseIcon :name="icon" :size="15" /></template>
        {{ loading ? '处理中…' : confirmText }}
      </el-button>
    </template>
  </BaseModal>
</template>

<style scoped>
.confirm {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 2px 0 4px;
}

.confirm__icon {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: var(--radius-md);
  flex-shrink: 0;
  color: var(--tone);
  background: var(--tone-soft);
}

.confirm__text {
  flex: 1;
  min-width: 0;
  padding-top: 1px;
}

.confirm__message {
  font-size: 14px;
  color: var(--text-2);
  line-height: 1.7;
  word-break: break-word;
}
</style>
