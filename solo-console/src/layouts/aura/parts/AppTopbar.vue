<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { useAuthStore } from '@/stores/auth'
import { useMessageStore } from '@/stores/message'
import { useToastStore } from '@/stores/toast'
import { useTabsStore } from '@/stores/tabs'
import { staticNavModules, homeModule, type NavModule } from '@/app/nav'
import type { SysMessage } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import DynamicIcon from '@/features/icon/DynamicIcon.vue'
import UserAvatar from '@/components/aura/UserAvatar.vue'
import ThemeSettingsPanel from '@/components/aura/ThemeSettingsPanel.vue'

const app = useAppStore()
const auth = useAuthStore()
const message = useMessageStore()
const toast = useToastStore()
const tabs = useTabsStore()
const route = useRoute()
const router = useRouter()

interface NoticeItem {
  id: string | number
  title: string
  desc: string
  time: string
  icon: string
  tone: string
  unread: boolean
  route?: string
}

const notifRef = ref<HTMLElement | null>(null)
const notifOpen = ref(false)

const userRef = ref<HTMLElement | null>(null)
const userOpen = ref(false)

const settingsRef = ref<HTMLElement | null>(null)
const settingsOpen = ref(false)

const modules = computed(() => [homeModule, ...staticNavModules])

// 顶部 / 混合 / 侧边栏布局使用通栏顶栏，品牌放在顶栏左侧
const showBrand = computed(() => ['top', 'mixed', 'sidebar'].includes(app.menuLayout))
const showModuleNav = computed(() => ['top', 'mixed'].includes(app.menuLayout))
const sidebarHidden = computed(() => (app.menuLayout === 'dual' ? app.dualAutoHide : app.sidebarCollapsed))

// 顶栏模块导航与侧栏共享当前模块
const activeModuleId = computed(() => {
  const key = app.activeModuleKey
  if (key && modules.value.some((module) => module.id === key)) return key
  return modules.value[0]?.id ?? homeModule.id
})

watch(
  () => route.path,
  (path) => {
    const matched = modules.value.find((module) => module.items.some((item) => item.path === path))
    if (matched) app.setActiveModuleKey(matched.id)
  },
  { immediate: true },
)

function selectModule(module: NavModule) {
  const first = module.items[0]
  if (!first) return
  if (app.menuLayout === 'mixed') app.setActiveModuleKey(module.id)
  void router.push(first.path)
}

// ---------- 顶栏模块过多时折叠进「更多」 ----------
const navRef = ref<HTMLElement | null>(null)
const measureRef = ref<HTMLElement | null>(null)
const moreRef = ref<HTMLElement | null>(null)
const visibleCount = ref(999)
const overflowOpen = ref(false)
const overflowGroup = ref('')
let navObserver: ResizeObserver | null = null

const overflowItems = computed(() => modules.value.slice(visibleCount.value))

function measureNav() {
  if (!showModuleNav.value || !navRef.value || !measureRef.value) {
    visibleCount.value = 999
    return
  }
  const widths = [...measureRef.value.children].map((el) => el.getBoundingClientRect().width)
  const total = widths.length
  const available = navRef.value.clientWidth
  const gap = 4
  const moreWidth = 38
  let used = 0
  let count = 0
  for (let i = 0; i < total; i++) {
    const need = used + widths[i] + (i > 0 ? gap : 0)
    const rest = total - i - 1
    if (rest === 0 ? need <= available : need + gap + moreWidth <= available) {
      used = need
      count = i + 1
    } else {
      break
    }
  }
  visibleCount.value = count === total ? total : count
}

function setupNavObserver() {
  if (navObserver) {
    navObserver.disconnect()
    navObserver = null
  }
  if (navRef.value && window.ResizeObserver) {
    navObserver = new ResizeObserver(() => measureNav())
    navObserver.observe(navRef.value)
  }
  nextTick(measureNav)
}

function toggleOverflow() {
  overflowOpen.value = !overflowOpen.value
  if (!overflowOpen.value) overflowGroup.value = ''
}

function closeOverflow() {
  overflowOpen.value = false
  overflowGroup.value = ''
}

function onOverflowModuleClick(module: NavModule) {
  if (app.menuLayout === 'mixed') {
    selectModule(module)
    closeOverflow()
    return
  }
  // 顶部布局：带子菜单的模块在「更多」面板内展开子项
  if (module.items.length > 1) {
    overflowGroup.value = overflowGroup.value === module.id ? '' : module.id
  } else {
    void router.push(module.items[0].path)
    closeOverflow()
  }
}

watch(showModuleNav, (visible) => {
  if (visible) setupNavObserver()
  else {
    visibleCount.value = 999
    closeOverflow()
  }
})

watch(
  () => [app.menuLayout, modules.value.map((module) => module.label).join('|')],
  () => nextTick(measureNav),
)

watch(
  () => route.path,
  () => closeOverflow(),
)

const crumbs = computed(() => {
  const list: Array<{ title: string; path: string | null }> = [{ title: '概览', path: '/' }]
  if (route.path === '/') return list
  const group = modules.value.find((module) => module.items.some((item) => item.path === route.path))
  if (group && group.label !== '工作台') list.push({ title: group.label, path: null })
  list.push({ title: (route.meta?.title as string) || '', path: null })
  return list
})

const toneOf = (level: string, type: string) => {
  if (level === 'ERROR' || type === 'DEVICE_ALARM') return 'rose'
  if (level === 'WARNING' || type === 'REMINDER') return 'amber'
  if (level === 'IMPORTANT' || type === 'BROADCAST') return 'violet'
  if (type === 'NOTICE') return 'teal'
  return 'indigo'
}

const iconOf = (level: string, type: string) => {
  if (level === 'ERROR' || type === 'DEVICE_ALARM') return 'alert'
  if (level === 'WARNING' || type === 'REMINDER') return 'clock'
  if (type === 'BROADCAST') return 'send'
  if (type === 'NOTICE') return 'info'
  return 'bell'
}

function formatTime(value: string) {
  if (!value) return ''
  const diff = Date.now() - new Date(value.replace(/-/g, '/')).getTime()
  if (Number.isNaN(diff)) return value
  const minutes = Math.floor(diff / 60000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  if (days < 30) return `${days} 天前`
  return value.slice(0, 16)
}

const unreadCount = computed(() => message.unreadCount)
const notifications = computed<NoticeItem[]>(() =>
  message.messages.slice(0, 30).map((item: SysMessage) => ({
    id: item.id,
    title: item.title,
    desc: item.content,
    time: formatTime(item.createTime),
    icon: iconOf(item.level, item.type),
    tone: toneOf(item.level, item.type),
    unread: item.readFlag === 0,
    route: item.route,
  })),
)

const displayName = computed(() => auth.user?.nickname || auth.user?.username || '用户')

function closeAll() {
  notifOpen.value = false
  userOpen.value = false
  settingsOpen.value = false
  closeOverflow()
}

function toggleNotif() {
  const next = !notifOpen.value
  closeAll()
  notifOpen.value = next
}

function toggleUser() {
  const next = !userOpen.value
  closeAll()
  userOpen.value = next
}

function toggleSettings() {
  const next = !settingsOpen.value
  closeAll()
  settingsOpen.value = next
}

function markAllRead() {
  if (!unreadCount.value) return
  void message.markAllRead()
  toast.success('已全部标为已读', '通知中心已清爽如初。')
}

function readOne(item: NoticeItem) {
  if (item.unread) void message.markRead(item.id)
  if (item.route) void router.push(item.route)
}

function handleUserAction(action: string) {
  userOpen.value = false
  if (action === 'profile' || action === 'settings') {
    void router.push('/profile')
    return
  }
  tabs.reset()
  auth.logout()
  void router.push({ name: 'login' })
}

async function toggleFullscreen() {
  try {
    if (!document.fullscreenElement) await document.documentElement.requestFullscreen()
    else await document.exitFullscreen()
  } catch {
    toast.info('全屏不可用', '当前浏览器环境不支持进入全屏。')
  }
}

function onDocMousedown(event: MouseEvent) {
  const target = event.target as Node
  if (notifRef.value && !notifRef.value.contains(target)) notifOpen.value = false
  if (userRef.value && !userRef.value.contains(target)) userOpen.value = false
  if (settingsRef.value && !settingsRef.value.contains(target)) settingsOpen.value = false
  if (moreRef.value && !moreRef.value.contains(target)) closeOverflow()
}

function onEscape(event: KeyboardEvent) {
  if (event.key === 'Escape') closeAll()
}

onMounted(() => {
  document.addEventListener('mousedown', onDocMousedown)
  window.addEventListener('keydown', onEscape)
  window.addEventListener('resize', measureNav)
  nextTick(setupNavObserver)
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onDocMousedown)
  window.removeEventListener('keydown', onEscape)
  window.removeEventListener('resize', measureNav)
  navObserver?.disconnect()
})
</script>

<template>
  <header class="topbar">
    <div class="topbar__left">
      <RouterLink v-if="showBrand" to="/" class="topbar-brand" aria-label="Solo 视频管理平台 首页">
        <span class="topbar-brand__mark" aria-hidden="true">S</span>
        <strong>Solo 视频管理平台</strong>
      </RouterLink>

      <button
        v-if="app.menuLayout !== 'top'"
        type="button"
        class="icon-btn"
        :title="app.isMobile ? '打开导航' : sidebarHidden ? '展开侧边栏' : '收起侧边栏'"
        aria-label="切换侧边栏"
        @click="app.toggleSidebar()"
      >
        <BaseIcon :name="app.isMobile ? 'menu' : 'sidebar'" :size="19" />
      </button>

      <nav
        v-if="showModuleNav"
        ref="navRef"
        class="module-nav"
        :class="{ 'module-nav--top': app.menuLayout === 'top' }"
        aria-label="一级模块"
      >
        <div v-for="(module, index) in modules" v-show="index < visibleCount" :key="module.id" class="module-nav__wrap">
          <button
            type="button"
            class="module-nav__item"
            :class="{ 'is-active': activeModuleId === module.id }"
            :aria-current="activeModuleId === module.id ? 'page' : undefined"
            @click="selectModule(module)"
          >
            <DynamicIcon :name="module.icon" :size="16" />
            <span>{{ module.label }}</span>
            <BaseIcon
              v-if="app.menuLayout === 'top' && module.items.length > 1"
              name="chevron-down"
              :size="13"
              class="module-nav__chevron"
            />
          </button>

          <div v-if="app.menuLayout === 'top' && module.items.length > 1" class="module-dropdown">
            <RouterLink
              v-for="item in module.items"
              :key="item.path"
              :to="item.path"
              class="module-dropdown__item"
              :class="{ 'is-active': route.path === item.path }"
            >
              <DynamicIcon :name="item.icon" :size="16" />
              <span>{{ item.label }}</span>
            </RouterLink>
          </div>
        </div>

        <div v-if="overflowItems.length" ref="moreRef" class="module-more">
          <button
            type="button"
            class="module-more__btn"
            :class="{ 'is-active': overflowOpen }"
            title="更多模块"
            aria-label="更多模块"
            aria-haspopup="menu"
            :aria-expanded="overflowOpen"
            @click="toggleOverflow"
          >
            <BaseIcon name="more" :size="18" />
          </button>

          <Transition name="pop">
            <div v-if="overflowOpen" class="module-more__panel" role="menu">
              <template v-for="module in overflowItems" :key="module.id">
                <button
                  v-if="module.items.length > 1 && app.menuLayout === 'top'"
                  type="button"
                  class="module-more__item"
                  :class="{ 'is-active': activeModuleId === module.id }"
                  @click="onOverflowModuleClick(module)"
                >
                  <DynamicIcon :name="module.icon" :size="16" />
                  <span class="module-more__label">{{ module.label }}</span>
                  <BaseIcon
                    name="chevron-down"
                    :size="13"
                    class="module-more__chevron"
                    :class="{ 'is-open': overflowGroup === module.id }"
                  />
                </button>
                <button
                  v-else
                  type="button"
                  class="module-more__item"
                  :class="{ 'is-active': activeModuleId === module.id }"
                  @click="onOverflowModuleClick(module)"
                >
                  <DynamicIcon :name="module.icon" :size="16" />
                  <span class="module-more__label">{{ module.label }}</span>
                </button>

                <div v-if="app.menuLayout === 'top' && module.items.length > 1" v-show="overflowGroup === module.id" class="module-more__sub">
                  <RouterLink
                    v-for="item in module.items"
                    :key="item.path"
                    :to="item.path"
                    class="module-more__item module-more__item--child"
                    :class="{ 'is-active': route.path === item.path }"
                    @click="closeOverflow"
                  >
                    <DynamicIcon :name="item.icon" :size="15" />
                    <span>{{ item.label }}</span>
                  </RouterLink>
                </div>
              </template>
            </div>
          </Transition>
        </div>

        <!-- 隐藏测量行：用于计算每个模块的实际宽度 -->
        <div ref="measureRef" class="module-nav__measure" aria-hidden="true">
          <span v-for="module in modules" :key="module.id" class="module-nav__measure-item">
            <DynamicIcon :name="module.icon" :size="16" />
            <span>{{ module.label }}</span>
            <BaseIcon v-if="app.menuLayout === 'top' && module.items.length > 1" name="chevron-down" :size="13" />
          </span>
        </div>
      </nav>

      <nav v-if="!showModuleNav" class="crumbs" aria-label="面包屑导航">
        <template v-for="(item, index) in crumbs" :key="`${item.title}-${index}`">
          <BaseIcon v-if="index > 0" name="chevron-right" :size="13" class="crumbs__sep" />
          <RouterLink
            v-if="item.path && index < crumbs.length - 1"
            :to="item.path"
            class="crumbs__item is-link"
          >
            {{ item.title }}
          </RouterLink>
          <span v-else class="crumbs__item" :class="{ 'is-current': index === crumbs.length - 1 }">
            {{ item.title }}
          </span>
        </template>
      </nav>
    </div>

    <div class="topbar__right">
      <div class="topbar__actions">
        <button
          type="button"
          class="icon-btn"
          :title="app.theme === 'dark' ? '切换到浅色模式' : '切换到深色模式'"
          :aria-label="app.theme === 'dark' ? '切换到浅色模式' : '切换到深色模式'"
          @click="app.toggleTheme()"
        >
          <Transition name="theme-icon" mode="out-in">
            <BaseIcon :key="app.theme" :name="app.theme === 'dark' ? 'sun' : 'moon'" :size="18" />
          </Transition>
        </button>

        <button
          type="button"
          class="icon-btn topbar__hide-sm"
          title="全屏显示"
          aria-label="全屏显示"
          @click="toggleFullscreen"
        >
          <BaseIcon name="maximize" :size="18" />
        </button>

        <div ref="notifRef" class="notif">
          <button
            type="button"
            class="icon-btn"
            :class="{ 'is-active': notifOpen }"
            title="通知中心"
            aria-label="通知中心"
            @click="toggleNotif"
          >
            <BaseIcon name="bell" :size="18" />
            <span v-if="unreadCount" class="icon-btn__dot" />
          </button>

          <Transition name="pop">
            <div v-if="notifOpen" class="popover notif__panel">
              <div class="notif__head">
                <div class="notif__head-title">
                  <strong>通知中心</strong>
                  <span v-if="unreadCount" class="notif__count">{{ unreadCount }} 条未读</span>
                </div>
                <button type="button" class="link-btn" :disabled="!unreadCount" @click="markAllRead">全部已读</button>
              </div>
              <div class="notif__list">
                <button
                  v-for="item in notifications"
                  :key="item.id"
                  type="button"
                  class="notif__item"
                  :class="{ 'is-unread': item.unread }"
                  @click="readOne(item)"
                >
                  <span class="notif__icon" :class="`tone-${item.tone}`">
                    <BaseIcon :name="item.icon" :size="17" />
                  </span>
                  <span class="notif__content">
                    <strong>{{ item.title }}</strong>
                    <small>{{ item.desc }}</small>
                    <em>{{ item.time }}</em>
                  </span>
                  <i v-if="item.unread" class="notif__dot" />
                </button>
                <div v-if="!notifications.length" class="notif__empty">暂无消息</div>
              </div>
              <button type="button" class="notif__foot notif__foot--link" @click="router.push('/messages'); closeAll()">
                查看全部消息
              </button>
            </div>
          </Transition>
        </div>

        <div ref="settingsRef" class="settings-entry">
          <button
            type="button"
            class="icon-btn"
            :class="{ 'is-active': settingsOpen }"
            title="主题设置"
            aria-label="主题设置"
            aria-haspopup="dialog"
            :aria-expanded="settingsOpen"
            @click="toggleSettings"
          >
            <BaseIcon name="settings" :size="18" />
          </button>

          <Transition name="pop">
            <div v-if="settingsOpen" class="settings-panel">
              <ThemeSettingsPanel @close="settingsOpen = false" />
            </div>
          </Transition>
        </div>

        <span class="topbar__divider" />

        <div ref="userRef" class="user">
          <button type="button" class="user__btn" :class="{ 'is-active': userOpen }" aria-label="账号菜单" @click="toggleUser">
            <UserAvatar :name="displayName" :tone="0" :size="34" />
            <span class="user__meta">
              <strong>{{ displayName }}</strong>
              <small>管理员</small>
            </span>
            <BaseIcon name="chevron-down" :size="14" class="user__arrow" />
          </button>

          <Transition name="pop">
            <div v-if="userOpen" class="popover user__panel">
              <div class="user__profile">
                <UserAvatar :name="displayName" :tone="0" :size="40" />
                <div class="user__profile-text">
                  <strong>{{ displayName }}</strong>
                  <small>{{ auth.user?.email || auth.user?.username }}</small>
                </div>
              </div>
              <div class="user__sep" />
              <button type="button" class="user__item" @click="handleUserAction('profile')">
                <BaseIcon name="user" :size="16" />个人资料
              </button>
              <button type="button" class="user__item" @click="handleUserAction('settings')">
                <BaseIcon name="settings" :size="16" />偏好设置
              </button>
              <div class="user__sep" />
              <button type="button" class="user__item is-danger" @click="handleUserAction('logout')">
                <BaseIcon name="logout" :size="16" />退出登录
              </button>
            </div>
          </Transition>
        </div>
      </div>
    </div>
  </header>
</template>

<style scoped>
.topbar {
  position: relative;
  z-index: 40;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: var(--topbar-height);
  padding: 0 20px;
  flex-shrink: 0;
  background: var(--topbar-bg);
  border-bottom: 1px solid var(--border-soft);
  transition: background-color 0.25s ease, border-color 0.25s ease;
}

.topbar__left {
  display: flex;
  flex: 1;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.topbar__right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.topbar__actions {
  display: flex;
  align-items: center;
  gap: 5px;
}

.topbar__divider {
  width: 1px;
  height: 22px;
  margin: 0 5px;
  background: var(--border);
}

/* 主题设置 */
.settings-entry {
  position: relative;
}

.settings-panel {
  position: absolute;
  top: calc(100% + 10px);
  right: -4px;
  z-index: 90;
  transform-origin: top right;
}

/* Icon buttons */
.icon-btn {
  position: relative;
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: var(--radius-sm);
  color: var(--text-2);
  transition: background-color 0.16s ease, color 0.16s ease;
}

.icon-btn:hover,
.icon-btn.is-active {
  color: var(--text-1);
  background: var(--surface-3);
}

.icon-btn__dot {
  position: absolute;
  top: 7px;
  right: 8px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--danger);
  box-shadow: 0 0 0 2px var(--surface);
}

/* 通栏顶栏品牌 */
.topbar-brand {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 204px;
  flex-shrink: 0;
  margin-left: -4px;
}

.topbar-brand__mark {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 7px;
  background: var(--primary);
  color: #fff;
  font-size: 16px;
  font-weight: 700;
  line-height: 1;
}

.topbar-brand strong {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-1);
  letter-spacing: 0.2px;
  white-space: nowrap;
}

/* 混合布局：顶栏一级模块导航 */
.module-nav {
  position: relative;
  display: flex;
  flex: 1;
  align-items: center;
  gap: 4px;
  min-width: 0;
  margin-left: 2px;
  padding-left: 12px;
  border-left: 1px solid var(--border-soft);
  overflow: visible;
}

.module-nav--top {
  margin-left: 0;
  padding-left: 4px;
  border-left: 0;
}

.module-nav__wrap {
  position: relative;
  flex-shrink: 0;
}

.module-nav__item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 12px;
  border-radius: var(--radius-sm);
  font-size: 14px;
  color: var(--text-2);
  white-space: nowrap;
  transition: background-color 0.16s ease, color 0.16s ease;
}

.module-nav__item:hover {
  color: var(--text-1);
  background: var(--surface-3);
}

.module-nav__item.is-active {
  color: var(--primary);
  background: var(--primary-soft);
}

.module-nav__chevron {
  color: currentColor;
  opacity: 0.7;
  transition: transform 0.2s var(--ease);
}

.module-nav__wrap:hover .module-nav__chevron {
  transform: rotate(180deg);
}

/* 顶部布局：悬停展开二级下拉 */
.module-dropdown {
  position: absolute;
  top: 100%;
  left: 0;
  z-index: 90;
  min-width: 176px;
  margin-top: 4px;
  padding: 6px;
  border-radius: var(--radius-md);
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-md);
  opacity: 0;
  visibility: hidden;
  transform: translateY(-4px);
  transition: opacity 0.16s ease, transform 0.18s var(--ease), visibility 0.16s;
}

.module-nav__wrap:hover .module-dropdown {
  opacity: 1;
  visibility: visible;
  transform: translateY(0);
}

.module-dropdown::before {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  top: -8px;
  height: 8px;
}

.module-dropdown__item {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 36px;
  padding: 0 10px;
  border-radius: var(--radius-xs);
  font-size: 13.5px;
  color: var(--text-2);
  white-space: nowrap;
  transition: color 0.16s ease, background-color 0.16s ease;
}

.module-dropdown__item:hover {
  color: var(--text-1);
  background: var(--surface-3);
}

.module-dropdown__item.is-active {
  color: var(--primary);
  background: var(--primary-soft);
}

/* 模块过多时折叠进「更多」 */
.module-more {
  position: relative;
  flex-shrink: 0;
  margin-left: 2px;
}

.module-more__btn {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: var(--radius-sm);
  color: var(--text-2);
  transition: background-color 0.16s ease, color 0.16s ease;
}

.module-more__btn:hover,
.module-more__btn.is-active {
  color: var(--text-1);
  background: var(--surface-3);
}

.module-more__panel {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 95;
  min-width: 188px;
  max-height: 360px;
  overflow-y: auto;
  padding: 6px;
  border-radius: var(--radius-md);
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-md);
  transform-origin: top right;
}

.module-more__item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  height: 36px;
  padding: 0 10px;
  border-radius: var(--radius-xs);
  font-size: 13.5px;
  color: var(--text-2);
  text-align: left;
  white-space: nowrap;
  transition: color 0.16s ease, background-color 0.16s ease;
}

.module-more__item:hover {
  color: var(--text-1);
  background: var(--surface-3);
}

.module-more__item.is-active {
  color: var(--primary);
  background: var(--primary-soft);
}

.module-more__label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}

.module-more__chevron {
  color: var(--text-3);
  transition: transform 0.2s var(--ease);
}

.module-more__chevron.is-open {
  transform: rotate(180deg);
}

.module-more__sub {
  margin: 2px 0 4px;
}

.module-more__item--child {
  height: 34px;
  padding-left: 32px;
  font-size: 13px;
}

/* 隐藏测量行 */
.module-nav__measure {
  position: fixed;
  left: -9999px;
  top: 0;
  display: flex;
  gap: 4px;
  visibility: hidden;
  pointer-events: none;
  white-space: nowrap;
}

.module-nav__measure-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 12px;
  font-size: 14px;
}

/* Breadcrumbs */
.crumbs {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  font-size: 13.5px;
  color: var(--text-3);
  white-space: nowrap;
}

.crumbs__sep {
  color: var(--text-4);
  flex-shrink: 0;
}

.crumbs__item {
  overflow: hidden;
  text-overflow: ellipsis;
}

.crumbs__item.is-link {
  color: var(--text-2);
  transition: color 0.18s ease;
}

.crumbs__item.is-link:hover {
  color: var(--primary);
}

.crumbs__item.is-current {
  color: var(--text-1);
  font-weight: 600;
}

/* Popover base */
.popover {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 90;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-md);
}

.pop-enter-active,
.pop-leave-active {
  transition: opacity 0.18s ease, transform 0.22s var(--ease);
}

.pop-enter-from,
.pop-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

/* Notification */
.notif {
  position: relative;
}

.notif__panel {
  width: 340px;
  padding: 0;
  overflow: hidden;
  transform-origin: top right;
}

.notif__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 15px 16px 12px;
  border-bottom: 1px solid var(--border-soft);
}

.notif__head-title {
  display: flex;
  align-items: center;
  gap: 8px;
}

.notif__head-title strong {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--text-1);
}

.notif__count {
  padding: 2px 7px;
  border-radius: 99px;
  font-size: 11px;
  font-weight: 600;
  color: var(--primary);
  background: var(--primary-soft);
}

.link-btn {
  font-size: 12.5px;
  font-weight: 500;
  color: var(--primary);
  padding: 4px 6px;
  border-radius: var(--radius-xs);
  transition: background-color 0.18s ease, opacity 0.18s ease;
}

.link-btn:hover:not(:disabled) {
  background: var(--primary-soft);
}

.link-btn:disabled {
  color: var(--text-4);
  cursor: default;
}

.notif__list {
  max-height: 340px;
  overflow-y: auto;
  padding: 6px;
}

.notif__item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  width: 100%;
  padding: 9px;
  border-radius: var(--radius-sm);
  text-align: left;
  transition: background-color 0.16s ease;
}

.notif__item:hover {
  background: var(--surface-3);
}

.notif__empty {
  padding: 30px 12px;
  text-align: center;
  font-size: 13px;
  color: var(--text-3);
}

.notif__icon {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-sm);
  flex-shrink: 0;
  color: var(--tone);
  background: var(--tone-soft);
}

.notif__content {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
  line-height: 1.45;
}

.notif__content strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-2);
}

.notif__item.is-unread .notif__content strong {
  color: var(--text-1);
}

.notif__content small {
  margin-top: 3px;
  font-size: 12px;
  color: var(--text-3);
  line-height: 1.55;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.notif__content em {
  margin-top: 5px;
  font-style: normal;
  font-size: 11.5px;
  color: var(--text-4);
}

.notif__dot {
  width: 7px;
  height: 7px;
  margin-top: 5px;
  border-radius: 50%;
  background: var(--primary);
  flex-shrink: 0;
}

.notif__foot {
  display: block;
  width: 100%;
  padding: 8px 16px;
  border-top: 1px solid var(--border-soft);
  text-align: center;
  font-size: 12px;
  color: var(--text-3);
  background: var(--surface-2);
  transition: color 0.16s ease, background-color 0.16s ease;
}

.notif__foot--link:hover {
  color: var(--primary);
}

/* User menu */
.user {
  position: relative;
}

.user__btn {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 38px;
  padding: 0 8px 0 4px;
  border-radius: var(--radius-sm);
  transition: background-color 0.16s ease;
}

.user__btn:hover,
.user__btn.is-active {
  background: var(--surface-3);
}

.user__meta {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.25;
  white-space: nowrap;
}

.user__meta strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-1);
}

.user__meta small {
  margin-top: 2px;
  font-size: 11px;
  color: var(--text-3);
}

.user__arrow {
  color: var(--text-3);
  transition: transform 0.22s var(--ease);
}

.user__btn.is-active .user__arrow {
  transform: rotate(180deg);
}

.user__panel {
  width: 220px;
  padding: 6px;
  transform-origin: top right;
}

.user__profile {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px;
}

.user__profile-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.user__profile-text strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text-1);
}

.user__profile-text small {
  font-size: 11.5px;
  color: var(--text-3);
  overflow: hidden;
  text-overflow: ellipsis;
}

.user__sep {
  height: 1px;
  margin: 4px 0;
  background: var(--border-soft);
}

.user__item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  height: 36px;
  padding: 0 10px;
  border-radius: var(--radius-xs);
  font-size: 13px;
  color: var(--text-2);
  transition: background-color 0.16s ease, color 0.16s ease;
}

.user__item:hover {
  color: var(--text-1);
  background: var(--surface-3);
}

.user__item.is-danger {
  color: var(--danger);
}

.user__item.is-danger:hover {
  background: var(--danger-soft);
}

/* Theme icon transition */
.theme-icon-enter-active,
.theme-icon-leave-active {
  transition: opacity 0.18s ease, transform 0.22s var(--ease);
}

.theme-icon-enter-from,
.theme-icon-leave-to {
  opacity: 0;
}

@media (max-width: 1180px) {
  .module-nav + .crumbs {
    display: none;
  }
}

@media (max-width: 1023px) {
  .topbar {
    padding: 0 12px;
  }
}

@media (max-width: 720px) {
  .topbar__hide-sm {
    display: none;
  }

  .topbar__right {
    gap: 8px;
  }

  .notif__panel {
    position: fixed;
    top: 62px;
    left: 12px;
    right: 12px;
    width: auto;
    transform-origin: top center;
  }

  .settings-panel {
    position: fixed;
    top: 62px;
    right: 12px;
    width: min(272px, calc(100vw - 24px));
  }

  .settings-panel :deep(.theme-panel) {
    width: 100%;
  }
}

@media (max-width: 620px) {
  .user__meta,
  .user__arrow {
    display: none;
  }

  .user__btn {
    padding: 0 3px;
    gap: 0;
  }

  .topbar__divider {
    margin: 0 2px;
  }

  .topbar__left {
    gap: 8px;
  }
}

@media (max-width: 520px) {
  .crumbs__sep,
  .crumbs__item:not(.is-current) {
    display: none;
  }
}
</style>
