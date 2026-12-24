<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { exportOpenApiLogApi, getOpenApiLogPageApi } from '@/api/openapi'
import { useToastStore } from '@/stores/toast'
import type { OpenApiLog } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'

const columns = [
  { key: 'appKey', label: '应用标识' },
  { key: 'method', label: '请求方法' },
  { key: 'path', label: '请求路径' },
  { key: 'clientIp', label: '来源地址' },
  { key: 'bizCode', label: '调用结果' },
  { key: 'costMs', label: '耗时' },
  { key: 'createTime', label: '调用时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()
const exporting = ref(false)

const toolbarActions = computed(() => [
  { key: 'export', label: '导出', icon: 'download', loading: exporting.value },
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
])

function handleToolbarAction(key: string) {
  if (key === 'export') void exportRows()
  else if (key === 'refresh') void reload()
}

const {
  draft, filters, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList(getOpenApiLogPageApi)


/* ------------------------------------------------------------------ */
/* 导出                                                                */
/* ------------------------------------------------------------------ */
async function exportRows() {
  if (exporting.value) return
  exporting.value = true
  try {
    const blob = (await exportOpenApiLogApi({
      page: 1,
      pageSize: Math.max(total.value, 1),
      ...filters.value,
    })) as unknown as Blob
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = '开放API调用日志.xlsx'
    link.click()
    URL.revokeObjectURL(url)
    toast.success('导出完成', '已按当前筛选条件导出调用日志。')
  } catch {
    // 请求层已统一提示
  } finally {
    exporting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailLog = ref<OpenApiLog | null>(null)
const isSuccess = (log?: OpenApiLog | null) => log?.bizCode === 200

const detailRows = computed<DetailRow[]>(() => {
  const log = detailLog.value
  if (!log) return []
  return [
    { label: '应用标识', value: log.appKey || '—（未提供）' },
    { label: '调用结果', slot: 'result' },
    { label: 'HTTP 状态', value: String(log.httpStatus) },
    { label: '业务码', value: log.bizCode == null ? '—' : String(log.bizCode) },
    { label: '请求方法', value: log.method },
    { label: '来源地址', value: log.clientIp || '—' },
    { label: '接口耗时', value: `${log.costMs} ms` },
    { label: '调用时间', value: log.createTime || '—' },
    { label: '请求路径', value: log.path, span: 2 },
    { label: '请求参数', value: log.queryString || '—', span: 2 },
    { label: '请求编号', slot: 'requestId', span: 2 },
    { label: '错误信息', slot: 'errorMsg', span: 2 },
  ]
})

function openDetail(row: OpenApiLog) {
  detailLog.value = row
  detailOpen.value = true
}

async function copyRequestId() {
  const id = detailLog.value?.requestId
  if (!id) return
  try {
    await navigator.clipboard.writeText(id)
    toast.success('已复制', '请求编号已复制到剪贴板。')
  } catch {
    toast.error('复制失败', '请手动选择并复制。')
  }
}

onMounted(() => {
  void reload()
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="调用日志筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">应用标识</span>
          <el-input
            v-model="draft.appKey"
            class="filter-input mono-input"
            placeholder="请输入 appKey"
            aria-label="搜索应用标识"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">请求路径</span>
          <el-input
            v-model="draft.path"
            class="filter-input mono-input"
            placeholder="请输入请求路径"
            aria-label="搜索请求路径"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">调用结果</span>
          <el-select
            v-model="draft.success"
            class="filter-select"
            placeholder="全部调用结果"
            aria-label="按调用结果筛选"
            clearable
            filterable
          >
            <el-option label="成功" :value="true" />
            <el-option label="失败" :value="false" />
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
    <ListToolbar :actions="toolbarActions" label="调用日志操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 条日志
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
      <template #appKey="{ row }">
        <span class="cell-mono">{{ row.appKey || '—' }}</span>
      </template>
      <template #method="{ row }">
        <span class="tag-pill tag-pill--info">{{ row.method }}</span>
      </template>
      <template #path="{ row }">
        <span class="cell-mono" :title="row.path">{{ row.path }}</span>
      </template>
      <template #clientIp="{ row }">
        <span class="cell-mono">{{ row.clientIp || '—' }}</span>
      </template>
      <template #bizCode="{ row }">
        <span
          class="tag-pill"
          :class="row.bizCode === 200 ? 'tag-pill--success' : 'tag-pill--danger'"
          :title="row.bizCode === 200 ? '' : row.errorMsg || `业务码 ${row.bizCode}`"
        >
          {{ row.bizCode === 200 ? '成功' : `失败 ${row.bizCode ?? ''}` }}
        </span>
      </template>
      <template #costMs="{ row }">
        <span class="cell-mono">{{ row.costMs }} ms</span>
      </template>
      <template #createTime="{ row }">
        <span class="cell-mono">{{ row.createTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions
          :actions="[{ key: 'detail', label: '详情', icon: 'eye', tone: 'primary' }]"
          @action="openDetail(row)"
        />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的日志' : '暂无调用日志'"
          :description="
            hasActiveFilters
              ? '调整应用标识、请求路径、调用结果或调用时间后再试试。'
              : '开放应用发起接口调用后，日志会自动记录在这里。'
          "
          icon="file-text"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="日志详情" subtitle="单次开放接口调用的完整记录" width="720px">
      <DetailList :rows="detailRows" :columns="2">
        <template #result>
          <span
            v-if="detailLog"
            class="tag-pill"
            :class="isSuccess(detailLog) ? 'tag-pill--success' : 'tag-pill--danger'"
          >
            {{ isSuccess(detailLog) ? '成功' : `失败 ${detailLog.bizCode ?? ''}` }}
          </span>
        </template>
        <template #requestId>
          <span class="request-id">
            <code>{{ detailLog?.requestId || '—' }}</code>
            <el-button
              v-if="detailLog?.requestId"
              plain
              size="small"
              title="复制请求编号"
              @click="copyRequestId"
            >
              <template #icon><BaseIcon name="copy" :size="14" /></template>
            </el-button>
          </span>
        </template>
        <template #errorMsg>
          <pre v-if="detailLog?.errorMsg" class="error-box">{{ detailLog.errorMsg }}</pre>
          <span v-else>—</span>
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
}

.request-id {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.request-id code {
  min-width: 0;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  color: var(--text-1);
  word-break: break-all;
}

.error-box {
  margin: 0;
  padding: 8px 10px;
  max-height: 180px;
  overflow: auto;
  border-radius: var(--radius-xs);
  background: var(--danger-soft);
  color: var(--danger);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
