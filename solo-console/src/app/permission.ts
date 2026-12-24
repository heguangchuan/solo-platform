import type { Directive, DirectiveBinding } from 'vue'
import { useAuthStore } from '@/stores/auth'

type AccessValue = string | string[]

function applyAccess(el: HTMLElement, binding: DirectiveBinding<AccessValue>) {
  const auth = useAuthStore()
  el.style.display = auth.hasPermission(binding.value) ? '' : 'none'
}

export const accessDirective: Directive<HTMLElement, AccessValue> = {
  mounted: applyAccess,
  updated: applyAccess,
}
