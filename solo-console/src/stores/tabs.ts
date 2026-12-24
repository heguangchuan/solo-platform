import { defineStore } from 'pinia'
import { ref } from 'vue'
import type { RouteLocationNormalizedLoaded } from 'vue-router'

export interface TabItem {
  path: string
  title: string
  icon?: string
  group?: string
  affix?: boolean
}

export type CloseScope = 'left' | 'right' | 'others' | 'all'

const HOME_TAB: TabItem = { path: '/', title: '概览', icon: 'dashboard', affix: true }

/** 模板自带的标签页 store：tabs.visit(route) 采集路由，AppTabs 消费 visited。 */
export const useTabsStore = defineStore('tabs', () => {
  const visited = ref<TabItem[]>([{ ...HOME_TAB }])

  function visit(route: RouteLocationNormalizedLoaded) {
    const title = route.meta?.title
    if (!title || typeof title !== 'string') return
    if (visited.value.some((tab) => tab.path === route.path)) return
    visited.value.push({
      path: route.path,
      title,
      icon: (route.meta?.icon as string) || 'file-text',
      group: (route.meta?.group as string) || '',
      affix: Boolean(route.meta?.affix),
    })
  }

  /** 关闭标签，返回接下来应该激活的标签（若关闭的不是当前页则返回 null） */
  function close(path: string, activePath: string): TabItem | null {
    const index = visited.value.findIndex((tab) => tab.path === path)
    if (index === -1 || visited.value[index].affix) return null
    visited.value.splice(index, 1)
    if (path !== activePath) return null
    return visited.value[Math.min(index, visited.value.length - 1)] || { ...HOME_TAB }
  }

  const targets = (path: string, scope: CloseScope) => {
    const index = visited.value.findIndex(tab => tab.path === path)
    if (index < 0) return []
    return visited.value.filter((tab, i) => {
      if (tab.affix) return false
      if (scope === 'left') return i < index
      if (scope === 'right') return i > index
      if (scope === 'others') return i !== index
      return scope === 'all'
    })
  }

  const closeGroup = (path: string, scope: CloseScope, activePath: string) => {
    const removed = new Set(targets(path, scope))
    visited.value = visited.value.filter(tab => !removed.has(tab))
    if (visited.value.some(tab => tab.path === activePath)) return null
    return visited.value.find(tab => tab.path === path) ?? visited.value[0]
  }

  function reset() {
    visited.value = [{ ...HOME_TAB }]
  }

  return { visited, visit, close, targets, closeGroup, reset }
})
