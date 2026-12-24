<script lang="ts">
export interface DetailRow {
  label: string
  value?: string | number | null
  /** 自定义渲染插槽名称，有值时忽略 value */
  slot?: string
  /** 跨列数，双列布局下传 2 可占满整行 */
  span?: number
}
</script>

<script setup lang="ts">
withDefaults(
  defineProps<{
    rows: DetailRow[]
    columns?: 1 | 2
    /** 是否显示边框表格，默认带边框 */
    border?: boolean
  }>(),
  { columns: 1, border: true },
)
</script>

<template>
  <el-descriptions
    class="detail-list"
    :column="columns"
    :border="border"
    label-width="96px"
  >
    <el-descriptions-item
      v-for="(row, index) in rows"
      :key="index"
      :label="row.label"
      :span="row.span ?? 1"
      label-class-name="detail-list__label"
      class-name="detail-list__value"
    >
      <slot v-if="row.slot" :name="row.slot" />
      <template v-else>{{ row.value === undefined || row.value === null || row.value === '' ? '—' : row.value }}</template>
    </el-descriptions-item>
  </el-descriptions>
</template>
