<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { listMediaServerApi } from '@/api/media'
import type { MediaServer } from '@/types/api'
import StreamPushPanel from '@/features/media/StreamPushPanel.vue'
import StreamPushClientPanel from '@/features/media/StreamPushClientPanel.vue'

type TabKey = 'push' | 'client'

const active = ref<TabKey>('push')
const servers = ref<MediaServer[]>([])

onMounted(() => {
  listMediaServerApi()
    .then((res) => {
      servers.value = res.data ?? []
    })
    .catch(() => {
      servers.value = []
    })
})
</script>

<template>
  <div class="page stream-push-page">
    <section class="card stream-push-card">
      <el-tabs v-model="active" class="push-tabs">
        <el-tab-pane label="推流列表" name="push" />
        <el-tab-pane label="推流方授权" name="client" />
      </el-tabs>

      <div class="push-body">
        <KeepAlive>
          <StreamPushPanel v-if="active === 'push'" :servers="servers" />
          <StreamPushClientPanel v-else />
        </KeepAlive>
      </div>
    </section>
  </div>
</template>

<style scoped>
.stream-push-page {
  height: 100%;
  min-height: 460px;
  overflow: hidden;
}

.stream-push-card {
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
  padding: 0;
}

.push-tabs {
  flex-shrink: 0;
  padding: 0 20px;
  border-bottom: 1px solid var(--border-soft);
}

.push-tabs :deep(.el-tabs__header) {
  margin: 0;
}

.push-tabs :deep(.el-tabs__nav-wrap::after) {
  display: none;
}

.push-tabs :deep(.el-tabs__content) {
  display: none;
}

.push-body {
  flex: 1;
  min-height: 0;
  padding: 16px 20px 20px;
  overflow: hidden;
}

.push-body > :deep(div) {
  height: 100%;
}
</style>
