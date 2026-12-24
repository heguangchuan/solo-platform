<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { getGbDeviceChannelPageApi } from '@/api/gb28181'
import type { GbDeviceChannel } from '@/types/api'

const PAGE_SIZE = 30

const props = defineProps<{
  /** 通道国标编码；空 = 全部通道 */
  modelValue?: string
  /** 所属设备国标编码；未选设备时通道选择不可用 */
  deviceId?: string
}>()
const emit = defineEmits<{
  'update:modelValue': [value: string | undefined]
}>()

const keyword = ref('')
const loading = ref(false)
const channels = ref<GbDeviceChannel[]>([])
const page = ref(1)
const finished = ref(false)

/** 已选通道：可能不在当前分页结果中，单独缓存以解析名称 */
const selectedChannel = ref<GbDeviceChannel | null>(null)

const displayName = (c: GbDeviceChannel) => c.name || c.reportName || c.channelId

const load = async (reset = false) => {
  if (!props.deviceId || loading.value) return
  if (!reset && finished.value) return
  if (reset) {
    page.value = 1
    finished.value = false
  }
  loading.value = true
  try {
    const res = (
      await getGbDeviceChannelPageApi({
        deviceId: props.deviceId,
        // 仅叶子通道可挂录像计划
        parental: 0,
        name: keyword.value.trim() || undefined,
        page: page.value,
        pageSize: PAGE_SIZE,
      })
    ).data
    channels.value = reset ? res.rows : [...channels.value, ...res.rows]
    if (channels.value.length >= res.total || res.rows.length === 0) {
      finished.value = true
    } else {
      page.value += 1
    }
  } finally {
    loading.value = false
  }
}

let debounceTimer: ReturnType<typeof setTimeout> | null = null
function onRemoteSearch(query: string) {
  keyword.value = query
  if (debounceTimer) clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => void load(true), 300)
}

const selected = computed(
  () =>
    channels.value.find((c) => c.channelId === props.modelValue) ??
    (selectedChannel.value?.channelId === props.modelValue ? selectedChannel.value : undefined),
)

const resolveSelected = async (channelId?: string) => {
  if (!channelId || !props.deviceId) {
    selectedChannel.value = null
    return
  }
  if (channels.value.some((c) => c.channelId === channelId)) return
  try {
    const res = (
      await getGbDeviceChannelPageApi({
        deviceId: props.deviceId,
        parental: 0,
        channelId,
        page: 1,
        pageSize: 1,
      })
    ).data
    selectedChannel.value = res.rows[0] ?? null
  } catch {
    selectedChannel.value = null
  }
}

watch(
  () => [props.modelValue, props.deviceId],
  ([v]) => resolveSelected(v as string | undefined),
  { immediate: true },
)

/* 设备切换：清空通道并重建 */
watch(
  () => props.deviceId,
  () => {
    channels.value = []
    finished.value = false
    emit('update:modelValue', undefined)
  },
)

const onVisibleChange = (visible: boolean) => {
  if (visible) {
    keyword.value = ''
    void load(true)
  }
}

const mergedOptions = computed(() => {
  const list = [...channels.value]
  if (selected.value && !list.some((c) => c.channelId === selected.value?.channelId)) {
    list.unshift(selected.value)
  }
  return list.map((c) => ({
    value: c.channelId,
    label: `${displayName(c)}  ${c.channelId}`,
  }))
})
</script>

<template>
  <el-select
    :model-value="modelValue"
    :disabled="!deviceId"
    clearable
    filterable
    remote
    reserve-keyword
    :remote-method="onRemoteSearch"
    :loading="loading"
    :placeholder="deviceId ? '全部通道' : '请先选择设备'"
    class="gb-channel-select"
    @visible-change="onVisibleChange"
    @update:model-value="(v?: string) => emit('update:modelValue', v || undefined)"
    @scroll="(e: Event) => { const el = e.target as HTMLElement; if (!finished && el.scrollTop + el.clientHeight >= el.scrollHeight - 24) load(false) }"
  >
    <el-option label="全部通道" value="" />
    <el-option
      v-for="opt in mergedOptions"
      :key="opt.value"
      :label="opt.label"
      :value="opt.value"
    />
  </el-select>
</template>

<style scoped>
.gb-channel-select {
  width: 100%;
}
</style>
