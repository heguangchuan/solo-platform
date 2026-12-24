<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { searchGbDeviceApi, getGbDeviceApi } from '@/api/gb28181'
import type { GbDevice } from '@/types/api'

const PAGE_SIZE = 30

const props = defineProps<{
  /** 设备国标编码；空 = 全部设备 */
  modelValue?: string
}>()
const emit = defineEmits<{
  'update:modelValue': [value: string | undefined]
}>()

const loading = ref(false)
const devices = ref<GbDevice[]>([])
const page = ref(1)
const finished = ref(false)
const keyword = ref('')

/** 已选设备：可能不在当前搜索结果中，单独缓存以解析名称 */
const selectedDevice = ref<GbDevice | null>(null)

const displayName = (d: GbDevice) => d.name || d.reportName || d.deviceId

const load = async (reset = false) => {
  if (loading.value) return
  if (!reset && finished.value) return
  if (reset) {
    page.value = 1
    finished.value = false
  }
  loading.value = true
  try {
    const res = (
      await searchGbDeviceApi({
        keyword: keyword.value.trim() || undefined,
        page: page.value,
        pageSize: PAGE_SIZE,
      })
    ).data
    devices.value = reset ? res.rows : [...devices.value, ...res.rows]
    if (devices.value.length >= res.total || res.rows.length === 0) {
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
    devices.value.find((d) => d.deviceId === props.modelValue) ??
    (selectedDevice.value?.deviceId === props.modelValue ? selectedDevice.value : undefined),
)

const resolveSelected = async (deviceId?: string) => {
  if (!deviceId) {
    selectedDevice.value = null
    return
  }
  if (devices.value.some((d) => d.deviceId === deviceId)) return
  try {
    selectedDevice.value = (await getGbDeviceApi(deviceId)).data
  } catch {
    selectedDevice.value = null
  }
}

watch(
  () => props.modelValue,
  (v) => resolveSelected(v),
  { immediate: true },
)

const onVisibleChange = (visible: boolean) => {
  if (visible) {
    keyword.value = ''
    void load(true)
  }
}

const mergedOptions = computed(() => {
  const list = [...devices.value]
  if (selected.value && !list.some((d) => d.deviceId === selected.value?.deviceId)) {
    list.unshift(selected.value)
  }
  return list.map((d) => ({
    value: d.deviceId,
    label: `${displayName(d)}  ${d.deviceId}`,
    status: d.status,
  }))
})
</script>

<template>
  <el-select
    :model-value="modelValue"
    clearable
    filterable
    remote
    reserve-keyword
    :remote-method="onRemoteSearch"
    :loading="loading"
    placeholder="全部设备"
    class="gb-device-select"
    @visible-change="onVisibleChange"
    @update:model-value="(v?: string) => emit('update:modelValue', v || undefined)"
    @scroll="(e: Event) => { const el = e.target as HTMLElement; if (!finished && el.scrollTop + el.clientHeight >= el.scrollHeight - 24) load(false) }"
  >
    <el-option label="全部设备" value="" />
    <el-option
      v-for="opt in mergedOptions"
      :key="opt.value"
      :label="opt.label"
      :value="opt.value"
    />
  </el-select>
</template>

<style scoped>
.gb-device-select {
  width: 100%;
}
</style>
