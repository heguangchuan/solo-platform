<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  createOpenAppApi,
  deleteOpenAppApi,
  disableOpenAppApi,
  enableOpenAppApi,
  getOpenAppPageApi,
  rotateOpenAppSecretApi,
  updateOpenAppApi,
} from '@/api/openapi'
import { useToastStore } from '@/stores/toast'
import type { OpenApp, OpenAppCreatedSecret, OpenAppSaveRequest } from '@/types/api'
import { useOpenApiScopes } from '@/shared/composables/useOpenApiScopes'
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
import SecretRow from '@/features/openapi/SecretRow.vue'
import OpenAppScopePanel from '@/features/openapi/OpenAppScopePanel.vue'
import OpenAppEventSelect from '@/features/openapi/OpenAppEventSelect.vue'

const columns = [
  { key: 'appName', label: '应用信息' },
  { key: 'appSecret', label: '接口密钥' },
  { key: 'callbackSecret', label: '回调密钥' },
  { key: 'ipWhitelist', label: '来源地址' },
  { key: 'status', label: '应用状态' },
  { key: 'qpsLimit', label: 'QPS 上限' },
  { key: 'expireTime', label: '过期时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()
const { namesOf, ensureLoaded } = useOpenApiScopes()

const toolbarActions = computed(() => [
  { key: 'create', label: '新增', icon: 'plus', tone: 'primary' as const },
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
])

function handleToolbarAction(key: string) {
  if (key === 'create') openCreate()
  else if (key === 'refresh') void reload()
}

const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList(getOpenAppPageApi)

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailApp = ref<OpenApp | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const a = detailApp.value
  if (!a) return []
  return [
    { label: '应用名称', value: a.appName },
    { label: '应用标识', value: a.appKey },
    { label: '应用状态', slot: 'status' },
    { label: '来源地址', value: a.ipWhitelist || '不限' },
    { label: '接口密钥', slot: 'appSecret', span: 2 },
    { label: '回调密钥', slot: 'callbackSecret', span: 2 },
    { label: '授权范围', slot: 'scopes', span: 2 },
    { label: '回调地址', value: a.callbackUrl, span: 2 },
    { label: '订阅事件', slot: 'events', span: 2 },
    { label: 'QPS 上限', value: a.qpsLimit ? String(a.qpsLimit) : '不限' },
    { label: '日调用量', value: a.dailyLimit ? String(a.dailyLimit) : '不限' },
    { label: '过期时间', value: a.expireTime || '永不过期' },
    { label: '旧密钥失效', value: a.oldSecretExpireTime || '—' },
    { label: '备注说明', value: a.remark, span: 2 },
    { label: '创建时间', value: a.createTime },
  ]
})

const scopeNames = (value?: string) =>
  (value ?? '')
    .split(',')
    .map((code) => code.trim())
    .filter(Boolean)
    .map((code) => ({ code, name: namesOf(code)[0] || code }))

const eventNames = (value?: string) =>
  (value ?? '')
    .split(',')
    .map((code) => code.trim())
    .filter(Boolean)

function openDetail(row: OpenApp) {
  detailApp.value = row
  detailOpen.value = true
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)
const activeTab = ref<'basic' | 'scope' | 'callback'>('basic')
const createdSecret = ref<OpenAppCreatedSecret | null>(null)

const blankForm = (): OpenAppSaveRequest => ({
  appName: '',
  scopes: '',
  ipWhitelist: '',
  callbackUrl: '',
  eventSubscriptions: '',
  qpsLimit: 0,
  dailyLimit: 0,
  expireTime: '',
  remark: '',
})

const form = reactive<OpenAppSaveRequest>(blankForm())
const errors = reactive({ appName: '' })

const modalTitle = computed(() => (modalMode.value === 'create' ? '新增应用' : '编辑应用'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '给第三方系统签发调用凭证，保存后立即生成密钥。'
    : '修改应用信息、授权范围、回调地址与调用配额。',
)

function clearErrors() {
  errors.appName = ''
}

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  createdSecret.value = null
  activeTab.value = 'basic'
  Object.assign(form, blankForm())
  clearErrors()
  modalOpen.value = true
}

function openEdit(row: OpenApp) {
  modalMode.value = 'edit'
  editingId.value = row.id
  createdSecret.value = null
  activeTab.value = 'basic'
  Object.assign(form, {
    appName: row.appName ?? '',
    scopes: row.scopes ?? '',
    ipWhitelist: row.ipWhitelist ?? '',
    callbackUrl: row.callbackUrl ?? '',
    eventSubscriptions: row.eventSubscriptions ?? '',
    qpsLimit: row.qpsLimit ?? 0,
    dailyLimit: row.dailyLimit ?? 0,
    expireTime: row.expireTime ?? '',
    remark: row.remark ?? '',
  })
  clearErrors()
  modalOpen.value = true
}

function normalizeForm(): OpenAppSaveRequest {
  return {
    ...form,
    appName: (form.appName ?? '').trim(),
    ipWhitelist: (form.ipWhitelist ?? '').trim(),
    callbackUrl: (form.callbackUrl ?? '').trim(),
    expireTime: (form.expireTime ?? '').trim(),
    remark: (form.remark ?? '').trim(),
    qpsLimit: Number(form.qpsLimit) || 0,
    dailyLimit: Number(form.dailyLimit) || 0,
  }
}

async function submitForm() {
  if (saving.value) return
  errors.appName = form.appName.trim() ? '' : '请输入应用名称'
  if (errors.appName) {
    activeTab.value = 'basic'
    return
  }
  saving.value = true
  try {
    if (modalMode.value === 'create') {
      createdSecret.value = (await createOpenAppApi(normalizeForm())).data
      toast.success('应用创建成功', '请妥善保存下方密钥，后续也可在详情中查看。')
      void reload()
    } else if (editingId.value) {
      await updateOpenAppApi({ ...normalizeForm(), id: editingId.value })
      modalOpen.value = false
      toast.success('应用信息已更新', `「${form.appName.trim()}」已保存。`)
      void reload()
    }
  } catch {
    // 请求层已统一提示
  } finally {
    saving.value = false
  }
}

function closeCreated() {
  modalOpen.value = false
  createdSecret.value = null
}

/* ------------------------------------------------------------------ */
/* 换钥结果                                                            */
/* ------------------------------------------------------------------ */
const rotatedSecret = ref('')
const rotatedOpen = ref(false)

/* ------------------------------------------------------------------ */
/* 启停 / 换钥 / 删除                                                  */
/* ------------------------------------------------------------------ */
const confirm = reactive({
  open: false,
  mode: '',
  loading: false,
  title: '',
  message: '',
  confirmText: '确认',
  tone: 'danger',
  icon: 'alert',
  appId: '',
  appName: '',
})

function askToggle(row: OpenApp, enable: boolean) {
  Object.assign(confirm, {
    open: true,
    mode: enable ? 'enable' : 'disable',
    loading: false,
    title: enable ? '启用应用' : '停用应用',
    message: enable
      ? `确认启用「${row.appName}」吗？启用后该应用可立即调用开放接口。`
      : `停用后「${row.appName}」的所有接口调用会立即被拒绝，确认停用吗？`,
    confirmText: enable ? '启用' : '停用',
    tone: enable ? 'primary' : 'danger',
    icon: enable ? 'check-circle' : 'x-circle',
    appId: row.id,
    appName: row.appName,
  })
}

function askRotate(row: OpenApp) {
  Object.assign(confirm, {
    open: true,
    mode: 'rotate',
    loading: false,
    title: '更换接口密钥',
    message: `确认更换「${row.appName}」的接口密钥吗？旧密钥会保留一段过渡期，到期后自动失效。`,
    confirmText: '换钥',
    tone: 'primary',
    icon: 'refresh',
    appId: row.id,
    appName: row.appName,
  })
}

function askDelete(row: OpenApp) {
  Object.assign(confirm, {
    open: true,
    mode: 'delete',
    loading: false,
    title: '删除应用',
    message: `删除后「${row.appName}」的密钥将立即失效，且无法恢复。确认删除吗？`,
    confirmText: '确认删除',
    tone: 'danger',
    icon: 'trash',
    appId: row.id,
    appName: row.appName,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    if (confirm.mode === 'enable') {
      await enableOpenAppApi(confirm.appId)
      toast.success('应用已启用', `「${confirm.appName}」可正常调用开放接口。`)
    } else if (confirm.mode === 'disable') {
      await disableOpenAppApi(confirm.appId)
      toast.warning('应用已停用', `「${confirm.appName}」的接口调用已被拒绝。`)
    } else if (confirm.mode === 'rotate') {
      const res = await rotateOpenAppSecretApi(confirm.appId)
      rotatedSecret.value = res.data.appSecret
      rotatedOpen.value = true
      toast.success('换钥成功', '新密钥已生效，旧密钥在过渡期内仍可用。')
    } else if (confirm.mode === 'delete') {
      await deleteOpenAppApi(confirm.appId)
      toast.success('应用已删除', `「${confirm.appName}」已从列表移除。`)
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
const rowActions = (row: OpenApp) => {
  const enabled = row.status === 1
  return [
    { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
    { key: 'edit', label: '编辑', icon: 'edit', tone: 'primary' as const },
    {
      key: enabled ? 'disable' : 'enable',
      label: enabled ? '停用' : '启用',
      icon: enabled ? 'x-circle' : 'check-circle',
      tone: (enabled ? 'warning' : 'success') as 'warning' | 'success',
    },
    { key: 'rotate', label: '换钥', icon: 'key', tone: 'warning' as const },
    { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
  ]
}

function handleRowAction(row: OpenApp, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'edit') openEdit(row)
  else if (key === 'delete') askDelete(row)
  else if (key === 'rotate') askRotate(row)
  else if (key === 'enable' || key === 'disable') askToggle(row, key === 'enable')
}

onMounted(() => {
  void Promise.all([reload(), ensureLoaded()])
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="应用筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">应用名称</span>
          <el-input
            v-model="draft.appName"
            class="filter-input"
            placeholder="请输入应用名称"
            aria-label="搜索应用名称"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">应用状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部应用状态"
            aria-label="按应用状态筛选"
            clearable
            filterable
          >
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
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
    <ListToolbar :actions="toolbarActions" label="应用列表操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 个应用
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
      <template #appName="{ row }">
        <IdentityCell icon="key" tone="violet" :title="row.appName" :subtitle="row.appKey" />
      </template>
      <template #appSecret="{ row }">
        <span v-if="row.appSecret" class="secret-mask" title="在详情中查看和复制">••••••••</span>
        <span v-else>—</span>
      </template>
      <template #callbackSecret="{ row }">
        <span v-if="row.callbackSecret" class="secret-mask" title="在详情中查看和复制">••••••••</span>
        <span v-else>—</span>
      </template>
      <template #ipWhitelist="{ row }">
        <span v-if="row.ipWhitelist" class="cell-mono">{{ row.ipWhitelist }}</span>
        <span v-else class="cell-warn" title="未限制来源 IP，密钥泄露后任何地址都可以调用">不限</span>
      </template>
      <template #status="{ row }">
        <span class="tag-pill" :class="row.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'">
          {{ row.status === 1 ? '启用' : '停用' }}
        </span>
      </template>
      <template #qpsLimit="{ row }">
        <span class="cell-mono">{{ row.qpsLimit ? row.qpsLimit : '不限' }}</span>
      </template>
      <template #expireTime="{ row }">
        <span class="cell-mono">{{ row.expireTime || '永不过期' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions(row)" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的应用' : '还没有创建开放应用'"
          :description="
            hasActiveFilters
              ? '调整应用名称或应用状态后再试试。'
              : '点击上方操作栏的「新增」签发第一个调用凭证。'
          "
          icon="key"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 新增 / 编辑弹窗 -->
    <BaseModal
      v-model="modalOpen"
      :title="modalTitle"
      :subtitle="modalSubtitle"
      width="720px"
      :close-on-esc="!saving"
      :show-close="!saving"
    >
      <!-- 创建成功：展示明文密钥 -->
      <div v-if="createdSecret" class="secret-result">
        <div class="secret-result__banner">
          <BaseIcon name="alert" :size="16" />
          应用已创建，密钥在详情「接口密钥 / 回调密钥」中也可随时查看和复制。
        </div>
        <div class="secret-result__list">
          <SecretRow label="appKey" :value="createdSecret.appKey" />
          <SecretRow label="appSecret" :value="createdSecret.appSecret" />
          <SecretRow
            v-if="createdSecret.callbackSecret"
            label="回调签名密钥"
            :value="createdSecret.callbackSecret"
          />
        </div>
      </div>

      <template v-else>
        <el-tabs v-model="activeTab" class="open-app-tabs">
          <el-tab-pane label="基本信息" name="basic">
            <el-form class="app-form" label-position="top" @submit.prevent="submitForm">
              <el-form-item label="应用名称" required :error="errors.appName">
                <el-input
                  v-model="form.appName"
                  placeholder="便于后台识别，如 XX 小区平台"
                  maxlength="60"
                  clearable
                  @input="errors.appName = ''"
                />
              </el-form-item>

              <el-form-item>
                <template #label>
                  <FormLabelTip
                    label="来源地址"
                    :tip="form.ipWhitelist?.trim()
                      ? '多个用逗号分隔；整段网段可写 CIDR，如 203.0.113.0/24。只接受字面量 IP，不支持域名。'
                      : '未限制来源 IP：密钥一旦泄露，任何地址都能调用。多个用逗号分隔，支持 CIDR，仅接受字面量 IP。'"
                  />
                </template>
                <el-input
                  v-model="form.ipWhitelist"
                  type="textarea"
                  :rows="2"
                  placeholder="203.0.113.10"
                  class="mono-input"
                />
              </el-form-item>

              <el-form-item label="备注说明">
                <el-input v-model="form.remark" placeholder="备注（可选）" maxlength="120" clearable />
              </el-form-item>
            </el-form>
          </el-tab-pane>

          <el-tab-pane label="授权范围" name="scope">
            <OpenAppScopePanel v-model="form.scopes" />
          </el-tab-pane>

          <el-tab-pane label="回调配额" name="callback">
            <el-form class="app-form" label-position="top" @submit.prevent="submitForm">
              <el-form-item label="回调地址">
                <el-input
                  v-model="form.callbackUrl"
                  class="mono-input"
                  placeholder="https://对方域名/webhook，留空不推送"
                  clearable
                />
              </el-form-item>

              <el-form-item>
                <template #label>
                  <FormLabelTip label="订阅事件" tip="勾选后事件将推送到上方回调地址。" />
                </template>
                <OpenAppEventSelect v-model="form.eventSubscriptions" />
              </el-form-item>

              <div class="form-row">
                <el-form-item>
                  <template #label><FormLabelTip label="QPS 上限" tip="0 表示不限" /></template>
                  <el-input-number v-model="form.qpsLimit" :min="0" :step="1" controls-position="right" />
                </el-form-item>
                <el-form-item>
                  <template #label><FormLabelTip label="日调用量" tip="0 表示不限" /></template>
                  <el-input-number v-model="form.dailyLimit" :min="0" :step="100" controls-position="right" />
                </el-form-item>
              </div>

              <el-form-item>
                <template #label><FormLabelTip label="过期时间" tip="留空永不过期" /></template>
                <el-input
                  v-model="form.expireTime"
                  class="mono-input"
                  placeholder="yyyy-MM-dd HH:mm:ss"
                  clearable
                />
              </el-form-item>
            </el-form>
          </el-tab-pane>
        </el-tabs>
      </template>

      <template #footer>
        <template v-if="createdSecret">
          <el-button type="primary" @click="closeCreated">
            <template #icon><BaseIcon name="check" :size="15" /></template>
            我已妥善保存
          </el-button>
        </template>
        <template v-else>
          <el-button
            v-if="activeTab === 'scope'"
            class="modal-foot__clear"
            plain
            :disabled="!form.scopes || saving"
            @click="form.scopes = ''"
          >
            <template #icon><BaseIcon name="trash" :size="15" /></template>
            清空
          </el-button>
          <FormActions :saving="saving" @cancel="modalOpen = false" @save="submitForm" />
        </template>
      </template>
    </BaseModal>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="应用详情" subtitle="应用凭证、授权范围与调用配额" width="720px">
      <DetailList :rows="detailRows" :columns="2">
        <template #appSecret>
          <SecretRow v-if="detailApp?.appSecret" label="" :value="detailApp.appSecret" />
          <span v-else>—</span>
        </template>
        <template #callbackSecret>
          <SecretRow v-if="detailApp?.callbackSecret" label="" :value="detailApp.callbackSecret" />
          <span v-else>—</span>
        </template>
        <template #status>
          <span
            v-if="detailApp"
            class="tag-pill"
            :class="detailApp.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'"
          >
            {{ detailApp.status === 1 ? '启用中' : '已停用' }}
          </span>
        </template>
        <template #scopes>
          <div v-if="scopeNames(detailApp?.scopes).length" class="detail-tags">
            <span v-for="scope in scopeNames(detailApp?.scopes)" :key="scope.code" class="tag-pill">
              {{ scope.name }}
            </span>
          </div>
          <span v-else>—</span>
        </template>
        <template #events>
          <div v-if="eventNames(detailApp?.eventSubscriptions).length" class="detail-tags">
            <span v-for="code in eventNames(detailApp?.eventSubscriptions)" :key="code" class="tag-pill">
              {{ code }}
            </span>
          </div>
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

    <!-- 换钥结果弹窗 -->
    <BaseModal v-model="rotatedOpen" title="换钥成功" subtitle="请立即更新对接方的签名密钥" width="560px">
      <div class="secret-result">
        <div class="secret-result__banner">
          <BaseIcon name="alert" :size="16" />
          新密钥已生效，旧密钥在过渡期内仍可用，到期后自动失效。
        </div>
        <div class="secret-result__list">
          <SecretRow label="appSecret" :value="rotatedSecret" />
        </div>
      </div>
      <template #footer>
        <el-button type="primary" @click="rotatedOpen = false">
          <template #icon><BaseIcon name="check" :size="15" /></template>
          我已妥善保存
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
.modal-foot__clear {
  margin-right: auto;
}

.secret-mask {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  color: var(--text-3);
  letter-spacing: 1px;
}

.cell-mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  color: var(--text-2);
  white-space: nowrap;
}

.cell-warn {
  font-size: 12.5px;
  color: var(--warning);
}

.open-app-tabs :deep(.el-tabs__header) {
  margin-bottom: 14px;
}

.open-app-tabs :deep(.el-tabs__content) {
  min-height: 320px;
}

.app-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.form-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.mono-input :deep(.el-input__inner),
.mono-input :deep(.el-textarea__inner) {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
}

.secret-result {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.secret-result__banner {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--warning);
  background: var(--warning-soft);
  border: 1px solid rgba(var(--warning-rgb), 0.24);
}

.secret-result__list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.detail-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
</style>
