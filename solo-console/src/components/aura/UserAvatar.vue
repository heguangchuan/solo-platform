<script setup lang="ts">
import { computed } from 'vue'

const AVATAR_COLORS = [
  '#5b8ff9',
  '#7a5af8',
  '#36a3f7',
  '#13a684',
  '#e6a23c',
  '#f56c6c',
  '#17a2b8',
  '#909399',
]

const props = withDefaults(
  defineProps<{
    name?: string
    tone?: number
    size?: number
  }>(),
  { name: '', tone: 0, size: 36 },
)

const initial = computed(() => {
  const text = (props.name || '?').trim()
  return text ? text.slice(0, 1).toUpperCase() : '?'
})

const style = computed(() => ({
  width: `${props.size}px`,
  height: `${props.size}px`,
  fontSize: `${Math.round(props.size * 0.4)}px`,
  borderRadius: `${Math.round(props.size * 0.28)}px`,
  background: AVATAR_COLORS[Math.abs(props.tone) % AVATAR_COLORS.length]
}))
</script>

<template>
  <span class="avatar" :style="style" aria-hidden="true">{{ initial }}</span>
</template>

<style scoped>
.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  color: #fff;
  font-weight: 600;
  line-height: 1;
  letter-spacing: 0;
  user-select: none;
}
</style>
