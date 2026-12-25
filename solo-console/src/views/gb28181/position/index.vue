<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { deleteGbPositionApi, getGbPositionPageApi } from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbMobilePosition } from '@/types/api'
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
  { key: 'deviceName', label: '设备信息' },
  { key: 'positionTime', label: '定位时间' },
  { key: 'longitude', label: '经纬度' },
  { key: 'speed', label: '移动速度' },
  { key: 'direction', label: '移动方向' },
  { key: 'altitude', label: '海拔高度' },
  { key: 'receiveTime', label: '接收时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()

const toolbarActions = computed(() => [
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
])

function handleToolbarAction(key: string) {
  if (key === 'refresh') void reload()
}

const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList(getGbPositionPageApi)


/* ------------------------------------------------------------------ */
/* 展示辅助                                                            */
/* ------------------------------------------------------------------ */
const fmtCoord = (p: GbMobilePosition) =>
  p.longitude != null && p.latitude != null
    ? `${p.longitude.toFixed(6)}, ${p.latitude.toFixed(6)}`
    : '—'

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailRow = ref<GbMobilePosition | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const p = detailRow.value
  if (!p) return []
  return [
    { label: '设备名称', value: p.deviceName || '—' },
    { label: '设备编码', value: p.deviceId || '—' },
    { label: '定位时间', value: p.positionTime || '—' },
    { label: '经度坐标', value: p.longitude != null ? p.longitude.toFixed(6) : '—' },
    { label: '纬度坐标', value: p.latitude != null ? p.latitude.toFixed(6) : '—' },
    { label: '海拔高度', value: p.altitude != null ? `${p.altitude} 米` : '—' },
    { label: '移动速度', value: p.speed != null ? String(p.speed) : '—' },
    { label: '移动方向', value: p.direction != null ? `${p.direction}°` : '—' },
    { label: '接收时间', value: p.receiveTime || '—' },
    { label: '入库时间', value: p.createTime || '—' },
  ]
})

function openDetail(row: GbMobilePosition) {
  detailRow.value = row
  detailOpen.value = true
}

/* ------------------------------------------------------------------ */
/* 删除                                                                */
/* ------------------------------------------------------------------ */
const confirm = reactive({ open: false, loading: false, message: '', positionId: '' })

function askDelete(row: GbMobilePosition) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    message: `确定删除「${row.deviceName || row.deviceId}」在 ${row.positionTime || '该时刻'} 的位置点吗？删除后不可恢复。`,
    positionId: row.id,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    await deleteGbPositionApi(confirm.positionId)
    toast.success('位置点已删除', '列表已同步更新。')
    confirm.open = false
    if (detailRow.value?.id === confirm.positionId) detailOpen.value = false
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
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: GbMobilePosition, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void reload()
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="移动轨迹筛选">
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
    <ListToolbar :actions="toolbarActions" label="位置记录操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 条位置点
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
      <template #deviceName="{ row }">
        <IdentityCell
          icon="IconDeviceCctv"
          tone="sky"
          :title="row.deviceName || '未知设备'"
          :subtitle="row.deviceId"
        />
      </template>
      <template #positionTime="{ row }">
        <span class="cell-mono">{{ row.positionTime || '—' }}</span>
      </template>
      <template #longitude="{ row }">
        <span class="cell-mono">{{ fmtCoord(row) }}</span>
      </template>
      <template #speed="{ row }">
        <span class="cell-mono">{{ row.speed != null ? row.speed : '—' }}</span>
      </template>
      <template #direction="{ row }">
        <span class="cell-mono">{{ row.direction != null ? `${row.direction}°` : '—' }}</span>
      </template>
      <template #altitude="{ row }">
        <span class="cell-mono">{{ row.altitude != null ? row.altitude : '—' }}</span>
      </template>
      <template #receiveTime="{ row }">
        <span class="cell-mono">{{ row.receiveTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的位置记录' : '暂无位置记录'"
          :description="
            hasActiveFilters
              ? '调整设备编码或定位时间后再试试。'
              : '设备上报移动定位后，轨迹点会自动记录在这里。'
          "
          icon="pin"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="位置详情" subtitle="设备单次移动定位上报" width="640px">
      <DetailList :rows="detailRows" :columns="2" />
      <template #footer>
        <el-button plain type="primary" @click="detailOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 确认弹窗 -->
    <ConfirmDialog
      v-model="confirm.open"
      title="删除位置点"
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
</style>
