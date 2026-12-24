<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { changePasswordApi } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { isStrongPassword, PASSWORD_RULE_TEXT } from '@/utils/password'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseModal from '@/components/aura/BaseModal.vue'

const auth = useAuthStore()
const router = useRouter()
const toast = useToastStore()

/** 仅当后端标记需要重置时打开；不提供任何关闭通道。
 *  用 computed 而非一次性 ref，以兼容登录后 profile 异步加载完成的时刻。 */
const required = computed(() => auth.user?.pwdResetRequired === 1)

const saving = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const errors = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const onSubmit = async () => {
  if (saving.value) return
  errors.oldPassword = pwd.oldPassword ? '' : '请输入当前密码'
  errors.newPassword = !pwd.newPassword
    ? '请输入新密码'
    : !isStrongPassword(pwd.newPassword)
      ? '需 8-32 位，四类字符至少包含三类'
      : pwd.newPassword === pwd.oldPassword
        ? '新密码不能与原密码相同'
        : ''
  errors.confirm =
    !pwd.confirmPassword || pwd.confirmPassword !== pwd.newPassword ? '两次输入的密码不一致' : ''
  if (errors.oldPassword || errors.newPassword || errors.confirm) return

  saving.value = true
  try {
    await changePasswordApi({
      oldPassword: pwd.oldPassword,
      newPassword: pwd.newPassword,
    })
    toast.success('密码修改成功', '请使用新密码重新登录。')
    auth.logout()
    await router.replace({ name: 'login' })
  } catch {
    // 请求层已统一提示
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <BaseModal
    :model-value="required"
    title="首次登录请修改密码"
    subtitle="检测到当前仍使用初始密码，为保障账号安全，请先修改密码后再使用系统。"
    width="460px"
    :close-on-backdrop="false"
    :close-on-esc="false"
    :show-close="false"
  >
    <el-form class="pwd-form" label-position="top" @submit.prevent="onSubmit">
      <el-form-item label="当前密码" required :error="errors.oldPassword">
        <el-input
          v-model="pwd.oldPassword"
          type="password"
          placeholder="请输入当前密码"
          autocomplete="current-password"
          show-password
          @input="errors.oldPassword = ''"
        />
      </el-form-item>

      <el-form-item label="新设密码" required :error="errors.newPassword">
        <el-input
          v-model="pwd.newPassword"
          type="password"
          placeholder="请输入新密码"
          autocomplete="new-password"
          show-password
          @input="errors.newPassword = ''"
        />
      </el-form-item>

      <el-form-item label="确认密码" required :error="errors.confirm">
        <el-input
          v-model="pwd.confirmPassword"
          type="password"
          placeholder="再次输入新密码"
          autocomplete="new-password"
          show-password
          @input="errors.confirm = ''"
        />
      </el-form-item>
    </el-form>

    <div class="pwd-rule">
      <BaseIcon name="info" :size="14" />
      <span>{{ PASSWORD_RULE_TEXT }}</span>
    </div>

    <template #footer>
      <el-button type="primary" plain class="pwd-submit" :loading="saving" @click="onSubmit">
        <template #icon><BaseIcon name="lock" :size="15" /></template>
        修改密码并重新登录
      </el-button>
    </template>
  </BaseModal>
</template>

<style scoped>
.pwd-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.pwd-form :deep(.el-form-item:last-child) {
  margin-bottom: 0;
}

.pwd-rule {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-top: 14px;
  padding: 10px 12px;
  border: 1px solid var(--border-soft);
  border-radius: var(--radius-xs);
  background: var(--surface-2);
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-3);
}

.pwd-rule :deep(svg) {
  flex-shrink: 0;
  margin-top: 2px;
}

.pwd-submit {
  width: 100%;
}
</style>
