/** 命令式轻量提示：桥接到模板的 toast store（ToastHost 渲染）。 */
import { useToastStore } from '@/stores/toast'

export type ToastType = 'success' | 'error' | 'warning' | 'info'

export interface ToastAction {
  label: string
  onClick: () => void
}

/** 可在组件外（如 axios 拦截器）直接调用的轻量提示 */
export const toast = {
  success: (message: string, _action?: ToastAction) => useToastStore().success(message),
  error: (message: string, _action?: ToastAction) => useToastStore().error(message),
  warning: (message: string, _action?: ToastAction) => useToastStore().warning(message),
  info: (message: string, _action?: ToastAction) => useToastStore().info(message),
}
