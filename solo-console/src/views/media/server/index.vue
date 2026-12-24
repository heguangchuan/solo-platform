<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { deleteMediaServerApi, getMediaServerPageApi, saveMediaServerApi } from '@/api/media'
import { useToastStore } from '@/stores/toast'
import type { MediaServer, MediaServerRequest } from '@/types/api'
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
  { key: 'serverId', label: '节点信息' },
  { key: 'hostIp', label: '服务地址' },
  { key: 'httpPort', label: '服务端口' },
  { key: 'rtcPort', label: 'WebRTC 端口' },
  { key: 'status', label: '节点状态' },
  { key: 'hookAliveTime', label: '最近心跳' },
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
  draft, hasActiveFilters, applyFilters, resetAll,
  rows, total, scrollRef, loading, loadingMore, finished, reload, loadMore,
} = usePaginatedList(getMediaServerPageApi)

/* ------------------------------------------------------------------ */
/* 详情                                                                */
/* ------------------------------------------------------------------ */
const detailOpen = ref(false)
const detailServer = ref<MediaServer | null>(null)
const detailRows = computed<DetailRow[]>(() => {
  const s = detailServer.value
  if (!s) return []
  return [
    { label: '节点标识', value: s.serverId },
    { label: '节点名称', value: s.name },
    { label: '节点状态', slot: 'status' },
    { label: '服务地址', value: s.hostIp },
    { label: '接口密钥', slot: 'secret', span: 2 },
    { label: '服务端口', value: String(s.httpPort) },
    { label: '播放地址', value: s.streamIp || '同服务地址' },
    { label: '播放端口', value: s.streamHttpPort ? String(s.streamHttpPort) : '同服务端口' },
    { label: 'RTSP 端口', value: s.rtspPort ? String(s.rtspPort) : '未启用' },
    { label: 'WebRTC 端口', value: s.rtcPort ? String(s.rtcPort) : '未启用' },
    { label: '最近心跳', value: s.hookAliveTime },
    { label: '创建时间', value: s.createTime },
    { label: '更新时间', value: s.updateTime },
  ]
})

function openDetail(row: MediaServer) {
  detailServer.value = row
  detailOpen.value = true
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑弹窗                                                     */
/* ------------------------------------------------------------------ */
const modalOpen = ref(false)
const modalMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | null>(null)
const saving = ref(false)

const blankForm = (): MediaServerRequest => ({
  serverId: '',
  name: '',
  hostIp: '',
  httpPort: 80,
  secret: '',
  streamIp: '',
  streamHttpPort: 0,
  rtspPort: 0,
  rtcPort: 0,
})

const form = reactive<MediaServerRequest>(blankForm())
const errors = reactive({ serverId: '', hostIp: '', httpPort: '' })

const modalTitle = computed(() => (modalMode.value === 'create' ? '新增节点' : '编辑节点'))
const modalSubtitle = computed(() =>
  modalMode.value === 'create'
    ? '接入 ZLMediaKit 节点，节点标识需与 ZLM mediaServerId 一致。'
    : '修改节点连接参数，节点标识创建后不可修改。',
)

function clearErrors() {
  errors.serverId = ''
  errors.hostIp = ''
  errors.httpPort = ''
}

function openCreate() {
  modalMode.value = 'create'
  editingId.value = null
  Object.assign(form, blankForm())
  clearErrors()
  modalOpen.value = true
}

function openEdit(row: MediaServer) {
  modalMode.value = 'edit'
  editingId.value = row.id
  Object.assign(form, {
    id: row.id,
    serverId: row.serverId,
    name: row.name ?? '',
    hostIp: row.hostIp,
    httpPort: row.httpPort,
    secret: row.secret ?? '',
    streamIp: row.streamIp ?? '',
    streamHttpPort: row.streamHttpPort ?? 0,
    rtspPort: row.rtspPort ?? 0,
    rtcPort: row.rtcPort ?? 0,
  })
  clearErrors()
  modalOpen.value = true
}

function validate() {
  errors.serverId = form.serverId.trim() ? '' : '请输入节点标识'
  errors.hostIp = form.hostIp.trim() ? '' : '请输入服务地址'
  errors.httpPort =
    Number(form.httpPort) >= 1 && Number(form.httpPort) <= 65535 ? '' : '端口范围 1 - 65535'
  return !errors.serverId && !errors.hostIp && !errors.httpPort
}

async function submitForm() {
  if (saving.value || !validate()) return
  saving.value = true
  try {
    if (modalMode.value === 'create') {
      await saveMediaServerApi({
        ...form,
        serverId: form.serverId.trim(),
        hostIp: form.hostIp.trim(),
      })
      toast.success('节点创建成功', `「${form.name || form.serverId.trim()}」已接入。`)
    } else if (editingId.value) {
      await saveMediaServerApi({ ...form, id: editingId.value, serverId: editingId.value && form.serverId.trim() })
      toast.success('节点信息已更新', `「${form.name || form.serverId}」已保存。`)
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
const confirm = reactive({ open: false, loading: false, message: '', serverId: '' })

function askDelete(row: MediaServer) {
  Object.assign(confirm, {
    open: true,
    loading: false,
    message: `确认删除节点「${row.serverId}」吗？删除后该节点下的流媒体服务将无法调度，且不可恢复。`,
    serverId: row.id,
  })
}

async function handleConfirm() {
  if (confirm.loading) return
  confirm.loading = true
  try {
    await deleteMediaServerApi(confirm.serverId)
    toast.success('节点已删除', '列表已同步更新。')
    confirm.open = false
    if (detailServer.value?.id === confirm.serverId) detailOpen.value = false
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
  { key: 'delete', label: '删除', icon: 'trash', tone: 'danger' as const },
]

function handleRowAction(row: MediaServer, key: string) {
  if (key === 'detail') openDetail(row)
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
    <section class="filter-bar card" aria-label="媒体节点筛选">
      <div class="filter-fields">
        <div class="filter-field">
          <span class="filter-field__label">节点名称</span>
          <el-input
            v-model="draft.name"
            class="filter-input"
            placeholder="请输入节点名称"
            aria-label="搜索节点名称"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">节点标识</span>
          <el-input
            v-model="draft.serverId"
            class="filter-input mono-input"
            placeholder="请输入节点标识"
            aria-label="搜索节点标识"
            autocomplete="off"
            clearable
          />
        </div>

        <div class="filter-field">
          <span class="filter-field__label">节点状态</span>
          <el-select
            v-model="draft.status"
            class="filter-select"
            placeholder="全部节点状态"
            aria-label="按节点状态筛选"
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
    <ListToolbar :actions="toolbarActions" label="媒体节点操作" @action="handleToolbarAction">
      <span class="toolbar-meta">
        已加载 <strong>{{ rows.length }}</strong> / {{ total.toLocaleString() }} 个节点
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
      <template #serverId="{ row }">
        <IdentityCell
          icon="database"
          tone="sky"
          :title="row.name || row.serverId"
          :subtitle="row.serverId"
        />
      </template>
      <template #hostIp="{ row }">
        <span class="cell-mono">{{ row.hostIp }}</span>
      </template>
      <template #httpPort="{ row }">
        <span class="cell-mono">{{ row.httpPort }}</span>
      </template>
      <template #rtcPort="{ row }">
        <span v-if="row.rtcPort" class="cell-mono" :title="`WebRTC UDP ${row.rtcPort}`">{{ row.rtcPort }}</span>
        <span v-else>—</span>
      </template>
      <template #status="{ row }">
        <span class="tag-pill" :class="row.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'">
          {{ row.status === 1 ? '在线' : '离线' }}
        </span>
      </template>
      <template #hookAliveTime="{ row }">
        <span class="cell-mono">{{ row.hookAliveTime || '—' }}</span>
      </template>
      <template #updateTime="{ row }">
        <span class="cell-mono">{{ row.updateTime || '—' }}</span>
      </template>
      <template #actions="{ row }">
        <RowActions :actions="rowActions()" @action="(key: string) => handleRowAction(row, key)" />
      </template>
      <template #empty>
        <EmptyState
          :title="hasActiveFilters ? '没有找到匹配的节点' : '还没有添加媒体节点'"
          :description="
            hasActiveFilters
              ? '调整节点名称、节点标识或节点状态后再试试。'
              : '点击上方操作栏的「新增」接入第一个 ZLMediaKit 节点。'
          "
          icon="database"
        >
          <button v-if="hasActiveFilters" type="button" class="btn btn--soft btn--sm" @click="resetAll">
            <BaseIcon name="rotate-ccw" :size="14" />
            清空筛选条件
          </button>
        </EmptyState>
      </template>
    </BaseTable>

    <!-- 详情弹窗 -->
    <BaseModal v-model="detailOpen" title="节点详情" subtitle="流媒体节点连接参数与运行状态" width="680px">
      <DetailList :rows="detailRows" :columns="2">
        <template #status>
          <span
            v-if="detailServer"
            class="tag-pill"
            :class="detailServer.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'"
          >
            {{ detailServer.status === 1 ? '在线' : '离线' }}
          </span>
        </template>
        <template #secret>
          <span v-if="detailServer?.secret" class="cell-mono">{{ detailServer.secret }}</span>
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
        <el-form-item label="节点标识" required :error="errors.serverId">
          <el-input
            v-model="form.serverId"
            class="mono-input"
            placeholder="与 ZLM mediaServerId 一致"
            :disabled="modalMode === 'edit'"
            clearable
            @input="errors.serverId = ''"
          />
        </el-form-item>

        <el-form-item label="节点名称">
          <el-input v-model="form.name" placeholder="节点显示名（可选）" maxlength="60" clearable />
        </el-form-item>

        <el-form-item label="服务地址" required :error="errors.hostIp">
          <el-input
            v-model="form.hostIp"
            class="mono-input"
            placeholder="ZLM 服务 IP，用于调用 REST API"
            clearable
            @input="errors.hostIp = ''"
          />
        </el-form-item>

        <el-form-item label="服务端口" required :error="errors.httpPort">
          <el-input-number v-model="form.httpPort" :min="1" :max="65535" controls-position="right" />
        </el-form-item>

        <el-form-item label="接口密钥">
          <el-input
            v-model="form.secret"
            class="mono-input"
            placeholder="与 ZLM [api].secret 一致"
            clearable
          />
        </el-form-item>

        <el-form-item label="播放地址">
          <el-input
            v-model="form.streamIp"
            class="mono-input"
            placeholder="留空则同服务地址"
            clearable
          />
        </el-form-item>

        <el-form-item label="播放端口">
          <el-input-number v-model="form.streamHttpPort" :min="0" :max="65535" controls-position="right" />
          <span class="form-hint form-hint--inline">0 表示同服务端口</span>
        </el-form-item>

        <el-form-item label="RTSP 端口">
          <el-input-number v-model="form.rtspPort" :min="0" :max="65535" controls-position="right" />
          <span class="form-hint form-hint--inline">0 表示不生成 RTSP 地址</span>
        </el-form-item>

        <el-form-item class="span-2" label="WebRTC 端口">
          <el-input-number v-model="form.rtcPort" :min="0" :max="65535" controls-position="right" />
          <span class="form-hint form-hint--inline">
            取 ZLM [rtc].port（默认 8000），网页喊话必配，防火墙需放行 UDP
          </span>
        </el-form-item>
      </el-form>

      <template #footer>
        <FormActions :saving="saving" @cancel="modalOpen = false" @save="submitForm" />
      </template>
    </BaseModal>

    <!-- 确认弹窗 -->
    <ConfirmDialog
      v-model="confirm.open"
      title="删除节点"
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

.form-hint--inline {
  margin-left: 8px;
  font-size: 12px;
  color: var(--text-3);
}
</style>
