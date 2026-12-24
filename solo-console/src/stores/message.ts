import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import type { SysMessage } from '@/types/api'

/**
 * 模板顶栏的消息中心 store 的 no-op 适配层。
 * solo 后端暂无消息中心 API，保持导出结构一致以复用模板顶栏，待后端补齐后接入。
 */
export const useMessageStore = defineStore('message', () => {
  const messages = ref<SysMessage[]>([])
  const unreadCount = ref(0)
  const isInitialized = ref(false)

  const badgeCount = computed(() => (unreadCount.value > 99 ? '99+' : unreadCount.value > 0 ? String(unreadCount.value) : ''))

  const refresh = async () => {
    /* solo 暂无消息 API，保持空实现 */
  }

  const init = () => {
    isInitialized.value = true
  }

  const clear = () => {
    isInitialized.value = false
    messages.value = []
    unreadCount.value = 0
  }

  const markRead = async (_id: string | number) => {
    /* no-op */
  }

  const markAllRead = async () => {
    /* no-op */
  }

  const onNewMessage = (_data: unknown) => {
    /* no-op */
  }

  return { messages, unreadCount, isInitialized, badgeCount, refresh, init, clear, markRead, markAllRead, onNewMessage }
})
