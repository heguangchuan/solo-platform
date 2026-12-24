<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { IconChevronDown, IconSearch, IconX } from '@tabler/icons-vue'
import { loadAllIcons } from './iconLibrary'
import DynamicIcon from './DynamicIcon.vue'

const props = defineProps<{ modelValue: string }>()
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()

const open = ref(false)
const keyword = ref('')
const allNames = ref<string[]>([])
const renderCount = ref(200)
const ready = ref(false)

loadAllIcons().then((icons) => {
  allNames.value = Object.keys(icons).sort()
  ready.value = true
})

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  const names = kw ? allNames.value.filter((name) => name.toLowerCase().includes(kw)) : allNames.value
  return names.slice(0, renderCount.value)
})

function onScroll(event: Event) {
  const el = event.target as HTMLElement
  if (el.scrollTop + el.clientHeight >= el.scrollHeight - 20) renderCount.value += 200
}

function select(name: string) {
  emit('update:modelValue', name)
  open.value = false
}

function clear() {
  emit('update:modelValue', '')
}

watch(open, (value) => {
  if (value) {
    keyword.value = ''
    renderCount.value = 200
  }
})
</script>

<template>
  <el-popover v-model:visible="open" placement="bottom-start" :width="360" trigger="click">
    <template #reference>
      <div class="app-icon-picker-reference">
        <el-input :model-value="props.modelValue" readonly placeholder="请选择图标"
       clearable
     >
          <template #prefix>
            <DynamicIcon v-if="props.modelValue" :name="props.modelValue" :size="15" />
          </template>
          <template #suffix>
            <IconX v-if="props.modelValue" class="app-icon-picker-clear" :size="14" @click.stop="clear" />
            <IconChevronDown v-else :size="14" />
          </template>
        </el-input>
      </div>
    </template>

    <div class="app-icon-picker">
      <div class="app-icon-picker-head">
        <el-input v-model="keyword" clearable :prefix-icon="IconSearch" placeholder="搜索图标名（英文）" />
      </div>
      <div v-if="filtered.length" class="app-icon-picker-grid" @scroll="onScroll">
        <el-button
          v-for="name in filtered"
          :key="name"
          class="app-icon-picker-button"
          :type="props.modelValue === name ? 'primary' : 'default'"
          size="small"
          :title="name"
          @click="select(name)"
        >
          <DynamicIcon :name="name" :size="17" />
        </el-button>
      </div>
      <div v-else class="app-icon-picker-empty">{{ ready ? '未找到匹配图标' : '图标加载中…' }}</div>
    </div>
  </el-popover>
</template>
