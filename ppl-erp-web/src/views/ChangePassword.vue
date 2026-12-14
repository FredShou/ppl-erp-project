<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElMessage } from 'element-plus'
import { clearIdentity, logout } from '../auth'
import PasswordChangeForm from '../components/PasswordChangeForm.vue'

const router = useRouter()
const saving = ref(false)

async function finish() {
  clearIdentity()
  ElMessage.success('密码已修改，请使用新密码登录')
  await router.replace({ name: 'login' })
}

async function signOut() {
  try {
    await logout()
    await router.replace({ name: 'login' })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '退出失败')
  }
}
</script>

<template>
  <main class="change-password-page">
    <section class="change-password-card" aria-labelledby="change-password-heading">
      <h1 id="change-password-heading">修改初始密码</h1>
      <p>修改密码后即可登录 ERP 工作台。</p>
      <PasswordChangeForm v-model:saving="saving" initial @changed="finish">
        <template #secondary>
          <ElButton :disabled="saving" @click="signOut">退出登录</ElButton>
        </template>
      </PasswordChangeForm>
    </section>
  </main>
</template>

<style scoped>
.change-password-page { display: grid; min-height: 100vh; place-items: center; padding: 24px; background: #f4f6fa; }
.change-password-card {
  width: min(100%, 450px);
  padding: clamp(22px, 5vw, 36px);
  border: 1px solid #e1e8f2;
  border-radius: 14px;
  background: #fff;
}
h1 { margin: 0; font-size: 24px; }
p { margin: 8px 0 22px; color: var(--el-text-color-regular); }
</style>
