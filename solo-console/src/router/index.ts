import { createRouter, createWebHistory, type RouteRecordRaw, type Router } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useTabsStore } from '@/stores/tabs'

let router: Router
const APP_TITLE = 'Solo 视频管理平台'

/** 静态路由：solo 无后端菜单体系，页面在 views/ 下按路径组织 */
const routes: RouteRecordRaw[] = [
  { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { title: '登录' } },
  { path: '/403', name: 'forbidden', component: () => import('@/views/ForbiddenView.vue'), meta: { title: '无权访问' } },
  { path: '/404', name: 'not-found-page', component: () => import('@/views/NotFoundView.vue'), meta: { title: '页面未找到' } },
  {
    path: '/',
    name: 'workspace',
    component: () => import('@/layouts/aura/AppLayout.vue'),
    children: [
      { path: '', name: 'home', component: () => import('@/views/HomeView.vue'), meta: { title: '概览' } },
      { path: '/profile', name: 'profile', component: () => import('@/views/ProfileView.vue'), meta: { title: '个人中心' } },

      { path: '/gb28181/device', name: 'gb-device', component: () => import('@/views/gb28181/device/index.vue'), meta: { title: '设备管理' } },
      { path: '/gb28181/device-channel', name: 'gb-channel', component: () => import('@/views/gb28181/device-channel/index.vue'), meta: { title: '通道管理' } },
      { path: '/gb28181/platform', name: 'gb-platform', component: () => import('@/views/gb28181/platform/index.vue'), meta: { title: '级联平台' } },
      { path: '/gb28181/alarm', name: 'gb-alarm', component: () => import('@/views/gb28181/alarm/index.vue'), meta: { title: '报警中心' } },
      { path: '/gb28181/position', name: 'gb-position', component: () => import('@/views/gb28181/position/index.vue'), meta: { title: '移动轨迹' } },
      { path: '/gb28181/cloud-record', name: 'gb-cloud-record', component: () => import('@/views/gb28181/cloud-record/index.vue'), meta: { title: '云端录像' } },
      { path: '/gb28181/broadcast', name: 'gb-broadcast', component: () => import('@/views/gb28181/broadcast/index.vue'), meta: { title: '语音广播' } },
      { path: '/gb28181/view-record', name: 'gb-view-record', component: () => import('@/views/gb28181/view-record/index.vue'), meta: { title: '观看记录' } },

      { path: '/onvif/device', name: 'onvif-device', component: () => import('@/views/onvif/device/index.vue'), meta: { title: 'ONVIF设备管理' } },

      { path: '/media/server', name: 'media-server', component: () => import('@/views/media/server/index.vue'), meta: { title: '节点管理' } },
      { path: '/media/stream-proxy', name: 'media-stream-proxy', component: () => import('@/views/media/stream-proxy/index.vue'), meta: { title: '拉流代理' } },
      { path: '/media/stream-push', name: 'media-stream-push', component: () => import('@/views/media/stream-push/index.vue'), meta: { title: '推流管理' } },

      { path: '/openapi/app', name: 'openapi-app', component: () => import('@/views/openapi/app/index.vue'), meta: { title: '应用管理' } },
      { path: '/openapi/log', name: 'openapi-log', component: () => import('@/views/openapi/log/index.vue'), meta: { title: '调用日志' } },

      { path: '/system/user', name: 'system-user', component: () => import('@/views/system/user/index.vue'), meta: { title: '用户管理' } },
    ],
  },
  { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/views/NotFoundView.vue'), meta: { title: '页面未找到' } },
]

router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  if (!auth.isLogin) {
    useTabsStore().reset()
    return to.name === 'login' ? true : { name: 'login', query: { redirect: to.fullPath } }
  }

  if (!auth.user) {
    try {
      await auth.loadProfile()
    } catch {
      auth.logout()
      return { name: 'login' }
    }
  }

  if (to.name === 'login') return { name: 'home' }
  return true
})

router.afterEach((to, _from, failure) => {
  if (failure) return

  const { title } = to.meta
  document.title = typeof title === 'string' && title ? title : APP_TITLE
})

export default router
