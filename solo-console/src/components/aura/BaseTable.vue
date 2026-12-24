<script setup lang="ts" generic="T extends object">
import { ref, watch } from 'vue'
import { ElTable, ElTableColumn, type TableInstance } from 'element-plus'
import InfiniteScroll from './InfiniteScroll.vue'

interface Column {
  key: string
  label: string
  width?: number
  minWidth?: number
  tooltip?: boolean
  fixed?: boolean | 'left' | 'right'
}

const props = defineProps<{
  rows: T[]
  columns: Column[]
  loading?: boolean
  visibleKeys?: Set<string>
  rowKey?: string
  selectable?: (row: T) => boolean
  total?: number
  loadingMore?: boolean
  finished?: boolean
  maxHeight?: number
  embedded?: boolean
  clickable?: boolean
}>()
const expandedKeys = defineModel<string[]>('expandedKeys', { default: () => [] })
const selectedIds = defineModel<string[]>('selectedIds')
const emit = defineEmits<{ load: []; rowClick: [row: T] }>()
const table = ref<TableInstance>()

defineExpose({ scrollToTop: () => table.value?.setScrollTop(0) })

function keyOf(row: T) {
  return String(row[(props.rowKey ?? 'id') as keyof T])
}

function canSelect(row: T) {
  return (props.visibleKeys?.has(keyOf(row)) ?? true) && (props.selectable?.(row) ?? true)
}

// 查询重置、过滤或折叠后，批量操作只保留当前可见的勾选项。
watch([selectedIds, () => props.rows, () => props.visibleKeys], ([ids, rows, visible]) => {
  const instance = table.value
  if (!instance || !ids) return
  if (!ids.length) {
    if (instance.getSelectionRows().length) instance.clearSelection()
    return
  }
  const keys = visible ?? new Set(rows.map(keyOf))
  const selected = new Set(ids)
  for (const row of instance.getSelectionRows()) {
    const key = keyOf(row)
    if (!keys.has(key) || !selected.has(key)) instance.toggleRowSelection(row, false)
  }
}, { flush: 'post' })

function onExpand(row: T, open: boolean | T[]) {
  if (Array.isArray(open)) return
  const keys = new Set(expandedKeys.value)
  if (open) keys.add(keyOf(row))
  else keys.delete(keyOf(row))
  expandedKeys.value = [...keys]
}

function onSelection(rows: T[]) {
  if (selectedIds.value) selectedIds.value = rows.map(keyOf)
}
</script>

<template>
  <section :class="embedded ? 'aura-table-embedded' : 'table-card card'">
    <div v-if="loading && !rows.length" class="table-loading" role="status" aria-label="正在加载">
      <div v-for="n in 8" :key="n">
        <span v-for="column in columns" :key="column.key" class="skeleton sk-line" />
      </div>
    </div>
    <el-table
      v-else
      ref="table"
      class="aura-table"
      :class="{ 'is-clickable': clickable }"
      :height="maxHeight ? undefined : '100%'"
      :max-height="maxHeight"
      :data="rows"
      :row-key="rowKey ?? 'id'"
      :tooltip-options="{ popperClass: 'aura-table-tooltip' }"
      :indent="24"
      :tree-props="{ children: 'children', checkStrictly: true }"
      :expand-row-keys="expandedKeys"
      @expand-change="onExpand"
      @selection-change="onSelection"
      @row-click="row => emit('rowClick', row)"
    >
      <el-table-column
        v-if="selectedIds"
        type="selection"
        width="48"
        align="center"
        :reserve-selection="true"
        :selectable="canSelect"
      />
      <el-table-column
        v-for="column in columns"
        :key="column.key"
        :prop="column.key"
        :label="column.label"
        :width="column.key === 'actions' ? 136 : column.width"
        :fixed="column.fixed ?? (column.key === 'actions' ? 'right' : false)"
        :resizable="column.key !== 'actions'"
        :show-overflow-tooltip="column.tooltip ?? !['actions', 'status'].includes(column.key)"
        :min-width="column.minWidth"
        align="left"
        header-align="left"
      >
        <template #default="{ row }">
          <slot :name="column.key" :row="row as T">{{ row[column.key] ?? '—' }}</slot>
        </template>
      </el-table-column>
      <template v-if="total && rows.length && !finished" #append>
        <InfiniteScroll
          root-selector=".el-scrollbar__wrap"
          :total="total"
          :loading="loadingMore || loading"
          :finished="finished"
          @load="emit('load')"
        />
      </template>
      <template #empty><slot name="empty" /></template>
    </el-table>
  </section>
</template>

<style scoped>
.aura-table-embedded { min-height: 0; flex: 1; }
.table-loading { overflow: hidden; padding: 0 20px; }
.table-loading > div { display: flex; gap: 24px; padding: 20px 0; }
.table-loading .sk-line { flex: 1; }
</style>
