<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  deleteGbPlatformApi,
  getGbLocalPlatformInfoApi,
  getGbPlatformPageApi,
  saveGbPlatformApi,
  updateGbPlatformApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'
import type { GbLocalPlatformInfo, GbPlatform, GbPlatformPageRequest } from '@/types/api'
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
  { key: 'platformId', label: '平台信息' },
  { key: 'name', label: '备注名' },
  { key: 'enabled', label: '接入方式' },
  { key: 'createTime', label: '登记时间' },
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
} = usePaginatedList<GbPlatformPageRequest, GbPlatform>(getGbPlatformPageApi)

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
    toast.success('已复制全部接入信息')
  } catch {
    toast.error('复制失败，请手动选择文本')
  }
}

const localInfoOpen = ref(false)

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)

const blankForm = () => ({ platformId: '', name: '', enabled: 0 })
const form = reactive(blankForm())
const errors = reactive({ platformId: '' })

const modalTitle = computed(() => (modalMode.value === 'create' ? '登记下级平台' : '编辑下级平台'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '登记后可控制该下级平台的接入，本平台 SIP 信息可在接入指引中查看。'
    : '修改备注名与接入方式。',
)

function clearErrors() {
  errors.platformId = ''
}

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  Object.assign(form, blankForm())
  clearErrors()
  modalOpen.value = true
}

function openEdit(row: GbPlatform) {
  modalMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    platformId: row.platformId ?? '',
    name: row.name ?? '',
    enabled: row.enabled ?? 0,
  })
  clearErrors()
  modalOpen.value = true
}

function validate() {
  clearErrors()
  if (!/^\d{20}$/.test(form.platformId.trim())) {
    errors.platformId = '国标编码必须是 20 位数字'
    return false
  }
  return true
}

async function submitForm() {
  if (saving.value || !validate()) return
  saving.value = true
  try {
    const payload = {
      platformId: form.platformId.trim(),
      name: form.name.trim(),
      enabled: form.enabled,
    }
    if (modalMode.value === 'create') {
      await saveGbPlatformApi(payload)
      toast.success('已登记下级平台')
    } else if (editingId.value) {
      await updateGbPlatformApi({ id: editingId.value, ...payload })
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

function askDelete(row: GbPlatform) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    id: row.id,
    title: '删除下级平台',
    message: `确定删除下级平台「${row.name || row.platformId}」的接入登记吗？`,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    await deleteGbPlatformApi(confirm.id)
    toast.success('已删除下级平台')
    confirm.open = false
    void onRefresh()
  } catch {
    // 请求层已统一提示
  } finally {
    confirm.loading = false
  }
}

const rowActions = () => [
  { key: 'edit', label: '编辑', icon: 'edit', tone: 'primary' as const },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]
function handleRowAction(row: GbPlatform, key: string) {
  if (key === 'edit') openEdit(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void Promise.all([reload(), fetchLocalInfo()])
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="下级平台筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">国标编码</span>
          <el-input
            v-model="draft.platformId"
            class="filter-input mono-input"
            placeholder="请输入国标编码"
            aria-label="搜索国标编码"
            autocomplete="off"
            clearable
          />
        </div>
        <div class="filter-field">
          <span class="filter-field__label">备注名</span>
          <el-input
            v-model="draft.name"
            class="filter-input"
            placeholder="请输入备注名"
            aria-label="搜索备注名"
            autocomplete="off"
            clearable
          />
        </div>
        <div class="filter-field">
          <span class="filter-field__label">接入方式</span>
          <el-select
            v-model="draft.enabled"
            class="filter-select"
            placeholder="全部接入方式"
            aria-label="按接入方式筛选"
            clearable
            filterable
          >
            <el-option label="允许接入" :value="1" />
            <el-option label="禁止接入" :value="0" />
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

    <ListToolbar :actions="toolbarActions" label="下级平台列表操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        <el-button text size="small" @click="localInfoOpen = true">
          <template #icon><BaseIcon name="info" :size="14" /></template>
          本平台接入信息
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
      <template #platformId="{ row }">
        <IdentityCell icon="link" tone="violet" :title="row.platformId" :subtitle="row.name || ''" />
      </template>
      <template #name="{ row }">
        {{ row.name || '—' }}
      </template>
      <template #enabled="{ row }">
        <span class="tag-pill" :class="row.enabled === 1 ? 'tag-pill--success' : 'tag-pill--danger'">
          {{ row.enabled === 1 ? '允许接入' : '禁止接入' }}
        </span>
      </template>
      <template #createTime="{ row }">
        <span class="cell-mono">{{ row.createTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的下级平台' : '还没有登记下级平台'"
          :description="
            hasActiveFilters
              ? '调整国标编码、备注名或接入方式后再试试。'
              : '点击上方「新增」登记下级平台，控制其接入权限。'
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

    <!-- 本平台接入信息弹窗 -->
    <BaseModal
      v-model="localInfoOpen"
      title="本平台接入信息"
      subtitle="把本平台接入信息提供给下级管理员，下级平台按此信息向上注册"
      width="520px"
    >
      <DetailList :rows="localRows" :columns="1" />
      <template #footer>
        <el-button plain @click="copyAllLocalInfo">
          <template #icon><BaseIcon name="copy" :size="15" /></template>
          复制全部
        </el-button>
        <el-button plain type="primary" @click="localInfoOpen = false">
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
        <el-form-item required :error="errors.platformId">
          <template #label><FormLabelTip label="国标编码" tip="20 位数字，登记后不可修改" /></template>
          <el-input
            v-model="form.platformId"
            class="mono-input"
            placeholder="20 位数字"
            maxlength="20"
            :disabled="modalMode === 'edit'"
            clearable
            @input="errors.platformId = ''"
          />
        </el-form-item>
        <el-form-item label="备注名">
          <el-input v-model="form.name" placeholder="可空，便于运维辨识" clearable />
        </el-form-item>
        <el-form-item label="接入方式">
          <el-select v-model="form.enabled" clearable filterable>
            <el-option label="允许接入" :value="1" />
            <el-option label="禁止接入" :value="0" />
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
</style>
