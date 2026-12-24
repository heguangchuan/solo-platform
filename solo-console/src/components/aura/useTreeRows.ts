import { computed, ref, type Ref } from 'vue'

export function useTreeRows<T extends { id: string; children?: T[] }>(roots: Ref<T[]>) {
  const expandedKeys = ref<string[]>([])
  const allRows = computed(() => {
    const rows: { node: T; depth: number }[] = []
    function visit(node: T, depth: number) {
      rows.push({ node, depth })
      node.children?.forEach(child => visit(child, depth + 1))
    }
    roots.value.forEach(node => visit(node, 0))
    return rows
  })
  const branchKeys = computed(() => allRows.value
    .filter(({ node }) => node.children?.length)
    .map(({ node }) => String(node.id)))
  const expanded = computed(() => new Set(expandedKeys.value))
  const allExpanded = computed(() =>
    branchKeys.value.length > 0 && branchKeys.value.every(id => expanded.value.has(id)),
  )
  const visibleKeys = computed(() => {
    const keys = new Set<string>()
    function visit(node: T) {
      const id = String(node.id)
      keys.add(id)
      if (expanded.value.has(id)) node.children?.forEach(visit)
    }
    roots.value.forEach(visit)
    return keys
  })

  function toggleExpandAll() {
    expandedKeys.value = allExpanded.value ? [] : [...branchKeys.value]
  }

  return { allRows, visibleKeys, expandedKeys, allExpanded, toggleExpandAll }
}
