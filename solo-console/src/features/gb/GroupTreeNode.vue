<script setup lang="ts">
import BaseIcon from '@/components/aura/BaseIcon.vue'
import type { GbPlatformGroup } from '@/types/api'

defineOptions({ name: 'GroupTreeNode' })

const props = defineProps<{
  node: GbPlatformGroup
  selectedId: string
  expanded: Set<string>
}>()

const emit = defineEmits<{
  select: [id: string]
  toggle: [id: string]
  createChild: [parentId: string]
  edit: [node: GbPlatformGroup]
  delete: [node: GbPlatformGroup]
  clear: [node: GbPlatformGroup]
}>()

const hasChildren = () => !!props.node.children?.length
const isOpen = () => props.expanded.has(props.node.id)
const isSelected = () => props.selectedId === props.node.id
</script>

<template>
  <div>
    <div
      class="tree-node"
      :class="isSelected() ? 'is-selected' : ''"
      @click="emit('select', node.id)"
    >
      <button
        type="button"
        class="tree-node__toggle"
        @click.stop="hasChildren() && emit('toggle', node.id)"
      >
        <BaseIcon
          name="chevron-right"
          :size="12"
          :class="isOpen() ? 'is-open' : ''"
        />
      </button>
      <BaseIcon name="folder" :size="14" class="tree-node__folder" />
      <span class="tree-node__name">{{ node.name }}</span>
      <span class="tree-node__code">{{ node.code }}</span>
      <span class="tree-node__ops">
        <button type="button" title="新建子分组" @click.stop="emit('createChild', node.id)">
          <BaseIcon name="plus" :size="12" />
        </button>
        <button type="button" title="编辑" @click.stop="emit('edit', node)">
          <BaseIcon name="edit" :size="12" />
        </button>
        <button type="button" title="清空本组挂载" @click.stop="emit('clear', node)">
          <BaseIcon name="rotate-ccw" :size="12" />
        </button>
        <button type="button" title="删除分组" class="is-danger" @click.stop="emit('delete', node)">
          <BaseIcon name="trash" :size="12" />
        </button>
      </span>
    </div>
    <div v-if="isOpen() && hasChildren()" class="tree-node__children">
      <GroupTreeNode
        v-for="child in node.children"
        :key="child.id"
        :node="child"
        :selected-id="selectedId"
        :expanded="expanded"
        @select="emit('select', $event)"
        @toggle="emit('toggle', $event)"
        @create-child="emit('createChild', $event)"
        @edit="emit('edit', $event)"
        @delete="emit('delete', $event)"
        @clear="emit('clear', $event)"
      />
    </div>
  </div>
</template>

<style scoped>
.tree-node {
  display: flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 6px;
  border-radius: var(--radius-xs);
  font-size: 12px;
  color: var(--text-1);
  cursor: pointer;
}
.tree-node:hover {
  background: var(--surface-3);
}
.tree-node.is-selected {
  background: var(--primary-soft);
}
.tree-node__toggle,
.tree-node__ops button {
  display: grid;
  place-items: center;
  width: 16px;
  height: 16px;
  border-radius: 3px;
  color: var(--text-3);
}
.tree-node__toggle :deep(.is-open) {
  transform: rotate(90deg);
}
.tree-node__folder {
  flex-shrink: 0;
  color: var(--warning);
}
.tree-node__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tree-node__code {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-3);
}
.tree-node__ops {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
  opacity: 0;
}
.tree-node:hover .tree-node__ops {
  opacity: 1;
}
.tree-node__ops button:hover {
  background: var(--surface-2);
  color: var(--text-1);
}
.tree-node__ops button.is-danger:hover {
  color: var(--danger);
}
.tree-node__children {
  padding-left: 16px;
}
</style>
