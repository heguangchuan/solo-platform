import { computed, onScopeDispose, ref, shallowReactive, shallowRef, type Ref } from 'vue'
import type { PageResult } from '@/types/api'

interface Pagination {
  page?: number
  pageSize?: number
}

interface ListOptions<Row> {
  pageSize?: number
  onReload?: () => void
  onPage?: (rows: Row[]) => void
}

export const usePaginatedList = <Query extends Pagination, Row>(
  request: (params: Query) => Promise<{ data: PageResult<Row> }>,
  options: ListOptions<Row> = {},
) => {
  type Filters = Omit<Query, keyof Pagination>
  const draft = shallowReactive<Partial<Filters>>({})
  const filters = shallowRef<Partial<Filters>>({})
  const hasActiveFilters = computed(() => Object.keys(filters.value).length > 0)
  const rows = ref([]) as Ref<Row[]>
  const total = ref(0)
  const selectedIds = ref<string[]>([])
  const scrollRef = ref<{ scrollToTop: () => void } | null>(null)
  const loading = ref(false)
  const loadingMore = ref(false)
  const finished = ref(false)
  const pageSize = options.pageSize ?? 40
  let nextPage = 1
  let generation = 0

  // 新查询或页面销毁后，忽略旧请求的结果和加载状态。
  onScopeDispose(() => { generation++ })

  const fetchPage = async (page: number) => {
    const current = generation
    const busy = page === 1 ? loading : loadingMore
    busy.value = true
    try {
      const { data } = await request({ ...filters.value, page, pageSize } as Query)
      if (current !== generation) return
      rows.value = page === 1 ? data.rows : rows.value.concat(data.rows)
      total.value = data.total
      finished.value = rows.value.length >= data.total || data.rows.length === 0
      nextPage = page + 1
      options.onPage?.(data.rows)
    } catch {
      // 请求层统一提示，阻止滚动观察器在失败时重复请求。
      if (current === generation) finished.value = true
    } finally {
      if (current === generation) busy.value = false
    }
  }

  const loadMore = () => {
    if (loading.value || loadingMore.value || finished.value || nextPage === 1) return
    return fetchPage(nextPage)
  }

  const reload = () => {
    generation++
    loadingMore.value = false
    finished.value = false
    rows.value = []
    total.value = 0
    selectedIds.value = []
    scrollRef.value?.scrollToTop()
    options.onReload?.()
    return fetchPage(1)
  }

  const applyFilters = () => {
    // 保留 0 和 false，滚动加载和导出只使用已提交的条件。
    const applied: Partial<Filters> = {}
    for (const key of Object.keys(draft) as (keyof Filters)[]) {
      const value = draft[key]
      const normalized = typeof value === 'string' ? value.trim() : value
      if (normalized != null && normalized !== '') applied[key] = normalized as Filters[typeof key]
    }
    filters.value = applied
    return reload()
  }

  const resetAll = () => {
    for (const key of Object.keys(draft) as (keyof Filters)[]) delete draft[key]
    return applyFilters()
  }

  return {
    draft, filters, hasActiveFilters, applyFilters, resetAll,
    rows, total, selectedIds, scrollRef, loading, loadingMore, finished, reload, loadMore,
  }
}
