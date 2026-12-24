<script setup lang="ts">
import { computed, ref } from 'vue'
import type { DropdownInstance } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { useTabsStore, type CloseScope, type TabItem } from '@/stores/tabs'
import { staticNavModules, homeModule } from '@/app/nav'
import DynamicIcon from '@/features/icon/DynamicIcon.vue'
import BaseIcon from '@/components/aura/BaseIcon.vue'

const emit = defineEmits<{ refresh: [] }>()
const route = useRoute()
const router = useRouter()
const tabs = useTabsStore()
const menus = ref<DropdownInstance[]>([])
const closeMenus = () => menus.value.forEach(menu => menu.handleClose())

// 标签图标取导航配置里的页面图标，未匹配时回退到默认文件图标
const iconMap = computed(() => {
  const map = new Map<string, string>()
  const modules = [homeModule, ...staticNavModules]
  for (const module of modules) {
    for (const item of module.items) map.set(item.path, item.icon)
  }
  return map
})

const iconOf = (tab: TabItem) => iconMap.value.get(tab.path) || 'IconFileText'

const activate = (tab: TabItem) => {
  if (route.path !== tab.path) void router.push(tab.path)
}

const closeTab = (tab: TabItem) => {
  const next = tabs.close(tab.path, route.path)
  if (next) void router.push(next.path)
}

const groups = [
  { key: 'left', label: '关闭左侧', icon: 'arrow-left' },
  { key: 'right', label: '关闭右侧', icon: 'arrow-right' },
  { key: 'others', label: '关闭其他', icon: 'layers' },
  { key: 'all', label: '关闭全部', icon: 'close' },
] as const

const runAction = (tab: TabItem, command: 'refresh' | 'close' | CloseScope) => {
  if (command === 'refresh') {
    if (route.path === tab.path) emit('refresh')
    else activate(tab)
    return
  }
  if (command === 'close') return closeTab(tab)
  const next = tabs.closeGroup(tab.path, command, route.path)
  if (next) void router.push(next.path)
}
</script>

<template>
  <div class="tabs-bar">
    <div
      class="tabs-scroll"
      role="tablist"
      aria-label="已打开的页面"
      @contextmenu.capture="closeMenus"
      @scroll="closeMenus"
      @click="closeMenus"
    >
      <el-dropdown
        v-for="tab in tabs.visited"
        :key="tab.path"
        ref="menus"
        trigger="contextmenu"
        placement="bottom-start"
        :trigger-keys="['ContextMenu']"
        :persistent="false"
        :show-arrow="false"
        @command="runAction(tab, $event)"
      >
        <div
          class="tab"
          :class="{ 'is-active': route.path === tab.path }"
          role="tab"
          :aria-selected="route.path === tab.path"
          tabindex="0"
          @click="activate(tab)"
          @keydown.enter.self="activate(tab)"
          @auxclick.middle.prevent="closeTab(tab)"
        >
          <span class="tab__icon"><DynamicIcon :name="iconOf(tab)" :size="14" /></span>
          <span class="tab__title">{{ tab.title }}</span>
          <button
            v-if="!tab.affix"
            type="button"
            class="tab__close"
            :aria-label="`关闭 ${tab.title}`"
            @click.stop="closeTab(tab)"
          >
            <BaseIcon name="close" :size="11" :stroke-width="2.2" />
          </button>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="refresh">
              <BaseIcon name="refresh" :size="15" />刷新页面
            </el-dropdown-item>
            <el-dropdown-item command="close" :disabled="tab.affix">
              <BaseIcon name="close" :size="15" />关闭当前
            </el-dropdown-item>
            <el-dropdown-item
              v-for="item in groups"
              :key="item.key"
              :command="item.key"
              :disabled="!tabs.targets(tab.path, item.key).length"
              :divided="item.key === 'left' || item.key === 'all'"
            >
              <BaseIcon :name="item.icon" :size="15" />{{ item.label }}
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </div>
</template>

<style scoped>
.tabs-bar {
  display: flex;
  align-items: center;
  height: var(--tabs-height);
  padding: 0 20px;
  flex-shrink: 0;
  background: var(--topbar-bg);
  border-bottom: 1px solid var(--border);
  transition: background-color 0.25s ease, border-color 0.25s ease;
}

.tabs-scroll {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.tabs-scroll::-webkit-scrollbar {
  display: none;
}

.tab {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 26px;
  padding: 0 8px 0 8px;
  border: 1px solid var(--border);
  border-radius: var(--radius-xs);
  font-size: 12.5px;
  color: var(--text-2);
  background: var(--surface);
  white-space: nowrap;
  cursor: pointer;
  user-select: none;
  transition: color 0.16s ease, background-color 0.16s ease, border-color 0.16s ease;
}

.tab:hover {
  color: var(--text-1);
  border-color: var(--border-strong);
}

.tab.is-active {
  color: var(--primary);
  background: var(--primary-soft);
  border-color: rgba(var(--primary-rgb), 0.32);
}

.tab__icon {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  color: var(--text-3);
}

.tab:hover .tab__icon {
  color: var(--text-2);
}

.tab.is-active .tab__icon {
  color: var(--primary);
}

.tab__close {
  display: grid;
  place-items: center;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  color: var(--text-3);
  transition: background-color 0.16s ease, color 0.16s ease;
}

.tab__close:hover {
  color: #fff;
  background: var(--primary);
}

.tab.is-active .tab__close:hover {
  color: #fff;
  background: var(--primary);
}

@media (max-width: 1023px) {
  .tabs-bar {
    padding: 0 12px;
  }
}
</style>
