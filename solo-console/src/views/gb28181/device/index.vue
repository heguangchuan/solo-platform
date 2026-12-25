<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import {
  batchDeleteGbDeviceApi,
  cancelGbDeviceSyncApi,
  deleteGbDeviceApi,
  detectGbDeviceApi,
  getDeviceSyncStatusApi,
  getGbDevicePageApi,
  getGbDeviceStatusCountApi,
  parseSyncStatus,
  saveGbDeviceApi,
  syncGbDeviceApi,
  updateGbDeviceApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbDevice, GbSyncStatus } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import FormActions from '@/components/aura/FormActions.vue'
import FormLabelTip from '@/components/aura/FormLabelTip.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'

const columns = [
  { key: 'name', label: '设备信息' },
  { key: 'status', label: '设备状态' },
  { key: 'source', label: '数据来源' },
  { key: 'hostAddress', label: '网络地址' },
  { key: 'keepaliveTime', label: '最近心跳' },
  { key: 'createTime', label: '创建时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()
const detecting = ref(false)
const counts = reactive({ all: 0, online: 0, offline: 0, unregistered: 0 })

const toolbarActions = computed(() => [
  { key: 'create', label: '新增', icon: 'plus', tone: 'primary' as const },
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
  {
    key: 'detect',
    label: '探测',
    icon: 'activity',
    disabled: selectedIds.value.length === 0,
    loading: detecting.value,
  },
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
  else if (key === 'detect') void onDetect()
  else if (key === 'delete') askBulkDelete()
}

const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, selectedIds, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList(getGbDevicePageApi)

async function fetchStatusCount() {
  try {
    const list = (await getGbDeviceStatusCountApi()).data
    const find = (s: number) => list.find((r) => r.status === s)?.count ?? 0
    const online = find(1)
    const offline = find(0)
    const unregistered = find(2)
    counts.online = online
    counts.offline = offline
    counts.unregistered = unregistered
    counts.all = online + offline + unregistered
  } catch {
    // 请求层已统一提示
  }
}

const onRefresh = () => Promise.all([reload(), fetchStatusCount()])

/* ------------------------------------------------------------------ */
/* 展示辅助                                                            */
/* ------------------------------------------------------------------ */
const displayName = (d: GbDevice) => d.name || d.reportName || d.deviceId || '—'
const statusText = (s: number) => (s === 1 ? '在线' : s === 2 ? '未注册' : '离线')
const statusTone = (s: number) => (s === 1 ? 'success' : s === 2 ? 'muted' : 'danger')
const SOURCE_TEXT: Record<number, string> = {
  1: '系统新增',
  2: '表格导入',
  3: '设备注册',
  4: '级联平台(历史)',
}
const sourceText = (s?: number) => (s == null ? '—' : SOURCE_TEXT[s] ?? '—')

/* ------------------------------------------------------------------ */
/* 详情与目录同步                                                      */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const syncOpen = ref(false)
const detailDevice = ref<GbDevice | null>(null)
const syncStatus = ref<GbSyncStatus | null>(null)
const syncing = ref(false)
const cancelling = ref(false)
let syncPollTimer: number | null = null

const detailRows = computed<DetailRow[]>(() => {
  const d = detailDevice.value
  if (!d) return []
  return [
    { label: '设备编码', value: d.deviceId },
    { label: '设备名称', value: displayName(d) },
    { label: '上报名称', value: d.reportName },
    { label: '设备状态', slot: 'status' },
    { label: '数据来源', value: sourceText(d.source) },
    { label: '设备厂商', value: d.manufacturer },
    { label: '设备型号', value: d.model },
    { label: '固件版本', value: d.firmware },
    { label: '网络地址', value: d.hostAddress },
    { label: '收流地址', value: d.recvIp || '跟随注册源IP' },
    { label: '传输协议', value: d.transport },
    { label: '字符编码', value: d.charset },
    { label: '注册有效期', value: d.expires != null ? `${d.expires} 秒` : '—' },
    { label: '目录订阅', value: d.subscribeCycleForCatalog ? `${d.subscribeCycleForCatalog} 秒` : '不订阅' },
    { label: '注册时间', value: d.registerTime },
    { label: '最近心跳', value: d.keepaliveTime },
    { label: '最近同步', value: d.lastCatalogSyncTime },
    { label: '创建时间', value: d.createTime },
  ]
})

const syncStateText = computed(() => {
  switch (syncStatus.value?.status) {
    case 'RUNNING':
      return '同步中'
    case 'SUCCESS':
      return '已完成'
    case 'FAILED':
      return '部分完成'
    default:
      return '未同步'
  }
})

const syncPercent = computed(() => {
  const s = syncStatus.value
  if (!s || s.total <= 0) return 0
  return Math.min(100, Math.round((s.received / s.total) * 100))
})

const syncProgressText = computed(() => {
  const s = syncStatus.value
  if (!s) return '—'
  return s.total > 0 ? `${s.received} / ${s.total}` : `${s.received}`
})

function stopSyncPoll() {
  if (syncPollTimer !== null) {
    clearInterval(syncPollTimer)
    syncPollTimer = null
  }
}

function startSyncPoll() {
  stopSyncPoll()
  syncPollTimer = window.setInterval(() => {
    if (!detailDevice.value || syncStatus.value?.status !== 'RUNNING') {
      stopSyncPoll()
      return
    }
    void loadSyncStatus(true)
  }, 2000)
}

async function loadSyncStatus(notifyOnFinished = false) {
  const d = detailDevice.value
  if (!d) {
    syncStatus.value = null
    return
  }
  const prev = syncStatus.value?.status
  try {
    const res = await getDeviceSyncStatusApi(d.deviceId)
    const next = parseSyncStatus(res.data, d.deviceId)
    if (detailDevice.value?.deviceId !== d.deviceId) return
    syncStatus.value = next
    const done = next.status === 'SUCCESS' || next.status === 'FAILED'
    if (notifyOnFinished && done && prev === 'RUNNING') {
      toast.success('目录同步完成', `已同步 ${next.received} 个目录项。`)
      void onRefresh()
    }
    if (next.status === 'RUNNING' && syncPollTimer === null) startSyncPoll()
    else if (done) stopSyncPoll()
  } catch {
    syncStatus.value = null
  }
}

function openDetail(row: GbDevice) {
  detailDevice.value = row
  detailOpen.value = true
}

function openSync(row: GbDevice) {
  stopSyncPoll()
  syncing.value = false
  cancelling.value = false
  syncStatus.value = null
  detailDevice.value = row
  syncOpen.value = true
  void loadSyncStatus(false)
}

async function onSync() {
  const d = detailDevice.value
  if (!d || d.status !== 1 || syncing.value || syncStatus.value?.status === 'RUNNING') return
  syncing.value = true
  stopSyncPoll()
  try {
    const res = await syncGbDeviceApi(d.deviceId)
    if (res.data?.result === 'ALREADY_RUNNING') {
      toast.info('同步进行中', '该设备已有目录同步任务在运行。')
    }
    if (res.data?.status) {
      syncStatus.value = parseSyncStatus(res.data.status, d.deviceId)
      if (syncStatus.value.status === 'RUNNING') startSyncPoll()
    }
  } catch {
    // 请求层已统一提示
  } finally {
    syncing.value = false
  }
}

async function onCancelSync() {
  const d = detailDevice.value
  if (!d || cancelling.value) return
  cancelling.value = true
  stopSyncPoll()
  try {
    await cancelGbDeviceSyncApi(d.deviceId)
    syncStatus.value = null
    toast.success('已取消同步', '同步进度与同步锁已清理。')
  } catch {
    // 请求层已统一提示
  } finally {
    cancelling.value = false
  }
}

watch(syncOpen, (open) => {
  if (!open) {
    stopSyncPoll()
    syncStatus.value = null
  }
})

onUnmounted(stopSyncPoll)

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editing = ref<GbDevice | null>(null)
const saving = ref(false)

const blankForm = () => ({
  deviceId: '',
  name: '',
  manufacturer: '',
  model: '',
  firmware: '',
  recvIp: '',
  transport: 'UDP',
  charset: 'GB2312',
  expires: 3600,
  subscribeCycleForCatalog: 0,
})

const form = reactive(blankForm())
const errors = reactive({ deviceId: '', name: '' })

const modalTitle = computed(() => (modalMode.value === 'create' ? '新增设备' : '编辑设备'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '录入国标设备基础信息，设备注册后即可同步通道目录。'
    : '修改设备基础参数与收流配置。',
)

function clearErrors() {
  errors.deviceId = ''
  errors.name = ''
}

function openCreate() {
  modalMode.value = 'create'
  editing.value = null
  Object.assign(form, blankForm())
  clearErrors()
  modalOpen.value = true
}

function openEdit(row: GbDevice) {
  modalMode.value = 'edit'
  editing.value = row
  Object.assign(form, {
    deviceId: row.deviceId,
    name: row.name ?? '',
    manufacturer: row.manufacturer ?? '',
    model: row.model ?? '',
    firmware: row.firmware ?? '',
    recvIp: row.recvIp ?? '',
    transport: row.transport ?? 'UDP',
    charset: row.charset ?? 'GB2312',
    expires: row.expires ?? 3600,
    subscribeCycleForCatalog: row.subscribeCycleForCatalog ?? 0,
  })
  clearErrors()
  modalOpen.value = true
}

function validate() {
  const id = form.deviceId.trim()
  errors.deviceId = !id
    ? '请输入设备国标编码'
    : !/^\d{20}$/.test(id)
      ? '设备国标编码为 20 位数字'
      : ''
  errors.name = form.name.trim() ? '' : '请输入设备名称'
  return !errors.deviceId && !errors.name
}

async function submitForm() {
  if (saving.value || !validate()) return
  saving.value = true
  try {
    if (modalMode.value === 'create') {
      await saveGbDeviceApi({
        device: {
          ...form,
          deviceId: form.deviceId.trim(),
          name: form.name.trim(),
          subscribeCycleForCatalog: Number(form.subscribeCycleForCatalog) || 0,
        },
        channels: [],
      })
      modalOpen.value = false
      toast.success('设备创建成功', '设备注册后可在详情中同步通道目录。')
    } else if (editing.value) {
      await updateGbDeviceApi({
        id: editing.value.id,
        deviceId: editing.value.deviceId,
        name: form.name.trim(),
        manufacturer: form.manufacturer,
        model: form.model,
        firmware: form.firmware,
        recvIp: form.recvIp,
        transport: form.transport,
        charset: form.charset,
        expires: Number(form.expires) || 3600,
        subscribeCycleForCatalog: Number(form.subscribeCycleForCatalog) || 0,
      })
      modalOpen.value = false
      toast.success('设备信息已更新', `「${form.name.trim()}」已保存。`)
    }
    void onRefresh()
  } catch {
    // 请求层已统一提示
  } finally {
    saving.value = false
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
  confirmText: '确认',
  tone: 'danger' as 'danger' | 'primary',
  icon: 'alert',
  deviceId: '',
})

function askDelete(row: GbDevice) {
  Object.assign(confirm, {
    open: true,
    mode: 'delete',
    loading: false,
    title: '删除设备',
    message: `确定删除设备「${row.deviceId}」的记录吗？不影响实际设备，设备重新注册后会再次出现。`,
    confirmText: '确认删除',
    icon: 'trash',
    deviceId: row.deviceId,
  })
}

function askBulkDelete() {
  const list = rows.value.filter((row) => selectedIds.value.includes(row.id))
  if (!list.length) return
  Object.assign(confirm, {
    open: true,
    mode: 'bulk-delete',
    loading: false,
    title: '批量删除设备',
    message: `确定删除选中的 ${list.length} 台设备吗？此操作不可恢复。`,
    confirmText: '确认删除',
    icon: 'trash',
    deviceId: '',
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    if (confirm.mode === 'delete') {
      await deleteGbDeviceApi(confirm.deviceId)
      toast.success('设备已删除', '列表已同步更新。')
      if (detailDevice.value?.deviceId === confirm.deviceId) {
        detailOpen.value = false
        syncOpen.value = false
      }
    } else if (confirm.mode === 'bulk-delete') {
      await batchDeleteGbDeviceApi([...selectedIds.value])
      toast.success('批量删除完成', '所选设备已删除。')
    }
    confirm.open = false
    void onRefresh()
  } catch {
    // 请求层已统一提示
  } finally {
    confirm.loading = false
  }
}

async function onDetect() {
  if (!selectedIds.value.length || detecting.value) return
  detecting.value = true
  try {
    const res = await detectGbDeviceApi([...selectedIds.value])
    const { detecting: started, skipped } = res.data
    toast.success(
      '检测已发起',
      skipped ? `已发起 ${started} 台，跳过 ${skipped} 台（无网络地址）。稍后刷新查看状态。` : `已发起 ${started} 台设备探测，稍后刷新查看状态。`,
    )
  } catch {
    // 请求层已统一提示
  } finally {
    detecting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 行内操作                                                            */
/* ------------------------------------------------------------------ */
const rowActions = () => [
  { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
  { key: 'sync', label: '目录同步', icon: 'refresh', tone: 'primary' as const },
  { key: 'edit', label: '编辑', icon: 'edit', tone: 'primary' as const },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: GbDevice, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'sync') openSync(row)
  else if (key === 'edit') openEdit(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void Promise.all([reload(), fetchStatusCount()])
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="设备筛选">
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
          <span class="filter-field__label">设备名称</span>
          <el-input
            v-model="draft.name"
            class="filter-input"
            placeholder="请输入设备名称"
            aria-label="搜索设备名称"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">设备状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部设备状态"
            aria-label="按设备状态筛选"
            clearable
            filterable
          >
            <el-option label="在线" :value="1" />
            <el-option label="离线" :value="0" />
            <el-option label="未注册" :value="2" />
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
    <ListToolbar :actions="toolbarActions" label="设备列表操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        全部 <strong>{{ counts.all }}</strong> · 在线 <strong>{{ counts.online }}</strong> · 离线
        <strong>{{ counts.offline }}</strong> · 未注册 <strong>{{ counts.unregistered }}</strong>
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
        <IdentityCell icon="IconDeviceCctv" tone="sky" :title="displayName(row)" :subtitle="row.deviceId" />
      </template>
      <template #status="{ row }">
        <span class="tag-pill" :class="`tag-pill--${statusTone(row.status)}`">
          {{ statusText(row.status) }}
        </span>
      </template>
      <template #source="{ row }">
        {{ sourceText(row.source) }}
      </template>
      <template #hostAddress="{ row }">
        <span class="cell-mono">{{ row.hostAddress || '—' }}</span>
      </template>
      <template #keepaliveTime="{ row }">
        <span class="cell-mono">{{ row.keepaliveTime || '—' }}</span>
      </template>
      <template #createTime="{ row }">
        <span class="cell-mono">{{ row.createTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的设备' : '还没有国标设备'"
          :description="
            hasActiveFilters
              ? '调整设备编码、设备名称、设备状态或数据来源后再试试。'
              : '点击上方操作栏的「新增」录入第一台设备，设备注册后会自动出现。'
          "
          icon="IconDeviceCctv"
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
      :title="detailDevice ? displayName(detailDevice) : '设备详情'"
      subtitle="设备基础信息"
      width="660px"
    >
      <DetailList :rows="detailRows" :columns="2">
        <template #status>
          <span
            v-if="detailDevice"
            class="tag-pill"
            :class="`tag-pill--${statusTone(detailDevice.status)}`"
          >
            {{ statusText(detailDevice.status) }}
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

    <!-- 独立目录同步弹窗 -->
    <BaseModal
      v-model="syncOpen"
      :title="detailDevice ? `目录同步 · ${displayName(detailDevice)}` : '通道目录同步'"
      subtitle="同步设备上报的通道与分组目录，重复同步会自动去重。"
      width="560px"
    >
      <section class="sync-panel">
        <div class="sync-panel__head">
          <div class="sync-panel__title">
            <BaseIcon name="refresh" :size="15" />
            <strong>同步状态</strong>
            <span class="sync-panel__state" :class="`is-${(syncStatus?.status || 'IDLE').toLowerCase()}`">
              {{ syncStateText }}
            </span>
          </div>
        </div>

        <div class="sync-panel__progress">
          <div class="sync-panel__bar">
            <div class="sync-panel__fill" :style="{ width: `${syncPercent}%` }" />
          </div>
          <span class="sync-panel__count">{{ syncProgressText }}</span>
        </div>
        <p class="sync-panel__hint">
          <template v-if="detailDevice?.status !== 1">设备离线或未注册，无法发起目录同步。</template>
          <template v-else-if="syncStatus?.errorMsg">{{ syncStatus.errorMsg }}</template>
          <template v-else-if="syncStatus?.finishedAt">完成时间：{{ syncStatus.finishedAt }}</template>
          <template v-else>同步设备上报的通道与分组目录，重复同步会自动去重。</template>
        </p>
      </section>
      <template #footer>
        <el-button
          v-if="syncStatus?.status === 'RUNNING'"
          plain
          type="danger"
          :loading="cancelling"
          @click="onCancelSync"
        >
          <template #icon><BaseIcon name="x-circle" :size="15" /></template>
          取消同步
        </el-button>
        <el-button
          v-else
          plain
          type="primary"
          :loading="syncing"
          :disabled="detailDevice?.status !== 1"
          :title="detailDevice?.status !== 1 ? '设备在线后才能同步目录' : ''"
          @click="onSync"
        >
          <template #icon><BaseIcon name="refresh" :size="15" /></template>
          同步目录
        </el-button>
        <el-button plain @click="syncOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 新增 / 编辑弹窗 -->
    <BaseModal
      v-model="modalOpen"
      :title="modalTitle"
      :subtitle="modalSubtitle"
      width="680px"
      :close-on-esc="!saving"
      :show-close="!saving"
    >
      <el-form class="form-grid" label-position="top" @submit.prevent="submitForm">
        <el-form-item label="设备编码" required :error="errors.deviceId">
          <el-input
            v-model="form.deviceId"
            class="mono-input"
            placeholder="设备国标编码（20 位数字）"
            maxlength="20"
            :disabled="modalMode === 'edit'"
            clearable
            @input="errors.deviceId = ''"
          />
        </el-form-item>

        <el-form-item label="设备名称" required :error="errors.name">
          <el-input
            v-model="form.name"
            placeholder="自定义显示名称"
            maxlength="60"
            clearable
            @input="errors.name = ''"
          />
        </el-form-item>

        <el-form-item label="设备厂商">
          <el-input v-model="form.manufacturer" placeholder="厂商" clearable />
        </el-form-item>

        <el-form-item label="设备型号">
          <el-input v-model="form.model" placeholder="型号" clearable />
        </el-form-item>

        <el-form-item label="固件版本">
          <el-input v-model="form.firmware" placeholder="固件版本" clearable />
        </el-form-item>

        <el-form-item label="收流地址">
          <el-input v-model="form.recvIp" class="mono-input" placeholder="留空使用注册源IP" clearable />
        </el-form-item>

        <el-form-item label="传输协议">
          <el-select v-model="form.transport" clearable filterable>
            <el-option label="UDP" value="UDP" />
            <el-option label="TCP" value="TCP" />
          </el-select>
        </el-form-item>

        <el-form-item label="字符编码">
          <el-select v-model="form.charset" clearable filterable>
            <el-option label="GB2312" value="GB2312" />
            <el-option label="UTF-8" value="UTF-8" />
          </el-select>
        </el-form-item>

        <el-form-item>
          <template #label><FormLabelTip label="注册有效期" tip="单位：秒" /></template>
          <el-input-number v-model="form.expires" :min="60" :step="60" controls-position="right" />
        </el-form-item>

        <el-form-item>
          <template #label><FormLabelTip label="目录订阅周期" tip="单位：秒，0 表示不订阅" /></template>
          <el-input-number v-model="form.subscribeCycleForCatalog" :min="0" :step="60" controls-position="right" />
        </el-form-item>
      </el-form>

      <template #footer>
        <FormActions :saving="saving" @cancel="modalOpen = false" @save="submitForm" />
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

.form-grid :deep(.el-select) {
  width: 100%;
}

.device-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.sync-panel {
  padding: 12px 14px;
  border-radius: var(--radius-md);
  border: 1px solid var(--border-soft);
  background: var(--surface-2);
}

.sync-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.sync-panel__title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--text-1);
}

.sync-panel__state {
  margin-left: 4px;
  font-size: 12px;
  color: var(--text-3);
}

.sync-panel__state.is-running {
  color: var(--primary);
}

.sync-panel__state.is-success {
  color: var(--success);
}

.sync-panel__state.is-failed {
  color: var(--warning);
}

.sync-panel__progress {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}

.sync-panel__bar {
  flex: 1;
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--surface-3);
}

.sync-panel__fill {
  height: 100%;
  border-radius: 999px;
  background: var(--primary);
  transition: width 0.25s ease;
}

.sync-panel__count {
  flex-shrink: 0;
  min-width: 64px;
  text-align: right;
  font-size: 12px;
  color: var(--text-2);
  font-variant-numeric: tabular-nums;
}

.sync-panel__hint {
  margin: 8px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--text-3);
}
</style>
