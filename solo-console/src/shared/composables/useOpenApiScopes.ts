import { computed, ref } from 'vue'
import { getOpenApiScopeListApi } from '@/api/openapi'
import type { OpenApiScope } from '@/types/api'

// 模块级单例：scope 目录在管理端全局只需加载一次，供列表回显 / inspector 摘要 / 授权面板共用
const scopes = ref<OpenApiScope[]>([])
const loaded = ref(false)
const loading = ref(false)
let loadPromise: Promise<void> | null = null

async function ensureLoaded(): Promise<void> {
  if (loaded.value) return
  if (loadPromise) return loadPromise
  loading.value = true
  loadPromise = getOpenApiScopeListApi()
    .then((res) => {
      scopes.value = res.data
      loaded.value = true
    })
    .finally(() => {
      loading.value = false
      loadPromise = null
    })
  return loadPromise
}

const scopeByCode = computed(() => new Map(scopes.value.map((scope) => [scope.code, scope])))

/** scope 码 → 4 字权限项名称；目录里没有时回退为原始码 */
const nameOf = (code: string) => scopeByCode.value.get(code)?.name ?? code

/** 逗号分隔的 scope 串 → 名称数组 */
const namesOf = (scopesValue?: string): string[] =>
  (scopesValue ?? '')
    .split(',')
    .map((code) => code.trim())
    .filter(Boolean)
    .map(nameOf)

/** 按权限组聚合，保持后端返回顺序 */
const groups = computed(() => {
  const map = new Map<string, OpenApiScope[]>()
  for (const scope of scopes.value) {
    const list = map.get(scope.group) ?? []
    list.push(scope)
    map.set(scope.group, list)
  }
  return [...map.entries()].map(([name, items]) => ({ name, items }))
})

export function useOpenApiScopes() {
  return { scopes, loaded, loading, ensureLoaded, scopeByCode, nameOf, namesOf, groups }
}
