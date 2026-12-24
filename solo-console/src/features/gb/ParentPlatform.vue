<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  deleteGbParentPlatformApi,
  getGbLocalPlatformInfoApi,
  getGbParentPlatformPageApi,
  saveGbParentPlatformApi,
  updateGbParentPlatformApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbLocalPlatformInfo, GbParentPlatform, GbParentPlatformPageRequest } from '@/types/api'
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
import ShareDirectoryDialog from './ShareDirectoryDialog.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'

const columns = [
  { key: 'name', label: '平台信息' },
  { key: 'serverGbDomain', label: '国标域' },
  { key: 'enabled', label: '启用状态' },
  { key: 'status', label: '在线状态' },
  { key: 'serverIp', label: '网络地址' },
  { key: 'transport', label: '传输协议' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()

const toolbarActions = computed(() => [
  { key: 'create', label: '新增', icon: 'plus', tone: 'primary' as const },
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
])
function handleToolbarAction(key: string) {
  if (key === 'create') openCreate()
  else if (key === 'refresh') void onRefresh()
}

const {
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList<GbParentPlatformPageRequest, GbParentPlatform>(getGbParentPlatformPageApi)

const localInfoOpen = ref(false)
const localInfo = ref<GbLocalPlatformInfo>({})
const localRows = computed<DetailRow[]>(() => {
  const info = localInfo.value
  return [
    { label: 'SIP ID', value: info.id || '—' },
    { label: 'SIP 域', value: info.domain || '—' },
    {
      label: 'SIP 地址',
      value: info.ip ? `${info.ip}${info.port != null ? `:${info.port}` : ''}` : '—',
    },
    { label: '鉴权码', value: info.password || '无鉴权' },
  ]
})
const fetchLocalInfo = async () => {
  try {
    localInfo.value = (await getGbLocalPlatformInfoApi()).data
  } catch {
    // 加载失败不影响主列表
  }
}
const onRefresh = () => Promise.all([reload(), fetchLocalInfo()])

const copyAllLocalInfo = async () => {
  const text = localRows.value.map((r) => `${r.label}：${r.value}`).join('\n')
  try {
    await navigator.clipboard.writeText(text)
    toast.success('已复制全部身份信息')
  } catch {
    toast.error('复制失败，请手动选择文本')
  }
}

/* ------------------------------------------------------------------ */
/* 详情弹窗                                                            */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailPlatform = ref<GbParentPlatform | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const p = detailPlatform.value
  if (!p) return []
  return [
    { label: '平台名称', value: p.name },
    { label: '上级国标编码', value: p.serverGbId },
    { label: '国标域', value: p.serverGbDomain || '—' },
    { label: '网络地址', value: p.serverIp ? `${p.serverIp}:${p.serverPort}` : '—' },
    { label: '在线状态', value: p.status === 1 ? '在线' : '未接入' },
    { label: '启用状态', value: p.enabled === 1 ? '启用' : '禁用' },
    { label: '传输协议', value: p.transport || '—' },
    { label: '字符编码', value: p.characterSet || '—' },
    { label: '注册期限', value: p.expires ?? '—' },
    { label: '心跳间隔', value: p.keepTimeout ?? '—' },
    { label: '目录分片', value: p.catalogGroup ?? '默认' },
    { label: '本地编号', value: p.deviceGbId || '—' },
    { label: '创建时间', value: p.createTime || '—' },
    { label: '更新时间', value: p.updateTime || '—' },
  ]
})
function openDetail(row: GbParentPlatform) {
  detailPlatform.value = row
  detailOpen.value = true
}

/* ------------------------------------------------------------------ */
/* 推送目录弹窗                                                        */
/* ------------------------------------------------------------------ */
const shareOpen = ref(false)
const shareTarget = ref<GbParentPlatform | null>(null)
function openShare(row: GbParentPlatform) {
  shareTarget.value = row
  shareOpen.value = true
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)

const blankForm = () => ({
  name: '',
  serverGbId: '',
  serverGbDomain: '',
  serverIp: '',
  serverPort: 5060 as number | undefined,
  password: '',
  catalogGroup: undefined as number | undefined,
  expires: 3600 as number | undefined,
  keepTimeout: 60 as number | undefined,
  transport: 'UDP',
  characterSet: 'GB2312',
  enabled: 1,
})
const form = reactive(blankForm())
const errors = reactive({ name: '', serverGbId: '', serverGbDomain: '', serverIp: '', serverPort: '' })

const modalTitle = computed(() => (modalMode.value === 'create' ? '接入上级平台' : '编辑上级平台'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '向上级平台注册并推送本平台目录，对方需先将本平台加入白名单。'
    : '修改注册与推送配置。',
)

function clearErrors() {
  errors.name = ''
  errors.serverGbId = ''
  errors.serverGbDomain = ''
  errors.serverIp = ''
  errors.serverPort = ''
}

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  Object.assign(form, blankForm())
  clearErrors()
  modalOpen.value = true
}

function openEdit(row: GbParentPlatform) {
  modalMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    name: row.name ?? '',
    serverGbId: row.serverGbId ?? '',
    serverGbDomain: row.serverGbDomain ?? '',
    serverIp: row.serverIp ?? '',
    serverPort: row.serverPort ?? 5060,
    password: row.password ?? '',
    catalogGroup: row.catalogGroup,
    expires: row.expires ?? 3600,
    keepTimeout: row.keepTimeout ?? 60,
    transport: row.transport ?? 'UDP',
    characterSet: row.characterSet ?? 'GB2312',
    enabled: row.enabled ?? 1,
  })
  clearErrors()
  modalOpen.value = true
}

function validate() {
  clearErrors()
  let ok = true
  if (!form.name.trim()) {
    errors.name = '请输入上级平台名称'
    ok = false
  }
  if (!/^\d{20}$/.test(form.serverGbId.trim())) {
    errors.serverGbId = '国标编码必须是 20 位数字'
    ok = false
  }
  if (!form.serverGbDomain.trim()) {
    errors.serverGbDomain = '请输入上级平台国标域'
    ok = false
  }
  if (!form.serverIp.trim()) {
    errors.serverIp = '请输入上级地址 IP'
    ok = false
  }
  if (!(form.serverPort && form.serverPort > 0)) {
    errors.serverPort = '请输入端口号'
    ok = false
  }
  return ok
}

async function submitForm() {
  if (saving.value || !validate()) return
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      serverGbId: form.serverGbId.trim(),
      serverGbDomain: form.serverGbDomain.trim(),
      serverIp: form.serverIp.trim(),
      serverPort: form.serverPort || 5060,
      password: form.password,
      catalogGroup: form.catalogGroup,
      expires: form.expires || 3600,
      keepTimeout: form.keepTimeout || 60,
      transport: form.transport,
      characterSet: form.characterSet,
      enabled: form.enabled,
    }
    if (modalMode.value === 'create') {
      await saveGbParentPlatformApi(payload)
      toast.success('接入成功')
    } else if (editingId.value) {
      await updateGbParentPlatformApi({ id: editingId.value, ...payload })
      toast.success('已保存')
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
/* 删除                                                                */
/* ------------------------------------------------------------------ */
const confirm = reactive({ open: false, loading: false, id: '', title: '', message: '' })

function askDelete(row: GbParentPlatform) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    id: row.id,
    title: '删除上级平台',
    message: `确定删除上级平台「${row.name || row.serverGbId}」吗？删除后本平台将不再向其注册和推送目录。`,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    await deleteGbParentPlatformApi(confirm.id)
    toast.success('删除成功')
    confirm.open = false
    void onRefresh()
  } catch {
    // 请求层已统一提示
  } finally {
    confirm.loading = false
  }
}

const rowActions = () => [
  { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
  { key: 'edit', label: '编辑', icon: 'edit', tone: 'primary' as const },
  { key: 'share', label: '推送目录', icon: 'folder', tone: 'primary' as const },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]
function handleRowAction(row: GbParentPlatform, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'edit') openEdit(row)
  else if (key === 'share') openShare(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void Promise.all([reload(), fetchLocalInfo()])
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="上级平台筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">上级编码</span>
          <el-input
            v-model="draft.serverGbId"
            class="filter-input mono-input"
            placeholder="请输入上级国标编码"
            aria-label="搜索上级国标编码"
            autocomplete="off"
            clearable
          />
        </div>
        <div class="filter-field">
          <span class="filter-field__label">平台名称</span>
          <el-input
            v-model="draft.name"
            class="filter-input"
            placeholder="请输入平台名称"
            aria-label="搜索平台名称"
            autocomplete="off"
            clearable
          />
        </div>
        <div class="filter-field">
          <span class="filter-field__label">启用状态</span>
          <el-select
            v-model="draft.enabled"
            class="filter-select"
            placeholder="全部启用状态"
            aria-label="按启用状态筛选"
            clearable
            filterable
          >
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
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

    <ListToolbar :actions="toolbarActions" label="上级平台列表操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        <el-button text size="small" @click="localInfoOpen = true">
          <template #icon><BaseIcon name="info" :size="14" /></template>
          本平台身份
        </el-button>
      </span>
    </ListToolbar>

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
      <template #name="{ row }">
        <IdentityCell icon="share" tone="sky" :title="row.name || row.serverGbId" :subtitle="row.serverGbId" />
      </template>
      <template #serverGbDomain="{ row }">
        <span class="cell-mono">{{ row.serverGbDomain || '—' }}</span>
      </template>
      <template #enabled="{ row }">
        <span class="tag-pill" :class="row.enabled === 1 ? 'tag-pill--success' : 'tag-pill--muted'">
          {{ row.enabled === 1 ? '启用' : '禁用' }}
        </span>
      </template>
      <template #status="{ row }">
        <span class="tag-pill" :class="row.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'">
          {{ row.status === 1 ? '在线' : '未接入' }}
        </span>
      </template>
      <template #serverIp="{ row }">
        <span class="cell-mono">{{ row.serverIp }}:{{ row.serverPort }}</span>
      </template>
      <template #transport="{ row }">
        {{ row.transport || '—' }}
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的上级平台' : '还没有接入上级平台'"
          :description="
            hasActiveFilters
              ? '调整上级编码、平台名称或启用状态后再试试。'
              : '点击上方「新增」向上级平台注册并推送本平台目录。'
          "
          icon="link"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 本平台身份弹窗 -->
    <BaseModal
      v-model="localInfoOpen"
      title="本平台身份"
      subtitle="把本平台身份提供给上级管理员，对方将本平台加入白名单后注册才会通过"
      width="520px"
    >
      <DetailList :rows="localRows" :columns="1" />
      <template #footer>
        <el-button plain @click="copyAllLocalInfo">
          <template #icon><BaseIcon name="copy" :size="15" /></template>
          复制全部
        </el-button>
        <el-button plain type="primary" @click="modalOpen = false">
          <template #icon><BaseIcon name="close" :size="15" /></template>
          关闭
        </el-button>
      </template>
    </BaseModal>

    <!-- 详情弹窗（只读） -->
    <BaseModal
      v-model="detailOpen"
      :title="detailPlatform ? detailPlatform.name || detailPlatform.serverGbId : '上级平台详情'"
      subtitle="注册信息、推送配置与运行状态"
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

    <!-- 推送目录弹窗 -->
    <BaseModal
      v-model="shareOpen"
      :title="shareTarget ? `推送目录 · ${shareTarget.name || shareTarget.serverGbId}` : '推送目录'"
      subtitle="维护向上级平台推送的目录分组与通道"
      width="min(1100px, calc(100vw - 32px))"
    >
      <div v-if="shareTarget" class="share-host">
        <ShareDirectoryDialog :platform-id="shareTarget.id" />
      </div>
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
        <el-form-item label="平台名称" required :error="errors.name">
          <el-input v-model="form.name" placeholder="上级平台显示名称" clearable @input="errors.name = ''" />
        </el-form-item>
        <el-form-item required :error="errors.serverGbId">
          <template #label><FormLabelTip label="国标编码" tip="上级平台 20 位编码，创建后不可修改" /></template>
          <el-input
            v-model="form.serverGbId"
            class="mono-input"
            placeholder="上级平台 20 位编码"
            maxlength="20"
            :disabled="modalMode === 'edit'"
            clearable
            @input="errors.serverGbId = ''"
          />
        </el-form-item>
        <el-form-item label="国标域" required :error="errors.serverGbDomain">
          <el-input v-model="form.serverGbDomain" class="mono-input" placeholder="通常为编码前 10 位" clearable @input="errors.serverGbDomain = ''" />
        </el-form-item>
        <el-form-item label="上级地址" required :error="errors.serverIp">
          <el-input v-model="form.serverIp" class="mono-input" placeholder="上级 SIP 服务器 IP" clearable @input="errors.serverIp = ''" />
        </el-form-item>
        <el-form-item label="上级端口" required :error="errors.serverPort">
          <el-input-number v-model="form.serverPort" :min="1" :max="65535" controls-position="right" @input="errors.serverPort = ''" />
        </el-form-item>
        <el-form-item label="注册密码">
          <el-input v-model="form.password" type="password" show-password placeholder="SIP 注册密码" clearable />
        </el-form-item>
        <el-form-item>
          <template #label><FormLabelTip label="目录分片" tip="每条 Catalog 通知携带的通道数，默认走全局配置" /></template>
          <el-select v-model="form.catalogGroup" clearable filterable placeholder="默认（走全局配置）">
            <el-option label="1 条/包" :value="1" />
            <el-option label="2 条/包" :value="2" />
            <el-option label="4 条/包" :value="4" />
            <el-option label="8 条/包" :value="8" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <template #label><FormLabelTip label="注册期限" tip="单位：秒，默认 3600" /></template>
          <el-input-number v-model="form.expires" :min="0" controls-position="right" />
        </el-form-item>
        <el-form-item>
          <template #label><FormLabelTip label="心跳间隔" tip="单位：秒，默认 60" /></template>
          <el-input-number v-model="form.keepTimeout" :min="0" controls-position="right" />
        </el-form-item>
        <el-form-item label="传输协议">
          <el-select v-model="form.transport" clearable filterable>
            <el-option label="UDP" value="UDP" />
            <el-option label="TCP" value="TCP" />
          </el-select>
        </el-form-item>
        <el-form-item label="字符编码">
          <el-select v-model="form.characterSet" clearable filterable>
            <el-option label="GB2312" value="GB2312" />
            <el-option label="UTF-8" value="UTF-8" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否启用">
          <el-select v-model="form.enabled" clearable filterable>
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <FormActions :saving="saving" @cancel="modalOpen = false" @save="submitForm" />
      </template>
    </BaseModal>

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
.share-host {
  height: 620px;
}
</style>
