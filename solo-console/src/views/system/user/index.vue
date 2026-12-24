<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  addUserApi,
  deleteUserApi,
  deleteUserBatchApi,
  editUserApi,
  exportUserApi,
  getUserPageApi,
  getUserStatusCountApi,
  switchUserStatusApi,
} from '@/api/user'
import { useToastStore } from '@/stores/toast'
import type { SysUser, UserRequest } from '@/types/api'
import { isStrongPassword, PASSWORD_RULE_TEXT } from '@/utils/password'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import DetailList, { type DetailRow } from '@/components/aura/DetailList.vue'
import EmptyState from '@/components/aura/EmptyState.vue'
import FormActions from '@/components/aura/FormActions.vue'
import FormChoice from '@/components/aura/FormChoice.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import ListToolbar from '@/components/aura/ListToolbar.vue'
import RowActions from '@/components/aura/RowActions.vue'
import StatusBadge from '@/components/aura/StatusBadge.vue'
import { usePaginatedList } from '@/composables/usePaginatedList'

const columns = [
  { key: 'username', label: '用户信息' },
  { key: 'email', label: '邮箱地址' },
  { key: 'phone', label: '手机号码' },
  { key: 'status', label: '账号状态' },
  { key: 'createTime', label: '创建时间' },
  { key: 'updateTime', label: '更新时间' },
  { key: 'actions', label: '操作' },
]

const toast = useToastStore()
const route = useRoute()
const router = useRouter()

const exporting = ref(false)
const counts = reactive({ all: 0, active: 0, disabled: 0 })

const toolbarActions = computed(() => [
  { key: 'create', label: '新增', icon: 'plus', tone: 'primary' as const },
  { key: 'refresh', label: '刷新', icon: 'refresh', loading: loading.value },
  { key: 'export', label: '导出', icon: 'download', loading: exporting.value },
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
  else if (key === 'export') void exportRows()
  else if (key === 'delete') askBulkDelete()
}

const {
  draft, filters, hasActiveFilters, applyFilters, resetAll,
  rows, total, selectedIds, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList(getUserPageApi)

async function fetchStatusCount() {
  try {
    const list = (await getUserStatusCountApi()).data
    const active = list.find((item) => item.status === 1)?.count ?? 0
    const disabled = list.find((item) => item.status === 0)?.count ?? 0
    counts.all = active + disabled
    counts.active = active
    counts.disabled = disabled
  } catch {
    // 请求层已统一提示
  }
}

const onRefresh = () => Promise.all([reload(), fetchStatusCount()])

/* ------------------------------------------------------------------ */
/* 导出                                                                */
/* ------------------------------------------------------------------ */
async function exportRows() {
  if (exporting.value) return
  exporting.value = true
  try {
    const blob = await exportUserApi({
      page: 1,
      pageSize: Math.max(total.value, 1),
      ...filters.value,
      ids: selectedIds.value.length ? [...selectedIds.value] : undefined,
    })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = '用户列表.xlsx'
    link.click()
    URL.revokeObjectURL(url)
    toast.success('导出完成', `已导出 ${selectedIds.value.length || total.value} 位用户。`)
  } catch {
    // 请求层已统一提示
  } finally {
    exporting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)

const detailOpen = ref(false)
const detailUser = ref<SysUser | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const u = detailUser.value
  if (!u) return []
  return [
    { label: '用户账号', value: u.username },
    { label: '用户昵称', value: u.nickname },
    { label: '邮箱地址', value: u.email },
    { label: '手机号码', value: u.phone },
    { label: '账号状态', slot: 'status' },
    { label: '创建时间', value: u.createTime },
    { label: '更新时间', value: u.updateTime },
  ]
})

function openDetail(row: SysUser) {
  detailUser.value = row
  detailOpen.value = true
}

const form = reactive({
  username: '',
  initialPassword: '',
  nickname: '',
  email: '',
  phone: '',
  avatar: '',
  status: 1,
})

const errors = reactive({
  username: '',
  nickname: '',
  email: '',
  phone: '',
  password: '',
})

const modalTitle = computed(() => (modalMode.value === 'create' ? '新增用户' : '编辑用户'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '设置登录账号与初始密码，用户首次登录后必须修改密码。'
    : '修改用户资料与账号状态。',
)

function clearErrors() {
  errors.username = ''
  errors.nickname = ''
  errors.email = ''
  errors.phone = ''
  errors.password = ''
}

function focusFirstField() {
  void Promise.resolve().then(() => {
    requestAnimationFrame(() => {
      document.querySelector<HTMLElement>('.modal-panel input')?.focus()
    })
  })
}

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  Object.assign(form, {
    username: '',
    initialPassword: '',
    nickname: '',
    email: '',
    phone: '',
    avatar: '',
    status: 1,
  })
  clearErrors()
  modalOpen.value = true
  focusFirstField()
}

function openEdit(row: SysUser) {
  modalMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    username: row.username,
    initialPassword: '',
    nickname: row.nickname ?? '',
    email: row.email ?? '',
    phone: row.phone ?? '',
    avatar: row.avatar ?? '',
    status: row.status,
  })
  clearErrors()
  modalOpen.value = true
  focusFirstField()
}

function validate() {
  const username = form.username.trim()
  errors.username = !username
    ? '请输入用户账号'
    : modalMode.value === 'create' && !/^[\w.-]{2,50}$/.test(username)
      ? '账号需为 2-50 位字母数字或 _.-'
      : ''

  errors.nickname = form.nickname.trim() ? '' : '请输入用户昵称'

  const email = form.email.trim()
  errors.email = email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) ? '邮箱格式不正确，请检查后重试' : ''

  errors.phone = form.phone.trim() && !/^[\d\s+-]{7,20}$/.test(form.phone.trim())
    ? '请输入有效的联系电话'
    : ''

  errors.password =
    modalMode.value === 'create' && !isStrongPassword(form.initialPassword)
      ? `密码不符合强度要求：${PASSWORD_RULE_TEXT}`
      : ''

  return !Object.values(errors).some(Boolean)
}

async function submitForm() {
  if (saving.value || !validate()) return
  saving.value = true
  const data: UserRequest = {
    nickname: form.nickname.trim(),
    email: form.email.trim(),
    phone: form.phone.trim(),
    avatar: form.avatar,
    status: form.status,
  }
  try {
    if (modalMode.value === 'create') {
      await addUserApi({
        ...data,
        username: form.username.trim(),
        initialPassword: form.initialPassword,
      })
    } else if (editingId.value) {
      await editUserApi(editingId.value, data)
    }
    modalOpen.value = false
    toast.success(
      modalMode.value === 'create' ? '用户创建成功' : '用户信息已更新',
      `${data.nickname} 的资料已保存。`,
    )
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
  tone: 'danger',
  icon: 'alert',
  userId: '',
})

function askDelete(row: SysUser) {
  Object.assign(confirm, {
    open: true,
    mode: 'delete',
    loading: false,
    title: '删除用户',
    message: `确定删除用户「${row.nickname || row.username}」吗？删除后该账号将无法登录，且此操作不可撤销。`,
    confirmText: '确认删除',
    tone: 'danger',
    icon: 'trash',
    userId: row.id,
  })
}

function askBulkDelete() {
  if (!selectedIds.value.length) return
  Object.assign(confirm, {
    open: true,
    mode: 'bulk-delete',
    loading: false,
    title: '批量删除用户',
    message: `确定删除选中的 ${selectedIds.value.length} 位用户吗？此操作不可撤销，请谨慎确认。`,
    confirmText: '确认删除',
    tone: 'danger',
    icon: 'trash',
    userId: '',
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    if (confirm.mode === 'delete') {
      await deleteUserApi(confirm.userId)
      toast.success('用户已删除', '列表已同步更新。')
    } else if (confirm.mode === 'bulk-delete') {
      await deleteUserBatchApi([...selectedIds.value])
      toast.success('批量删除完成', '所选用户已删除。')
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
const rowActions = (row: SysUser) => {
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
    { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
  ]
}

function handleRowAction(row: SysUser, key: string) {
  if (key === 'detail') openDetail(row)
  else if (key === 'edit') openEdit(row)
  else if (key === 'delete') askDelete(row)
  else if (key === 'enable' || key === 'disable') void setUserStatus(row, key === 'enable' ? 1 : 0)
}

async function setUserStatus(row: SysUser, status: number) {
  try {
    await switchUserStatusApi(row.id, status)
    row.status = status
    if (status === 1) toast.success('用户已启用', `「${row.nickname || row.username}」已恢复正常使用。`)
    else toast.warning('用户已停用', `「${row.nickname || row.username}」已停用，将无法登录后台。`)
    void fetchStatusCount()
    if (filters.value.status !== undefined && filters.value.status !== status) void reload()
  } catch {
    // 请求层已统一提示
  }
}

onMounted(() => {
  void Promise.all([reload(), fetchStatusCount()])
  if (route.query.action === 'new') {
    openCreate()
    void router.replace({ path: route.path })
  }
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="用户筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">用户账号</span>
          <el-input
            v-model="draft.username"
            class="filter-input"
            placeholder="请输入用户账号"
            aria-label="搜索用户账号"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">用户昵称</span>
          <el-input
            v-model="draft.nickname"
            class="filter-input"
            placeholder="请输入用户昵称"
            aria-label="搜索用户昵称"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">账号状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部账号状态"
            aria-label="按账号状态筛选"
            clearable
            filterable
          >
            <el-option label="正常" :value="1" />
            <el-option label="已停用" :value="0" />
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
    <ListToolbar
      :actions="toolbarActions"
      label="用户列表操作"
      @action="handleToolbarAction"
    >
      <span class="toolbar-meta">
        全部 <strong>{{ counts.all }}</strong> · 正常 <strong>{{ counts.active }}</strong> · 停用
        <strong>{{ counts.disabled }}</strong> · 已加载 <strong>{{ rows.length }}</strong> /
        {{ total.toLocaleString() }} 位用户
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
      <template #username="{ row }">
        <IdentityCell
          icon="user"
          tone="sky"
          :title="row.nickname || row.username"
          :subtitle="'@' + row.username"
        />
      </template>
      <template #status="{ row }">
        <StatusBadge :status="row.status === 1 ? 'active' : 'disabled'" type="user" />
      </template>
      <template #createTime="{ row }">
        <span class="cell-time">{{ row.createTime || '—' }}</span>
      </template>
      <template #updateTime="{ row }">
        <span class="cell-time">{{ row.updateTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions(row)" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的用户' : '暂无用户数据'"
          :description="
            hasActiveFilters
              ? '调整用户账号、用户昵称或账号状态后再试试。'
              : '点击上方操作栏的「新增」创建第一位成员。'
          "
          icon="users"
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
      width="640px"
      :close-on-esc="!saving"
      :show-close="!saving"
    >
      <el-form class="form-grid" label-position="top" @submit.prevent="submitForm">
        <el-form-item v-if="modalMode === 'create'" label="用户账号" required :error="errors.username">
          <el-input
            v-model="form.username"
            placeholder="2-50 位字母数字_.-"
            maxlength="50"
            autocomplete="off"
            clearable
            @input="errors.username = ''"
          />
        </el-form-item>

        <el-form-item v-if="modalMode === 'create'" label="初始密码" required :error="errors.password">
          <el-input
            v-model="form.initialPassword"
            type="password"
            show-password
            :placeholder="PASSWORD_RULE_TEXT"
            autocomplete="new-password"
            clearable
            @input="errors.password = ''"
          />
        </el-form-item>

        <el-form-item label="用户昵称" required :error="errors.nickname">
          <el-input
            v-model="form.nickname"
            placeholder="请输入用户昵称"
            maxlength="30"
            clearable
            @input="errors.nickname = ''"
          />
        </el-form-item>

        <el-form-item label="邮箱地址" :error="errors.email">
          <el-input
            v-model="form.email"
            placeholder="name@example.com"
            autocomplete="off"
            clearable
            @input="errors.email = ''"
          />
        </el-form-item>

        <el-form-item label="手机号码" :error="errors.phone">
          <el-input
            v-model="form.phone"
            placeholder="选填，例如 13800138000"
            autocomplete="off"
            clearable
            @input="errors.phone = ''"
          />
        </el-form-item>

        <el-form-item label="账号状态">
          <FormChoice v-model="form.status">
            <el-option label="正常" :value="1" />
            <el-option label="已停用" :value="0" />
          </FormChoice>
        </el-form-item>
      </el-form>

      <template #footer>
        <FormActions :saving="saving" @cancel="modalOpen = false" @save="submitForm" />
      </template>
    </BaseModal>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="用户详情" subtitle="成员基础信息与账号状态" width="560px">
      <DetailList :rows="detailRows">
        <template #status>
          <StatusBadge
            v-if="detailUser"
            :status="detailUser.status === 1 ? 'active' : 'disabled'"
            type="user"
          />
        </template>
      </DetailList>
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
.cell-time {
  font-size: 12.5px;
  color: var(--text-2);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.form-grid :deep(.el-select) {
  width: 100%;
}
</style>
