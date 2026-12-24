<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import ConfirmDialog from '@/components/aura/ConfirmDialog.vue'
import GroupTreeNode from './GroupTreeNode.vue'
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
  GbDeviceChannel,
  GbPlatformGroup,
  GbSharedChannel,
} from '@/types/api'

const props = defineProps<{
  platformId: string
}>()


/* ---------------- 分组树 ---------------- */
const tree = ref<GbPlatformGroup[]>([])
const expanded = ref<Set<string>>(new Set())
const selectedGroupId = ref('')

const loadTree = async () => {
  tree.value = (await getParentPlatformShareGroupTreeApi(props.platformId)).data
}

const onToggle = (id: string) => {
  const next = new Set(expanded.value)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  expanded.value = next
}

const onSelectGroup = (id: string) => {
  selectedGroupId.value = id
  keyword.value = ''
  shared.value = []
  sharedPage.value = 1
}

/* ---------------- 分组 CRUD（inline 表单） ---------------- */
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
  if (!groupForm.value.name.trim()) e.name = '请输入分组名称'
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
    await loadTree()
  } finally {
    groupSaving.value = false
  }
}

const onDeleteGroup = (node: GbPlatformGroup) => {
  askConfirm(`确定删除分组 “${node.name}” 吗？`, '不影响已挂载的通道记录。', '删除', async () => {
    await deletePlatformGroupApi(props.platformId, node.id)
    toast.success('删除成功')
    if (selectedGroupId.value === node.id) selectedGroupId.value = ''
    await loadTree()
  })
}

const onClearGroup = (node: GbPlatformGroup) => {
  askConfirm(`确定清空分组 “${node.name}” 的挂载吗？`, '该分组下所有通道将被卸载。', '清空', async () => {
    const res = await clearSharesApi(props.platformId, node.id)
    toast.success(`已清空 ${res.data.cleared} 条`)
    if (selectedGroupId.value === node.id) {
      shared.value = []
      sharedTotal.value = 0
    }
  })
}

/* ---------------- 已挂载列表 ---------------- */
const shared = ref<GbSharedChannel[]>([])
const sharedTotal = ref(0)
const sharedPage = ref(1)
const loadingShared = ref(false)
const keyword = ref('')
const sharedScroller = ref<HTMLElement>()
const sharedSentinel = ref<HTMLElement>()
const selectedIds = ref<Set<string>>(new Set())

const displayName = (c: GbDeviceChannel) => c.name || c.reportName || c.channelId

const loadShared = async (reset = false) => {
  if (!selectedGroupId.value || loadingShared.value) return
  if (reset) {
    sharedPage.value = 1
    shared.value = []
    selectedIds.value = new Set()
  }
  loadingShared.value = true
  try {
    const res = await getParentPlatformSharedByGroupPageApi(
      props.platformId,
      selectedGroupId.value,
      { page: sharedPage.value, pageSize: 30, keyword: keyword.value.trim() || undefined },
    )
    shared.value = [...shared.value, ...res.data.rows]
    sharedTotal.value = res.data.total
    if (shared.value.length < res.data.total) sharedPage.value += 1
  } finally {
    loadingShared.value = false
  }
}

watch(selectedGroupId, () => loadShared(true))

let kwTimer: ReturnType<typeof setTimeout> | null = null
watch(keyword, () => {
  if (kwTimer) clearTimeout(kwTimer)
  kwTimer = setTimeout(() => loadShared(true), 250)
})

const allSelected = computed(
  () => shared.value.length > 0 && shared.value.every((c) => selectedIds.value.has(c.id)),
)

const toggleAll = (v: boolean) => {
  const next = new Set<string>()
  if (v) shared.value.forEach((c) => next.add(c.id))
  selectedIds.value = next
}

const toggleOne = (id: string, checked: boolean) => {
  const next = new Set(selectedIds.value)
  if (checked) next.add(id)
  else next.delete(id)
  selectedIds.value = next
}

const onUnmountSelected = () => {
  if (selectedIds.value.size === 0) {
    toast.warning('请先勾选要卸载的通道')
    return
  }
  const ids = new Set(selectedIds.value)
  askConfirm(`确定卸载选中的 ${ids.size} 个通道吗？`, '不影响通道本身。', '卸载', async () => {
    await Promise.all(
      [...ids].map((id) => removeShareApi(props.platformId, selectedGroupId.value, id)),
    )
    toast.success('卸载成功')
    shared.value = shared.value.filter((x) => !ids.has(x.id))
    sharedTotal.value = Math.max(0, sharedTotal.value - ids.size)
    selectedIds.value = new Set()
  })
}

const onClearAll = () => {
  askConfirm('确定清空该平台的全部挂载吗？', '所有分组下的通道都将被卸载。', '全部清空', async () => {
    const res = await clearAllSharesByPlatformApi(props.platformId)
    toast.success(`已清空 ${res.data.cleared} 条`)
    shared.value = []
    sharedTotal.value = 0
    selectedIds.value = new Set()
  })
}

const onPushCatalog = async () => {
  await pushCatalogApi(props.platformId)
  toast.success('已触发推送')
}

/* ---------------- 通道选择（覆盖面板） ---------------- */
const pickerOpen = ref(false)
const pickerItems = ref<GbDeviceChannel[]>([])
const pickerPage = ref(1)
const loadingPicker = ref(false)
const pickerKeyword = ref('')
const pickedIds = ref<Set<string>>(new Set())
const adding = ref(false)
const pickerScroller = ref<HTMLElement>()
const pickerSentinel = ref<HTMLElement>()

const loadPicker = async (reset = false) => {
  if (!selectedGroupId.value || loadingPicker.value) return
  if (reset) {
    pickerPage.value = 1
    pickerItems.value = []
  }
  loadingPicker.value = true
  try {
    const res = await getParentPlatformUnmountedChannelsApi(
      props.platformId,
      selectedGroupId.value,
      { page: pickerPage.value, pageSize: 30, keyword: pickerKeyword.value.trim() || undefined },
    )
    pickerItems.value = [...pickerItems.value, ...res.data.rows]
    if (pickerItems.value.length < res.data.total) pickerPage.value += 1
  } finally {
    loadingPicker.value = false
  }
}

const openPicker = () => {
  pickedIds.value = new Set()
  pickerKeyword.value = ''
  pickerOpen.value = true
  loadPicker(true)
}

let pkTimer: ReturnType<typeof setTimeout> | null = null
watch(pickerKeyword, () => {
  if (pkTimer) clearTimeout(pkTimer)
  pkTimer = setTimeout(() => loadPicker(true), 250)
})

const pickerAllOnPage = () =>
  pickerItems.value.length > 0 &&
  pickerItems.value.every((c) => pickedIds.value.has(c.id))

const onPickerTogglePage = (v: boolean) => {
  const next = new Set(pickedIds.value)
  pickerItems.value.forEach((c) => {
    if (v) next.add(c.id)
    else next.delete(c.id)
  })
  pickedIds.value = next
}

const onPickOne = (id: string, checked: boolean) => {
  const next = new Set(pickedIds.value)
  if (checked) next.add(id)
  else next.delete(id)
  pickedIds.value = next
}

const onConfirmPicker = async () => {
  if (pickedIds.value.size === 0) {
    toast.warning('请先勾选要挂载的通道')
    return
  }
  adding.value = true
  try {
    const res = await addSharesApi(props.platformId, selectedGroupId.value, {
      resourceIds: [...pickedIds.value],
    })
    toast.success(`挂载成功，新增 ${res.data.added} 条`)
    pickerOpen.value = false
    loadShared(true)
  } finally {
    adding.value = false
  }
}

/* ---------------- observers ---------------- */
let sharedObserver: IntersectionObserver | null = null
let pickerObserver: IntersectionObserver | null = null

const setupObservers = () => {
  sharedObserver = new IntersectionObserver(
    (entries) => {
      if (entries[0].isIntersecting) loadShared(false)
    },
    { root: sharedScroller.value, rootMargin: '60px' },
  )
  if (sharedSentinel.value) sharedObserver.observe(sharedSentinel.value)

  pickerObserver = new IntersectionObserver(
    (entries) => {
      if (entries[0].isIntersecting) loadPicker(false)
    },
    { root: pickerScroller.value, rootMargin: '60px' },
  )
  if (pickerSentinel.value) pickerObserver.observe(pickerSentinel.value)
}

onMounted(async () => {
  await loadTree()
  setupObservers()
})

onBeforeUnmount(() => {
  sharedObserver?.disconnect()
  pickerObserver?.disconnect()
  if (kwTimer) clearTimeout(kwTimer)
  if (pkTimer) clearTimeout(pkTimer)
})
</script>

<template>
  <div class="share-dialog">
    <!-- 左右分栏 -->
    <div class="share-dialog__body">
      <!-- 左：分组树 -->
      <div class="share-tree">
        <div v-if="groupFormOpen" class="share-tree__form">
          <el-input v-model="groupForm.name" maxlength="64" placeholder="分组名称" size="small" />
          <el-input v-model="groupForm.code" maxlength="20" placeholder="分组编码（20位）" size="small" />
          <p v-if="groupErrors.name" class="share-err">{{ groupErrors.name }}</p>
          <p v-if="groupErrors.code" class="share-err">{{ groupErrors.code }}</p>
          <div class="share-tree__form-actions">
            <el-button size="small" @click="groupFormOpen = false">取消</el-button>
            <el-button type="primary" size="small" :loading="groupSaving" @click="onSubmitGroup">确定</el-button>
          </div>
        </div>

        <div class="share-tree__bar">
          <span class="share-tree__bar-title">推送分组</span>
          <el-button text title="新建顶级分组" @click="onCreateGroup('0')">
            <template #icon><BaseIcon name="plus" :size="15" /></template>
          </el-button>
        </div>

        <div class="share-tree__list">
          <GroupTreeNode
            v-for="node in tree"
            :key="node.id"
            :node="node"
            :selected-id="selectedGroupId"
            :expanded="expanded"
            @select="onSelectGroup"
            @toggle="onToggle"
            @create-child="onCreateGroup"
            @edit="onEditGroup"
            @delete="onDeleteGroup"
            @clear="onClearGroup"
          />
          <div v-if="!tree.length" class="share-empty">暂无分组，点右上角新建</div>
        </div>
      </div>

      <!-- 右：通道列表 -->
      <div class="share-channels">
        <div class="share-channels__bar">
          <template v-if="selectedGroupId">
            <BaseIcon name="search" :size="14" class="share-muted" />
            <el-input v-model="keyword" placeholder="名称 / 编码" size="small" class="share-kw" />
            <span class="share-hint">共 {{ sharedTotal }} 条</span>
          </template>
          <template v-else>
            <span class="share-hint">请先在左侧选择一个推送分组</span>
          </template>
          <span class="share-spacer" />
          <el-button text title="清空平台全部挂载" @click="onClearAll">
            <template #icon><BaseIcon name="rotate-ccw" :size="15" /></template>
          </el-button>
          <el-button text title="主动推送" @click="onPushCatalog">
            <template #icon><BaseIcon name="send" :size="15" /></template>
          </el-button>
          <template v-if="selectedGroupId">
            <el-button text title="卸载选中通道" @click="onUnmountSelected">
              <template #icon><BaseIcon name="trash" :size="15" /></template>
            </el-button>
            <el-button size="small" plain @click="openPicker">
              <template #icon><BaseIcon name="plus" :size="14" /></template>
              添加
            </el-button>
          </template>
        </div>

        <div ref="sharedScroller" class="share-channels__list">
          <table v-if="selectedGroupId" class="share-table">
            <thead>
              <tr>
                <th class="share-table__check">
                  <el-checkbox
                    :model-value="allSelected"
                    @update:model-value="toggleAll($event === true)"
                  />
                </th>
                <th>通道名称</th>
                <th>国标编码</th>
                <th>推送码</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="c in shared" :key="c.id">
                <td class="share-table__check">
                  <el-checkbox
                    :model-value="selectedIds.has(c.id)"
                    @update:model-value="toggleOne(c.id, $event === true)"
                  />
                </td>
                <td :title="displayName(c)" class="share-ellipsis">{{ displayName(c) }}</td>
                <td class="share-mono">{{ c.channelId }}</td>
                <td class="share-mono">{{ c.exposedCode || '—' }}</td>
              </tr>
            </tbody>
          </table>

          <div v-if="selectedGroupId && !loadingShared && shared.length === 0" class="share-empty">
            该分组还没有挂载通道
          </div>

          <div ref="sharedSentinel" class="share-sentinel">
            <BaseIcon v-if="loadingShared && shared.length" name="refresh" :size="15" class="share-spin" />
          </div>
        </div>

        <!-- 通道选择覆盖面板 -->
        <div v-if="pickerOpen" class="share-picker">
          <div class="share-picker__bar">
            <BaseIcon name="search" :size="14" class="share-muted" />
            <el-input v-model="pickerKeyword" placeholder="名称 / 编码" size="small" class="share-kw" />
            <span class="share-spacer" />
            <el-checkbox :model-value="pickerAllOnPage()" @update:model-value="onPickerTogglePage($event === true)" />
            <span class="share-hint">本页全选</span>
          </div>

          <div ref="pickerScroller" class="share-picker__list">
            <label
              v-for="c in pickerItems"
              :key="c.id"
              class="share-picker__item"
            >
              <el-checkbox
                :model-value="pickedIds.has(c.id)"
                @update:model-value="onPickOne(c.id, $event === true)"
              />
              <span class="share-ellipsis">{{ displayName(c) }}</span>
              <span class="share-mono">{{ c.channelId }}</span>
            </label>
            <div v-if="!loadingPicker && pickerItems.length === 0" class="share-empty">
              没有可挂载的通道
            </div>
            <div ref="pickerSentinel" class="share-sentinel">
              <BaseIcon v-if="loadingPicker && pickerItems.length" name="refresh" :size="15" class="share-spin" />
            </div>
          </div>

          <div class="share-picker__foot">
            <span class="share-hint">已选 {{ pickedIds.size }} 条</span>
            <span class="share-spacer" />
            <el-button size="small" @click="pickerOpen = false">取消</el-button>
            <el-button type="primary" size="small" :loading="adding" @click="onConfirmPicker">挂载</el-button>
          </div>
        </div>
      </div>
    </div>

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
  </div>
</template>

<style scoped>
.share-dialog {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}
.share-dialog__body {
  display: flex;
  gap: 12px;
  flex: 1;
  min-height: 0;
}
.share-tree,
.share-channels {
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
}
.share-tree {
  width: 320px;
  flex-shrink: 0;
}
.share-channels {
  position: relative;
  flex: 1;
  min-width: 0;
}
.share-tree__form {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 8px;
  border-bottom: 1px solid var(--border);
}
.share-tree__form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 6px;
}
.share-err {
  margin: 0;
  font-size: 11px;
  color: var(--danger);
}
.share-tree__bar,
.share-channels__bar,
.share-picker__bar {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  flex-shrink: 0;
  padding: 0 8px;
  border-bottom: 1px solid var(--border);
}
.share-tree__bar-title {
  flex: 1;
  font-size: 12px;
  font-weight: 500;
  color: var(--text-1);
}
.share-tree__list,
.share-channels__list,
.share-picker__list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 6px;
}
.share-kw {
  width: 160px;
}
.share-spacer {
  flex: 1;
}
.share-muted,
.share-hint {
  color: var(--text-3);
  font-size: 12px;
}
.share-empty {
  padding: 36px 0;
  text-align: center;
  font-size: 12px;
  color: var(--text-3);
}
.share-sentinel {
  display: grid;
  place-items: center;
  padding: 8px;
  color: var(--text-3);
}
.share-spin {
  animation: share-spin 1s linear infinite;
}
@keyframes share-spin {
  to { transform: rotate(360deg); }
}
.share-table {
  width: 100%;
  table-layout: fixed;
  border-collapse: collapse;
  font-size: 12px;
}
.share-table th {
  position: sticky;
  top: 0;
  z-index: 1;
  background: var(--surface-2);
  color: var(--text-3);
  font-weight: 400;
  text-align: left;
  padding: 8px 10px;
}
.share-table th:nth-child(2) { width: 160px; }
.share-table th:nth-child(3) { width: 176px; }
.share-table td {
  padding: 8px 10px;
  color: var(--text-1);
  border-bottom: 1px solid var(--border-soft);
}
.share-table tbody tr:hover {
  background: var(--surface-2);
}
.share-table__check {
  width: 40px;
}
.share-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.share-mono {
  font-family: var(--font-mono);
  color: var(--text-3);
}
.share-picker {
  position: absolute;
  inset: 0;
  z-index: 10;
  display: flex;
  flex-direction: column;
  background: var(--surface);
}
.share-picker__item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: var(--radius-xs);
  font-size: 12px;
  cursor: pointer;
}
.share-picker__item:hover {
  background: var(--surface-2);
}
.share-picker__foot {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 40px;
  flex-shrink: 0;
  padding: 0 8px;
  border-top: 1px solid var(--border);
}
</style>
