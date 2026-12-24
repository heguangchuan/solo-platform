<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  deleteStreamPushClientApi,
  getStreamPushClientPageApi,
  resetStreamPushClientTokenApi,
  saveStreamPushClientApi,
  updateStreamPushClientApi,
} from '@/api/media'
import { useToastStore } from '@/stores/toast'
import type { StreamPushClient, StreamPushClientPageRequest, StreamPushClientRequest } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import FormActions from '@/components/aura/FormActions.vue'
import FormLabelTip from '@/components/aura/FormLabelTip.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import ToggleSwitch from '@/components/aura/ToggleSwitch.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'

const columns = [
  { key: 'clientId', label: '推流方' },
  { key: 'token', label: 'Token' },
  { key: 'enabled', label: '状态' },
  { key: 'updateTime', label: '更新时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()

const toolbarActions = computed(() => [
  { key: 'create', label: '新增', icon: 'plus', tone: 'primary' as const },
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
])

function handleToolbarAction(key: string) {
  if (key === 'create') openCreate()
  else if (key === 'refresh') void reload()
}

const {
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList<StreamPushClientPageRequest, StreamPushClient>(getStreamPushClientPageApi)

/* ------------------------------------------------------------------ */
/* Token 展示 / 复制                                                   */
/* ------------------------------------------------------------------ */
async function copyToken(token: string) {
  if (!token) return
  try {
    await navigator.clipboard.writeText(token)
    toast.success('Token 已复制到剪贴板')
  } catch {
    toast.warning('复制失败', '请手动选择文本复制。')
  }
}

const tokenResult = reactive({ open: false, clientId: '', token: '' })

function showTokenResult(client: StreamPushClient) {
  tokenResult.clientId = client.clientId
  tokenResult.token = client.token
  tokenResult.open = true
}

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailClient = ref<StreamPushClient | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const c = detailClient.value
  if (!c) return []
  return [
    { label: '推流方标识', value: c.clientId },
    { label: '授权状态', slot: 'status' },
    { label: 'Token', slot: 'token', span: 2 },
    { label: '备注', value: c.remark || '—', span: 2 },
    { label: '创建时间', value: c.createTime || '—' },
    { label: '更新时间', value: c.updateTime || '—' },
  ]
})

function openDetail(row: StreamPushClient) {
  detailClient.value = row
  detailOpen.value = true
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)

interface ClientForm {
  clientId: string
  enabled: number
  remark: string
}

const blankForm = (): ClientForm => ({ clientId: '', enabled: 1, remark: '' })

const form = reactive<ClientForm>(blankForm())
const clientIdError = ref('')

const modalTitle = computed(() => (modalMode.value === 'create' ? '新增推流方' : '编辑推流方'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '创建一个可推流的客户端身份，保存后自动生成推流 Token。'
    : '修改推流方状态与备注，推流方标识创建后不可修改。',
)

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  Object.assign(form, blankForm())
  clientIdError.value = ''
  modalOpen.value = true
}

function openEdit(row: StreamPushClient) {
  modalMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    clientId: row.clientId,
    enabled: row.enabled ?? 1,
    remark: row.remark ?? '',
  })
  clientIdError.value = ''
  modalOpen.value = true
}

async function submitForm() {
  if (saving.value) return
  if (modalMode.value === 'create' && !form.clientId.trim()) {
    clientIdError.value = '请输入推流方标识'
    return
  }
  clientIdError.value = ''
  saving.value = true
  try {
    const payload: StreamPushClientRequest = {
      clientId: form.clientId.trim(),
      enabled: form.enabled,
      remark: form.remark.trim() || undefined,
    }
    if (modalMode.value === 'create') {
      const res = await saveStreamPushClientApi(payload)
      modalOpen.value = false
      toast.success('推流方创建成功', `「${res.data.clientId}」已生成推流 Token。`)
      showTokenResult(res.data)
    } else if (editingId.value) {
      await updateStreamPushClientApi({
        ...payload,
        id: editingId.value,
        clientId: detailClient.value?.clientId ?? payload.clientId,
      })
      modalOpen.value = false
      toast.success('推流方已保存', `「${payload.clientId}」已更新。`)
    }
    void reload()
  } catch {
    // 请求层已统一提示
  } finally {
    saving.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 重置 Token / 删除                                                   */
/* ------------------------------------------------------------------ */
const confirm = reactive({
  open: false,
  loading: false,
  title: '',
  message: '',
  confirmText: '确认',
  tone: 'danger' as 'danger' | 'primary',
  icon: 'trash',
  mode: 'reset-token' as 'reset-token' | 'delete',
  clientId: '',
  recordId: '',
})

function askResetToken(row: StreamPushClient) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    title: '重置 Token',
    message: `确认重置「${row.clientId}」的 Token 吗？老 Token 立即失效，正在推流的连接不会断开。`,
    confirmText: '确认重置',
    tone: 'danger',
    icon: 'key',
    mode: 'reset-token',
    clientId: row.clientId,
    recordId: row.id,
  })
}

function askDelete(row: StreamPushClient) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    title: '删除推流方',
    message: `确认删除推流方「${row.clientId}」吗？该 Token 立即失效。`,
    confirmText: '确认删除',
    tone: 'danger',
    icon: 'trash',
    mode: 'delete',
    clientId: row.clientId,
    recordId: row.id,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    if (confirm.mode === 'reset-token') {
      const res = await resetStreamPushClientTokenApi(confirm.recordId)
      toast.success('Token 已重置', `「${res.data.clientId}」已生成新 Token。`)
      confirm.open = false
      showTokenResult(res.data)
    } else {
      await deleteStreamPushClientApi(confirm.recordId)
      toast.success('推流方已删除', `「${confirm.clientId}」的 Token 已失效。`)
      if (detailClient.value?.id === confirm.recordId) detailOpen.value = false
      confirm.open = false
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
const rowActions = () => [
  { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
  { key: 'edit', label: '编辑', icon: 'edit', tone: 'primary' as const },
  { key: 'reset-token', label: '重置 Token', icon: 'key', tone: 'primary' as const },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: StreamPushClient, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'edit') openEdit(row)
  else if (key === 'reset-token') askResetToken(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void reload()
})

defineExpose({ reload })
</script>

<template>
  <div class="list-page client-panel">
    <!-- 列表操作栏 -->
    <ListToolbar :actions="toolbarActions" label="推流方授权操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 个推流方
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
      <template #clientId="{ row }">
        <IdentityCell
          icon="key"
          tone="indigo"
          :title="row.clientId"
          :subtitle="row.remark || '推流鉴权身份'"
        />
      </template>
      <template #token="{ row }">
        <div class="token-cell">
          <code class="token-cell__value" :title="row.token">{{ row.token }}</code>
          <el-button
            text
            size="small"
            class="token-cell__copy"
            title="复制 Token"
            aria-label="复制 Token"
            @click.stop="copyToken(row.token)"
          >
            <BaseIcon name="copy" :size="14" />
          </el-button>
        </div>
      </template>
      <template #enabled="{ row }">
        <span class="tag-pill" :class="row.enabled === 1 ? 'tag-pill--success' : 'tag-pill--muted'">
          {{ row.enabled === 1 ? '启用' : '禁用' }}
        </span>
      </template>
      <template #updateTime="{ row }">
        <span class="cell-mono">{{ row.updateTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          title="还没有创建推流方"
          description="点击上方操作栏的「新增」创建推流方身份，用于校验推流 Token。"
          icon="key"
        />
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="推流方详情" subtitle="授权信息与推流 Token" width="640px">
      <DetailList v-if="detailClient" :rows="detailRows" :columns="2">
        <template #status>
          <span
            class="tag-pill"
            :class="detailClient.enabled === 1 ? 'tag-pill--success' : 'tag-pill--muted'"
          >
            {{ detailClient.enabled === 1 ? '启用' : '禁用' }}
          </span>
        </template>
        <template #token>
          <div class="token-box">
            <code class="token-box__value">{{ detailClient.token }}</code>
            <el-button
              plain
              size="small"
              title="复制 Token"
              aria-label="复制 Token"
              @click="copyToken(detailClient.token)"
            >
              <template #icon><BaseIcon name="copy" :size="14" /></template>
              复制
            </el-button>
          </div>
        </template>
      </DetailList>

      <template #footer>
        <template v-if="detailClient">
          <el-button plain type="primary" @click="askResetToken(detailClient)">
            <template #icon><BaseIcon name="key" :size="15" /></template>
            重置 Token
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
      width="560px"
      :close-on-esc="!saving"
      :show-close="!saving"
    >
      <el-form class="form-grid" label-position="top" @submit.prevent="submitForm">
        <el-form-item required :error="clientIdError">
          <template #label>
            <FormLabelTip label="推流方标识" :tip="modalMode === 'edit' ? '创建后不可修改' : ''" />
          </template>
          <el-input
            v-model="form.clientId"
            class="mono-input"
            placeholder="唯一标识，如 obs / cam-01"
            :disabled="modalMode === 'edit'"
            clearable
            @input="clientIdError = ''"
          />
        </el-form-item>

        <el-form-item label="授权状态">
          <div class="switch-field">
            <ToggleSwitch
              :model-value="form.enabled === 1"
              label="授权状态"
              @update:model-value="(value: boolean) => (form.enabled = value ? 1 : 0)"
            />
            <span>{{ form.enabled === 1 ? '启用' : '禁用' }}</span>
          </div>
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

    <!-- Token 结果弹窗 -->
    <BaseModal
      v-model="tokenResult.open"
      :title="`${tokenResult.clientId} 的 Token`"
      subtitle="请妥善保存，关闭后仍可在列表中查看与复制"
      width="560px"
    >
      <div class="token-result">
        <div class="token-box">
          <code class="token-box__value">{{ tokenResult.token }}</code>
          <el-button
            plain
            size="small"
            title="复制 Token"
            aria-label="复制 Token"
            @click="copyToken(tokenResult.token)"
          >
            <template #icon><BaseIcon name="copy" :size="14" /></template>
            复制
          </el-button>
        </div>

        <div class="token-tip">
          <span class="token-tip__label">推流 URL 示例：</span>
          <code class="token-tip__code">
            rtmp://&lt;zlm&gt;:1935/&lt;app&gt;/&lt;stream&gt;?token={{ tokenResult.token }}
          </code>
        </div>
      </div>

      <template #footer>
        <el-button type="primary" plain @click="tokenResult.open = false">
          <template #icon><BaseIcon name="check" :size="15" /></template>
          我已保存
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

.token-cell {
  display: flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.token-cell__value {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--text-2);
}

.token-cell__copy {
  flex-shrink: 0;
}

.token-box {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
  padding: 8px 8px 8px 10px;
  border: 1px solid var(--border-soft);
  border-radius: var(--radius-xs);
  background: var(--surface-2);
}

.token-box__value {
  flex: 1;
  min-width: 0;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-1);
  word-break: break-all;
}

.token-result {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.token-tip {
  padding: 10px;
  border: 1px dashed var(--border);
  border-radius: var(--radius-xs);
  font-size: 12px;
}

.token-tip__label {
  color: var(--text-3);
}

.token-tip__code {
  display: block;
  margin-top: 4px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--primary);
  word-break: break-all;
}

.switch-field {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: var(--text-2);
}
</style>
