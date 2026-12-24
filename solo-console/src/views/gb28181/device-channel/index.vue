<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  batchDeleteGbDeviceChannelApi,
  deleteGbDeviceChannelApi,
  getGbChannelStatusCountApi,
  getGbDeviceChannelPageApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbDeviceChannel } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'
import GbChannelInspector from '@/features/gb/GbChannelInspector.vue'

const columns = [
  { key: 'name', label: '通道信息' },
  { key: 'deviceId', label: '所属设备' },
  { key: 'status', label: '通道状态' },
  { key: 'parental', label: '资源类型' },
  { key: 'ptzType', label: '云台类型' },
  { key: 'source', label: '数据来源' },
  { key: 'createTime', label: '创建时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()
const counts = reactive({ all: 0, group: 0, channel: 0, online: 0, offline: 0, unregistered: 0 })

const toolbarActions = computed(() => [
  { key: 'create', label: '新增', icon: 'plus', tone: 'primary' as const },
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
  if (key === 'create') openCreate()
  else if (key === 'refresh') void onRefresh()
  else if (key === 'delete') askBulkDelete()
}

const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, selectedIds, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList(getGbDeviceChannelPageApi)

async function fetchStatusCount() {
  try {
    const list = (await getGbChannelStatusCountApi()).data
    const find = (parental: number, status: string) =>
      list.find((r) => r.parental === parental && r.status === status)?.count ?? 0
    const group = find(1, 'ON')
    const online = find(0, 'ON')
    const offline = find(0, 'OFF')
    const unregistered = find(0, 'UNREGISTERED')
    counts.group = group
    counts.online = online
    counts.offline = offline
    counts.unregistered = unregistered
    counts.channel = online + offline + unregistered
    counts.all = group + counts.channel
  } catch {
    // 请求层已统一提示
  }
}

const onRefresh = () => Promise.all([reload(), fetchStatusCount()])

/* ------------------------------------------------------------------ */
/* 展示辅助                                                            */
/* ------------------------------------------------------------------ */
const displayName = (c: GbDeviceChannel) => c.name || c.reportName || c.channelId
const statusText = (c: GbDeviceChannel) => {
  if (c.parental === 1) return '—'
  if (c.status === 'ON') return '在线'
  if (c.status === 'OFF') return '离线'
  return '未注册'
}
const statusTone = (c: GbDeviceChannel) => {
  if (c.parental === 1) return 'muted'
  if (c.status === 'ON') return 'success'
  if (c.status === 'OFF') return 'danger'
  return 'muted'
}
const SOURCE_TEXT: Record<number, string> = {
  1: '系统新增',
  2: '表格导入',
  3: '设备注册',
  4: '级联平台(历史)',
}
const sourceText = (s?: number) => (s == null ? '—' : SOURCE_TEXT[s] ?? '—')
const PTZ_TEXT: Record<number, string> = { 0: '未知', 1: '球机', 2: '半球', 3: '固定枪机', 4: '遥控枪机' }
const ptzText = (c: GbDeviceChannel) =>
  c.parental === 1 || c.ptzType == null ? '—' : PTZ_TEXT[c.ptzType] ?? '未知'

/* ------------------------------------------------------------------ */
/* 详情 / 编辑 / 新增（复用国标通道检视器）                             */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const creating = ref(false)
const selected = ref<GbDeviceChannel | null>(null)

const modalTitle = computed(() => {
  if (creating.value) return '新增通道'
  const c = selected.value
  return c ? displayName(c) : '通道详情'
})
const modalSubtitle = computed(() => {
  if (creating.value) return '手动录入国标通道或分组，或查看已有通道的预览、录制与回放。'
  const c = selected.value
  if (!c) return ''
  return c.parental === 1 ? '分组目录信息' : '通道资料、实时预览、云端录制与回放'
})

function openCreate() {
  selected.value = null
  creating.value = true
  modalOpen.value = true
}

function openDetail(row: GbDeviceChannel) {
  selected.value = row
  creating.value = false
  modalOpen.value = true
}

function onSaved() {
  void onRefresh()
}

function onCreated() {
  modalOpen.value = false
  creating.value = false
  void onRefresh()
}

function onDeleted(row: GbDeviceChannel) {
  modalOpen.value = false
  selected.value = null
  if (rows.value.some((item) => item.id === row.id)) void onRefresh()
}

function onRecordChanged(
  id: string,
  streamId: string | undefined,
  status: GbDeviceChannel['recordStatus'],
) {
  const channel = rows.value.find((item) => item.id === id)
  if (channel) {
    channel.recordStreamId = streamId
    channel.recordStatus = status
  }
  if (selected.value?.id === id) {
    selected.value.recordStreamId = streamId
    selected.value.recordStatus = status
  }
}

/* ------------------------------------------------------------------ */
/* 删除 / 批量操作                                                     */
/* ------------------------------------------------------------------ */
const confirm = reactive({
  open: false,
  mode: '',
  loading: false,
  title: '',
  message: '',
  channelId: '',
})

function askDelete(row: GbDeviceChannel) {
  Object.assign(confirm, {
    open: true,
    mode: 'delete',
    loading: false,
    title: '删除通道',
    message: `确定删除「${displayName(row)}」的记录吗？不影响设备实际目录，设备重新同步后可能再次出现。`,
    channelId: row.id,
  })
}

function askBulkDelete() {
  if (!selectedIds.value.length) return
  Object.assign(confirm, {
    open: true,
    mode: 'bulk-delete',
    loading: false,
    title: '批量删除通道',
    message: `确定删除选中的 ${selectedIds.value.length} 条通道吗？此操作不可恢复。`,
    channelId: '',
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    if (confirm.mode === 'delete') {
      await deleteGbDeviceChannelApi(confirm.channelId)
      toast.success('通道已删除', '列表已同步更新。')
      if (selected.value?.id === confirm.channelId) modalOpen.value = false
    } else if (confirm.mode === 'bulk-delete') {
      await batchDeleteGbDeviceChannelApi([...selectedIds.value])
      toast.success('批量删除完成', '所选通道已删除。')
    }
    confirm.open = false
    void onRefresh()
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
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: GbDeviceChannel, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void Promise.all([reload(), fetchStatusCount()])
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="通道筛选">
      <div class="filter-fields">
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
          <span class="filter-field__label">通道名称</span>
          <el-input
            v-model="draft.name"
            class="filter-input"
            placeholder="请输入通道名称"
            aria-label="搜索通道名称"
            autocomplete="off"
            clearable
          />
        </div>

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
          <span class="filter-field__label">资源类型</span>
          <el-select
            v-model="draft.parental"
            class="filter-select"
            placeholder="全部资源类型"
            aria-label="按资源类型筛选"
            clearable
            filterable
          >
            <el-option label="通道" :value="0" />
            <el-option label="分组" :value="1" />
          </el-select>
        </div>

        <div class="filter-field">
          <span class="filter-field__label">通道状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部通道状态"
            aria-label="按通道状态筛选"
            clearable
            filterable
          >
            <el-option label="在线" value="ON" />
            <el-option label="离线" value="OFF" />
            <el-option label="未注册" value="UNREGISTERED" />
          </el-select>
        </div>

        <div class="filter-field">
          <span class="filter-field__label">云台类型</span>
          <el-select
            v-model="draft.ptzType"
            class="filter-select"
            placeholder="全部云台类型"
            aria-label="按云台类型筛选"
            clearable
            filterable
          >
            <el-option label="未知" :value="0" />
            <el-option label="球机" :value="1" />
            <el-option label="半球" :value="2" />
            <el-option label="固定枪机" :value="3" />
            <el-option label="遥控枪机" :value="4" />
          </el-select>
        </div>

        <div class="filter-field">
          <span class="filter-field__label">数据来源</span>
          <el-select
            v-model="draft.source"
            class="filter-select"
            placeholder="全部数据来源"
            aria-label="按数据来源筛选"
            clearable
            filterable
          >
            <el-option label="系统新增" :value="1" />
            <el-option label="表格导入" :value="2" />
            <el-option label="设备注册" :value="3" />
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
    <ListToolbar :actions="toolbarActions" label="通道列表操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        分组 <strong>{{ counts.group }}</strong> · 通道 <strong>{{ counts.channel }}</strong> · 在线
        <strong>{{ counts.online }}</strong> · 离线 <strong>{{ counts.offline }}</strong> · 未注册
        <strong>{{ counts.unregistered }}</strong>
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
      <template #name="{ row }">
        <IdentityCell
          :icon="row.parental === 1 ? 'folder' : 'monitor'"
          :tone="row.parental === 1 ? 'violet' : 'sky'"
          :title="displayName(row)"
          :subtitle="row.channelId"
        />
      </template>
      <template #deviceId="{ row }">
        <span class="cell-mono">{{ row.deviceId || '—' }}</span>
      </template>
      <template #status="{ row }">
        <span class="tag-pill" :class="`tag-pill--${statusTone(row)}`">
          {{ statusText(row) }}
        </span>
      </template>
      <template #parental="{ row }">
        <span class="tag-pill" :class="row.parental === 1 ? 'tag-pill--warning' : 'tag-pill--primary'">
          {{ row.parental === 1 ? '分组' : '通道' }}
        </span>
      </template>
      <template #ptzType="{ row }">
        {{ ptzText(row) }}
      </template>
      <template #source="{ row }">
        {{ sourceText(row.source) }}
      </template>
      <template #createTime="{ row }">
        <span class="cell-mono">{{ row.createTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的通道' : '还没有通道'"
          :description="
            hasActiveFilters
              ? '调整通道编码、通道名称、设备编码、资源类型、通道状态、云台类型或数据来源后再试试。'
              : '点击上方操作栏的「新增」手动录入通道，或在设备管理中同步设备目录。'
          "
          icon="monitor"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情 / 新增弹窗（内容复用国标通道检视器） -->
    <BaseModal
      v-model="modalOpen"
      :title="modalTitle"
      :subtitle="modalSubtitle"
      width="580px"
    >
      <div class="legacy-inspector">
        <GbChannelInspector
          v-if="modalOpen"
          :channel="selected ?? undefined"
          :creating="creating"
          @close="modalOpen = false"
          @saved="onSaved"
          @created="onCreated"
          @deleted="onDeleted"
          @record-changed="onRecordChanged"
        />
      </div>
    </BaseModal>

    <!-- 确认弹窗 -->
    <ConfirmDialog
      v-model="confirm.open"
      :title="confirm.title"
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

/* 隐藏旧检视器自带头部，统一使用 BaseModal 标题栏 */
.legacy-inspector > :first-child,
.legacy-inspector > :nth-child(2) {
  display: none;
}
</style>
