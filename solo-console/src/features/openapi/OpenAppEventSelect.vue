<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { getOpenApiEventListApi } from '@/api/openapi'
import type { OpenApiEvent } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'

const props = defineProps<{ modelValue?: string }>()
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()

const events = ref<OpenApiEvent[]>([])
const loading = ref(false)
const error = ref('')

const selectedCodes = computed(() =>
  (props.modelValue ?? '')
    .split(',')
    .map((code) => code.trim())
    .filter(Boolean),
)

async function load() {
  loading.value = true
  error.value = ''
  try {
    events.value = (await getOpenApiEventListApi()).data
  } catch {
    error.value = '事件目录加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)

function toggle(code: string) {
  const next = selectedCodes.value.includes(code)
    ? selectedCodes.value.filter((item) => item !== code)
    : [...selectedCodes.value, code]
  emit('update:modelValue', next.join(','))
}
</script>

<template>
  <div class="event-select">
    <span v-if="loading" class="event-select__hint">正在加载事件目录…</span>
    <span v-else-if="error" class="event-select__error">
      {{ error }}
      <button type="button" class="event-select__retry" @click="load">
        <BaseIcon name="refresh" :size="13" />
        重试
      </button>
    </span>
    <template v-else>
      <el-checkbox
        v-for="event in events"
        :key="event.code"
        :model-value="selectedCodes.includes(event.code)"
        :title="event.description || event.name"
        @change="toggle(event.code)"
      >
        {{ event.name }}
      </el-checkbox>
      <span v-if="!events.length" class="event-select__hint">暂无可订阅事件</span>
    </template>
  </div>
</template>

<style scoped>
.event-select {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 16px;
  min-height: 32px;
}

.event-select__hint {
  font-size: 12.5px;
  color: var(--text-3);
}

.event-select__error {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--danger);
}

.event-select__retry {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--primary);
  font-size: 12.5px;
  cursor: pointer;
  background: none;
  border: 0;
  padding: 0;
}
</style>
