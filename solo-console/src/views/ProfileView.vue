<template>
  <div class="app-profile-page">
    <div class="app-profile-layout">
      <section class="card app-profile-card">
        <div class="app-profile-identity">
          <el-avatar :size="64" :src="auth.user?.avatar || undefined" class="app-profile-avatar">
            {{ initial }}
          </el-avatar>
          <div class="app-profile-identity-name">{{ auth.user?.nickname || '—' }}</div>
          <div class="app-profile-identity-account">@{{ auth.user?.username || '—' }}</div>
        </div>

        <el-divider class="app-profile-divider" />

        <div class="app-profile-info">
          <div class="app-profile-info-row">
            <span class="app-profile-info-label">
              <BaseIcon name="user" :size="14" />用户账号
            </span>
            <span class="app-profile-info-value">{{ auth.user?.username || '—' }}</span>
          </div>
          <div class="app-profile-info-row">
            <span class="app-profile-info-label">
              <BaseIcon name="user-circle" :size="14" />用户昵称
            </span>
            <span class="app-profile-info-value">{{ auth.user?.nickname || '—' }}</span>
          </div>
          <div class="app-profile-info-row">
            <span class="app-profile-info-label">
              <BaseIcon name="phone" :size="14" />手机号码
            </span>
            <span class="app-profile-info-value">{{ auth.user?.phone || '—' }}</span>
          </div>
          <div class="app-profile-info-row">
            <span class="app-profile-info-label">
              <BaseIcon name="mail" :size="14" />邮箱地址
            </span>
            <span class="app-profile-info-value">{{ auth.user?.email || '—' }}</span>
          </div>
          <div class="app-profile-info-row">
            <span class="app-profile-info-label">
              <BaseIcon name="circle" :size="14" />账号状态
            </span>
            <StatusBadge :status="auth.user?.status === 1 ? 'active' : 'disabled'" type="user" />
          </div>
        </div>

        <el-alert
          v-if="auth.user?.pwdResetRequired === 1"
          class="app-profile-alert"
          type="warning"
          :closable="false"
          show-icon
          title="当前为初始密码，请在右侧尽快修改。"
        />
      </section>

      <section class="card app-profile-editor">
        <el-tabs v-model="activeTab" class="app-profile-tabs">
          <el-tab-pane name="profile">
            <template #label>
              <span class="app-profile-tab-label"><BaseIcon name="user" :size="15" />用户资料</span>
            </template>
            <el-form
              ref="profileFormRef"
              class="app-profile-form"
              :model="profileForm"
              :rules="profileRules"
              label-position="right"
              label-width="96px"
            >
              <el-form-item label="用户昵称" prop="nickname">
                <el-input v-model="profileForm.nickname" clearable placeholder="请输入用户昵称" />
              </el-form-item>
              <el-form-item label="手机号码" prop="phone">
                <el-input v-model="profileForm.phone" clearable placeholder="请输入手机号码" />
              </el-form-item>
              <el-form-item label="邮箱地址" prop="email">
                <el-input v-model="profileForm.email" clearable placeholder="请输入邮箱地址" />
              </el-form-item>
            </el-form>
            <div class="app-profile-footer">
              <el-button @click="syncProfile">
                <template #icon><BaseIcon name="refresh" :size="14" /></template>
                重置
              </el-button>
              <el-button type="primary" :loading="savingProfile" @click="saveProfile">
                <template #icon><BaseIcon name="check" :size="14" /></template>
                保存
              </el-button>
            </div>
          </el-tab-pane>

          <el-tab-pane name="password">
            <template #label>
              <span class="app-profile-tab-label"><BaseIcon name="key" :size="15" />修改密码</span>
            </template>
            <el-alert
              class="app-profile-alert"
              type="warning"
              :closable="false"
              show-icon
              title="密码强度要求"
            >
              <ul class="app-profile-password-rules">
                <li>{{ PASSWORD_RULE_TEXT }}</li>
                <li>不能与原密码相同</li>
                <li>修改成功后需要重新登录</li>
              </ul>
            </el-alert>
            <el-form
              ref="passwordFormRef"
              class="app-profile-form"
              :model="passwordForm"
              :rules="passwordRules"
              label-position="right"
              label-width="96px"
            >
              <el-form-item label="当前密码" prop="oldPassword">
                <el-input v-model="passwordForm.oldPassword" type="password" show-password clearable placeholder="请输入当前密码" />
              </el-form-item>
              <el-form-item label="新设密码" prop="newPassword">
                <el-input v-model="passwordForm.newPassword" type="password" show-password clearable placeholder="请输入新密码" autocomplete="new-password" />
              </el-form-item>
              <el-form-item label="确认密码" prop="confirmPassword">
                <el-input v-model="passwordForm.confirmPassword" type="password" show-password clearable placeholder="请再次输入新密码" />
              </el-form-item>
            </el-form>
            <div class="app-profile-footer">
              <el-button @click="passwordFormRef?.resetFields()">
                <template #icon><BaseIcon name="refresh" :size="14" /></template>
                重置
              </el-button>
              <el-button type="primary" :loading="savingPassword" @click="savePassword">
                <template #icon><BaseIcon name="check" :size="14" /></template>
                保存
              </el-button>
            </div>
          </el-tab-pane>
        </el-tabs>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { changePasswordApi, updateProfileApi } from '@/api/auth'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import StatusBadge from '@/components/aura/StatusBadge.vue'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { isStrongPassword, PASSWORD_RULE_TEXT } from '@/utils/password'

const auth = useAuthStore()
const router = useRouter()
const toast = useToastStore()

const activeTab = ref('profile')
const profileFormRef = ref<FormInstance>()
const passwordFormRef = ref<FormInstance>()
const savingProfile = ref(false)
const savingPassword = ref(false)

const profileForm = reactive({ nickname: '', email: '', phone: '' })
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const initial = computed(
  () => auth.user?.nickname?.slice(0, 1) || auth.user?.username?.slice(0, 1) || '?',
)

const profileRules: FormRules = {
  nickname: [{ required: true, message: '请输入用户昵称', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
}

const passwordRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新设密码', trigger: 'blur' },
    {
      validator: (_rule, value: string, callback) => {
        if (!isStrongPassword(value || '')) callback(new Error('密码不符合强度要求'))
        else callback()
      },
      trigger: 'blur',
    },
    {
      validator: (_rule, _value, callback) => {
        if (passwordForm.newPassword === passwordForm.oldPassword) {
          callback(new Error('新设密码不能与原密码相同'))
        } else callback()
      },
      trigger: 'blur',
    },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新设密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== passwordForm.newPassword) callback(new Error('两次输入的新设密码不一致'))
        else callback()
      },
      trigger: 'blur',
    },
  ],
}

function syncProfile() {
  profileForm.nickname = auth.user?.nickname ?? ''
  profileForm.email = auth.user?.email ?? ''
  profileForm.phone = auth.user?.phone ?? ''
  profileFormRef.value?.clearValidate()
}

async function saveProfile() {
  if (!profileFormRef.value) return
  try {
    await profileFormRef.value.validate()
  } catch {
    return
  }
  savingProfile.value = true
  try {
    await updateProfileApi({
      nickname: profileForm.nickname,
      email: profileForm.email || undefined,
      phone: profileForm.phone || undefined,
    })
    await auth.loadProfile()
    toast.success('资料已更新')
  } catch {
    // 请求层已经统一提示错误。
  } finally {
    savingProfile.value = false
  }
}

async function savePassword() {
  if (!passwordFormRef.value) return
  try {
    await passwordFormRef.value.validate()
  } catch {
    return
  }
  savingPassword.value = true
  try {
    await changePasswordApi({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
    })
    passwordFormRef.value.resetFields()
    // 后端改密会撤销双 token，清掉本地登录态，用新密码重新登录
    toast.success('密码已修改，请重新登录')
    auth.logout()
    await router.replace('/login')
  } catch {
    // 请求层已经统一提示错误。
  } finally {
    savingPassword.value = false
  }
}

onMounted(() => {
  syncProfile()
})
</script>
