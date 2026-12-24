<script setup lang="ts" generic="T extends number | string">
const value = defineModel<T>({ required: true })
// 弹窗每次打开时重新挂载，清空操作恢复本次打开时的选项。
const initialValue = value.value
</script>

<template>
  <el-select v-model="value" clearable filterable :value-on-clear="() => initialValue">
    <slot>
      <el-option label="启用" :value="1" />
      <el-option label="停用" :value="0" />
    </slot>
  </el-select>
</template>
