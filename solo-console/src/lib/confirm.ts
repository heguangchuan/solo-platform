import { ElMessageBox } from 'element-plus'

export interface ConfirmOptions {
  title: string
  description?: string
  confirmText?: string
  cancelText?: string
  danger?: boolean
}

/** 命令式确认弹窗：桥接到 Element Plus MessageBox，返回是否确认。 */
export const confirm = (options: ConfirmOptions): Promise<boolean> => {
  return ElMessageBox.confirm(options.description || '', options.title, {
    confirmButtonText: options.confirmText || '确定',
    cancelButtonText: options.cancelText || '取消',
    type: options.danger ? 'warning' : 'info',
    draggable: true,
  })
    .then(() => true)
    .catch(() => false)
}
