<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { staticNavModules, homeModule, type NavItem, type NavModule } from '@/app/nav'
import DynamicIcon from '@/features/icon/DynamicIcon.vue'
import BaseIcon from '@/components/aura/BaseIcon.vue'

const app = useAppStore()
const route = useRoute()
const router = useRouter()

const modules = computed<NavModule[]>(() => [homeModule, ...staticNavModules])

// 双列布局的折叠由「固定子菜单」控制，不走 sidebarCollapsed
const isCollapsed = computed(() => app.menuLayout !== 'dual' && app.sidebarCollapsed && !app.isMobile)

const isDual = computed(() => app.menuLayout === 'dual')
const isMixed = computed(() => app.menuLayout === 'mixed')
const isLeft = computed(() => app.menuLayout === 'left')
const isHover = computed(() => app.menuLayout === 'hover')
const isSidebar = computed(() => app.menuLayout === 'sidebar')
const isNested = computed(() => isLeft.value || isSidebar.value)

// 手风琴展开的模块（左侧 / 侧边栏布局）
const expanded = ref('')

// 悬浮布局：悬停一级模块时在右侧弹出的子菜单
interface FlyoutState {
  title: string
  icon: string
  items: NavItem[]
  top: number
  left: number
}
const flyout = ref<FlyoutState | null>(null)
let flyoutTimer: number | undefined

// 当前模块记录在 app store 中，双列 / 混合 / 悬浮 / 手风琴侧栏共用
const activeModuleId = computed<string>(() => {
  const key = app.activeModuleKey
  if (key && modules.value.some((module) => module.id === key)) return key
  return modules.value[0]?.id ?? homeModule.id
})

// 后端菜单异步返回时，保持当前模块有效；否则跟随当前路由或回退到第一个模块
watch(
  [modules, () => route.path],
  ([list, path]) => {
    const matched = list.find((module) => module.items.some((item) => item.path === path))
    if (matched) {
      app.setActiveModuleKey(matched.id)
      if (matched.items.length > 1) expanded.value = matched.id
    } else if (!list.some((module) => module.id === app.activeModuleKey)) {
      app.setActiveModuleKey(list[0]?.id ?? homeModule.id)
    }
    closeFlyout()
  },
  { immediate: true },
)

const activeModule = computed<NavModule>(
  () => modules.value.find((module) => module.id === activeModuleId.value) || modules.value[0] || homeModule,
)

const panelItems = computed(() => activeModule.value?.items ?? [])

function isModuleActive(module: NavModule) {
  return activeModuleId.value === module.id
}

function isModuleCurrent(module: NavModule) {
  return module.items.some((item) => item.path === route.path)
}

function selectModule(module: NavModule) {
  const first = module.items[0]
  if (!first) return
  app.setActiveModuleKey(module.id)
  if (module.items.length > 1 && isCollapsed.value) app.expandSidebar()
  void router.push(first.path)
  closeMobile()
}

function toggleExpand(module: NavModule) {
  if (isCollapsed.value) app.expandSidebar()
  expanded.value = expanded.value === module.id ? '' : module.id
}

// ---------- 悬浮布局：悬停一级模块，在右侧弹出子菜单 ----------
function openFlyout(module: NavModule, event: MouseEvent) {
  if (module.items.length <= 1) {
    closeFlyout()
    return
  }
  window.clearTimeout(flyoutTimer)
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  flyout.value = {
    title: module.label,
    icon: module.icon,
    items: module.items,
    top: Math.min(rect.top, window.innerHeight - 320),
    left: rect.right + 6,
  }
}

function keepFlyout() {
  window.clearTimeout(flyoutTimer)
}

function scheduleCloseFlyout() {
  window.clearTimeout(flyoutTimer)
  flyoutTimer = window.setTimeout(() => {
    flyout.value = null
  }, 140)
}

function closeFlyout() {
  window.clearTimeout(flyoutTimer)
  flyout.value = null
}

function onHoverParentClick(module: NavModule) {
  if (module.items.length > 1) void router.push(module.items[0].path)
}

onBeforeUnmount(closeFlyout)

function closeMobile() {
  app.closeMobile()
}
</script>

<template>
  <aside
    class="app-sidebar"
    :class="[
      `mode-${app.menuLayout}`,
      {
        'is-collapsed': isCollapsed,
        'is-mobile-open': app.mobileOpen,
        'is-rail-text': isDual && app.dualShowText,
        'is-auto-hide': isDual && app.dualAutoHide
      }
    ]"
  >
    <!-- 双列布局：左列一级模块图标栏 + 右列页面面板 -->
    <template v-if="isDual">
      <div class="side-rail">
        <RouterLink to="/" class="rail__brand" aria-label="Solo 视频管理平台 首页" @click="closeMobile">
          <span class="brand__mark" aria-hidden="true">S</span>
        </RouterLink>

        <nav class="rail-nav" aria-label="模块切换">
          <button
            v-for="module in modules"
            :key="module.id"
            type="button"
            class="rail__item"
            :class="{ 'is-active': isModuleActive(module) }"
            :title="module.label"
            :aria-label="module.label"
            :aria-current="isModuleCurrent(module) ? 'page' : undefined"
            @click="selectModule(module)"
          >
            <span class="rail__box">
              <span class="rail__icon"><DynamicIcon :name="module.icon" :size="20" /></span>
              <span v-if="app.dualShowText" class="rail__label">{{ module.label }}</span>
            </span>
          </button>
        </nav>

        <div class="rail-foot">
          <div class="rail-foot__line" />
          <div class="rail-actions">
            <button
              type="button"
              class="rail-action"
              :class="{ 'is-active': app.dualShowText }"
              :title="app.dualShowText ? '隐藏菜单文字' : '显示菜单文字'"
              :aria-label="app.dualShowText ? '隐藏菜单文字' : '显示菜单文字'"
              :aria-pressed="app.dualShowText"
              @click="app.toggleDualShowText()"
            >
              <BaseIcon name="arrow-left-right" :size="18" />
            </button>
          </div>
        </div>
      </div>

      <div v-show="!isCollapsed" class="side-panel">
        <div class="panel-brand">
          <RouterLink to="/" class="brand__link" aria-label="Solo 视频管理平台 首页" @click="closeMobile">
            <span class="brand__text"><strong>Solo 视频管理平台</strong></span>
          </RouterLink>
          <button type="button" class="brand__close" aria-label="关闭导航" @click="closeMobile">
            <BaseIcon name="close" :size="18" />
          </button>
        </div>

        <nav class="panel-nav" aria-label="主导航">
          <RouterLink
            v-for="item in panelItems"
            :key="item.path"
            :to="item.path"
            class="nav__item"
            :class="{ 'is-active': route.path === item.path }"
            @click="closeMobile"
          >
            <span class="nav__icon"><DynamicIcon :name="item.icon" :size="17" /></span>
            <span class="nav__label">{{ item.label }}</span>
          </RouterLink>
        </nav>
      </div>
    </template>

    <!-- 混合布局：仅展示当前模块的页面 -->
    <div v-else-if="isMixed" v-show="!isCollapsed" class="side-panel side-panel--full">
      <nav class="panel-nav panel-nav--mixed" aria-label="主导航">
        <RouterLink
          v-for="item in panelItems"
          :key="item.path"
          :to="item.path"
          class="nav__item"
          :class="{ 'is-active': route.path === item.path }"
          @click="closeMobile"
        >
          <span class="nav__icon"><DynamicIcon :name="item.icon" :size="17" /></span>
          <span class="nav__label">{{ item.label }}</span>
        </RouterLink>
      </nav>
    </div>

    <!-- 左侧 / 侧边栏布局：单列手风琴菜单 -->
    <div v-else-if="isNested" v-show="!isCollapsed" class="side-single">
      <div v-if="isLeft" class="panel-brand panel-brand--single">
        <RouterLink to="/" class="brand__link" aria-label="Solo 视频管理平台 首页" @click="closeMobile">
          <span class="brand__mark brand__mark--single" aria-hidden="true">S</span>
          <span class="brand__text"><strong>Solo 视频管理平台</strong></span>
        </RouterLink>
        <button type="button" class="brand__close" aria-label="关闭导航" @click="closeMobile">
          <BaseIcon name="close" :size="18" />
        </button>
      </div>

      <nav class="panel-nav panel-nav--nested" aria-label="主导航">
        <template v-for="module in modules" :key="module.id">
          <button
            v-if="module.items.length > 1"
            type="button"
            class="nav__item nav__item--parent"
            :class="{ 'is-active': isModuleCurrent(module), 'is-open': expanded === module.id }"
            :aria-expanded="expanded === module.id"
            @click="toggleExpand(module)"
          >
            <span class="nav__icon"><DynamicIcon :name="module.icon" :size="17" /></span>
            <span class="nav__label">{{ module.label }}</span>
            <BaseIcon name="chevron-down" :size="14" class="nav__chevron" />
          </button>
          <RouterLink
            v-else
            :to="module.items[0].path"
            class="nav__item"
            :class="{ 'is-active': route.path === module.items[0].path }"
            @click="closeMobile"
          >
            <span class="nav__icon"><DynamicIcon :name="module.icon" :size="17" /></span>
            <span class="nav__label">{{ module.label }}</span>
          </RouterLink>

          <div v-if="module.items.length > 1" v-show="expanded === module.id" class="nav__sub">
            <RouterLink
              v-for="item in module.items"
              :key="item.path"
              :to="item.path"
              class="nav__item nav__item--child"
              :class="{ 'is-active': route.path === item.path }"
              @click="closeMobile"
            >
              <span class="nav__icon"><DynamicIcon :name="item.icon" :size="16" /></span>
              <span class="nav__label">{{ item.label }}</span>
            </RouterLink>
          </div>
        </template>
      </nav>
    </div>

    <!-- 悬浮布局：一级模块列表 + 悬停浮层 -->
    <div v-else-if="isHover" v-show="!isCollapsed" class="side-single">
      <div class="panel-brand panel-brand--single">
        <RouterLink to="/" class="brand__link" aria-label="Solo 视频管理平台 首页" @click="closeMobile">
          <span class="brand__mark brand__mark--single" aria-hidden="true">S</span>
          <span class="brand__text"><strong>Solo 视频管理平台</strong></span>
        </RouterLink>
        <button type="button" class="brand__close" aria-label="关闭导航" @click="closeMobile">
          <BaseIcon name="close" :size="18" />
        </button>
      </div>

      <nav class="panel-nav panel-nav--hover" aria-label="主导航">
        <template v-for="module in modules" :key="module.id">
          <button
            v-if="module.items.length > 1"
            type="button"
            class="nav__item"
            :class="{ 'is-active': isModuleCurrent(module) }"
            @mouseenter="openFlyout(module, $event)"
            @mouseleave="scheduleCloseFlyout"
            @click="onHoverParentClick(module)"
          >
            <span class="nav__icon"><DynamicIcon :name="module.icon" :size="17" /></span>
            <span class="nav__label">{{ module.label }}</span>
            <BaseIcon name="chevron-right" :size="14" class="nav__chevron" />
          </button>
          <RouterLink
            v-else
            :to="module.items[0].path"
            class="nav__item"
            :class="{ 'is-active': route.path === module.items[0].path }"
            @click="closeMobile"
          >
            <span class="nav__icon"><DynamicIcon :name="module.icon" :size="17" /></span>
            <span class="nav__label">{{ module.label }}</span>
          </RouterLink>
        </template>
      </nav>
    </div>
  </aside>

  <Teleport to="body">
    <Transition name="flyout">
      <div
        v-if="isHover && flyout"
        class="side-flyout"
        :style="{ top: `${flyout.top}px`, left: `${flyout.left}px` }"
        @mouseenter="keepFlyout"
        @mouseleave="scheduleCloseFlyout"
      >
        <div class="side-flyout__title">
          <span class="side-flyout__icon"><DynamicIcon :name="flyout.icon" :size="16" /></span>
          <span>{{ flyout.title }}</span>
        </div>
        <RouterLink
          v-for="item in flyout.items"
          :key="item.path"
          :to="item.path"
          class="side-flyout__item"
          :class="{ 'is-active': route.path === item.path }"
          @click="closeFlyout(); closeMobile()"
        >
          <DynamicIcon :name="item.icon" :size="16" />
          <span>{{ item.label }}</span>
        </RouterLink>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.app-sidebar {
  position: relative;
  z-index: 60;
  display: flex;
  width: var(--sidebar-width);
  height: 100%;
  flex-shrink: 0;
  background: var(--sidebar-bg);
  border-right: 1px solid var(--border-soft);
  transition: width 0.24s var(--ease), transform 0.24s var(--ease), background-color 0.25s ease;
}

/* ---------- 左列图标栏 ---------- */
.side-rail {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: var(--sidebar-rail-width);
  flex-shrink: 0;
  border-right: 1px solid var(--border-soft);
}

.rail__brand {
  display: grid;
  place-items: center;
  width: 100%;
  height: var(--topbar-height);
  flex-shrink: 0;
}

.brand__mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 7px;
  background: var(--primary);
  color: #fff;
  font-size: 17px;
  font-weight: 700;
  line-height: 1;
}

.rail-nav {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  width: 100%;
  min-height: 0;
  padding: 8px 0;
  overflow-y: auto;
  scrollbar-width: none;
}

.rail-nav::-webkit-scrollbar {
  display: none;
}

.rail__item {
  display: grid;
  place-items: center;
  width: 100%;
  height: 46px;
  flex-shrink: 0;
  color: var(--text-3);
}

.rail__box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  width: 34px;
  height: 34px;
  border-radius: var(--radius-xs);
  transition: background-color 0.16s ease, color 0.16s ease;
}

.rail__icon {
  display: grid;
  place-items: center;
}

.rail__label {
  display: none;
}

.rail__item:hover .rail__box {
  color: var(--text-1);
  background: var(--surface-3);
}

.rail__item.is-active {
  color: var(--primary);
}

.rail__item.is-active .rail__box {
  color: var(--primary);
  background: var(--primary-soft);
}

/* 图标列显示文字：加宽到 80px，图标与文字上下排列 */
.app-sidebar.mode-dual.is-rail-text {
  --sidebar-rail-width: 80px;
}

.app-sidebar.mode-dual.is-rail-text .rail__item {
  height: 60px;
}

.app-sidebar.mode-dual.is-rail-text .rail__box {
  width: 64px;
  height: 52px;
}

.app-sidebar.mode-dual.is-rail-text .rail__label {
  display: block;
  max-width: 100%;
  padding: 0 4px;
  font-size: 11px;
  line-height: 1.1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rail-foot {
  flex-shrink: 0;
  width: 100%;
  padding: 0 0 10px;
}

.rail-foot__line {
  height: 1px;
  margin: 0 14px 8px;
  background: var(--border-soft);
}

.rail-actions {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.rail-action {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: var(--radius-xs);
  color: var(--text-3);
  transition: background-color 0.16s ease, color 0.16s ease;
}

.rail-action:hover,
.rail-action.is-active {
  color: var(--text-1);
  background: var(--surface-3);
}

/* ---------- 右侧菜单面板 ---------- */
.side-panel {
  display: flex;
  flex-direction: column;
  width: var(--sidebar-panel-width);
  min-width: 0;
  flex-shrink: 0;
  overflow: hidden;
}

.side-panel--full {
  width: 100%;
}

.panel-brand {
  display: flex;
  align-items: center;
  height: var(--topbar-height);
  padding: 0 14px 0 12px;
  flex-shrink: 0;
}

.panel-brand--single {
  padding: 0 14px 0 16px;
  gap: 8px;
}

.brand__link {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.brand__text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.2;
  white-space: nowrap;
}

.brand__text strong {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-1);
  letter-spacing: 0.2px;
}

.brand__mark--single {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  font-size: 15px;
}

.brand__close {
  display: none;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: var(--radius-sm);
  color: var(--text-3);
}

.brand__close:hover {
  background: var(--surface-3);
  color: var(--text-1);
}

.panel-nav {
  flex: 1;
  min-height: 0;
  padding: 0 8px 10px;
  overflow-y: auto;
  overflow-x: hidden;
  scrollbar-width: none;
}

.panel-nav::-webkit-scrollbar {
  display: none;
}

.panel-nav--mixed {
  padding-top: 12px;
}

.app-sidebar.mode-sidebar .panel-nav--nested {
  padding-top: 12px;
}

.nav__item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  height: 38px;
  margin-bottom: 4px;
  padding: 0 16px;
  border-radius: var(--radius-xs);
  color: var(--text-2);
  font-size: 14px;
  font-weight: 400;
  white-space: nowrap;
  transition: color 0.16s ease, background-color 0.16s ease;
}

.nav__item:hover {
  color: var(--text-1);
  background: var(--surface-3);
}

.nav__icon {
  display: grid;
  place-items: center;
  width: 18px;
  flex-shrink: 0;
  color: var(--text-3);
}

.nav__item:hover .nav__icon,
.nav__item.is-active .nav__icon {
  color: currentColor;
}

.nav__label {
  flex: 1;
  min-width: 0;
  text-align: left;
  overflow: hidden;
  text-overflow: ellipsis;
}

.nav__item.is-active,
.nav__item.is-active:hover {
  color: var(--primary);
  background: var(--primary-soft);
}

/* 手风琴父级与子级 */
.nav__item--parent {
  justify-content: flex-start;
}

.nav__item--parent.is-open {
  color: var(--text-1);
}

.nav__item--parent.is-active {
  color: var(--primary);
  background: transparent;
}

.nav__item--parent.is-active:hover {
  background: var(--surface-3);
}

.nav__chevron {
  flex-shrink: 0;
  color: var(--text-3);
  transition: transform 0.2s var(--ease);
}

.nav__item--parent.is-open .nav__chevron {
  transform: rotate(180deg);
}

.nav__sub {
  margin-bottom: 4px;
}

.nav__item--child {
  height: 36px;
  padding-left: 34px;
  margin-bottom: 2px;
  font-size: 13.5px;
}

.nav__item--child .nav__icon {
  width: 16px;
}

/* ---------- 单列侧栏（左侧 / 侧边栏 / 悬浮） ---------- */
.side-single {
  display: flex;
  flex-direction: column;
  width: 100%;
  min-width: 0;
  overflow: hidden;
}

.app-sidebar.mode-dual {
  width: calc(var(--sidebar-rail-width) + var(--sidebar-panel-width));
}

.app-sidebar.mode-left,
.app-sidebar.mode-sidebar,
.app-sidebar.mode-hover,
.app-sidebar.mode-mixed {
  width: var(--sidebar-panel-width);
}

.app-sidebar.mode-mixed .side-panel {
  width: 100%;
}

.app-sidebar:not(.mode-dual).is-collapsed {
  width: 0;
  border-right: 0;
  overflow: hidden;
}

/* 双列折叠态 */
.app-sidebar.mode-dual.is-collapsed {
  width: var(--sidebar-collapsed-width);
}

.app-sidebar.mode-dual.is-collapsed .side-rail {
  border-right: 0;
}

/* 双列自动隐藏：只保留左侧图标列，悬停时子菜单浮出 */
@media (min-width: 1024px) {
  .app-sidebar.mode-dual.is-auto-hide {
    width: var(--sidebar-rail-width);
    overflow: visible;
  }

  .app-sidebar.mode-dual.is-auto-hide .side-rail {
    border-right: 0;
  }

  .app-sidebar.mode-dual.is-auto-hide .side-panel {
    position: absolute;
    top: 0;
    bottom: 0;
    left: var(--sidebar-rail-width);
    z-index: 70;
    width: var(--sidebar-panel-width);
    height: 100%;
    background: var(--sidebar-bg);
    border-right: 1px solid var(--border-soft);
    box-shadow: var(--shadow-md);
    opacity: 0;
    visibility: hidden;
    pointer-events: none;
    transform: translateX(-10px);
    transition: opacity 0.18s ease, transform 0.2s var(--ease), visibility 0.18s;
  }

  .app-sidebar.mode-dual.is-auto-hide:hover .side-panel,
  .app-sidebar.mode-dual.is-auto-hide:focus-within .side-panel {
    opacity: 1;
    visibility: visible;
    pointer-events: auto;
    transform: translateX(0);
  }
}

/* ---------- 悬浮子菜单浮层 ---------- */
.side-flyout {
  position: fixed;
  z-index: 300;
  min-width: 196px;
  padding: 8px;
  border-radius: var(--radius-md);
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-md);
}

.side-flyout__title {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 8px;
  margin-bottom: 4px;
  border-bottom: 1px solid var(--border-soft);
  font-size: 12.5px;
  font-weight: 600;
  color: var(--text-3);
}

.side-flyout__icon {
  display: grid;
  place-items: center;
  color: var(--text-3);
}

.side-flyout__item {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 36px;
  padding: 0 10px;
  border-radius: var(--radius-xs);
  font-size: 13.5px;
  color: var(--text-2);
  transition: color 0.16s ease, background-color 0.16s ease;
}

.side-flyout__item:hover {
  color: var(--text-1);
  background: var(--surface-3);
}

.side-flyout__item.is-active {
  color: var(--primary);
  background: var(--primary-soft);
}

.flyout-enter-active,
.flyout-leave-active {
  transition: opacity 0.14s ease, transform 0.16s var(--ease);
}

.flyout-enter-from,
.flyout-leave-to {
  opacity: 0;
  transform: translateX(-4px);
}

/* ---------- 移动端抽屉 ---------- */
@media (max-width: 1023px) {
  .app-sidebar {
    position: fixed;
    top: 0;
    left: 0;
    bottom: 0;
    width: var(--sidebar-width) !important;
    transform: translateX(-104%);
    z-index: 200;
    box-shadow: var(--shadow-lg);
  }

  .app-sidebar:not(.mode-dual) {
    width: 240px !important;
  }

  .app-sidebar.is-mobile-open {
    transform: translateX(0);
  }

  .brand__close {
    display: grid;
  }
}
</style>
