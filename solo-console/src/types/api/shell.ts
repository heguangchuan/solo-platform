/**
 * matrix 模板骨架所需的类型（认证 / 菜单 / 消息）。
 * solo 业务类型见同目录各文件（gb28181 / media / onvif / openapi / home / user）。
 */
import type { LoginResponse, UserInfoVO } from './auth'

/** 双 token 登录响应（solo 后端 LoginResponse 与模板契约一致） */
export type TokenPair = LoginResponse

/** 当前登录用户档案 */
export type UserProfile = UserInfoVO

/** 后端菜单节点（solo 无后端菜单体系，仅为模板兼容保留） */
export interface UserMenu {
  id?: number | string
  permissionName: string
  url?: string
  icon?: string
  children?: UserMenu[]
}

/** 顶栏消息中心消息（solo 暂无消息 API，为模板兼容保留） */
export interface SysMessage {
  id: string | number
  username: string
  title: string
  content: string
  type: 'SYSTEM' | 'NOTICE' | 'REMINDER' | 'BROADCAST' | 'DEVICE_ALARM'
  level: 'INFO' | 'IMPORTANT' | 'WARNING' | 'ERROR'
  readFlag: number
  route?: string
  createTime: string
}
