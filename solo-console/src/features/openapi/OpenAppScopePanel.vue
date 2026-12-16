<template>
  <div class="space-y-3">
    <div class="flex items-center justify-between">
      <p class="text-[11px] text-muted-foreground">勾选的权限决定该应用可调用的开放接口</p>
      <span class="shrink-0 text-[11px] text-muted-foreground">已选 {{ selectedCodes.length }} 项</span>
    </div>

    <!-- 搜索 -->
    <div class="flex items-center gap-2 rounded-md border border-border px-2.5 focus-within:border-primary/50">
      <IconSearch class="size-3.5 shrink-0 text-muted-foreground" />
      <input
        v-model="keyword"
        class="h-8 min-w-0 flex-1 bg-transparent text-xs outline-none placeholder:text-muted-foreground"
        placeholder="搜索权限名称或 scope 编码"
      />
      <button
        v-if="keyword"
        type="button"
        class="shrink-0 text-muted-foreground hover:text-foreground"
        title="清除搜索"
        @click="keyword = ''"
      >
        <IconX class="size-3.5" />
      </button>
    </div>

    <!-- 权限分组列表 -->
    <div>
      <div
        v-if="loading"
        class="flex items-center justify-center gap-2 py-12 text-xs text-muted-foreground"
      >
        <IconLoader2 class="size-4 animate-spin" />
        正在加载授权范围…
      </div>

      <template v-else>
        <section v-for="group in filteredGroups" :key="group.name" class="mb-4 last:mb-0">
          <div class="mb-1.5 flex items-center justify-between">
            <div class="flex items-center gap-2">
              <span class="text-[13px] font-medium">{{ group.name }}</span>
              <span class="text-[11px] text-muted-foreground">
                {{ groupSelectedCount(group) }}/{{ group.items.length }}
              </span>
            </div>
            <button
              type="button"
              class="text-[11px] text-muted-foreground hover:text-foreground"
              @click="toggleGroup(group)"
            >
              {{ isGroupAllSelected(group) ? '取消全选' : '全选' }}
            </button>
          </div>
          <div class="space-y-1">
            <button
              v-for="scope in group.items"
              :key="scope.code"
              type="button"
              class="flex w-full items-center gap-3 rounded-md border px-3 py-2 text-left transition-colors hover:bg-muted/40"
              :class="
                selectedCodes.includes(scope.code)
                  ? 'border-primary/40 bg-primary/5'
                  : 'border-border'
              "
              :title="endpointTitle(scope)"
              @click="toggle(scope.code)"
            >
              <Checkbox
                as="span"
                :model-value="selectedCodes.includes(scope.code)"
                tabindex="-1"
                class="pointer-events-none inline-block"
              />
              <span class="min-w-0 flex-1">
                <span class="block text-xs font-medium">{{ scope.name }}</span>
                <span class="block truncate font-mono text-[11px] text-muted-foreground">
                  {{ scope.code }}
                </span>
              </span>
              <span class="shrink-0 text-[11px] text-muted-foreground">
                {{ scope.endpoints.length }} 个接口
              </span>
            </button>
          </div>
        </section>

        <div v-if="unknownCodes.length" class="mb-4">
          <div class="mb-1.5 text-[11px] text-destructive/80">目录中不存在（建议移除）</div>
          <div class="flex flex-wrap gap-1">
            <button
              v-for="code in unknownCodes"
              :key="code"
              type="button"
              class="rounded bg-destructive/10 px-2 py-1 font-mono text-[11px] text-destructive hover:bg-destructive/20"
              :title="'点击移除 ' + code"
              @click="toggle(code)"
            >
              {{ code }} ×
            </button>
          </div>
        </div>

        <div
          v-if="!filteredGroups.length && !unknownCodes.length"
          class="py-12 text-center text-xs text-muted-foreground"
        >
          没有匹配的权限项
        </div>
      </template>
    </div>

    <div class="flex justify-end border-t border-border pt-3">
      <Button
        variant="ghost"
        size="sm"
        :disabled="!selectedCodes.length"
        @click="clearAll"
      >
        清空选择
      </Button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Checkbox } from '@/components/ui/checkbox'
import Button from '@/components/ui/button/Button.vue'
import { IconSearch, IconX, IconLoader2 } from '@tabler/icons-vue'
import { useOpenApiScopes } from '@/shared/composables/useOpenApiScopes'
import type { OpenApiScope } from '@/types/api'

const props = defineProps<{ modelValue?: string }>()
const emit = defineEmits<{
  'update:modelValue': [value: string]
}>()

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
        (scope) =>
          scope.name.toLowerCase().includes(kw) ||
          scope.code.toLowerCase().includes(kw),
      ),
    }))
    .filter((group) => group.items.length > 0)
})

const unknownCodes = computed(() => {
  const known = new Set(groups.value.flatMap((group) => group.items.map((s) => s.code)))
  return selectedCodes.value.filter((code) => !known.has(code))
})

const groupSelectedCount = (group: { items: OpenApiScope[] }) =>
  group.items.filter((scope) => selectedCodes.value.includes(scope.code)).length

const isGroupAllSelected = (group: { items: OpenApiScope[] }) =>
  group.items.length > 0 &&
  group.items.every((scope) => selectedCodes.value.includes(scope.code))

const toggleGroup = (group: { items: OpenApiScope[] }) => {
  const codes = group.items.map((scope) => scope.code)
  const next = isGroupAllSelected(group)
    ? selectedCodes.value.filter((code) => !codes.includes(code))
    : [...new Set([...selectedCodes.value, ...codes])]
  emit('update:modelValue', next.join(','))
}

const toggle = (code: string) => {
  const next = selectedCodes.value.includes(code)
    ? selectedCodes.value.filter((item) => item !== code)
    : [...selectedCodes.value, code]
  emit('update:modelValue', next.join(','))
}

const clearAll = () => emit('update:modelValue', '')

const endpointTitle = (scope: OpenApiScope) =>
  scope.endpoints
    .map((item) => `${item.method} ${item.path} ${item.summary}`.trim())
    .join('\n')

onMounted(ensureLoaded)
</script>
