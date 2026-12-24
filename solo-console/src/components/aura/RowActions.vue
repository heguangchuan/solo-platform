<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import BaseIcon from './BaseIcon.vue'

interface RowAction {
  key: string
  label: string
  icon: string
  tone?: 'primary' | 'success' | 'warning' | 'danger' | 'default'
  disabled?: boolean
  title?: string
}

const props = withDefaults(
  defineProps<{
    actions?: RowAction[]
    max?: number
  }>(),
  { actions: () => [], max: 3 },
)

const emit = defineEmits<{ action: [key: string] }>()

const rootRef = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLElement | null>(null)
const menuRef = ref<HTMLElement | null>(null)
const open = ref(false)
const menuStyle = ref<Record<string, string>>({})

const limit = computed(() => Math.max(1, props.max))
const collapsed = computed(() => props.actions.length > limit.value)
const visibleActions = computed(() =>
  collapsed.value ? props.actions.slice(0, limit.value - 1) : props.actions,
)
const overflowActions = computed(() =>
  collapsed.value ? props.actions.slice(limit.value - 1) : [],
)

function labelOf(action: RowAction) {
  return action.title || action.label
}

function placeMenu() {
  const trigger = triggerRef.value?.getBoundingClientRect()
  if (!trigger) return
  const menu = menuRef.value
  const menuWidth = menu?.offsetWidth || 150
  const menuHeight = menu?.offsetHeight || overflowActions.value.length * 36 + 12
  const gap = 6

  const spaceBelow = window.innerHeight - trigger.bottom - gap
  const spaceAbove = trigger.top - gap
  const top =
    spaceBelow >= menuHeight || spaceBelow >= spaceAbove
      ? Math.min(trigger.bottom + gap, window.innerHeight - menuHeight - 8)
      : Math.max(8, trigger.top - gap - menuHeight)
  const left = Math.max(8, Math.min(trigger.right - menuWidth, window.innerWidth - menuWidth - 8))

  menuStyle.value = { top: `${Math.round(top)}px`, left: `${Math.round(left)}px` }
}

function toggle() {
  if (!overflowActions.value.length) return
  open.value = !open.value
  if (open.value) {
    placeMenu()
    nextTick(placeMenu)
  }
}

function run(action: RowAction) {
  if (!action || action.disabled) return
  open.value = false
  emit('action', action.key)
}

function onDocMousedown(event: MouseEvent) {
  if (!open.value) return
  const target = event.target as Node
  if (rootRef.value?.contains(target) || menuRef.value?.contains(target)) return
  open.value = false
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && open.value) open.value = false
}

function closeMenu() {
  if (open.value) open.value = false
}

onMounted(() => {
  document.addEventListener('mousedown', onDocMousedown)
  window.addEventListener('keydown', onKeydown)
  window.addEventListener('resize', closeMenu)
  window.addEventListener('scroll', closeMenu, true)
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onDocMousedown)
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('resize', closeMenu)
  window.removeEventListener('scroll', closeMenu, true)
})
</script>

<template>
  <div ref="rootRef" class="row-actions">
    <el-button
      v-for="action in visibleActions"
      :key="action.key"
      native-type="button"
      class="row-act"
      :type="action.tone || 'default'"
      plain
      :disabled="action.disabled"
      :title="labelOf(action)"
      :aria-label="labelOf(action)"
      @click="run(action)"
    >
      <template #icon><BaseIcon :name="action.icon" :size="15" /></template>
    </el-button>

    <div v-if="collapsed" ref="triggerRef" class="row-more">
      <el-button
        native-type="button"
        class="row-act row-act--more"
        type="primary"
        plain
        :class="{ 'is-open': open }"
        title="更多操作"
        aria-label="更多操作"
        aria-haspopup="menu"
        :aria-expanded="open"
        @click="toggle"
      >
        <template #icon><BaseIcon name="more" :size="16" /></template>
      </el-button>
    </div>

    <Teleport to="body">
      <Transition name="row-pop">
        <div v-if="open" ref="menuRef" class="row-menu" role="menu" :style="menuStyle">
          <el-button
            v-for="action in overflowActions"
            :key="action.key"
            native-type="button"
            class="row-menu__item"
            text
            :type="action.tone || 'default'"
            role="menuitem"
            :disabled="action.disabled"
            @click="run(action)"
          >
            <template #icon><BaseIcon :name="action.icon" :size="14" /></template>
            {{ action.label }}
          </el-button>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>

<style scoped>
.row-actions {
  display: inline-flex;
  align-items: center;
  justify-content: flex-start;
  gap: 8px;
  vertical-align: middle;
}

.row-more {
  position: relative;
  display: inline-flex;
}

/* 更多菜单：挂载到 body，按触发按钮定位（避免被表格滚动容器裁切） */
.row-menu {
  position: fixed;
  z-index: 2600;
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 148px;
  padding: 4px;
  border-radius: var(--radius-sm);
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-lg);
}

.row-pop-enter-active,
.row-pop-leave-active {
  transition: opacity 0.14s ease, transform 0.18s var(--ease);
}

.row-pop-enter-from,
.row-pop-leave-to {
  opacity: 0;
  transform: translateY(-3px);
}
</style>
