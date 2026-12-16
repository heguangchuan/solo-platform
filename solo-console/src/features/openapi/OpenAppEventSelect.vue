<template>
  <div class="flex flex-wrap gap-x-4 gap-y-2">
    <div v-if="loading" class="flex items-center gap-2 text-xs text-muted-foreground">
      <IconLoader2 class="size-3.5 animate-spin" />
      加载中…
    </div>

    <div v-else-if="error" class="flex items-center gap-2 text-xs">
      <span class="text-destructive">{{ error }}</span>
      <Button variant="ghost" size="sm" class="h-6 px-1.5 text-xs" @click="load">重试</Button>
    </div>

    <template v-else>
      <label
        v-for="event in events"
        :key="event.code"
        class="flex cursor-pointer items-center gap-1.5 text-xs"
      >
        <Checkbox
          as="span"
          :model-value="selectedCodes.includes(event.code)"
          tabindex="-1"
          class="pointer-events-none inline-block"
        />
        <input
          type="checkbox"
          class="sr-only"
          :checked="selectedCodes.includes(event.code)"
          @change="toggle(event.code)"
        />
        {{ event.name }}
      </label>

      <span v-if="!events.length" class="text-xs text-muted-foreground">暂无可订阅事件</span>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { IconLoader2 } from '@tabler/icons-vue'
import { Checkbox } from '@/components/ui/checkbox'
import Button from '@/components/ui/button/Button.vue'
import { getOpenApiEventListApi } from '@/api/openapi'
import type { OpenApiEvent } from '@/types/api'

const props = defineProps<{ modelValue?: string }>()
const emit = defineEmits<{
  'update:modelValue': [value: string]
}>()

const events = ref<OpenApiEvent[]>([])
const loading = ref(false)
const error = ref('')

const selectedCodes = computed(() =>
  (props.modelValue ?? '')
    .split(',')
    .map((code) => code.trim())
    .filter(Boolean),
)

const load = async () => {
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

const toggle = (code: string) => {
  const next = selectedCodes.value.includes(code)
    ? selectedCodes.value.filter((item) => item !== code)
    : [...selectedCodes.value, code]
  emit('update:modelValue', next.join(','))
}
</script>
