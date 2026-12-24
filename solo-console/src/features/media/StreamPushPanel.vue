<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  batchDeleteStreamPushApi,
  deleteStreamPushApi,
  getStreamPushPageApi,
  stopStreamPushApi,
} from '@/api/media'
import { useToastStore } from '@/stores/toast'
import type { MediaServer, StreamPush, StreamPushPageRequest } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'
import StreamPlayPanel from '@/features/media/StreamPlayPanel.vue'

const props = defineProps<{ servers: MediaServer[] }>()

const ORIGIN_TYPE_MAP: Record<string, string> = {
  rtmp: 'RTMP 推流',
  rtsp: 'RTSP 推流',
  rtc: 'WebRTC 推流',
}
const originTypeText = (t?: string) => (!t ? '—' : (ORIGIN_TYPE_MAP[t] ?? t.toUpperCase()))

function formatDuration(sec?: number) {
  if (sec === undefined || sec === null) return '—'
  const h = Math.floor(sec / 3600)
  const m = Math.floor((sec % 3600) / 60)
  const s = sec % 60
  if (h) return `${h} 小时 ${m} 分`
  if (m) return `${m} 分 ${s} 秒`
  return `${s} 秒`
}

const columns = [
  { key: 'app', label: '推流信息' },
  { key: 'originType', label: '推流类型' },
  { key: 'mediaServerId', label: '目标节点' },
  { key: 'clientId', label: '推流方' },
  { key: 'aliveSecond', label: '已持续' },
  { key: 'pushTime', label: '开始时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()

const toolbarActions = computed(() => [
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
  {
    key: 'delete',
    label: '删除',
    icon: 'trash',
    tone: 'danger' as const,
    disabled: selectedIds.value.length === 0,
  },
])

function handleToolbarAction(key: string) {
  if (key === 'refresh') void reload()
  else if (key === 'delete') askBulkDelete()
}

const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, selectedIds, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList<StreamPushPageRequest, StreamPush>(getStreamPushPageApi)

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailPush = ref<StreamPush | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const p = detailPush.value
  if (!p) return []
  return [
    { label: '应用名称', value: p.app },
    { label: '流标识', value: p.stream },
    { label: '推流类型', slot: 'originType' },
    { label: '流协议', value: p.streamSchema ? p.streamSchema.toUpperCase() : '—' },
    { label: '虚拟主机', value: p.vhost || '—' },
    { label: '目标节点', value: p.mediaServerId || '—' },
    { label: '推流方', value: p.clientId || '—' },
    { label: '已持续', value: formatDuration(p.aliveSecond) },
    { label: '开始时间', value: p.pushTime || '—' },
  ]
})

function openDetail(row: StreamPush) {
  detailPush.value = row
  detailOpen.value = true
}

/* ------------------------------------------------------------------ */
/* 中止 / 删除                                                         */
/* ------------------------------------------------------------------ */
const confirm = reactive({
  open: false,
  loading: false,
  title: '',
  message: '',
  confirmText: '确认',
  tone: 'danger' as 'danger' | 'primary',
  icon: 'trash',
  mode: 'stop' as 'stop' | 'delete' | 'bulk-delete',
  pushId: '',
})

function askStop(row: StreamPush) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    title: '强制中止推流',
    message: `确认中止「${row.app}/${row.stream}」吗？推流方将立即断开连接。`,
    confirmText: '确认中止',
    tone: 'danger',
    icon: 'pause',
    mode: 'stop',
    pushId: row.id,
  })
}

function askDelete(row: StreamPush) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    title: '删除推流记录',
    message: `确认删除「${row.app}/${row.stream}」记录吗？仍在推流的行将跳过。`,
    confirmText: '确认删除',
    tone: 'danger',
    icon: 'trash',
    mode: 'delete',
    pushId: row.id,
  })
}

function askBulkDelete() {
  if (!selectedIds.value.length) return
  Object.assign(confirm, {
    open: true,
    loading: false,
    title: '批量删除推流记录',
    message: `确认删除选中的 ${selectedIds.value.length} 条记录吗？仍在推流的行会跳过。`,
    confirmText: '确认删除',
    tone: 'danger',
    icon: 'trash',
    mode: 'bulk-delete',
    pushId: '',
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    if (confirm.mode === 'stop') {
      await stopStreamPushApi(confirm.pushId)
      toast.success('已通知 ZLM 关流', '推流方连接已断开。')
      if (detailPush.value?.id === confirm.pushId) detailOpen.value = false
    } else if (confirm.mode === 'delete') {
      await deleteStreamPushApi(confirm.pushId)
      toast.success('推流记录已删除', '列表已同步更新。')
      if (detailPush.value?.id === confirm.pushId) detailOpen.value = false
    } else {
      const count = selectedIds.value.length
      await batchDeleteStreamPushApi([...selectedIds.value])
      toast.success('批量删除完成', `已处理 ${count} 条推流记录。`)
    }
    confirm.open = false
    void reload()
  } catch {
    // 请求层已统一提示
  } finally {
    confirm.loading = false
  }
}

/* ------------------------------------------------------------------ */
/* 行内操作                                                            */
/* ------------------------------------------------------------------ */
const rowActions = () => [
  { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
  { key: 'stop', label: '中止', icon: 'pause', tone: 'primary' as const },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: StreamPush, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'stop') askStop(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void reload()
})

defineExpose({ reload })
</script>

<template>
  <div class="list-page push-panel">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="推流筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">应用名称</span>
          <el-input
            v-model="draft.app"
            class="filter-input mono-input"
            placeholder="请输入应用名称"
            aria-label="搜索应用名称"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">流标识</span>
          <el-input
            v-model="draft.stream"
            class="filter-input mono-input"
            placeholder="请输入流标识"
            aria-label="搜索流标识"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">目标节点</span>
          <el-select
            v-model="draft.mediaServerId"
            class="filter-select"
            placeholder="全部节点"
            aria-label="按目标节点筛选"
            clearable
            filterable
          >
            <el-option
              v-for="server in props.servers"
              :key="server.serverId"
              :label="server.name || server.serverId"
              :value="server.serverId"
            />
          </el-select>
        </div>
      </div>

      <div class="filter-controls">
        <el-button type="primary" plain :disabled="loading || loadingMore" @click="applyFilters">
          <template #icon><BaseIcon name="search" :size="15" /></template>
          查询
        </el-button>
        <el-button :disabled="loading || loadingMore" @click="resetAll">
          <template #icon><BaseIcon name="rotate-ccw" :size="15" /></template>
          重置
        </el-button>
      </div>
    </section>

    <!-- 列表操作栏 -->
    <ListToolbar :actions="toolbarActions" label="推流列表操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 路推流
      </span>
    </ListToolbar>

    <!-- 表格卡片 -->
    <BaseTable
      ref="scrollRef"
      v-model:selected-ids="selectedIds"
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :total="total"
      :finished="finished"
      :loading-more="loadingMore"
      @load="loadMore"
    >
      <template #app="{ row }">
        <IdentityCell icon="IconBroadcast" tone="sky" :title="row.app" :subtitle="row.stream" />
      </template>
      <template #originType="{ row }">
        <span class="tag-pill tag-pill--info">{{ originTypeText(row.originType) }}</span>
      </template>
      <template #mediaServerId="{ row }">
        <span class="cell-mono">{{ row.mediaServerId || '—' }}</span>
      </template>
      <template #clientId="{ row }">
        <span v-if="row.clientId" class="cell-mono">{{ row.clientId }}</span>
        <span v-else class="cell-muted">—</span>
      </template>
      <template #aliveSecond="{ row }">
        <span class="cell-muted">{{ formatDuration(row.aliveSecond) }}</span>
      </template>
      <template #pushTime="{ row }">
        <span class="cell-mono">{{ row.pushTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的推流' : '当前没有活动推流'"
          :description="
            hasActiveFilters
              ? '调整应用名称、流标识或目标节点后再试试。'
              : '推流方连接 ZLMediaKit 推流后，记录会自动出现在这里。'
          "
          icon="IconBroadcast"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="推流详情" subtitle="实时画面与推流参数（只读）" width="760px">
      <div v-if="detailPush" class="detail-stack">
        <StreamPlayPanel kind="push" :target="detailPush" />

        <DetailList :rows="detailRows" :columns="2">
          <template #originType>
            <span class="tag-pill tag-pill--info">{{ originTypeText(detailPush.originType) }}</span>
          </template>
        </DetailList>
      </div>

      <template #footer>
        <template v-if="detailPush">
          <el-button plain type="danger" @click="askStop(detailPush)">
            <template #icon><BaseIcon name="pause" :size="15" /></template>
            强制中止
          </el-button>
        </template>
        <el-button plain type="primary" @click="detailOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 确认弹窗 -->
    <ConfirmDialog
      v-model="confirm.open"
      :title="confirm.title"
      :message="confirm.message"
      :confirm-text="confirm.confirmText"
      :tone="confirm.tone"
      :icon="confirm.icon"
      :loading="confirm.loading"
      @confirm="handleConfirm"
    />
  </div>
</template>

<style scoped>
.mono-input :deep(.el-input__inner) {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
}

.cell-mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  color: var(--text-2);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.cell-muted {
  font-size: 12.5px;
  color: var(--text-3);
  white-space: nowrap;
}

.detail-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.form-grid :deep(.el-select) {
  width: 100%;
}
</style>
