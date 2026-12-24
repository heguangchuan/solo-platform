import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { getProfileApi } from '@/api/auth'
import type { TokenPair, UserProfile } from '@/types/api'

const TOKEN_KEY = 'solo_token'
const REFRESH_KEY = 'solo_refresh_token'

/** 模板骨架的登录态 store：双 token + 用户档案（solo 后端契约与模板一致）。 */
export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const refreshToken = ref(localStorage.getItem(REFRESH_KEY) || '')
  const user = ref<UserProfile | null>(null)

  const isLogin = computed(() => !!token.value)

  const setTokens = (pair: TokenPair) => {
    token.value = pair.token
    refreshToken.value = pair.refreshToken
    if (pair.user) user.value = pair.user
    localStorage.setItem(TOKEN_KEY, pair.token)
    localStorage.setItem(REFRESH_KEY, pair.refreshToken)
  }

  const loadProfile = async () => {
    const profileResult = await getProfileApi()
    user.value = profileResult.data
  }

  /** solo 无后端权限体系，恒放行（保留模板 v-access 指令兼容） */
  const hasPermission = (_required: string | string[]) => true

  const logout = () => {
    token.value = ''
    refreshToken.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(REFRESH_KEY)
  }

  return { token, refreshToken, user, isLogin, setTokens, loadProfile, hasPermission, logout }
})
