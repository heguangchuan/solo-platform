<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  deleteGbAlarmApi,
  getGbAlarmDetailApi,
  getGbAlarmPageApi,
  handleGbAlarmApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbDeviceAlarm } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import FormActions from '@/components/aura/FormActions.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'

const columns = [
  { key: 'channelName', label: '报警信息' },
  { key: 'alarmPriority', label: '报警级别' },
  { key: 'alarmMethodDesc', label: '报警方式' },
  { key: 'alarmType', label: '报警类型' },
  { key: 'alarmDescription', label: '报警描述' },
  { key: 'alarmTime', label: '报警时间' },
  { key: 'handleStatus', label: '处置状态' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()
const unhandledCount = ref(0)

const toolbarActions = computed(() => [
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
])

function handleToolbarAction(key: string) {
  if (key === 'refresh') void onRefresh()
}

const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList(getGbAlarmPageApi)


async function fetchUnhandled() {
  try {
    const res = await getGbAlarmPageApi({ page: 1, pageSize: 1, handleStatus: 0 })
    unhandledCount.value = res.data.total
  } catch {
    // 请求层已统一提示
  }
}

const onRefresh = () => Promise.all([reload(), fetchUnhandled()])

/* ------------------------------------------------------------------ */
/* 展示映射                                                            */
/* ------------------------------------------------------------------ */
const PRIORITY_LABEL = ['一级', '二级', '三级', '四级']
const priorityLabel = (p?: number | null) => (p == null ? '—' : PRIORITY_LABEL[p - 1] ?? String(p))
const priorityTone = (p?: number | null) =>
  p === 1 ? 'danger' : p === 2 ? 'warning' : p === 3 ? 'info' : 'muted'

const ALARM_TYPE_TEXT: Record<string, string> = {
  '1': '视频丢失',
  '2': '视频遮挡',
  '3': '移动侦测',
  '4': '硬盘满',
  '5': '硬盘故障',
  '6': '网线断开',
  '7': 'IP冲突',
  '8': '非法访问',
  '9': '视频信号异常',
  '10': '录像异常',
  '11': '智能分析',
}
const alarmTypeText = (t?: string | null) =>
  t == null || t === '' ? '—' : ALARM_TYPE_TEXT[t] ?? `类型${t}`

const HANDLE_LABEL = ['未处理', '已确认', '已处置', '误报']
const handleLabel = (s?: number | null) => HANDLE_LABEL[s ?? 0] ?? '—'
const handleTone = (s?: number | null) =>
  s === 0 ? 'danger' : s === 1 ? 'warning' : s === 2 ? 'success' : 'muted'

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailAlarm = ref<GbDeviceAlarm | null>(null)

const detailRows = computed<DetailRow[]>(() => {
  const a = detailAlarm.value
  if (!a) return []
  return [
    { label: '报警设备', value: a.deviceId },
    { label: '报警通道', value: a.channelName || a.channelId },
    { label: '通道编码', value: a.channelId },
    { label: '报警级别', slot: 'priority' },
    { label: '处置状态', slot: 'status' },
    { label: '报警方式', value: a.alarmMethodDesc || a.alarmMethod || '—' },
    { label: '报警类型', value: alarmTypeText(a.alarmType) },
    { label: '报警时间', value: a.alarmTime || '—' },
    { label: '接收时间', value: a.receiveTime || '—' },
    {
      label: '经纬度',
      value:
        a.longitude != null && a.latitude != null ? `${a.longitude}, ${a.latitude}` : '—',
    },
    { label: '报警描述', slot: 'description', span: 2 },
    { label: '处置备注', value: a.handleRemark, span: 2 },
    { label: '处置人员', value: a.handleUser },
    { label: '处置时间', value: a.handleTime },
  ]
})

async function openDetail(row: GbDeviceAlarm) {
  detailAlarm.value = row
  detailOpen.value = true
  try {
    const res = await getGbAlarmDetailApi(row.id)
    if (detailAlarm.value?.id === row.id) detailAlarm.value = res.data
  } catch {
    // 请求层已统一提示
  }
}

/* ------------------------------------------------------------------ */
/* 处置弹窗                                                            */
/* ------------------------------------------------------------------ */
const handleOpen = ref(false)
const handleTarget = ref<GbDeviceAlarm | null>(null)
const handling = ref(false)
const handleForm = reactive({ status: 1, remark: '' })
const handleChoices = [
  { value: 1, label: '已确认', desc: '已知悉该报警，正在跟进' },
  { value: 2, label: '已处置', desc: '报警已处理完毕' },
  { value: 3, label: '误报', desc: '经核实为误报，无需处理' },
]

function openHandle(row: GbDeviceAlarm) {
  handleTarget.value = row
  handleForm.status = row.handleStatus === 1 ? 2 : 1
  handleForm.remark = row.handleRemark || ''
  handleOpen.value = true
}

async function confirmHandle() {
  if (!handleTarget.value || handling.value) return
  handling.value = true
  try {
    await handleGbAlarmApi({
      id: handleTarget.value.id,
      handleStatus: handleForm.status,
      handleRemark: handleForm.remark || undefined,
    })
    toast.success('处置成功', '报警处置结果已保存。')
    handleOpen.value = false
    await Promise.all([reload(), fetchUnhandled()])
    if (detailOpen.value && detailAlarm.value) {
      const res = await getGbAlarmDetailApi(detailAlarm.value.id)
      detailAlarm.value = res.data
    }
  } catch {
    // 请求层已统一提示
  } finally {
    handling.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 删除                                                                */
/* ------------------------------------------------------------------ */
const confirm = reactive({
  open: false,
  loading: false,
  title: '删除报警',
  message: '',
  alarmId: '',
})

function askDelete(row: GbDeviceAlarm) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    title: '删除报警',
    message: `确定删除「${row.channelName || row.channelId || row.deviceId}」的这条报警记录吗？删除后不可恢复。`,
    alarmId: row.id,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    await deleteGbAlarmApi(confirm.alarmId)
    toast.success('报警已删除', '列表已同步更新。')
    confirm.open = false
    if (detailAlarm.value?.id === confirm.alarmId) detailOpen.value = false
    await Promise.all([reload(), fetchUnhandled()])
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
  { key: 'handle', label: '处置', icon: 'check-circle', tone: 'success' as const },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: GbDeviceAlarm, key: string) {
  if (key === 'detail') void openDetail(row)
  else if (key === 'handle') openHandle(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void Promise.all([reload(), fetchUnhandled()])
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="报警筛选">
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
          <span class="filter-field__label">报警级别</span>
          <el-select
            v-model="draft.alarmPriority"
            class="filter-select"
            placeholder="全部报警级别"
            aria-label="按报警级别筛选"
            clearable
            filterable
          >
            <el-option label="一级" :value="1" />
            <el-option label="二级" :value="2" />
            <el-option label="三级" :value="3" />
            <el-option label="四级" :value="4" />
          </el-select>
        </div>

        <div class="filter-field">
          <span class="filter-field__label">处置状态</span>
          <el-select
            v-model="draft.handleStatus"
            class="filter-select"
            placeholder="全部处置状态"
            aria-label="按处置状态筛选"
            clearable
            filterable
          >
            <el-option label="未处理" :value="0" />
            <el-option label="已确认" :value="1" />
            <el-option label="已处置" :value="2" />
            <el-option label="误报" :value="3" />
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
    <ListToolbar :actions="toolbarActions" label="报警列表操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        未处理 <strong>{{ unhandledCount }}</strong> · 已加载 <strong>{{ rows.length }}</strong> /
        {{ total.toLocaleString() }} 条报警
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
      <template #channelName="{ row }">
        <IdentityCell
          icon="bell"
          :tone="row.alarmPriority === 1 ? 'violet' : 'sky'"
          :title="row.channelName || row.channelId || '报警记录'"
          :subtitle="row.deviceId || ''"
        />
      </template>
      <template #alarmPriority="{ row }">
        <span class="tag-pill" :class="`tag-pill--${priorityTone(row.alarmPriority)}`">
          {{ priorityLabel(row.alarmPriority) }}
        </span>
      </template>
      <template #alarmMethodDesc="{ row }">
        {{ row.alarmMethodDesc || row.alarmMethod || '—' }}
      </template>
      <template #alarmType="{ row }">
        {{ alarmTypeText(row.alarmType) }}
      </template>
      <template #alarmTime="{ row }">
        <span class="cell-time">{{ row.alarmTime || '—' }}</span>
      </template>
      <template #handleStatus="{ row }">
        <span class="tag-pill" :class="`tag-pill--${handleTone(row.handleStatus)}`">
          {{ handleLabel(row.handleStatus) }}
        </span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的报警' : '暂无报警记录'"
          :description="
            hasActiveFilters
              ? '调整设备编码、通道编码、报警级别、处置状态或报警时间后再试试。'
              : '设备上报报警后，记录会自动出现在这里。'
          "
          icon="bell"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="报警详情" subtitle="报警内容与处置记录" width="700px">
      <DetailList :rows="detailRows" :columns="2">
        <template #priority>
          <span
            v-if="detailAlarm"
            class="tag-pill"
            :class="`tag-pill--${priorityTone(detailAlarm.alarmPriority)}`"
          >
            {{ priorityLabel(detailAlarm.alarmPriority) }}
          </span>
        </template>
        <template #status>
          <span
            v-if="detailAlarm"
            class="tag-pill"
            :class="`tag-pill--${handleTone(detailAlarm.handleStatus)}`"
          >
            {{ handleLabel(detailAlarm.handleStatus) }}
          </span>
        </template>
        <template #description>
          <span class="detail-desc">{{ detailAlarm?.alarmDescription || '—' }}</span>
        </template>
      </DetailList>
      <template #footer>
        <el-button
          v-if="detailAlarm"
          plain
          type="success"
          @click="openHandle(detailAlarm)"
        >
          <template #icon><BaseIcon name="check-circle" :size="15" /></template>
          处置
        </el-button>
        <el-button plain type="primary" @click="detailOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 处置弹窗 -->
    <BaseModal
      v-model="handleOpen"
      title="报警处置"
      subtitle="选择处置结果并填写备注，提交后同步更新报警状态。"
      width="520px"
      :close-on-esc="!handling"
      :show-close="!handling"
    >
      <div v-if="handleTarget" class="handle-panel">
        <div class="handle-target">
          <span class="tag-pill" :class="`tag-pill--${priorityTone(handleTarget.alarmPriority)}`">
            {{ priorityLabel(handleTarget.alarmPriority) }}
          </span>
          <span class="handle-target__text">
            {{ handleTarget.channelName || handleTarget.channelId || handleTarget.deviceId }}
          </span>
        </div>

        <div class="handle-choices">
          <button
            v-for="choice in handleChoices"
            :key="choice.value"
            type="button"
            class="handle-choice"
            :class="{ 'is-active': handleForm.status === choice.value }"
            @click="handleForm.status = choice.value"
          >
            <span class="handle-choice__dot" />
            <span class="handle-choice__text">
              <strong>{{ choice.label }}</strong>
              <small>{{ choice.desc }}</small>
            </span>
          </button>
        </div>

        <el-input
          v-model="handleForm.remark"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          placeholder="处置备注（选填）"
        />
      </div>

      <template #footer>
        <FormActions :saving="handling" @cancel="handleOpen = false" @save="confirmHandle" />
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

.cell-time {
  font-size: 12.5px;
  color: var(--text-2);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.detail-desc {
  line-height: 1.65;
}

.handle-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.handle-target {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  font-size: 13px;
  color: var(--text-2);
}

.handle-target__text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.handle-choices {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.handle-choice {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  border: 1px solid var(--border);
  background: var(--surface);
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease;
}

.handle-choice:hover {
  background: var(--surface-2);
}

.handle-choice.is-active {
  border-color: var(--primary);
  background: var(--primary-softer);
}

.handle-choice__dot {
  width: 14px;
  height: 14px;
  margin-top: 3px;
  flex-shrink: 0;
  border-radius: 50%;
  border: 1px solid var(--border-strong);
  background: var(--surface);
}

.handle-choice.is-active .handle-choice__dot {
  border: 4px solid var(--primary);
}

.handle-choice__text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.handle-choice__text strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-1);
}

.handle-choice__text small {
  font-size: 12px;
  color: var(--text-3);
}
</style>
