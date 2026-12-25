<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { getViewRecordPageApi } from '@/api/gb28181'
import type { GbViewRecord } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'

const columns = [
  { key: 'actorName', label: '观看信息' },
  { key: 'deviceName', label: '所属设备', width: 220 },
  { key: 'channelName', label: '所属通道', width: 220 },
  { key: 'clientIp', label: '来源地址' },
  { key: 'startTime', label: '开始时间' },
  { key: 'durationSec', label: '观看时长' },
  { key: 'totalBytes', label: '消耗流量' },
  { key: 'status', label: '观看状态' },
  { key: 'actions', label: '操作' },
]

const toolbarActions = computed(() => [
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
])

function handleToolbarAction(key: string) {
  if (key === 'refresh') void reload()
}

/* 后端分页字段是 size，这里把 pageSize 映射过去；start/end 由时间范围拆出 */
const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList<
  {
    page: number
    pageSize: number
    deviceId?: string
    channelId?: string
    actorType?: number
    status?: number
    startTime?: string
    endTime?: string
  },
  GbViewRecord
>(({ page, pageSize, startTime, endTime, ...rest }) =>
  getViewRecordPageApi({
    ...rest,
    page,
    size: pageSize,
    start: startTime,
    end: endTime,
  }),
)


/* ------------------------------------------------------------------ */
/* 展示映射                                                            */
/* ------------------------------------------------------------------ */
const actorLabel = (t: number) => (t === 2 ? '开放应用' : '平台用户')
const actorTone = (t: number) => (t === 2 ? 'violet' : 'info')

const statusLabel = (s: number) => (s === 0 ? '观看中' : s === 2 ? '兜底关闭' : '正常结束')
const statusTone = (s: number) => (s === 0 ? 'info' : s === 2 ? 'warning' : 'success')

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
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailRow = ref<GbViewRecord | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const r = detailRow.value
  if (!r) return []
  return [
    { label: '观看者', value: r.actorName || r.actorId || '—' },
    { label: '观看类型', slot: 'actorType' },
    { label: '所属设备', value: r.deviceName || r.deviceId || '—' },
    { label: '设备编码', value: r.deviceId || '—' },
    { label: '所属通道', value: r.channelName || r.channelId || '—' },
    { label: '通道编码', value: r.channelId || '—' },
    { label: '来源地址', value: r.clientIp || '—' },
    { label: '播放协议', value: r.streamSchema || '—' },
    { label: '流媒体节点', value: r.mediaServerId || '—' },
    { label: '开始时间', value: r.startTime || '—' },
    { label: '结束时间', value: r.endTime || '—' },
    { label: '观看时长', value: fmtDuration(r.durationSec) },
    { label: '消耗流量', value: fmtSize(r.totalBytes) },
    { label: '观看状态', slot: 'status' },
    { label: '关闭原因', value: r.closeReason || '—', span: 2 },
    { label: '链路 ID', value: r.requestId || '—', span: 2 },
    { label: '会话编号', value: r.sessionId || '—', span: 2 },
  ]
})

function openDetail(row: GbViewRecord) {
  detailRow.value = row
  detailOpen.value = true
}

onMounted(() => {
  void reload()
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="观看记录筛选">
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
          <span class="filter-field__label">观看类型</span>
          <el-select
            v-model="draft.actorType"
            class="filter-select"
            placeholder="全部观看类型"
            aria-label="按观看类型筛选"
            clearable
            filterable
          >
            <el-option label="平台用户" :value="1" />
            <el-option label="开放应用" :value="2" />
          </el-select>
        </div>

        <div class="filter-field">
          <span class="filter-field__label">观看状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部观看状态"
            aria-label="按观看状态筛选"
            clearable
            filterable
          >
            <el-option label="观看中" :value="0" />
            <el-option label="正常结束" :value="1" />
            <el-option label="兜底关闭" :value="2" />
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
    <ListToolbar :actions="toolbarActions" label="观看记录操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 条记录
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
      <template #actorName="{ row }">
        <IdentityCell
          icon="eye"
          :tone="row.actorType === 2 ? 'violet' : 'sky'"
          :title="row.actorName || row.actorId || '—'"
          :subtitle="actorLabel(row.actorType)"
        />
      </template>
      <template #deviceName="{ row }">
        <IdentityCell
          icon="IconDeviceCctv"
          tone="sky"
          :title="row.deviceName || row.deviceId || '—'"
          :subtitle="row.deviceName ? row.deviceId || '' : ''"
        />
      </template>
      <template #channelName="{ row }">
        <IdentityCell
          icon="IconVideo"
          tone="violet"
          :title="row.channelName || row.channelId || '—'"
          :subtitle="row.channelName ? row.channelId || '' : ''"
        />
      </template>
      <template #clientIp="{ row }">
        <span class="cell-mono">{{ row.clientIp || '—' }}</span>
      </template>
      <template #startTime="{ row }">
        <span class="cell-mono">{{ row.startTime || '—' }}</span>
      </template>
      <template #durationSec="{ row }">
        <span class="cell-mono">{{ fmtDuration(row.durationSec) }}</span>
      </template>
      <template #totalBytes="{ row }">
        <span class="cell-mono">{{ fmtSize(row.totalBytes) }}</span>
      </template>
      <template #status="{ row }">
        <span
          class="tag-pill"
          :class="`tag-pill--${statusTone(row.status)}`"
          :title="row.closeReason ? `关闭原因：${row.closeReason}` : ''"
        >
          {{ statusLabel(row.status) }}
        </span>
      </template>
      <template #actions="{ row }">
        <RowActions
          :actions="[{ key: 'detail', label: '详情', icon: 'eye', tone: 'primary' }]"
          @action="openDetail(row)"
        />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的观看记录' : '暂无观看记录'"
          :description="
            hasActiveFilters
              ? '调整设备编码、通道编码、观看类型、观看状态或开始时间后再试试。'
              : '有人观看设备通道后，记录会自动出现在这里。'
          "
          icon="eye"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="观看记录详情" subtitle="单次播放会话的完整审计信息" width="700px">
      <DetailList :rows="detailRows" :columns="2">
        <template #actorType>
          <span
            v-if="detailRow"
            class="tag-pill"
            :class="`tag-pill--${actorTone(detailRow.actorType)}`"
          >
            {{ actorLabel(detailRow.actorType) }}
          </span>
        </template>
        <template #status>
          <span
            v-if="detailRow"
            class="tag-pill"
            :class="`tag-pill--${statusTone(detailRow.status)}`"
          >
            {{ statusLabel(detailRow.status) }}
          </span>
        </template>
      </DetailList>
      <template #footer>
        <el-button plain type="primary" @click="detailOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>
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
</style>
