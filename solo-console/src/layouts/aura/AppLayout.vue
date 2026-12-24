<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { useTabsStore } from '@/stores/tabs'
import { useAuthStore } from '@/stores/auth'
import { useMessageStore } from '@/stores/message'
import ForcePasswordChangeDialog from '@/features/auth/ForcePasswordChangeDialog.vue'
import AppSidebar from './parts/AppSidebar.vue'
import AppTopbar from './parts/AppTopbar.vue'
import AppTabs from './parts/AppTabs.vue'

const app = useAppStore()
const tabs = useTabsStore()
const auth = useAuthStore()
const message = useMessageStore()
const route = useRoute()
const refreshKey = ref(0)
const contentRef = ref<HTMLElement | null>(null)

const passwordResetRequired = computed(() => auth.user?.pwdResetRequired === 1)

// 顶部 / 混合 / 侧边栏布局：顶栏通栏展示，侧栏位于顶栏下方
const fullHeader = computed(() => ['top', 'mixed', 'sidebar'].includes(app.menuLayout))
const hasSidebar = computed(() => app.menuLayout !== 'top')

onMounted(() => {
  app.initViewport()
  tabs.visit(route)
})

watch(passwordResetRequired, required => {
  if (required) message.clear()
  else message.init()
}, { immediate: true })

onBeforeUnmount(() => message.clear())

watch(
  () => route.fullPath,
  () => {
    tabs.visit(route)
    app.closeMobile()
    if (contentRef.value) contentRef.value.scrollTop = 0
  },
)
</script>

<template>
  <div v-if="passwordResetRequired" class="app-shell app-center">
    <ForcePasswordChangeDialog />
    <p class="force-password-tip">首次登录请先修改密码，修改成功后用新密码重新登录。</p>
  </div>

  <div
    v-else
    class="app-shell"
    :class="[`layout-${app.menuLayout}`, { 'is-full-header': fullHeader }]"
  >
    <template v-if="fullHeader">
      <AppTopbar />
      <div class="app-body">
        <AppSidebar v-if="hasSidebar" />

        <Transition name="fade">
          <div v-if="app.mobileOpen" class="app-backdrop" @click="app.closeMobile()" />
        </Transition>

        <div class="app-main">
          <AppTabs @refresh="refreshKey++" />

          <main ref="contentRef" class="app-content">
            <router-view v-slot="{ Component, route: current }">
              <Transition name="page-fade" mode="out-in">
                <component :is="Component" :key="current.path + '#' + refreshKey" />
              </Transition>
            </router-view>
          </main>
        </div>
      </div>
    </template>

    <template v-else>
      <AppSidebar />

      <Transition name="fade">
        <div v-if="app.mobileOpen" class="app-backdrop" @click="app.closeMobile()" />
      </Transition>

      <div class="app-main">
        <AppTopbar />
        <AppTabs @refresh="refreshKey++" />

        <main ref="contentRef" class="app-content">
          <router-view v-slot="{ Component, route: current }">
            <Transition name="page-fade" mode="out-in">
              <component :is="Component" :key="current.path + '#' + refreshKey" />
            </Transition>
          </router-view>
        </main>
      </div>
    </template>
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  height: 100vh;
  height: 100dvh;
  overflow: hidden;
  background: var(--bg);
}

.app-shell.is-full-header {
  flex-direction: column;
}

.app-center {
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
}

.force-password-tip {
  font-size: 13px;
  color: var(--text-3);
}

.app-body {
  display: flex;
  flex: 1;
  min-width: 0;
  min-height: 0;
}

.app-main {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
  min-height: 0;
  height: 100%;
}

.app-content {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 12px 20px 20px;
  background: var(--bg);
}

.app-backdrop {
  position: fixed;
  inset: 0;
  z-index: 150;
  background: var(--overlay);
  display: none;
}

@media (max-width: 1023px) {
  .app-backdrop {
    display: block;
  }

  .app-content {
    padding: 10px 12px 12px;
  }
}

@media (max-width: 640px) {
  .app-content {
    padding: 8px 10px 10px;
  }
}
</style>
