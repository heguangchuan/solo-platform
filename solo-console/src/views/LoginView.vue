<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { loginApi } from '@/api/auth'
import { useAppStore } from '@/stores/app'
import { useAuthStore } from '@/stores/auth'
import BaseIcon from '@/components/aura/BaseIcon.vue'

const REMEMBER_KEY = 'solo-console-login-user'

const app = useAppStore()
const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const form = reactive({ username: '', password: '' })
const remember = ref(true)
const loading = ref(false)
const errors = reactive({ username: '', password: '' })

function prefillUsername() {
  try {
    form.username = localStorage.getItem(REMEMBER_KEY) || ''
  } catch {
    /* 隐私模式下忽略本地存储异常 */
  }
}

function rememberUsername() {
  try {
    if (remember.value) localStorage.setItem(REMEMBER_KEY, form.username.trim())
    else localStorage.removeItem(REMEMBER_KEY)
  } catch {
    /* 隐私模式下忽略本地存储异常 */
  }
}

async function submit() {
  if (loading.value) return
  errors.username = form.username.trim() ? '' : '请输入账号'
  errors.password = form.password ? '' : '请输入密码'
  if (errors.username || errors.password) return

  loading.value = true
  try {
    const result = await loginApi({
      username: form.username.trim(),
      password: form.password,
    })
    rememberUsername()
    auth.setTokens(result.data)
    await router.push(String(route.query.redirect || '/'))
  } catch {
    // 请求层已经统一提示错误，这里只保留表单状态。
  } finally {
    loading.value = false
  }
}

onMounted(prefillUsername)
</script>

<template>
  <main class="entry" :class="{ night: app.theme === 'dark' }">
    <svg class="waves" viewBox="0 0 1440 900" preserveAspectRatio="none" aria-hidden="true">
      <defs>
        <linearGradient id="flow" x2="1" y2="0">
          <stop stop-color="#3579ff" />
          <stop offset=".5" stop-color="#8982ff" />
          <stop offset="1" stop-color="#259cff" />
        </linearGradient>
      </defs>
      <g fill="none" stroke="url(#flow)" stroke-width="1">
        <path v-for="n in 76" :key="n"
          :d="`M-20 ${355+n*5} C290 ${260+n*8} 370 ${1020-n*6} 800 ${605+n*2} S1180 ${55+n*8} 1460 ${355+n*2}`"
          :opacity=".48 - n*.005" />
      </g>
    </svg>
    <header>
      <div class="brand">
        <svg width="36" height="36" viewBox="0 0 36 36" aria-hidden="true">
          <path fill="#4265ff" d="M1 32 15 4h7L8 32Z"/>
          <path fill="#789aff" d="M23 7 35 32h-8l-8-17Z"/>
          <path fill="#4265ff" d="M15 23h9l3 6H12Z"/>
        </svg>
        Solo Console
      </div>
      <button type="button" :aria-label="app.theme === 'dark' ? '切换到浅色模式' : '切换到深色模式'" @click="app.toggleTheme()">
        <BaseIcon :name="app.theme === 'dark' ? 'sun' : 'moon'" :size="19" />
      </button>
    </header>

    <form @submit.prevent="submit" aria-labelledby="login-title">
      <h1 id="login-title">登录控制台</h1>
      <p>使用你的管理账号继续</p>
      <div class="field">
        <label for="account">用户账号</label>
        <el-input id="account" v-model="form.username" placeholder="请输入账号" autocomplete="username"
          clearable :disabled="loading" @input="errors.username = ''">
          <template #prefix><BaseIcon name="user" :size="18" /></template>
        </el-input>
        <small role="alert">{{ errors.username }}</small>
      </div>
      <div class="field">
        <label for="password">登录密码</label>
        <el-input id="password" v-model="form.password" type="password" placeholder="请输入密码"
          autocomplete="current-password" show-password clearable :disabled="loading" @input="errors.password = ''">
          <template #prefix><BaseIcon name="lock" :size="18" /></template>
        </el-input>
        <small role="alert">{{ errors.password }}</small>
      </div>
      <div class="options">
        <el-checkbox v-model="remember" :disabled="loading">记住账号</el-checkbox>
        <span>忘记密码请联系管理员</span>
      </div>
      <el-button class="submit" type="primary" native-type="submit" :loading="loading">
        <template #icon><BaseIcon name="arrow-right" :size="18" /></template>
        {{ loading ? '登录中…' : '登录' }}
      </el-button>
    </form>
  </main>
</template>

<style scoped>
.entry {
  --ink: #172642;
  --muted: #697890;
  --surface: #fffffffa;
  --line: #dce3ef;
  --el-color-primary: #365ff2;
  position: relative;
  isolation: isolate;
  display: grid;
  place-items: center;
  height: 100dvh;
  overflow: auto;
  padding: 94px 20px;
  color: var(--ink);
  background: radial-gradient(ellipse at 50% 34%, #fff 8%, transparent 62%),
    linear-gradient(150deg, #dceaff, #f6f8ff 48%, #d6e6ff);
}

.night {
  --ink: #edf3ff;
  --muted: #a0afc8;
  --surface: #111d33fa;
  --line: #31405a;
  background: radial-gradient(ellipse at center, #1c3464, #080f20 78%);
}

.waves {
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
  z-index: -1;
}

header, .brand, .options {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

header {
  position: absolute;
  inset: 28px 4% auto;
}

.brand {
  gap: 10px;
  font: 700 22px Arial, sans-serif;
  letter-spacing: -.6px;
}

header button {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  border: 1px solid var(--line);
  background: var(--surface);
  color: inherit;
  cursor: pointer;
}

header button:hover { color: #527aff; }

form {
  width: min(440px, 100%);
  min-width: 0;
  padding: 44px;
  border-radius: 24px;
  background: var(--surface);
  box-shadow: 0 26px 80px #183f941c, 0 3px 12px #16358009;
  border: 1px solid var(--line);
}

h1 { margin: 0; font-size: 30px; line-height: 1.35; }
p { margin: 8px 0 32px; color: var(--muted); font-size: 14px; }
.field { position: relative; padding-bottom: 25px; }
.field > label { display: block; margin-bottom: 9px; font-size: 14px; font-weight: 600; }
small { position: absolute; bottom: 4px; left: 0; color: var(--el-color-danger); }

.field :deep(.el-input__wrapper) {
  min-height: 48px;
  border-radius: 10px;
  padding: 0 14px;
  background: transparent;
}

.field :deep(input) { color: var(--ink); font-size: 15px; }
.options { flex-wrap: wrap; color: var(--muted); font-size: 13px; margin: -5px 0 22px; }
.options :deep(.el-checkbox__label) { color: var(--ink); font-size: 13px; }

.submit {
  width: 100%;
  height: 48px;
  border-radius: 10px;
  font-size: 16px;
  font-weight: 600;
  background: linear-gradient(110deg, #346fff, #494eef);
  border: 0;
  box-shadow: 0 8px 20px #355eff30;
}

.submit:hover { filter: brightness(1.08); }

@media (max-width: 520px) {
  header { inset: 20px 20px auto; }
  form { padding: 30px 22px; }
  h1 { font-size: 26px; }
}
</style>
