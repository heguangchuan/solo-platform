<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  batchDeleteStreamProxyApi,
  deleteStreamProxyApi,
  disableStreamProxyApi,
  enableStreamProxyApi,
  getStreamProxyPageApi,
  listMediaServerApi,
  saveStreamProxyApi,
  updateStreamProxyApi,
} from '@/api/media'
import { useToastStore } from '@/stores/toast'
import type { MediaServer, StreamProxy, StreamProxyPageRequest, StreamProxyRequest } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import FormActions from '@/components/aura/FormActions.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'
import StreamPlayPanel from '@/features/media/StreamPlayPanel.vue'

const STREAM_RE = /^[A-Za-z0-9_\-.]+$/
const RTP_TYPES = [
  { value: 0, label: 'TCP + UDP 自适应' },
  { value: 1, label: 'TCP' },
  { value: 2, label: 'UDP' },
  { value: 3, label: '组播' },
]
const rtpTypeText = (value?: number) =>
  RTP_TYPES.find((item) => item.value === value)?.label ?? 'TCP + UDP 自适应'

const columns = [
  { key: 'app', label: '代理信息' },
  { key: 'srcUrl', label: '源地址' },
  { key: 'mediaServerId', label: '目标节点' },
  { key: 'rtpType', label: '传输方式' },
  { key: 'status', label: '运行状态' },
  { key: 'updateTime', label: '更新时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()

const servers = ref<MediaServer[]>([])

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
  else if (key === 'refresh') void reload()
  else if (key === 'delete') askBulkDelete()
}

const {
  draft, filters, hasActiveFilters, applyFilters, resetAll,
  rows, total, selectedIds, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList<StreamProxyPageRequest, StreamProxy>(getStreamProxyPageApi)

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailProxy = ref<StreamProxy | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const p = detailProxy.value
  if (!p) return []
  return [
    { label: '应用名称', value: p.app },
    { label: '流标识', value: p.stream },
    { label: '目标节点', value: p.mediaServerId || '自动挑选' },
    { label: '传输方式', value: rtpTypeText(p.rtpType) },
    { label: '运行状态', slot: 'status' },
    { label: '代理密钥', value: p.proxyKey || '—' },
    { label: '源地址', value: p.srcUrl, span: 2 },
    { label: '错误原因', value: p.status === 1 ? '—' : p.lastError || '—', span: 2 },
    { label: '备注', value: p.remark || '—', span: 2 },
    { label: '创建时间', value: p.createTime || '—' },
    { label: '更新时间', value: p.updateTime || '—' },
  ]
})

function openDetail(row: StreamProxy) {
  detailProxy.value = row
  detailOpen.value = true
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)

interface ProxyForm {
  app: string
  stream: string
  srcUrl: string
  mediaServerId: string
  rtpType: number
  remark: string
}

const blankForm = (): ProxyForm => ({
  app: 'proxy',
  stream: '',
  srcUrl: '',
  mediaServerId: '',
  rtpType: 0,
  remark: '',
})

const form = reactive<ProxyForm>(blankForm())
const errors = reactive({ app: '', stream: '', srcUrl: '' })

const modalTitle = computed(() => (modalMode.value === 'create' ? '新增拉流代理' : '编辑拉流代理'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '代理一路外部源流到媒体节点，支持 RTSP / RTMP / HTTP-FLV / HLS 源。'
    : '修改代理配置后，已运行的代理会自动重启以应用新参数。',
)

function clearErrors() {
  errors.app = ''
  errors.stream = ''
  errors.srcUrl = ''
}

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  Object.assign(form, blankForm())
  clearErrors()
  modalOpen.value = true
}

function openEdit(row: StreamProxy) {
  modalMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    app: row.app ?? 'proxy',
    stream: row.stream ?? '',
    srcUrl: row.srcUrl ?? '',
    mediaServerId: row.mediaServerId ?? '',
    rtpType: row.rtpType ?? 0,
    remark: row.remark ?? '',
  })
  clearErrors()
  modalOpen.value = true
}

function validate() {
  errors.app = form.app.trim() ? '' : '请输入应用名称'
  errors.stream = !form.stream.trim()
    ? '请输入流标识'
    : STREAM_RE.test(form.stream.trim())
      ? ''
      : '只允许字母 / 数字 / 下划线 / 中划线 / 点'
  errors.srcUrl = form.srcUrl.trim() ? '' : '请输入源地址'
  return !errors.app && !errors.stream && !errors.srcUrl
}

async function submitForm() {
  if (saving.value || !validate()) return
  saving.value = true
  try {
    const payload: StreamProxyRequest = {
      app: form.app.trim(),
      stream: form.stream.trim(),
      srcUrl: form.srcUrl.trim(),
      mediaServerId: form.mediaServerId || undefined,
      rtpType: form.rtpType,
      remark: form.remark.trim() || undefined,
    }
    if (modalMode.value === 'create') {
      await saveStreamProxyApi(payload)
      toast.success('代理创建成功', `「${payload.app}/${payload.stream}」已提交启动。`)
    } else if (editingId.value) {
      await updateStreamProxyApi({ ...payload, id: editingId.value })
      toast.success('代理已保存', `「${payload.app}/${payload.stream}」已更新。`)
    }
    modalOpen.value = false
    void reload()
  } catch {
    // 请求层已统一提示
  } finally {
    saving.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 启停 / 删除                                                         */
/* ------------------------------------------------------------------ */
async function setProxyStatus(row: StreamProxy, status: number) {
  try {
    if (status === 1) await enableStreamProxyApi(row.id)
    else await disableStreamProxyApi(row.id)
    row.status = status
    if (status === 1) toast.success('代理已启用', `「${row.app}/${row.stream}」已开始拉流。`)
    else toast.warning('代理已停用', `「${row.app}/${row.stream}」已停止拉流。`)
    if (filters.value.status !== undefined && filters.value.status !== status) void reload()
  } catch {
    // 请求层已统一提示
  }
}

const confirm = reactive({
  open: false,
  loading: false,
  title: '',
  message: '',
  confirmText: '确认删除',
  tone: 'danger' as 'danger' | 'primary',
  icon: 'trash',
  mode: 'delete' as 'delete' | 'bulk-delete',
  proxyId: '',
})

function askDelete(row: StreamProxy) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    title: '删除拉流代理',
    message: `确认删除代理「${row.app}/${row.stream}」吗？删除后不可恢复。`,
    confirmText: '确认删除',
    tone: 'danger',
    icon: 'trash',
    mode: 'delete',
    proxyId: row.id,
  })
}

function askBulkDelete() {
  if (!selectedIds.value.length) return
  Object.assign(confirm, {
    open: true,
    loading: false,
    title: '批量删除拉流代理',
    message: `确认删除选中的 ${selectedIds.value.length} 个拉流代理吗？删除后不可恢复。`,
    confirmText: '确认删除',
    tone: 'danger',
    icon: 'trash',
    mode: 'bulk-delete',
    proxyId: '',
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    if (confirm.mode === 'delete') {
      await deleteStreamProxyApi(confirm.proxyId)
      if (detailProxy.value?.id === confirm.proxyId) detailOpen.value = false
      toast.success('代理已删除', '列表已同步更新。')
    } else {
      const count = selectedIds.value.length
      await batchDeleteStreamProxyApi([...selectedIds.value])
      toast.success('批量删除完成', `已删除 ${count} 个代理。`)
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
const rowActions = (row: StreamProxy) => [
  { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
  { key: 'edit', label: '编辑', icon: 'edit', tone: 'primary' as const },
  {
    key: 'toggle',
    label: row.status === 1 ? '停用' : '启用',
    icon: row.status === 1 ? 'pause' : 'play',
    tone: 'primary' as const,
  },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: StreamProxy, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'edit') openEdit(row)
  else if (key === 'toggle') void setProxyStatus(row, row.status === 1 ? 0 : 1)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void reload()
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
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="拉流代理筛选">
      <div class="filter-fields">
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
          <span class="filter-field__label">运行状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部运行状态"
            aria-label="按运行状态筛选"
            clearable
            filterable
          >
            <el-option label="运行中" :value="1" />
            <el-option label="已停止" :value="0" />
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
    <ListToolbar :actions="toolbarActions" label="拉流代理操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 个代理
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
        <IdentityCell icon="IconShare" tone="sky" :title="row.app" :subtitle="row.stream" />
      </template>
      <template #srcUrl="{ row }">
        <span class="cell-mono cell-ellipsis" :title="row.srcUrl">{{ row.srcUrl || '—' }}</span>
      </template>
      <template #mediaServerId="{ row }">
        <span v-if="row.mediaServerId" class="cell-mono">{{ row.mediaServerId }}</span>
        <span v-else class="cell-muted">自动挑选</span>
      </template>
      <template #rtpType="{ row }">
        <span class="tag-pill tag-pill--muted">{{ rtpTypeText(row.rtpType) }}</span>
      </template>
      <template #status="{ row }">
        <span
          class="tag-pill"
          :class="row.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'"
          :title="row.status !== 1 && row.lastError ? row.lastError : ''"
        >
          {{ row.status === 1 ? '运行中' : '已停止' }}
        </span>
      </template>
      <template #updateTime="{ row }">
        <span class="cell-mono">{{ row.updateTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions(row)" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的代理' : '还没有创建拉流代理'"
          :description="
            hasActiveFilters
              ? '调整流标识或运行状态后再试试。'
              : '点击上方操作栏的「新增」创建第一个拉流代理。'
          "
          icon="IconShare"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="拉流代理详情" subtitle="代理配置与实时画面" width="760px">
      <div v-if="detailProxy" class="detail-stack">
        <StreamPlayPanel
          v-if="detailProxy.status === 1"
          kind="proxy"
          :target="detailProxy"
        />
        <div v-else class="play-placeholder">代理未启用，无实时画面</div>

        <DetailList :rows="detailRows" :columns="2">
          <template #status>
            <span
              class="tag-pill"
              :class="detailProxy.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'"
            >
              {{ detailProxy.status === 1 ? '运行中' : '已停止' }}
            </span>
          </template>
        </DetailList>
      </div>

      <template #footer>
        <template v-if="detailProxy">
          <el-button
            plain
            :type="detailProxy.status === 1 ? 'danger' : 'primary'"
            @click="setProxyStatus(detailProxy, detailProxy.status === 1 ? 0 : 1)"
          >
            <template #icon>
              <BaseIcon :name="detailProxy.status === 1 ? 'pause' : 'play'" :size="15" />
            </template>
            {{ detailProxy.status === 1 ? '停用代理' : '启用代理' }}
          </el-button>
        </template>
        <el-button plain type="primary" @click="detailOpen = false">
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
        <el-form-item label="应用名称" required :error="errors.app">
          <el-input
            v-model="form.app"
            class="mono-input"
            placeholder="ZLM app，默认 proxy"
            clearable
            @input="errors.app = ''"
          />
        </el-form-item>

        <el-form-item label="流标识" required :error="errors.stream">
          <el-input
            v-model="form.stream"
            class="mono-input"
            placeholder="唯一标识一路流，如 cam01"
            clearable
            @input="errors.stream = ''"
          />
        </el-form-item>

        <el-form-item class="span-2" label="源地址" required :error="errors.srcUrl">
          <el-input
            v-model="form.srcUrl"
            class="mono-input"
            type="textarea"
            :rows="2"
            placeholder="rtsp:// / rtmp:// / http://...flv / http://...m3u8"
            @input="errors.srcUrl = ''"
          />
        </el-form-item>

        <el-form-item label="目标节点">
          <el-select v-model="form.mediaServerId" placeholder="留空自动挑选" clearable filterable>
            <el-option
              v-for="server in servers"
              :key="server.serverId"
              :label="`${server.name || server.serverId}（${server.hostIp}:${server.httpPort}）`"
              :value="server.serverId"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="传输方式">
          <el-select v-model="form.rtpType" placeholder="选择 RTP 传输方式" filterable>
            <el-option
              v-for="item in RTP_TYPES"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item class="span-2" label="备注">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            placeholder="备注（可选）"
          />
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
.mono-input :deep(.el-input__inner),
.mono-input :deep(.el-textarea__inner) {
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

.cell-ellipsis {
  display: block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cell-muted {
  font-size: 12.5px;
  color: var(--text-3);
}

.detail-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.play-placeholder {
  display: grid;
  place-items: center;
  aspect-ratio: 16 / 9;
  border-radius: var(--radius-sm);
  background: var(--surface-2);
  font-size: 12.5px;
  color: var(--text-3);
}

.form-grid :deep(.el-select) {
  width: 100%;
}
</style>
