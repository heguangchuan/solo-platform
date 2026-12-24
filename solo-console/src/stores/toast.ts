import { ref } from 'vue'
import { defineStore } from 'pinia'

export type ToastType = 'success' | 'info' | 'warning' | 'error'

export interface ToastItem {
  id: number
  type: ToastType
  title: string
  message: string
  onClick?: () => void
}

interface ToastOptions {
  type?: ToastType
  title?: string
  message?: string
  duration?: number
  onClick?: () => void
}

let seed = 0

export const useToastStore = defineStore('toast', () => {
  const items = ref<ToastItem[]>([])
  const timers = new Map<number, ReturnType<typeof setTimeout>>()

  function remove(id: number) {
    items.value = items.value.filter((item) => item.id !== id)
    const timer = timers.get(id)
    if (timer) {
      clearTimeout(timer)
      timers.delete(id)
    }
  }

  function push({ type = 'success', title = '', message = '', duration = 3400, onClick }: ToastOptions) {
    const id = ++seed
    items.value.push({ id, type, title, message, onClick })
    if (items.value.length > 4) remove(items.value[0].id)
    if (duration > 0) timers.set(id, setTimeout(() => remove(id), duration))
    return id
  }

  const success = (title: string, message = '', duration?: number) =>
    push({ type: 'success', title, message, duration })
  const info = (title: string, message = '', duration?: number) =>
    push({ type: 'info', title, message, duration })
  const warning = (title: string, message = '', duration?: number) =>
    push({ type: 'warning', title, message, duration })
  const error = (title: string, message = '', duration?: number) =>
    push({ type: 'error', title, message, duration })

  return { items, push, remove, success, info, warning, error }
})
