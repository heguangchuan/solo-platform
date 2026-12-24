<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  deleteOnvifDeviceApi,
  getOnvifDeviceDetailApi,
  getOnvifDevicePageApi,
  probeOnvifDeviceApi,
  saveOnvifDeviceApi,
  updateOnvifDeviceApi,
} from '@/api/onvif'
import { useToastStore } from '@/stores/toast'
import type { OnvifDevice, OnvifDevicePageRequest, OnvifDeviceRequest } from '@/types/api'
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
import OnvifPlayPanel from '@/features/onvif/OnvifPlayPanel.vue'

const columns = [
  { key: 'name', label: '设备信息' },
  { key: 'host', label: '设备地址' },
  { key: 'port', label: '服务端口' },
  { key: 'status', label: '在线状态' },
  { key: 'streamUri', label: '流地址' },
  { key: 'lastCheckTime', label: '最近探测' },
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
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList<OnvifDevicePageRequest, OnvifDevice>(getOnvifDevicePageApi)

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailDevice = ref<OnvifDevice | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const d = detailDevice.value
  if (!d) return []
  return [
    { label: '设备名称', value: d.name || '—' },
    { label: '设备地址', value: d.host },
    { label: '流地址', value: d.streamUri || '未探测到', span: 2 },
    { label: '服务端口', value: String(d.port) },
    { label: '鉴权账号', value: d.username || '—' },
    { label: '在线状态', slot: 'status' },
    { label: '最近探测', value: d.lastCheckTime || '—' },
    { label: '创建时间', value: d.createTime || '—' },
    { label: '更新时间', value: d.updateTime || '—' },
  ]
})

async function openDetail(row: OnvifDevice) {
  detailDevice.value = row
  detailOpen.value = true
  try {
    const res = await getOnvifDeviceDetailApi(row.id)
    if (detailDevice.value?.id === row.id && res.data) detailDevice.value = res.data
  } catch {
    // 详情拉取失败时保留列表行数据
  }
}

const probing = ref(false)

async function probeDevice(row: OnvifDevice) {
  if (probing.value) return
  probing.value = true
  try {
    await probeOnvifDeviceApi(row.id)
    toast.success('探测完成', `「${row.name || `${row.host}:${row.port}`}」状态已刷新。`)
    if (detailOpen.value && detailDevice.value?.id === row.id) {
      try {
        const res = await getOnvifDeviceDetailApi(row.id)
        if (detailDevice.value?.id === row.id && res.data) detailDevice.value = res.data
      } catch {
        // 忽略详情刷新失败
      }
    }
    void reload()
  } catch {
    // 请求层已统一提示
  } finally {
    probing.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)

interface DeviceForm {
  name: string
  host: string
  port: number
  username: string
  password: string
}

const blankForm = (): DeviceForm => ({
  name: '',
  host: '',
  port: 80,
  username: '',
  password: '',
})

const form = reactive<DeviceForm>(blankForm())
const errors = reactive({ host: '', port: '' })

const modalTitle = computed(() => (modalMode.value === 'create' ? '新增 ONVIF 设备' : '编辑 ONVIF 设备'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '保存后会自动探测一次，取回在线状态与流地址。'
    : '修改设备连接参数，保存后可点击「立即探测」刷新状态。',
)

function clearErrors() {
  errors.host = ''
  errors.port = ''
}

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  Object.assign(form, blankForm())
  clearErrors()
  modalOpen.value = true
}

function openEdit(row: OnvifDevice) {
  modalMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    name: row.name ?? '',
    host: row.host ?? '',
    port: row.port ?? 80,
    username: row.username ?? '',
    password: row.password ?? '',
  })
  clearErrors()
  modalOpen.value = true
}

function validate() {
  errors.host = form.host.trim() ? '' : '请输入设备地址'
  errors.port =
    Number(form.port) >= 1 && Number(form.port) <= 65535 ? '' : '请输入 1 - 65535 的端口'
  return !errors.host && !errors.port
}

async function submitForm() {
  if (saving.value || !validate()) return
  saving.value = true
  try {
    const payload: OnvifDeviceRequest = {
      name: form.name.trim() || undefined,
      host: form.host.trim(),
      port: Number(form.port),
      username: form.username.trim() || undefined,
      password: form.password || undefined,
    }
    if (modalMode.value === 'create') {
      await saveOnvifDeviceApi(payload)
      toast.success('设备创建成功', `「${payload.name || payload.host}」已添加并开始探测。`)
    } else if (editingId.value) {
      await updateOnvifDeviceApi({ ...payload, id: editingId.value })
      toast.success('设备已保存', `「${payload.name || payload.host}」已更新。`)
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
/* 删除                                                                */
/* ------------------------------------------------------------------ */
const confirm = reactive({
  open: false,
  loading: false,
  message: '',
  deviceId: '',
})

function askDelete(row: OnvifDevice) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    message: `确认删除设备「${row.name || `${row.host}:${row.port}`}」吗？删除后不可恢复。`,
    deviceId: row.id,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    await deleteOnvifDeviceApi(confirm.deviceId)
    toast.success('设备已删除', '列表已同步更新。')
    if (detailDevice.value?.id === confirm.deviceId) detailOpen.value = false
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
const rowActions = () => [
  { key: 'detail', label: '详情', icon: 'eye', tone: 'primary' as const },
  { key: 'probe', label: '探测', icon: 'IconRadar', tone: 'primary' as const },
  { key: 'edit', label: '编辑', icon: 'edit', tone: 'primary' as const },
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: OnvifDevice, key: string) {
  if (key === 'detail') void openDetail(row)
  else if (key === 'probe') void probeDevice(row)
  else if (key === 'edit') openEdit(row)
  else if (key === 'delete') askDelete(row)
}

onMounted(() => {
  void reload()
})
</script>

<template>
  <div class="page list-page">
    <!-- 筛选栏 -->
    <section class="filter-bar card" aria-label="ONVIF 设备筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">设备名称</span>
          <el-input
            v-model="draft.name"
            class="filter-input"
            placeholder="请输入设备名称"
            aria-label="搜索设备名称"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">设备地址</span>
          <el-input
            v-model="draft.host"
            class="filter-input mono-input"
            placeholder="请输入设备地址"
            aria-label="搜索设备地址"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">在线状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部在线状态"
            aria-label="按在线状态筛选"
            clearable
            filterable
          >
            <el-option label="在线" :value="1" />
            <el-option label="离线" :value="0" />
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
    <ListToolbar :actions="toolbarActions" label="ONVIF 设备操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 台设备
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
      <template #name="{ row }">
        <IdentityCell
          icon="IconDeviceCctv"
          tone="sky"
          :title="row.name || `${row.host}:${row.port}`"
          :subtitle="row.name ? `${row.host}:${row.port}` : 'ONVIF 设备'"
        />
      </template>
      <template #host="{ row }">
        <span class="cell-mono">{{ row.host }}</span>
      </template>
      <template #port="{ row }">
        <span class="cell-mono">{{ row.port }}</span>
      </template>
      <template #status="{ row }">
        <span class="tag-pill" :class="row.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'">
          {{ row.status === 1 ? '在线' : '离线' }}
        </span>
      </template>
      <template #streamUri="{ row }">
        <span class="cell-mono cell-ellipsis" :title="row.streamUri || ''">
          {{ row.streamUri || '—' }}
        </span>
      </template>
      <template #lastCheckTime="{ row }">
        <span class="cell-mono">{{ row.lastCheckTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的设备' : '还没有添加 ONVIF 设备'"
          :description="
            hasActiveFilters
              ? '调整设备名称、设备地址或在线状态后再试试。'
              : '点击上方操作栏的「新增」添加第一台 ONVIF 设备。'
          "
          icon="IconDeviceCctv"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="ONVIF 设备详情" subtitle="实时画面与设备参数" width="760px">
      <div v-if="detailDevice" class="detail-stack">
        <OnvifPlayPanel v-if="detailDevice.status === 1" :device="detailDevice" />
        <div v-else class="play-placeholder">设备离线，无实时画面</div>

        <DetailList :rows="detailRows" :columns="2">
          <template #status>
            <span
              class="tag-pill"
              :class="detailDevice.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'"
            >
              {{ detailDevice.status === 1 ? '在线' : '离线' }}
            </span>
          </template>
        </DetailList>
      </div>

      <template #footer>
        <template v-if="detailDevice">
          <el-button plain type="primary" :loading="probing" @click="probeDevice(detailDevice)">
            <template #icon><BaseIcon name="IconRadar" :size="15" /></template>
            立即探测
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
      width="640px"
      :close-on-esc="!saving"
      :show-close="!saving"
    >
      <el-form class="form-grid" label-position="top" @submit.prevent="submitForm">
        <el-form-item class="span-2" label="设备名称">
          <el-input
            v-model="form.name"
            placeholder="显示名（可选）"
            maxlength="60"
            clearable
          />
        </el-form-item>

        <el-form-item label="设备地址" required :error="errors.host">
          <el-input
            v-model="form.host"
            class="mono-input"
            placeholder="设备 IP，如 192.168.1.64"
            clearable
            @input="errors.host = ''"
          />
        </el-form-item>

        <el-form-item label="服务端口" required :error="errors.port">
          <el-input-number
            v-model="form.port"
            :min="1"
            :max="65535"
            controls-position="right"
            @change="errors.port = ''"
          />
        </el-form-item>

        <el-form-item label="鉴权账号">
          <el-input
            v-model="form.username"
            class="mono-input"
            placeholder="用户名（可选）"
            autocomplete="off"
            clearable
          />
        </el-form-item>

        <el-form-item label="鉴权密码">
          <el-input
            v-model="form.password"
            class="mono-input"
            type="password"
            placeholder="密码（可选）"
            autocomplete="new-password"
            show-password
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
      title="删除 ONVIF 设备"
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

.cell-ellipsis {
  display: block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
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
</style>
