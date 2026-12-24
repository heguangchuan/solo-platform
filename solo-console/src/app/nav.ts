import type { UserMenu } from '@/types/api'

export interface NavItem {
  path: string
  label: string
  icon: string
}

export interface NavModule {
  id: string
  label: string
  icon: string
  items: NavItem[]
}

/** 固定在首位的工作台模块，独立于菜单配置 */
export const homeModule: NavModule = {
  id: 'home',
  label: '工作台',
  icon: 'IconLayoutDashboard',
  items: [
    { path: '/', label: '概览', icon: 'IconLayoutDashboard' },
    { path: '/profile', label: '个人中心', icon: 'IconUser' },
  ],
}

/**
 * solo 无后端菜单体系，导航为静态配置（沿用 matrix 模板的 NavModule 结构，
 * 图标名由 DynamicIcon 按名称从 @tabler/icons-vue 动态解析）。
 */
export const staticNavModules: NavModule[] = [
  {
    id: 'gb28181',
    label: '国标管理',
    icon: 'IconDeviceCctv',
    items: [
      { path: '/gb28181/device', label: '设备管理', icon: 'IconDeviceCctv' },
      { path: '/gb28181/device-channel', label: '通道管理', icon: 'IconList' },
      { path: '/gb28181/platform', label: '级联平台', icon: 'IconShare2' },
      { path: '/gb28181/alarm', label: '报警中心', icon: 'IconBellPlus' },
      { path: '/gb28181/position', label: '移动轨迹', icon: 'IconRoute' },
      { path: '/gb28181/cloud-record', label: '云端录像', icon: 'IconMovie' },
      { path: '/gb28181/broadcast', label: '语音广播', icon: 'IconSpeakerphone' },
      { path: '/gb28181/view-record', label: '观看记录', icon: 'IconEye' },
    ],
  },
  {
    id: 'onvif',
    label: 'ONVIF管理',
    icon: 'IconCamera',
    items: [{ path: '/onvif/device', label: '设备管理', icon: 'IconCamera' }],
  },
  {
    id: 'media',
    label: '流媒体管理',
    icon: 'IconServer2',
    items: [
      { path: '/media/server', label: '节点管理', icon: 'IconServer2' },
      { path: '/media/stream-proxy', label: '拉流代理', icon: 'IconShare' },
      { path: '/media/stream-push', label: '推流管理', icon: 'IconUpload' },
    ],
  },
  {
    id: 'openapi',
    label: '开放平台管理',
    icon: 'IconPlugConnected',
    items: [
      { path: '/openapi/app', label: '应用管理', icon: 'IconPlugConnected' },
      { path: '/openapi/log', label: '调用日志', icon: 'IconFileText' },
    ],
  },
  {
    id: 'system',
    label: '系统管理',
    icon: 'IconUsers',
    items: [{ path: '/system/user', label: '用户管理', icon: 'IconUsers' }],
  },
]

/** 兼容 matrix 模板侧栏/顶栏的取数方式：忽略后端菜单，返回静态导航 */
export function buildNavFromMenus(_menus?: UserMenu[]): NavModule[] {
  return staticNavModules
}
