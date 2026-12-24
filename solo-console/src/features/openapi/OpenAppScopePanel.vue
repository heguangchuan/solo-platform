<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useOpenApiScopes } from '@/shared/composables/useOpenApiScopes'
import type { OpenApiScope } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'

const props = defineProps<{ modelValue?: string }>()
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()

const { groups, loading, ensureLoaded } = useOpenApiScopes()
const keyword = ref('')

const selectedCodes = computed(() =>
  (props.modelValue ?? '')
    .split(',')
    .map((code) => code.trim())
    .filter(Boolean),
)

const filteredGroups = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return groups.value
  return groups.value
    .map((group) => ({
      ...group,
      items: group.items.filter(
        (scope) => scope.name.toLowerCase().includes(kw) || scope.code.toLowerCase().includes(kw),
      ),
    }))
    .filter((group) => group.items.length > 0)
})

const unknownCodes = computed(() => {
  const known = new Set(groups.value.flatMap((group) => group.items.map((scope) => scope.code)))
  return selectedCodes.value.filter((code) => !known.has(code))
})

const groupSelectedCount = (group: { items: OpenApiScope[] }) =>
  group.items.filter((scope) => selectedCodes.value.includes(scope.code)).length

const isGroupAllSelected = (group: { items: OpenApiScope[] }) =>
  group.items.length > 0 && group.items.every((scope) => selectedCodes.value.includes(scope.code))

function toggleGroup(group: { items: OpenApiScope[] }) {
  const codes = group.items.map((scope) => scope.code)
  const next = isGroupAllSelected(group)
    ? selectedCodes.value.filter((code) => !codes.includes(code))
    : [...new Set([...selectedCodes.value, ...codes])]
  emit('update:modelValue', next.join(','))
}

function toggle(code: string) {
  const next = selectedCodes.value.includes(code)
    ? selectedCodes.value.filter((item) => item !== code)
    : [...selectedCodes.value, code]
  emit('update:modelValue', next.join(','))
}

const clearAll = () => emit('update:modelValue', '')

const endpointTitle = (scope: OpenApiScope) =>
  scope.endpoints.map((item) => `${item.method} ${item.path} ${item.summary}`.trim()).join('\n')

onMounted(ensureLoaded)
</script>

<template>
  <div class="scope-panel">
    <div class="scope-panel__head">
      <span class="scope-panel__hint">勾选的权限决定该应用可调用的开放接口</span>
      <span class="scope-panel__count">已选 {{ selectedCodes.length }} 项</span>
    </div>

    <el-input
      v-model="keyword"
      class="scope-panel__search"
      placeholder="搜索权限名称或 scope 编码"
      clearable
    >
      <template #prefix><BaseIcon name="search" :size="14" /></template>
    </el-input>

    <div v-if="loading" class="scope-panel__loading">正在加载授权范围…</div>

    <template v-else>
      <div class="scope-panel__groups">
        <section v-for="group in filteredGroups" :key="group.name" class="scope-group">
          <header class="scope-group__head">
            <div class="scope-group__title">
              <strong>{{ group.name }}</strong>
              <span>{{ groupSelectedCount(group) }}/{{ group.items.length }}</span>
            </div>
            <button type="button" class="scope-panel__link" @click="toggleGroup(group)">
              {{ isGroupAllSelected(group) ? '取消全选' : '全选' }}
            </button>
          </header>
          <div class="scope-group__items">
            <label
              v-for="scope in group.items"
              :key="scope.code"
              class="scope-item"
              :class="{ 'is-active': selectedCodes.includes(scope.code) }"
              :title="endpointTitle(scope)"
            >
              <el-checkbox
                :model-value="selectedCodes.includes(scope.code)"
                @change="toggle(scope.code)"
              />
              <span class="scope-item__text" @click.prevent="toggle(scope.code)">
                <strong>{{ scope.name }}</strong>
                <code>{{ scope.code }}</code>
              </span>
              <span class="scope-item__meta">{{ scope.endpoints.length }} 个接口</span>
            </label>
          </div>
        </section>
      </div>

      <div v-if="unknownCodes.length" class="scope-panel__unknown">
        <div class="scope-panel__unknown-title">目录中不存在（建议移除）</div>
        <div class="scope-panel__unknown-list">
          <button
            v-for="code in unknownCodes"
            :key="code"
            type="button"
            class="scope-panel__unknown-chip"
            :title="'点击移除 ' + code"
            @click="toggle(code)"
          >
            {{ code }} ×
          </button>
        </div>
      </div>

      <div v-if="!filteredGroups.length && !unknownCodes.length" class="scope-panel__empty">
        没有匹配的权限项
      </div>
    </template>

    <div class="scope-panel__foot">
      <el-button plain :disabled="!selectedCodes.length" @click="clearAll">
        <template #icon><BaseIcon name="trash" :size="14" /></template>
        清空
      </el-button>
    </div>
  </div>
</template>

<style scoped>
.scope-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
}

.scope-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 12.5px;
  color: var(--text-3);
}

.scope-panel__count {
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.scope-panel__search {
  width: 100%;
}

.scope-panel__loading,
.scope-panel__empty {
  padding: 40px 0;
  text-align: center;
  font-size: 13px;
  color: var(--text-3);
}

.scope-panel__groups {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-height: 340px;
  overflow-y: auto;
  padding-right: 2px;
}

.scope-group__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.scope-group__title {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.scope-group__title strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-1);
}

.scope-group__title span {
  font-size: 12px;
  color: var(--text-3);
  font-variant-numeric: tabular-nums;
}

.scope-panel__link {
  border: 0;
  background: none;
  padding: 0;
  font-size: 12.5px;
  color: var(--primary);
  cursor: pointer;
}

.scope-group__items {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.scope-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 12px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border-soft);
  background: var(--surface);
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease;
}

.scope-item:hover {
  border-color: var(--border-strong);
  background: var(--surface-2);
}

.scope-item.is-active {
  border-color: rgba(var(--primary-rgb), 0.45);
  background: var(--primary-softer);
}

.scope-item__text {
  display: flex;
  flex-direction: column;
  gap: 1px;
  flex: 1;
  min-width: 0;
}

.scope-item__text strong {
  font-size: 13px;
  font-weight: 500;
  color: var(--text-1);
}

.scope-item__text code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11.5px;
  color: var(--text-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.scope-item__meta {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--text-3);
}

.scope-panel__unknown {
  padding: 8px 10px;
  border-radius: var(--radius-sm);
  background: var(--danger-soft);
}

.scope-panel__unknown-title {
  margin-bottom: 6px;
  font-size: 12px;
  color: var(--danger);
}

.scope-panel__unknown-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.scope-panel__unknown-chip {
  padding: 2px 8px;
  border-radius: var(--radius-xs);
  border: 0;
  background: rgba(var(--danger-rgb), 0.12);
  color: var(--danger);
  font-family: ui-monospace, monospace;
  font-size: 12px;
  cursor: pointer;
}

.scope-panel__foot {
  display: flex;
  justify-content: flex-end;
  padding-top: 10px;
  border-top: 1px solid var(--border-soft);
}
</style>
