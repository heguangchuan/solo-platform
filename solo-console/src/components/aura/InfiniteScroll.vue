<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = withDefaults(
  defineProps<{
    loading?: boolean
    finished?: boolean
    total?: number
    rootSelector?: string
  }>(),
  {
    loading: false,
    finished: false,
    total: 0,
    rootSelector: '.app-content',
  },
)

const emit = defineEmits<{ load: [] }>()

const sentinel = ref<HTMLElement | null>(null)
let observer: IntersectionObserver | null = null

function requestLoad() {
  if (props.loading || props.finished) return
  emit('load')
}

function observe() {
  if (!observer) return
  observer.disconnect()
  if (sentinel.value) observer.observe(sentinel.value)
}

onMounted(() => {
  const root =
    (props.rootSelector && sentinel.value?.closest(props.rootSelector)) ||
    sentinel.value?.closest('.app-content') ||
    null
  observer = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting)) requestLoad()
    },
    { root, rootMargin: '0px 0px 180px 0px', threshold: 0.01 }
  )
  observe()
})

watch(
  () => [props.loading, props.finished, props.total],
  async () => {
    await nextTick()
    observe()
  }
)

onBeforeUnmount(() => {
  observer?.disconnect()
  observer = null
})
</script>

<template>
  <div v-if="total > 0 && !finished" ref="sentinel" class="infinite" aria-live="polite">
    <div v-if="loading" class="infinite__status">
      <span class="spinner" />
      <span>正在加载更多…</span>
    </div>

    <button v-else type="button" class="infinite__more" @click="requestLoad">
      <span class="infinite__pulse" />
      继续向下滚动，自动加载更多
    </button>
  </div>
</template>

<style scoped>
.infinite {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 58px;
  padding: 16px 20px 20px;
}

.infinite__status {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 12.5px;
  color: var(--text-3);
}

.infinite__more {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 34px;
  padding: 0 14px;
  border-radius: 99px;
  font-size: 12.5px;
  color: var(--text-2);
  background: var(--surface-2);
  border: 1px solid var(--border);
  transition: color 0.18s ease, border-color 0.18s ease, background-color 0.18s ease;
}

.infinite__more:hover {
  color: var(--primary);
  border-color: rgba(var(--primary-rgb), 0.35);
  background: var(--primary-softer);
}

.infinite__pulse {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--primary);
  box-shadow: 0 0 0 0 rgba(var(--primary-rgb), 0.4);
  animation: pulse-ring 1.8s infinite;
}

.spinner {
  width: 15px;
  height: 15px;
  border: 2px solid rgba(var(--primary-rgb), 0.2);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
}

@keyframes pulse-ring {
  0% { box-shadow: 0 0 0 0 rgba(var(--primary-rgb), 0.42); }
  70% { box-shadow: 0 0 0 6px rgba(var(--primary-rgb), 0); }
  100% { box-shadow: 0 0 0 0 rgba(var(--primary-rgb), 0); }
}
</style>
