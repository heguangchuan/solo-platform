<script setup lang="ts">
const props = withDefaults(
  defineProps<{
    modelValue?: boolean
    disabled?: boolean
    label?: string
  }>(),
  { modelValue: false, disabled: false, label: '' },
)

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  change: [value: boolean]
}>()

function toggle() {
  if (props.disabled) return
  const next = !props.modelValue
  emit('update:modelValue', next)
  emit('change', next)
}
</script>

<template>
  <button
    type="button"
    class="switch"
    :class="{ 'is-checked': modelValue, 'is-disabled': disabled }"
    role="switch"
    :aria-checked="modelValue"
    :aria-label="label || '切换状态'"
    :disabled="disabled"
    @click="toggle"
  >
    <span class="switch__thumb" />
  </button>
</template>

<style scoped>
.switch {
  position: relative;
  display: inline-flex;
  align-items: center;
  width: 40px;
  height: 23px;
  padding: 2px;
  border-radius: 99px;
  background: var(--border-strong);
  transition: background-color 0.22s ease, box-shadow 0.22s ease;
  flex-shrink: 0;
}

.switch__thumb {
  width: 19px;
  height: 19px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.2);
  transition: transform 0.2s ease;
}

.switch.is-checked {
  background: var(--primary);
}

.switch.is-checked .switch__thumb {
  transform: translateX(17px);
}

.switch.is-disabled {
  opacity: 0.48;
  cursor: not-allowed;
}
</style>
