<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  batchDeleteGbDeviceChannelApi,
  deleteGbDeviceChannelApi,
  getGbChannelStatusCountApi,
  getGbDeviceChannelPageApi,
  saveGbDeviceChannelApi,
  startCloudRecordApi,
  stopCloudRecordApi,
  updateGbDeviceChannelApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbDeviceChannel } from '@/types/api'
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
import GbMonitorDialog from '@/features/gb/GbMonitorDialog.vue'
import GbPlaybackDialog from '@/features/gb/GbPlaybackDialog.vue'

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
const PTZ_OPTIONS = [
  { value: 0, label: '未知' },
  { value: 1, label: '球机' },
  { value: 2, label: '半球' },
  { value: 3, label: '固定枪机' },
  { value: 4, label: '遥控枪机' },
]
const ptzText = (c: GbDeviceChannel) =>
  c.parental === 1 || c.ptzType == null ? '—' : PTZ_OPTIONS.find((o) => o.value === c.ptzType)?.label ?? '未知'

/* ------------------------------------------------------------------ */
/* 详情弹窗                                                            */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailChannel = ref<GbDeviceChannel | null>(null)
const playOpen = ref(false)
const playChannel = ref<GbDeviceChannel | null>(null)
const playbackOpen = ref(false)
const playbackChannel = ref<GbDeviceChannel | null>(null)
const recordOpen = ref(false)
const recordChannel = ref<GbDeviceChannel | null>(null)
const recordLoading = ref(false)
const recordConfirm = ref(false)

const detailRows = computed<DetailRow[]>(() => {
  const c = detailChannel.value
  if (!c) return []
  return [
    { label: '通道名称', value: displayName(c) },
    { label: '通道编码', value: c.channelId },
    { label: '通道状态', value: statusText(c) },
    { label: '资源类型', value: c.parental === 1 ? '分组' : '通道' },
    { label: '所属设备', value: c.deviceId || '—' },
    { label: '数据来源', value: sourceText(c.source) },
    { label: '设备厂商', value: c.manufacturer || '—' },
    { label: '设备型号', value: c.model || '—' },
    { label: '设备归属', value: c.owner || '—' },
    { label: '行政编码', value: c.civilCode || '—' },
    { label: '云台类型', value: c.parental === 1 ? '—' : ptzText(c) },
    { label: '上报名称', value: c.reportName || '—' },
    { label: '通道经度', value: c.longitude ?? '—' },
    { label: '通道纬度', value: c.latitude ?? '—' },
    { label: '安装地址', value: c.address || '—', span: 2 },
    { label: '父分组编码', value: c.parentId || '—' },
    { label: '所属警区', value: c.block || '—' },
    { label: '创建时间', value: c.createTime || '—' },
  ]
})

function openDetail(row: GbDeviceChannel) {
  detailChannel.value = row
  detailOpen.value = true
}

function openPlay(row: GbDeviceChannel) {
  playChannel.value = row
  playOpen.value = true
}

function openPlayback(row: GbDeviceChannel) {
  playbackChannel.value = row
  playbackOpen.value = true
}

function openRecord(row: GbDeviceChannel) {
  recordChannel.value = row
  recordOpen.value = true
}

function onRecordChanged(
  id: string,
  streamId: string | undefined,
  status: GbDeviceChannel['recordStatus'],
) {
  const targets = [rows.value.find((item) => item.id === id), recordChannel.value]
  for (const channel of targets) {
    if (channel?.id === id) {
      channel.recordStreamId = streamId
      channel.recordStatus = status
    }
  }
}

const canStartRecording = computed(() => {
  const c = recordChannel.value
  return !!c && !!c.deviceId && c.parental !== 1 && c.status === 'ON'
})

const recordStatusText = computed(() => {
  const c = recordChannel.value
  if (!c) return '未录制'
  return c.recordStatus === 'INVITING'
    ? '连接中'
    : c.recordStreamId
      ? '录制中'
      : '未录制'
})

async function confirmStopRecord() {
  const streamId = recordChannel.value?.recordStreamId
  if (!streamId || recordLoading.value) return
  recordLoading.value = true
  try {
    await stopCloudRecordApi(streamId)
    onRecordChanged(recordChannel.value!.id, undefined, undefined)
    toast.success('已停止云端录制')
    recordConfirm.value = false
  } catch {
    // 请求层已统一提示
  } finally {
    recordLoading.value = false
  }
}

async function onToggleRecord() {
  const c = recordChannel.value
  if (!c || recordLoading.value) return
  if (c.recordStreamId) {
    recordConfirm.value = true
    return
  }
  if (!canStartRecording.value) return
  recordLoading.value = true
  try {
    const { data } = await startCloudRecordApi({
      deviceId: c.deviceId || '',
      channelId: c.channelId,
    })
    onRecordChanged(c.id, data, 'INVITING')
    toast.success('已发起云端录制')
  } catch {
    // 请求层已统一提示
  } finally {
    recordLoading.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)

const blankForm = () => ({
  deviceId: '',
  channelId: '',
  name: '',
  manufacturer: '',
  model: '',
  owner: '',
  civilCode: '',
  address: '',
  ptzType: 0 as number | undefined,
  longitude: undefined as number | undefined,
  latitude: undefined as number | undefined,
})

const form = reactive(blankForm())
const errors = reactive({ deviceId: '', channelId: '', name: '' })

const modalTitle = computed(() => (modalMode.value === 'create' ? '新增通道' : '编辑通道'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '手动录入国标通道，设备编码与通道编码为 20 位数字。'
    : '修改通道名称与设备资料。',
)

function clearErrors() {
  errors.deviceId = ''
  errors.channelId = ''
  errors.name = ''
}

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  Object.assign(form, blankForm())
  clearErrors()
  modalOpen.value = true
}

function openEdit(row: GbDeviceChannel) {
  modalMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    deviceId: row.deviceId ?? '',
    channelId: row.channelId ?? '',
    name: row.name ?? '',
    manufacturer: row.manufacturer ?? '',
    model: row.model ?? '',
    owner: row.owner ?? '',
    civilCode: row.civilCode ?? '',
    address: row.address ?? '',
    ptzType: row.ptzType ?? 0,
    longitude: row.longitude,
    latitude: row.latitude,
  })
  clearErrors()
  modalOpen.value = true
}

const normNum = (v: number | undefined) =>
  typeof v === 'number' && !Number.isNaN(v) ? v : undefined

function validate() {
  clearErrors()
  let ok = true
  const devId = form.deviceId.trim()
  if (!devId) {
    errors.deviceId = '请输入设备国标编码'
    ok = false
  } else if (!/^\d{20}$/.test(devId)) {
    errors.deviceId = '设备国标编码为 20 位数字'
    ok = false
  }
  const cid = form.channelId.trim()
  if (!cid) {
    errors.channelId = '请输入通道国标编码'
    ok = false
  } else if (!/^\d{20}$/.test(cid)) {
    errors.channelId = '通道国标编码为 20 位数字'
    ok = false
  }
  if (!form.name.trim()) {
    errors.name = '请输入通道名称'
    ok = false
  }
  return ok
}

async function submitForm() {
  if (saving.value || !validate()) return
  const payload = {
    deviceId: form.deviceId.trim(),
    channelId: form.channelId.trim(),
    name: form.name.trim(),
    manufacturer: form.manufacturer.trim(),
    model: form.model.trim(),
    owner: form.owner.trim(),
    civilCode: form.civilCode.trim(),
    address: form.address.trim(),
    ptzType: form.ptzType ?? 0,
    longitude: normNum(form.longitude),
    latitude: normNum(form.latitude),
  }
  saving.value = true
  try {
    if (modalMode.value === 'create') {
      await saveGbDeviceChannelApi(payload)
      toast.success('新增成功')
    } else if (editingId.value) {
      await updateGbDeviceChannelApi({ id: editingId.value, ...payload })
      toast.success('修改成功')
    }
    modalOpen.value = false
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
      if (detailChannel.value?.id === confirm.channelId) detailOpen.value = false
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
const rowActions = (row: GbDeviceChannel) => [
  { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
  {
    key: 'play',
    label: '播放',
    icon: 'play',
    tone: 'primary' as const,
    disabled: row.parental === 1,
  },
  {
    key: 'playback',
    label: '回放',
    icon: 'clock',
    tone: 'primary' as const,
    disabled: row.parental === 1,
  },
  {
    key: 'record',
    label: '录制',
    icon: 'circle',
    tone: 'primary' as const,
    disabled: row.parental === 1,
  },
  { key: 'edit', label: '编辑', icon: 'edit', tone: 'primary' as const },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: GbDeviceChannel, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'play') openPlay(row)
  else if (key === 'playback') openPlayback(row)
  else if (key === 'record') openRecord(row)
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
            <el-option v-for="o in PTZ_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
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
        <RowActions :actions="rowActions(row)" @action="(key: string) => handleRowAction(row, key)" />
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

    <!-- 详情弹窗（只读） -->
    <BaseModal
      v-model="detailOpen"
      :title="detailChannel ? displayName(detailChannel) : '通道详情'"
      :subtitle="detailChannel?.parental === 1 ? '分组目录信息' : '通道资料与目录上报信息'"
      width="720px"
    >
      <DetailList :rows="detailRows" :columns="2" />
      <template #footer>
        <el-button plain type="primary" @click="detailOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 播放弹窗（实时点播 / 码流切换 / 云台控制 / 预置位 / 巡航） -->
    <GbMonitorDialog
      v-if="playChannel"
      v-model:open="playOpen"
      :channel="playChannel"
    />

    <!-- 回放弹窗（历史录像查询与播放） -->
    <GbPlaybackDialog
      v-if="playbackChannel"
      v-model:open="playbackOpen"
      :channel="playbackChannel"
    />

    <!-- 录制弹窗（云端录制开启 / 停止） -->
    <BaseModal
      v-model="recordOpen"
      :title="recordChannel ? `录制 · ${displayName(recordChannel)}` : '云端录制'"
      subtitle="对该通道开启或停止云端录制"
      width="480px"
      @update:model-value="(v: boolean) => { if (!v) recordChannel = null }"
    >
      <div class="record-panel">
        <div class="record-panel__meta">
          <strong>云端录制</strong>
          <span>{{ recordStatusText }}</span>
        </div>
        <p class="record-panel__desc">
          录制通道实时视频并保存为云端录像文件，可在「云端录像」页面回放与下载。
        </p>
      </div>
      <template #footer>
        <el-button
          plain
          :type="recordChannel?.recordStreamId ? 'danger' : 'primary'"
          :loading="recordLoading"
          :disabled="!recordChannel?.recordStreamId && !canStartRecording"
          @click="onToggleRecord"
        >
          <template #icon>
            <BaseIcon :name="recordChannel?.recordStreamId ? 'pause' : 'circle'" :size="15" />
          </template>
          {{ recordChannel?.recordStreamId ? '停止录制' : '录制' }}
        </el-button>
        <el-button plain @click="recordOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 停止录制确认 -->
    <ConfirmDialog
      v-model="recordConfirm"
      title="停止云端录制"
      message="确定停止该通道的云端录制吗？已生成的录像文件会保留。"
      confirm-text="确认停止"
      tone="danger"
      icon="pause"
      :loading="recordLoading"
      @confirm="confirmStopRecord"
    />

    <!-- 新增 / 编辑弹窗 -->
    <BaseModal
      v-model="modalOpen"
      :title="modalTitle"
      :subtitle="modalSubtitle"
      width="640px"
      :close-on-esc="!saving"
      :show-close="!saving"
    >
      <el-form class="form-grid" label-position="top" @submit.prevent="submitForm">
        <el-form-item required :error="errors.deviceId">
          <template #label><FormLabelTip label="所属设备" tip="设备国标编码，20 位数字" /></template>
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

        <el-form-item required :error="errors.channelId">
          <template #label><FormLabelTip label="通道编码" tip="通道国标编码，20 位数字" /></template>
          <el-input
            v-model="form.channelId"
            class="mono-input"
            placeholder="通道国标编码（20 位数字）"
            maxlength="20"
            :disabled="modalMode === 'edit'"
            clearable
            @input="errors.channelId = ''"
          />
        </el-form-item>

        <el-form-item label="通道名称" required :error="errors.name">
          <el-input
            v-model="form.name"
            placeholder="自定义显示名称"
            maxlength="50"
            clearable
            @input="errors.name = ''"
          />
        </el-form-item>

        <el-form-item>
          <template #label><FormLabelTip label="云台类型" tip="未知 / 球机 / 半球 / 固定枪机 / 遥控枪机" /></template>
          <el-select v-model="form.ptzType" clearable filterable>
            <el-option v-for="o in PTZ_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
          </el-select>
        </el-form-item>

        <el-form-item label="设备厂商">
          <el-input v-model="form.manufacturer" placeholder="厂商" clearable />
        </el-form-item>

        <el-form-item label="设备型号">
          <el-input v-model="form.model" placeholder="型号" clearable />
        </el-form-item>

        <el-form-item label="设备归属">
          <el-input v-model="form.owner" placeholder="归属" clearable />
        </el-form-item>

        <el-form-item label="行政编码">
          <el-input v-model="form.civilCode" class="mono-input" placeholder="行政区域编码" clearable />
        </el-form-item>

        <el-form-item>
          <template #label><FormLabelTip label="通道经度" tip="WGS84 经度" /></template>
          <el-input-number v-model="form.longitude" :controls="false" :precision="6" />
        </el-form-item>

        <el-form-item>
          <template #label><FormLabelTip label="通道纬度" tip="WGS84 纬度" /></template>
          <el-input-number v-model="form.latitude" :controls="false" :precision="6" />
        </el-form-item>

        <el-form-item label="安装地址" class="span-2">
          <el-input v-model="form.address" placeholder="安装地址" clearable />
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

.record-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.record-panel__meta {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 14px;
  color: var(--text-1);
}

.record-panel__meta span {
  font-size: 12px;
  color: var(--text-3);
}

.record-panel__desc {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--text-2);
}
</style>
