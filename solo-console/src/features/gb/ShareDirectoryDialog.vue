<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import BaseModal from '@/components/aura/BaseModal.vue'
import FormActions from '@/components/aura/FormActions.vue'
import IdentityCell from '@/components/aura/IdentityCell.vue'
import {
  getParentPlatformShareGroupTreeApi,
  savePlatformGroupApi,
  updatePlatformGroupApi,
  deletePlatformGroupApi,
  getParentPlatformSharedByGroupPageApi,
  getParentPlatformUnmountedChannelsApi,
  addSharesApi,
  removeShareApi,
  clearSharesApi,
  clearAllSharesByPlatformApi,
  pushCatalogApi,
} from '@/api/gb28181'
import { useToastStore } from '@/stores/toast'

const toast = useToastStore()
const confirmAction = ref<{
  title: string
  message: string
  confirmText: string
  run: () => Promise<void>
} | null>(null)

function askConfirm(title: string, message: string, confirmText: string, run: () => Promise<void>) {
  confirmAction.value = { title, message, confirmText, run }
}

async function onConfirmAction() {
  const action = confirmAction.value
  if (!action) return
  await action.run()
  confirmAction.value = null
}
import type {
  GbPlatformGroup,
  GbSharedChannel,
} from '@/types/api'

const props = defineProps<{
  platformId: string
}>()


/* ---------------- 分组树 ---------------- */
const tree = ref<GbPlatformGroup[]>([])
const selected = ref<GbPlatformGroup>()
const selectedGroupId = computed(() => selected.value?.id || '')
const picker = ref(false)
const keyword = ref('')
const query = ref('')
const page = ref(1)
const tableKey = ref(0)
const pageSize = 20
const total = ref(0)
const rows = ref<GbSharedChannel[]>([])
const loading = ref(false)
const saving = ref(false)
const checked = ref<GbSharedChannel[]>([])
let revision = 0

const load = async (next = 1) => {
  const current = ++revision
  page.value = next
  rows.value = []
  if (!selectedGroupId.value) {
    total.value = 0
    loading.value = false
    return
  }
  loading.value = true
  try {
    const api = picker.value ? getParentPlatformUnmountedChannelsApi : getParentPlatformSharedByGroupPageApi
    const { data } = await api(props.platformId, selectedGroupId.value, {
      page: next, pageSize, keyword: query.value || undefined,
    })
    if (current !== revision) return
    rows.value = data.rows
    total.value = data.total
  } finally {
    if (current === revision) loading.value = false
  }
}

const resetList = (selecting = false) => {
  tableKey.value++
  picker.value = selecting
  checked.value = []
  keyword.value = ''
  query.value = ''
  total.value = 0
  void load()
}

const search = () => {
  query.value = keyword.value.trim()
  void load()
}

const selectGroup = (node: GbPlatformGroup) => {
  if (picker.value || saving.value || selectedGroupId.value === node.id) return
  selected.value = node
  resetList()
}

const loadTree = async (code = selected.value?.code) => {
  tree.value = (await getParentPlatformShareGroupTreeApi(props.platformId)).data
  const find = (nodes: GbPlatformGroup[]): GbPlatformGroup | undefined => {
    for (const node of nodes) {
      if (node.code === code) return node
      const match = find(node.children ?? [])
      if (match) return match
    }
  }
  selected.value = find(tree.value) ?? tree.value[0]
  resetList()
}

onMounted(() => loadTree())

const groupFormOpen = ref(false)
const groupIsEdit = ref(false)
const groupSaving = ref(false)
const groupForm = ref<{ id?: string; parentId: string; name: string; code: string }>({
  parentId: '0',
  name: '',
  code: '',
})
const groupErrors = ref<Record<string, string>>({})

const onCreateGroup = (parentId: string) => {
  groupIsEdit.value = false
  groupForm.value = { parentId, name: '', code: '' }
  groupErrors.value = {}
  groupFormOpen.value = true
}

const onEditGroup = (node: GbPlatformGroup) => {
  groupIsEdit.value = true
  groupForm.value = {
    id: node.id,
    parentId: node.parentId,
    name: node.name,
    code: node.code,
  }
  groupErrors.value = {}
  groupFormOpen.value = true
}

const validateGroup = () => {
  const e: Record<string, string> = {}
  if (!groupForm.value.name.trim()) e.name = '请输入目录名称'
  if (!/^\d{10}(215|216)\d{7}$/.test(groupForm.value.code))
    e.code = '必须为 20 位数字，且第 11-13 位为 215 或 216'
  groupErrors.value = e
  return Object.keys(e).length === 0
}

const onSubmitGroup = async () => {
  if (groupSaving.value || !validateGroup()) return
  groupSaving.value = true
  try {
    const { name, code, parentId } = groupForm.value
    if (groupIsEdit.value) {
      await updatePlatformGroupApi(props.platformId, groupForm.value.id!, {
        name,
        code,
        parentId,
      })
      toast.success('修改成功')
    } else {
      await savePlatformGroupApi(props.platformId, { name, code, parentId })
      toast.success('新建成功')
    }
    groupFormOpen.value = false
    await loadTree(code)
  } finally {
    groupSaving.value = false
  }
}

const onDeleteGroup = (node: GbPlatformGroup) => {
  askConfirm(`确定删除目录 “${node.name}” 吗？`, '该目录的通道将解除挂载，原通道不会删除。', '删除', async () => {
    await deletePlatformGroupApi(props.platformId, node.id)
    toast.success('删除成功')
    await loadTree()
  })
}

const onClearGroup = (node: GbPlatformGroup) => {
  askConfirm(`确定清空目录 “${node.name}” 的挂载吗？`, '该目录下所有通道将被卸载。', '清空', async () => {
    const res = await clearSharesApi(props.platformId, node.id)
    toast.success(`已清空 ${res.data.cleared} 条`)
    if (selectedGroupId.value === node.id) {
      resetList()
    }
  })
}

const saveSelection = async () => {
  if (!checked.value.length || saving.value) return
  saving.value = true
  try {
    const { data } = await addSharesApi(props.platformId, selectedGroupId.value, {
      resourceIds: checked.value.map(row => row.id),
    })
    toast.success(`已挂载 ${data.added} 个通道`)
    resetList()
  } catch (error) {
    // 其他操作员可能已挂载所选通道，重新获取候选范围。
    resetList(true)
    throw error
  } finally {
    saving.value = false
  }
}

const removeSelected = () => {
  const ids = checked.value.map(row => row.id)
  const group = selectedGroupId.value
  askConfirm(`卸载已选的 ${ids.length} 个通道？`, '通道仍保留在设备中。', '卸载', async () => {
    try {
      await Promise.all(ids.map(id => removeShareApi(props.platformId, group, id)))
      toast.success('卸载成功')
    } finally {
      resetList()
    }
  })
}

const clearAll = () => askConfirm('清空全部目录的挂载？', '该上级平台的所有目录都将移除已挂载通道。', '全部清空', async () => {
  await clearAllSharesByPlatformApi(props.platformId)
  resetList()
  toast.success('已清空全部挂载')
})

const push = async () => {
  saving.value = true
  try {
    await pushCatalogApi(props.platformId)
    toast.success('已触发推送')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="share">
    <aside>
      <header>
        <strong>推送目录</strong>
        <el-button link type="primary" :disabled="picker || saving" @click="onCreateGroup('0')">
          <template #icon><BaseIcon name="plus" :size="15" /></template>新增
        </el-button>
      </header>
      <el-scrollbar>
        <el-tree :data="tree" node-key="id" :props="{ label: 'name' }" :current-node-key="selectedGroupId"
          :highlight-current="false" :expand-on-click-node="false" default-expand-all empty-text="暂无目录"
          @node-click="selectGroup">
          <template #default="{ data }">
            <div class="node" :class="{ active: data.id === selectedGroupId }">
              <BaseIcon name="folder" :size="16" />
              <span class="name" :title="data.name">{{ data.name }}<small>{{ data.code }}</small></span>
              <el-dropdown trigger="click" :disabled="picker || saving" @click.stop>
                <el-button text circle aria-label="目录操作" @click.stop><BaseIcon name="more" /></el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item @click="onCreateGroup(data.id)">新增子目录</el-dropdown-item>
                    <el-dropdown-item @click="onEditGroup(data)">编辑</el-dropdown-item>
                    <el-dropdown-item @click="onClearGroup(data)">清空挂载</el-dropdown-item>
                    <el-dropdown-item divided @click="onDeleteGroup(data)">删除</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </template>
        </el-tree>
      </el-scrollbar>
    </aside>
    <main>
      <header>
        <strong>{{ picker ? '选择未挂载通道' : '已挂载通道' }}</strong>
        <span class="target">{{ selected?.name }}</span>
        <template v-if="!picker">
          <el-button type="primary" :disabled="!selected || saving" @click="resetList(true)">
            <template #icon><BaseIcon name="plus" :size="15" /></template>挂载
          </el-button>
          <el-button type="danger" plain :disabled="!checked.length || saving" @click="removeSelected">
            <template #icon><BaseIcon name="trash" :size="15" /></template>卸载
          </el-button>
        </template>
      </header>
      <form @submit.prevent="search">
        <el-input v-model="keyword" clearable placeholder="通道名称 / 国标编码" :disabled="!selected" />
        <el-button native-type="submit" :disabled="!selected">
          <template #icon><BaseIcon name="search" :size="15" /></template>查询
        </el-button>
        <el-button :disabled="!selected" @click="keyword = ''; search()">
          <template #icon><BaseIcon name="rotate-ccw" :size="15" /></template>重置
        </el-button>
      </form>
      <div class="table">
        <el-table :key="tableKey" v-loading="loading" :data="rows" row-key="id" height="100%"
          :empty-text="!selected ? '请先新增目录' : query ? '没有匹配的通道' : picker ? '暂无可挂载通道' : '暂无已挂载通道'"
          @selection-change="checked = $event">
          <el-table-column type="selection" reserve-selection width="44" />
          <el-table-column label="通道信息" show-overflow-tooltip>
            <template #default="{ row }">
              <IdentityCell icon="IconVideo" tone="violet" :title="row.name || row.reportName || '未命名通道'" :subtitle="row.channelId" />
            </template>
          </el-table-column>
          <el-table-column prop="deviceId" label="设备编码" show-overflow-tooltip />
          <el-table-column v-if="!picker" prop="exposedCode" label="推送编码" show-overflow-tooltip>
            <template #default="{ row }">{{ row.exposedCode || row.channelId }}</template>
          </el-table-column>
        </el-table>
      </div>
      <footer>
        <span>已选 {{ checked.length }} / 共 {{ total }} 条</span>
        <el-pagination small background :current-page="page" :page-size="pageSize" :total="total"
          :pager-count="5" layout="prev, pager, next" @current-change="load" />
      </footer>
    </main>
    <div class="actions">
      <FormActions v-if="picker" :saving="saving" @cancel="!saving && resetList()" @save="saveSelection" />
      <template v-else>
        <el-button type="danger" link :disabled="!tree.length || saving" @click="clearAll">清空全部挂载</el-button>
        <el-button type="primary" :loading="saving" :disabled="!tree.length" @click="push">
          <template #icon><BaseIcon name="send" :size="15" /></template>推送
        </el-button>
      </template>
    </div>
  </div>

  <BaseModal v-model="groupFormOpen" :title="groupIsEdit ? '编辑目录' : '新增目录'" width="440px">
    <el-form label-position="top" @submit.prevent="onSubmitGroup">
      <el-form-item label="目录名称" required :error="groupErrors.name">
        <el-input v-model="groupForm.name" maxlength="64" placeholder="请输入目录名称" @input="groupErrors.name = ''" />
      </el-form-item>
      <el-form-item label="国标编码" required :error="groupErrors.code">
        <el-input v-model="groupForm.code" maxlength="20" placeholder="20 位编码，类型为 215 或 216" @input="groupErrors.code = ''" />
      </el-form-item>
    </el-form>
    <template #footer><FormActions :saving="groupSaving" @cancel="groupFormOpen = false" @save="onSubmitGroup" /></template>
  </BaseModal>
    <ConfirmDialog
      :model-value="!!confirmAction"
      :title="confirmAction?.title || ''"
      :message="confirmAction?.message || ''"
      :confirm-text="confirmAction?.confirmText || '确认'"
      tone="danger"
      icon="trash"
      @update:model-value="(v: boolean) => { if (!v) confirmAction = null }"
      @confirm="onConfirmAction"
    />
</template>

<style scoped>
.share { display: grid; grid-template-columns: minmax(240px, 28%) minmax(0, 1fr); grid-template-rows: minmax(0, 1fr) auto; gap: 14px; height: 100%; }
aside, main { display: flex; flex-direction: column; min-height: 0; border: 1px solid var(--border); border-radius: var(--radius-md); overflow: hidden; }
header, footer, form, .actions, .node { display: flex; align-items: center; }
header, footer { justify-content: space-between; padding: 0 14px; min-height: 52px; }
header { background: var(--surface-2); border-bottom: 1px solid var(--border-soft); font-size: 14px; }
aside :deep(.el-tree-node__content) { height: 54px; }
.node { gap: 8px; padding: 5px 6px; flex: 1; min-width: 0; border-radius: var(--radius-sm); }
.node.active { color: var(--primary); background: var(--primary-soft); }
.name, .target { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: 1; }
small, footer, .target { font-size: 12px; color: var(--text-3); }
small { display: block; margin-top: 3px; font-family: var(--font-mono); }
.target { margin: 0 10px; }
form { padding: 12px 14px; }
form .el-input { max-width: 260px; margin-right: 10px; }
.table { flex: 1; min-height: 0; }
.actions { grid-column: 1 / -1; justify-content: flex-end; }
.actions > .el-button:first-child { margin-right: auto; }
@media (max-width: 800px) {
  .share { grid-template-columns: minmax(0, 1fr); grid-template-rows: 165px minmax(320px, 1fr) auto; overflow: auto; }
  header, footer { flex-wrap: wrap; }
}
</style>
