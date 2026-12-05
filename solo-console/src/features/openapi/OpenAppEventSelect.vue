<template>
  <div class="space-y-1.5">
    <div v-if="loading" class="flex items-center gap-2 py-1 text-xs text-muted-foreground">
      <IconLoader2 class="size-3.5 animate-spin" />
      正在加载事件目录…
    </div>

    <div v-else-if="error" class="flex flex-col items-start gap-1 text-xs">
      <span class="text-destructive">{{ error }}</span>
      <Button variant="ghost" size="sm" class="h-7 text-xs" @click="load">重试</Button>
    </div>

    <template v-else>
      <label
        v-for="event in events"
        :key="event.code"
        class="flex cursor-pointer items-start gap-2 rounded-md border border-border px-2 py-1.5 hover:bg-muted/40"
      >
        <Checkbox
          as="span"
          :model-value="selectedCodes.includes(event.code)"
          tabindex="-1"
          class="pointer-events-none mt-0.5 inline-block"
        />
        <input
          type="checkbox"
          class="sr-only"
          :checked="selectedCodes.includes(event.code)"
          @change="toggle(event.code)"
        />
        <span class="min-w-0 flex-1">
          <span class="block text-xs">{{ event.name }}</span>
          <span class="block font-mono text-[11px] text-muted-foreground">{{ event.code }}</span>
          <span class="block text-[11px] text-muted-foreground">{{ event.description }}</span>
        </span>
      </label>

      <div v-if="!events.length" class="py-1 text-xs text-muted-foreground">暂无可订阅事件</div>

      <div
        v-if="unknownCodes.length"
        class="flex flex-wrap items-center gap-1 text-[11px] text-amber-500"
      >
        <span>目录中不存在（保存前请移除）：</span>
        <button
          v-for="code in unknownCodes"
          :key="code"
          type="button"
          class="rounded bg-amber-500/10 px-1 font-mono hover:bg-amber-500/20"
          @click="toggle(code)"
        >
          {{ code }} ×
        </button>
      </div>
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
const loaded = ref(false)
const error = ref('')

const selectedCodes = computed(() =>
  (props.modelValue ?? '')
    .split(',')
    .map((code) => code.trim())
    .filter(Boolean),
)

const unknownCodes = computed(() =>
  loaded.value
    ? selectedCodes.value.filter((code) => !events.value.some((event) => event.code === code))
    : [],
)

const load = async () => {
  loading.value = true
  error.value = ''
  try {
    events.value = (await getOpenApiEventListApi()).data
    loaded.value = true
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
