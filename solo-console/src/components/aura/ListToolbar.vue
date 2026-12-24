<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import BaseIcon from './BaseIcon.vue'

interface ToolbarAction {
  key: string
  label: string
  icon?: string
  tone?: 'primary' | 'default' | 'danger'
  disabled?: boolean
  loading?: boolean
}

const props = withDefaults(
  defineProps<{
    actions?: ToolbarAction[]
    more?: ToolbarAction[]
    maxVisible?: number
    moreLabel?: string
    label?: string
  }>(),
  { actions: () => [], more: () => [], maxVisible: 4, moreLabel: '更多', label: '列表操作' },
)

const emit = defineEmits<{ action: [key: string] }>()

const rootRef = ref<HTMLElement | null>(null)
const open = ref(false)

const visibleActions = computed(() => props.actions.slice(0, Math.max(0, props.maxVisible)))
const overflowActions = computed(() => [
  ...props.actions.slice(Math.max(0, props.maxVisible)),
  ...props.more,
])

function run(action: ToolbarAction) {
  if (!action || action.disabled || action.loading) return
  open.value = false
  emit('action', action.key)
}

function onDocMousedown(event: MouseEvent) {
  if (rootRef.value && !rootRef.value.contains(event.target as Node)) open.value = false
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') open.value = false
}

onMounted(() => {
  document.addEventListener('mousedown', onDocMousedown)
  window.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onDocMousedown)
  window.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <div ref="rootRef" class="list-toolbar">
    <div class="list-toolbar__left">
      <div class="action-group" role="toolbar" :aria-label="label">
        <el-button
          v-for="action in visibleActions"
          :key="action.key"
          native-type="button"
          class="tool-btn"
          :type="action.tone || 'default'"
          plain
          :loading="action.loading"
          :disabled="action.disabled"
          @click="run(action)"
        >
          <template v-if="action.icon" #icon><BaseIcon :name="action.icon" :size="15" /></template>
          {{ action.label }}
        </el-button>

        <div v-if="overflowActions.length" class="tool-more">
          <el-button
            native-type="button"
            class="tool-btn tool-btn--more"
            :class="{ 'is-open': open }"
            aria-haspopup="menu"
            :aria-expanded="open"
            @click="open = !open"
          >
            {{ moreLabel }}
            <BaseIcon name="chevron-down" :size="14" class="tool-more__arrow" />
          </el-button>

          <Transition name="tool-pop">
            <div v-if="open" class="tool-more__menu" role="menu">
              <el-button
                v-for="action in overflowActions"
                :key="action.key"
                native-type="button"
                class="tool-more__item"
                text
                :type="action.tone || 'default'"
                :loading="action.loading"
                role="menuitem"
                :disabled="action.disabled"
                @click="run(action)"
              >
                <template v-if="action.icon" #icon><BaseIcon :name="action.icon" :size="15" /></template>
                {{ action.label }}
              </el-button>
            </div>
          </Transition>
        </div>
      </div>
    </div>

    <div v-if="$slots.default" class="list-toolbar__right">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.list-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
  flex-wrap: wrap;
  width: 100%;
  flex: 0 0 auto;
  padding: 20px 20px 12px;
  /* 与下方表格卡片拼成一张卡片 */
  margin-bottom: -12px;
  background: var(--surface);
  border: 1px solid var(--border);
  border-bottom: 0;
  border-radius: var(--radius-md) var(--radius-md) 0 0;
  box-shadow: var(--shadow-sm);
  box-sizing: border-box;
}

.list-toolbar__left {
  display: flex;
  align-items: center;
  gap: 10px 12px;
  flex-wrap: wrap;
  min-width: 0;
}

.action-group {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.list-toolbar__right {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  flex-wrap: wrap;
  flex-shrink: 0;
  min-height: 28px;
  padding: 4px 10px;
  border-radius: var(--radius-xs);
  background: var(--surface-2);
  color: var(--text-3);
}

.tool-more__arrow {
  transition: transform 0.22s var(--ease);
}

.tool-btn--more.is-open .tool-more__arrow {
  transform: rotate(180deg);
}

/* More menu */
.tool-more {
  position: relative;
}

.tool-more__menu {
  position: absolute;
  top: calc(100% + 8px);
  left: 0;
  z-index: 70;
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 168px;
  padding: 4px;
  border-radius: var(--radius-sm);
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-lg);
}

.tool-pop-enter-active,
.tool-pop-leave-active {
  transition: opacity 0.16s ease, transform 0.2s var(--ease);
}

.tool-pop-enter-from,
.tool-pop-leave-to {
  opacity: 0;
  transform: translateY(-3px);
}

@media (max-width: 640px) {
  .list-toolbar__left {
    width: 100%;
  }

  .action-group {
    gap: 8px 6px;
  }

  .list-toolbar__right {
    width: auto;
    margin-left: auto;
    justify-content: flex-end;
  }
}
</style>
