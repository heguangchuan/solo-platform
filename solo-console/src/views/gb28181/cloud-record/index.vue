<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  deleteCloudRecordApi,
  getCloudRecordPageApi,
  getCloudRecordUrlApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbRecordFile } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'

const columns = [
  { key: 'deviceId', label: '设备信息', width: 220 },
  { key: 'channelId', label: '通道信息', width: 220 },
  { key: 'startTime', label: '开始时间' },
  { key: 'endTime', label: '结束时间' },
  { key: 'duration', label: '录像时长' },
  { key: 'fileSize', label: '文件大小' },
  { key: 'status', label: '录像状态' },
  { key: 'createTime', label: '入库时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()

const toolbarActions = computed(() => [
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
])

function handleToolbarAction(key: string) {
  if (key === 'refresh') void reload()
}

/* 后端分页字段是 size；时间范围拆成 start/end */
const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList<
  {
    page: number
    pageSize: number
    deviceId?: string
    channelId?: string
    status?: number
    startTime?: string
    endTime?: string
  },
  GbRecordFile
>(({ page, pageSize, startTime, endTime, ...rest }) =>
  getCloudRecordPageApi({
    ...rest,
    page,
    size: pageSize,
    start: startTime,
    end: endTime,
  }),
)


/* ------------------------------------------------------------------ */
/* 展示辅助                                                            */
/* ------------------------------------------------------------------ */
const statusLabel = (s: number) => (s === 1 ? '成功' : s === 2 ? '失败' : '处理中')
const statusTone = (s: number) => (s === 1 ? 'success' : s === 2 ? 'danger' : 'muted')

function fmtDuration(sec?: number | null) {
  if (sec == null) return '—'
  const s = Math.max(0, Math.floor(sec))
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(Math.floor(s / 3600))}:${pad(Math.floor((s % 3600) / 60))}:${pad(s % 60)}`
}

function fmtSize(bytes?: number | null) {
  if (bytes == null) return '—'
  if (bytes >= 1024 ** 3) return `${(bytes / 1024 ** 3).toFixed(2)} GB`
  if (bytes >= 1024 ** 2) return `${(bytes / 1024 ** 2).toFixed(1)} MB`
  if (bytes >= 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${bytes} B`
}

/* ------------------------------------------------------------------ */
/* 详情与回放                                                          */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailFile = ref<GbRecordFile | null>(null)
const playOpen = ref(false)
const playUrl = ref('')
const urlLoading = ref(false)
const urlError = ref('')

const detailRows = computed<DetailRow[]>(() => {
  const f = detailFile.value
  if (!f) return []
  return [
    { label: '所属设备', value: f.deviceName || f.deviceId || '—' },
    { label: '设备编码', value: f.deviceId || '—' },
    { label: '所属通道', value: f.channelName || f.channelId || '—' },
    { label: '通道编码', value: f.channelId || '—' },
    { label: '录像状态', slot: 'status' },
    { label: '开始时间', value: f.startTime || '—' },
    { label: '结束时间', value: f.endTime || '—' },
    { label: '录像时长', value: fmtDuration(f.duration) },
    { label: '文件大小', value: fmtSize(f.fileSize) },
    { label: '入库时间', value: f.createTime || '—' },
  ]
})

async function loadPlayUrl(id: string) {
  playUrl.value = ''
  urlError.value = ''
  urlLoading.value = true
  try {
    playUrl.value = (await getCloudRecordUrlApi(id)).data
  } catch (e) {
    urlError.value = e instanceof Error ? e.message : String(e)
  } finally {
    urlLoading.value = false
  }
}

function openDetail(row: GbRecordFile) {
  detailFile.value = row
  detailOpen.value = true
}

function openPlay(row: GbRecordFile) {
  detailFile.value = row
  playUrl.value = ''
  urlError.value = ''
  playOpen.value = true
  if (row.status === 1) void loadPlayUrl(row.id)
}

async function downloadRecord(row: GbRecordFile) {
  try {
    const url = playUrl.value && detailFile.value?.id === row.id
      ? playUrl.value
      : (await getCloudRecordUrlApi(row.id)).data
    const link = document.createElement('a')
    link.href = url
    link.download = ''
    link.target = '_blank'
    link.click()
  } catch (e) {
    toast.error('下载失败', e instanceof Error ? e.message : String(e))
  }
}

/* ------------------------------------------------------------------ */
/* 删除                                                                */
/* ------------------------------------------------------------------ */
const confirm = reactive({ open: false, loading: false, message: '', recordId: '' })

function askDelete(row: GbRecordFile) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    message: `确定删除「${row.channelName || row.channelId || row.deviceId}」的这条录像吗？云端存储对象会一并删除，且不可恢复。`,
    recordId: row.id,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    await deleteCloudRecordApi(confirm.recordId)
    toast.success('录像已删除', '云端文件与列表记录已同步清理。')
    confirm.open = false
    if (detailFile.value?.id === confirm.recordId) {
      detailOpen.value = false
      playOpen.value = false
    }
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
const rowActions = (row: GbRecordFile) => [
  { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
  {
    key: 'play',
    label: '回放',
    icon: 'play',
    tone: 'primary' as const,
    disabled: row.status !== 1,
  },
  {
    key: 'download',
    label: '下载',
    icon: 'download',
    tone: 'primary' as const,
    disabled: row.status !== 1,
  },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: GbRecordFile, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'play') openPlay(row)
  else if (key === 'download') void downloadRecord(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void reload()
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="录像筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">设备编码</span>
          <el-input
            v-model="draft.deviceId"
            class="filter-input mono-input"
            placeholder="请输入设备编码"
            aria-label="搜索设备编码"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">通道编码</span>
          <el-input
            v-model="draft.channelId"
            class="filter-input mono-input"
            placeholder="请输入通道编码"
            aria-label="搜索通道编码"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">录像状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部录像状态"
            aria-label="按录像状态筛选"
            clearable
            filterable
          >
            <el-option label="成功" :value="1" />
            <el-option label="处理中" :value="0" />
            <el-option label="失败" :value="2" />
          </el-select>
        </div>

        <div class="filter-field">
          <span class="filter-field__label">开始时间</span>
          <el-date-picker
            v-model="draft.startTime"
            type="datetime"
            placeholder="请选择开始时间"
            aria-label="开始时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">结束时间</span>
          <el-date-picker
            v-model="draft.endTime"
            type="datetime"
            placeholder="请选择结束时间"
            aria-label="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            clearable
          />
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
    <ListToolbar :actions="toolbarActions" label="云端录像操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 条录像
      </span>
    </ListToolbar>

    <!-- 表格卡片 -->
    <BaseTable
      ref="scrollRef"
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :total="total"
      :finished="finished"
      :loading-more="loadingMore"
      @load="loadMore"
    >
      <template #deviceId="{ row }">
        <IdentityCell
          icon="IconDeviceCctv"
          tone="sky"
          :title="row.deviceName || row.deviceId || '—'"
          :subtitle="row.deviceName ? row.deviceId || '' : ''"
        />
      </template>
      <template #channelId="{ row }">
        <IdentityCell
          icon="IconVideo"
          tone="violet"
          :title="row.channelName || row.channelId || '—'"
          :subtitle="row.channelName ? row.channelId || '' : ''"
        />
      </template>
      <template #startTime="{ row }">
        <span class="cell-mono">{{ row.startTime || '—' }}</span>
      </template>
      <template #endTime="{ row }">
        <span class="cell-mono">{{ row.endTime || '—' }}</span>
      </template>
      <template #duration="{ row }">
        <span class="cell-mono">{{ fmtDuration(row.duration) }}</span>
      </template>
      <template #fileSize="{ row }">
        <span class="cell-mono">{{ fmtSize(row.fileSize) }}</span>
      </template>
      <template #status="{ row }">
        <span class="tag-pill" :class="`tag-pill--${statusTone(row.status)}`">
          {{ statusLabel(row.status) }}
        </span>
      </template>
      <template #createTime="{ row }">
        <span class="cell-mono">{{ row.createTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions(row)" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的录像' : '暂无录像文件'"
          :description="
            hasActiveFilters
              ? '调整设备编码、通道编码、录像状态或录制时间后再试试。'
              : '通道开启云端录制后，生成的录像文件会出现在这里。'
          "
          icon="play"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 只读详情弹窗 -->
    <BaseModal
      v-model="detailOpen"
      title="录像详情"
      subtitle="录像文件基础信息"
      width="660px"
    >
      <DetailList :rows="detailRows" :columns="2">
        <template #status>
          <span
            v-if="detailFile"
            class="tag-pill"
            :class="`tag-pill--${statusTone(detailFile.status)}`"
          >
            {{ statusLabel(detailFile.status) }}
          </span>
        </template>
      </DetailList>
      <template #footer>
        <el-button plain @click="detailOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 独立回放弹窗 -->
    <BaseModal
      v-model="playOpen"
      :title="detailFile ? `录像回放 · ${detailFile.channelName || detailFile.channelId || '录像'}` : '录像回放'"
      subtitle="在线回放，播放地址 1 小时内有效。"
      width="760px"
      @update:model-value="(v: boolean) => { if (!v) playUrl = '' }"
    >
      <div class="record-player">
        <div v-if="urlError" class="record-player__error">{{ urlError }}</div>
        <div v-else-if="urlLoading" class="record-player__loading">正在获取播放地址…</div>
        <video
          v-else-if="playUrl"
          :src="playUrl"
          controls
          autoplay
          class="record-player__video"
        />
        <div v-else class="record-player__empty">
          <el-button plain type="primary" @click="detailFile && loadPlayUrl(detailFile.id)">
            <template #icon><BaseIcon name="play" :size="15" /></template>
            加载播放地址
          </el-button>
        </div>
      </div>
      <template #footer>
        <el-button
          v-if="detailFile?.status === 1"
          plain
          type="primary"
          @click="detailFile && downloadRecord(detailFile)"
        >
          <template #icon><BaseIcon name="download" :size="15" /></template>
          下载
        </el-button>
        <el-button plain @click="playOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 确认弹窗 -->
    <ConfirmDialog
      v-model="confirm.open"
      title="删除录像"
      :message="confirm.message"
      confirm-text="确认删除"
      tone="danger"
      icon="trash"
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

.record-player {
  display: grid;
  place-items: center;
  min-height: 220px;
  overflow: hidden;
  border-radius: var(--radius-md);
  background: #000;
}

.record-player__video {
  width: 100%;
  max-height: 380px;
}

.record-player__loading,
.record-player__empty {
  color: #cfd3dc;
  font-size: 13px;
}

.record-player__error {
  padding: 16px;
  color: var(--danger);
  font-size: 13px;
  text-align: center;
}
</style>
