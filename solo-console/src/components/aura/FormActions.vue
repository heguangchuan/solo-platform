<script setup lang="ts">
import BaseIcon from './BaseIcon.vue'

defineProps<{ saving: boolean; disabled?: boolean }>()
defineEmits(['cancel', 'save'])
</script>

<template>
  <el-button plain :disabled="saving" @click="$emit('cancel')">
    <template #icon><BaseIcon name="close" :size="15" /></template>
    取消
  </el-button>
  <el-button type="primary" plain :loading="saving" :disabled="disabled" @click="$emit('save')">
    <template #icon><BaseIcon name="check" :size="15" /></template>
    保存
  </el-button>
</template>
