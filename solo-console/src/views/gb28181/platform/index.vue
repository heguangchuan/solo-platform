<script setup lang="ts">
import { ref } from 'vue'
import ChildPlatform from '@/features/gb/ChildPlatform.vue'
import ParentPlatform from '@/features/gb/ParentPlatform.vue'

const active = ref<'child' | 'parent'>('child')
</script>

<template>
  <div class="page platform-page">
    <section class="card platform-card">
      <el-tabs v-model="active" class="platform-tabs">
        <el-tab-pane label="下级平台" name="child" />
        <el-tab-pane label="上级平台" name="parent" />
      </el-tabs>

      <div class="platform-body">
        <KeepAlive>
          <ChildPlatform v-if="active === 'child'" />
          <ParentPlatform v-else />
        </KeepAlive>
      </div>
    </section>
  </div>
</template>

<style scoped>
.platform-page {
  height: 100%;
  min-height: 460px;
  overflow: hidden;
}

.platform-card {
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
  padding: 0;
}

.platform-tabs {
  flex-shrink: 0;
  padding: 0 20px;
  border-bottom: 1px solid var(--border-soft);
}

.platform-tabs :deep(.el-tabs__header) {
  margin: 0;
}

.platform-tabs :deep(.el-tabs__nav-wrap::after) {
  display: none;
}

.platform-tabs :deep(.el-tabs__content) {
  display: none;
}

.platform-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

/* 子平台页面自带外层留白与边框卡片，这里去掉重复的 padding */
.platform-body :deep(> div) {
  padding: 0;
  height: 100%;
}
</style>
