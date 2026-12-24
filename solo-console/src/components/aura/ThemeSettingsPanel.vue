<script setup lang="ts">
import { computed } from 'vue'
import { ACCENTS, APPEARANCES, MENU_LAYOUTS, RADII, CARD_STYLES, useAppStore } from '@/stores/app'
import BaseIcon from './BaseIcon.vue'

const emit = defineEmits<{ (event: 'close'): void }>()
const app = useAppStore()

const accentList = Object.entries(ACCENTS).map(([key, value]) => ({ key, ...value }))
const activeAccentName = computed(() => ACCENTS[app.accent]?.name || '明亮蓝')
</script>

<template>
  <section class="theme-panel" role="dialog" aria-label="主题设置面板">
    <header class="theme-panel__head">
      <h2>主题设置</h2>
      <button type="button" class="theme-panel__close" aria-label="关闭主题设置" @click="emit('close')">
        <BaseIcon name="close" :size="16" />
      </button>
    </header>

    <div class="theme-panel__body">
      <div class="theme-group">
        <div class="theme-group__head">
          <span class="theme-group__label">外观模式</span>
        </div>
        <div class="theme-segment">
          <button
            v-for="item in APPEARANCES"
            :key="item.key"
            type="button"
            class="theme-segment__btn"
            :class="{ 'is-active': app.appearance === item.key }"
            :aria-pressed="app.appearance === item.key"
            @click="app.setAppearance(item.key)"
          >
            {{ item.label }}
          </button>
        </div>
      </div>

      <div class="theme-group">
        <div class="theme-group__head">
          <span class="theme-group__label">菜单布局</span>
        </div>
        <div class="theme-layouts">
          <button
            v-for="item in MENU_LAYOUTS"
            :key="item.key"
            type="button"
            class="theme-layout"
            :class="{ 'is-active': app.menuLayout === item.key }"
            :aria-pressed="app.menuLayout === item.key"
            @click="app.setMenuLayout(item.key)"
          >
            <span class="theme-layout__preview" aria-hidden="true">
              <svg viewBox="0 0 46 28" fill="none">
                <rect x="1" y="1" width="44" height="26" rx="3" stroke="currentColor" stroke-opacity="0.35" />
                <template v-if="item.key === 'dual'">
                  <rect x="1" y="1" width="8" height="26" rx="2" fill="currentColor" fill-opacity="0.5" />
                  <rect x="9" y="1" width="12" height="26" fill="currentColor" fill-opacity="0.18" />
                  <rect x="21" y="1" width="24" height="6" fill="currentColor" fill-opacity="0.12" />
                </template>
                <template v-else-if="item.key === 'left'">
                  <rect x="1" y="1" width="14" height="26" rx="2" fill="currentColor" fill-opacity="0.5" />
                  <rect x="15" y="1" width="30" height="6" fill="currentColor" fill-opacity="0.12" />
                </template>
                <template v-else-if="item.key === 'top'">
                  <rect x="1" y="1" width="44" height="6" fill="currentColor" fill-opacity="0.5" />
                  <rect x="1" y="7" width="44" height="4" fill="currentColor" fill-opacity="0.12" />
                </template>
                <template v-else-if="item.key === 'mixed'">
                  <rect x="1" y="1" width="44" height="6" fill="currentColor" fill-opacity="0.5" />
                  <rect x="1" y="7" width="14" height="20" rx="1" fill="currentColor" fill-opacity="0.18" />
                  <rect x="15" y="11" width="30" height="4" fill="currentColor" fill-opacity="0.12" />
                </template>
                <template v-else-if="item.key === 'hover'">
                  <rect x="1" y="1" width="14" height="26" rx="2" fill="currentColor" fill-opacity="0.18" />
                  <rect x="15" y="1" width="30" height="6" fill="currentColor" fill-opacity="0.12" />
                  <rect x="15" y="8" width="14" height="14" rx="1" fill="currentColor" fill-opacity="0.55" />
                </template>
                <template v-else>
                  <rect x="1" y="1" width="44" height="6" fill="currentColor" fill-opacity="0.5" />
                  <rect x="1" y="7" width="14" height="20" rx="1" fill="currentColor" fill-opacity="0.18" />
                </template>
              </svg>
            </span>
            <span class="theme-layout__label">{{ item.label }}</span>
          </button>
        </div>
      </div>

      <div class="theme-group">
        <div class="theme-group__head">
          <span class="theme-group__label">主题色</span>
          <span class="theme-group__value">{{ activeAccentName }}</span>
        </div>
        <div class="theme-swatches">
          <button
            v-for="item in accentList"
            :key="item.key"
            type="button"
            class="theme-swatch"
            :class="{ 'is-active': app.accent === item.key }"
            :style="{ '--swatch': item.color }"
            :title="item.name"
            :aria-label="item.name"
            :aria-pressed="app.accent === item.key"
            @click="app.setAccent(item.key)"
          >
            <BaseIcon v-if="app.accent === item.key" name="check" :size="13" :stroke-width="2.4" />
          </button>
        </div>
      </div>

      <div class="theme-group">
        <div class="theme-group__head">
          <span class="theme-group__label">圆角</span>
        </div>
        <div class="theme-segment">
          <button
            v-for="item in RADII"
            :key="item.key"
            type="button"
            class="theme-segment__btn"
            :class="{ 'is-active': app.radius === item.key }"
            :aria-pressed="app.radius === item.key"
            @click="app.setRadius(item.key)"
          >
            {{ item.label }}
          </button>
        </div>
      </div>

      <div class="theme-group">
        <div class="theme-group__head">
          <span class="theme-group__label">卡片样式</span>
        </div>
        <div class="theme-segment theme-segment--2">
          <button
            v-for="item in CARD_STYLES"
            :key="item.key"
            type="button"
            class="theme-segment__btn"
            :class="{ 'is-active': app.cardStyle === item.key }"
            :aria-pressed="app.cardStyle === item.key"
            @click="app.setCardStyle(item.key)"
          >
            {{ item.label }}
          </button>
        </div>
      </div>
    </div>

    <footer class="theme-panel__foot">
      <button type="button" class="theme-reset" @click="app.resetTheme()">
        <BaseIcon name="rotate-ccw" :size="14" />
        <span>重置默认</span>
      </button>
    </footer>
  </section>
</template>

<style scoped>
.theme-panel {
  width: 272px;
  max-height: calc(100vh - 96px);
  display: flex;
  flex-direction: column;
  padding: 14px;
  border-radius: 12px;
  background: #202124;
  color: rgba(255, 255, 255, 0.9);
  box-shadow: 0 16px 40px rgba(0, 0, 0, 0.2);
}

.theme-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 0 2px;
}

.theme-panel__head h2 {
  font-size: 15px;
  font-weight: 600;
  line-height: 22px;
  color: #fff;
}

.theme-panel__close {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 7px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.72);
  transition: background-color 0.16s ease, color 0.16s ease;
}

.theme-panel__close:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.1);
}

.theme-panel__body {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 14px;
  min-height: 0;
  overflow-y: auto;
  scrollbar-width: none;
}

.theme-panel__body::-webkit-scrollbar {
  display: none;
}

.theme-group {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.theme-group__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 0 2px;
}

.theme-group__label {
  font-size: 12px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.55);
}

.theme-group__value {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.75);
}

.theme-segment {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 4px;
  padding: 4px;
  border-radius: 10px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  background: rgba(255, 255, 255, 0.05);
}

.theme-segment--2 {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.theme-segment__btn {
  height: 30px;
  min-width: 0;
  border-radius: 7px;
  font-size: 12.5px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.62);
  white-space: nowrap;
  transition: background-color 0.16s ease, color 0.16s ease;
}

.theme-segment__btn:hover {
  color: rgba(255, 255, 255, 0.9);
  background: rgba(255, 255, 255, 0.08);
}

.theme-segment__btn.is-active {
  color: #fff;
  background: rgba(255, 255, 255, 0.16);
}

.theme-layouts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.theme-layout {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  padding: 7px 4px 6px;
  border-radius: 9px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  background: rgba(255, 255, 255, 0.04);
  color: rgba(255, 255, 255, 0.62);
  transition: border-color 0.16s ease, background-color 0.16s ease, color 0.16s ease;
}

.theme-layout:hover {
  color: rgba(255, 255, 255, 0.88);
  background: rgba(255, 255, 255, 0.08);
}

.theme-layout.is-active {
  color: #fff;
  border-color: rgba(255, 255, 255, 0.42);
  background: rgba(255, 255, 255, 0.14);
}

.theme-layout__preview {
  display: block;
  width: 100%;
  max-width: 52px;
  line-height: 0;
}

.theme-layout__preview svg {
  display: block;
  width: 100%;
  height: auto;
}

.theme-layout__label {
  font-size: 11.5px;
  font-weight: 500;
  line-height: 1.2;
  white-space: nowrap;
}

.theme-swatches {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 2px;
}

.theme-swatch {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: var(--swatch);
  color: #fff;
  box-shadow: 0 0 0 2px #202124, 0 0 0 3px transparent;
  transition: box-shadow 0.16s ease, transform 0.16s ease;
}

.theme-swatch:hover {
  transform: scale(1.06);
}

.theme-swatch.is-active {
  box-shadow: 0 0 0 2px #202124, 0 0 0 3.5px var(--swatch);
}

.theme-panel__foot {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

.theme-reset {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  height: 34px;
  border-radius: 8px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  background: rgba(255, 255, 255, 0.06);
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.82);
  transition: background-color 0.16s ease, color 0.16s ease;
}

.theme-reset:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.12);
}
</style>
