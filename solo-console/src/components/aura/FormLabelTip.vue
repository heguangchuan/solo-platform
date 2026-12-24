<script setup lang="ts">
import BaseIcon from './BaseIcon.vue'

withDefaults(defineProps<{ label: string; tip?: string }>(), { tip: '' })
</script>

<template>
  <span class="form-label-tip">
    <span>{{ label }}</span>
    <el-tooltip v-if="tip" :content="tip" placement="top" :show-after="150">
      <span class="form-label-tip__trigger" tabindex="0" :aria-label="`${label}说明`">
        <BaseIcon name="info" :size="14" />
      </span>
    </el-tooltip>
  </span>
</template>

<style scoped>
.form-label-tip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.form-label-tip__trigger {
  display: inline-flex;
  align-items: center;
  color: var(--text-3);
  cursor: help;
}

.form-label-tip__trigger:hover {
  color: var(--primary);
}
</style>
