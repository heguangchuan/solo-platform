<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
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
const keyword = ref('')
const query = ref('')
const saving = ref(false)
const pageSize = 20
const panels = reactive([false, true].map(mounted => ({
  mounted, page: 1, total: 0, loading: false, revision: 0, key: 0,
  rows: [] as GbSharedChannel[], checked: [] as GbSharedChannel[],
})))
type Panel = typeof panels[number]

const load = async (panel: Panel, page = 1): Promise<void> => {
  const revision = ++panel.revision
  panel.page = page
  panel.rows = []
  if (!selectedGroupId.value) {
    panel.loading = false
    return
  }
  panel.loading = true
  try {
    const api = panel.mounted ? getParentPlatformSharedByGroupPageApi : getParentPlatformUnmountedChannelsApi
    const { data } = await api(props.platformId, selectedGroupId.value, {
      page, pageSize, keyword: query.value || undefined,
    })
    if (revision !== panel.revision) return
    panel.total = data.total
    const last = Math.max(1, Math.ceil(data.total / pageSize))
    if (page > last) return load(panel, last)
    panel.rows = data.rows
  } finally {
    if (revision === panel.revision) panel.loading = false
  }
}

const refresh = (firstPage = false) => {
  for (const panel of panels) {
    panel.key++
    panel.checked = []
    if (firstPage) panel.total = 0
    void load(panel, firstPage ? 1 : panel.page)
  }
}

const search = () => {
  query.value = keyword.value.trim()
  refresh(true)
}

const resetList = () => {
  keyword.value = ''
  search()
}

const selectGroup = (node: GbPlatformGroup) => {
  if (saving.value || selectedGroupId.value === node.id) return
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

const changeMount = async (panel: Panel, channels: GbSharedChannel[]) => {
  const groupId = selectedGroupId.value
  if (!groupId || saving.value || !channels.length) return
  saving.value = true
  try {
    const resourceIds = channels.map(row => row.id)
    if (panel.mounted) {
      for (const id of resourceIds) await removeShareApi(props.platformId, groupId, id)
      toast.success('已取消挂载')
    } else {
      const { data } = await addSharesApi(props.platformId, groupId, { resourceIds })
      toast.success(`已挂载 ${data.added} 个通道`)
    }
  } finally {
    saving.value = false
    refresh()
  }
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
        <el-button link type="primary" :disabled="saving" @click="onCreateGroup('0')">
          <template #icon><BaseIcon name="plus" :size="15" /></template>新增
        </el-button>
      </header>
      <el-scrollbar>
        <el-tree :data="tree" node-key="id" :props="{ label: 'name' }" :current-node-key="selectedGroupId"
          :highlight-current="false" :expand-on-click-node="false" default-expand-all empty-text="暂无目录"
          @node-click="selectGroup">
          <template #default="{ data }">
            <div class="node" :class="{ active: data.id === selectedGroupId }">

              <span class="name" :title="data.name">{{ data.name }}</span>
              <el-dropdown trigger="click" :disabled="saving" @click.stop>
                <el-button text circle aria-label="目录操作" @click.stop><BaseIcon name="more" /></el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item @click="onCreateGroup(data.id)">新增</el-dropdown-item>
                    <el-dropdown-item @click="onEditGroup(data)">编辑</el-dropdown-item>
                    <el-dropdown-item @click="onClearGroup(data)">清空</el-dropdown-item>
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
      <form class="search" @submit.prevent="search">
        <el-input v-model="keyword" clearable placeholder="通道名称 / 国标编码" :disabled="!selected" />
        <el-button native-type="submit" :disabled="!selected">
          <template #icon><BaseIcon name="search" :size="15" /></template>查询
        </el-button>
        <el-button :disabled="!selected" @click="resetList()">
          <template #icon><BaseIcon name="rotate-ccw" :size="15" /></template>重置
        </el-button>
      </form>
      <div class="channels">
        <section v-for="panel in panels" :key="String(panel.mounted)">
          <header>
            <strong>{{ panel.mounted ? '已挂载' : '可挂载' }} · {{ panel.total }}</strong>
            <el-button v-if="panel.checked.length" link :type="panel.mounted ? 'danger' : 'primary'"
              :disabled="saving || panel.loading" @click="changeMount(panel, panel.checked)">
              {{ panel.mounted ? '批量取消' : '批量挂载' }} ({{ panel.checked.length }})
            </el-button>
          </header>
          <div class="table">
            <el-table :key="panel.key" v-loading="panel.loading" :data="panel.rows" row-key="id" height="100%"
              :empty-text="!selected ? '请先新增目录' : query ? '没有匹配的通道' : panel.mounted ? '该目录暂无通道' : '暂无可挂载通道'"
              @selection-change="panel.checked = $event">
              <el-table-column type="selection" reserve-selection width="38" />
              <el-table-column label="通道信息">
                <template #default="{ row }">
                  <div :title="[row.name || row.reportName, row.deviceId, row.exposedCode].filter(Boolean).join(' · ')">
                    <IdentityCell icon="IconVideo" tone="violet" :title="row.name || row.reportName || '未命名通道'" :subtitle="row.channelId" />
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="66">
                <template #default="{ row }">
                  <el-button link :type="panel.mounted ? 'danger' : 'primary'" :disabled="saving"
                    @click="changeMount(panel, [row])">{{ panel.mounted ? '取消' : '挂载' }}</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
          <footer>
            <el-pagination small background :current-page="panel.page" :page-size="pageSize" :total="panel.total"
              :pager-count="5" layout="prev, pager, next" @current-change="load(panel, $event)" />
          </footer>
        </section>
      </div>
    </main>
    <div class="actions">
      <el-button type="danger" link :disabled="!tree.length || saving" @click="clearAll">清空全部挂载</el-button>
      <el-button type="primary" :loading="saving" :disabled="!tree.length" @click="push">
        <template #icon><BaseIcon name="send" :size="15" /></template>推送
      </el-button>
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
.share { display: grid; grid-template-columns: minmax(200px, 22%) minmax(0, 1fr); grid-template-rows: minmax(0, 1fr) auto; gap: 14px; height: 100%; }
aside, main { display: flex; flex-direction: column; min-height: 0; border: 1px solid var(--border); border-radius: var(--radius-md); overflow: hidden; }
header, footer, .search, .actions, .node { display: flex; align-items: center; }
header, footer { justify-content: space-between; padding: 0 14px; min-height: 52px; }
header { background: var(--surface-2); border-bottom: 1px solid var(--border-soft); font-size: 14px; }
aside :deep(.el-tree-node__content) { height: 42px; }
aside :deep(.el-tree-node__content:has(> .node.active)) {
  color: var(--primary);
  background: var(--primary-soft);
}
aside :deep(.el-tree-node__expand-icon.is-leaf) { display: none; }
aside :deep(.el-tree-node__expand-icon.is-leaf + .node) { padding-left: 14px; }
.node { gap: 8px; padding: 0 6px 0 0; flex: 1; min-width: 0; }

.name, .target { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: 1; }
footer { font-size: 12px; color: var(--text-3); }
.search { padding: 12px 14px; }
.search .el-input { max-width: 260px; margin-right: 10px; }
.channels { flex: 1; min-height: 0; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); }
.channels section { display: flex; flex-direction: column; min-height: 0; }
.channels section + section { border-left: 1px solid var(--border); }
.channels footer { justify-content: center; }
.table { flex: 1; min-height: 0; }
.actions { grid-column: 1 / -1; justify-content: flex-end; }
.actions > .el-button:first-child { margin-right: auto; }
@media (max-width: 960px) {
  .channels { grid-template-columns: 1fr; grid-template-rows: repeat(2, minmax(320px, 1fr)); overflow: auto; }
  .share { grid-template-columns: minmax(0, 1fr); grid-template-rows: 165px minmax(320px, 1fr) auto; overflow: auto; }
  header, footer { flex-wrap: wrap; }
}
</style>
