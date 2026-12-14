<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElAlert, ElButton, ElForm, ElFormItem, ElInput } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import pplIcon from '../assets/ppl-icon.png'
import { login, sessionNotice } from '../auth'

const router = useRouter()
const route = useRoute()
const username = ref('')
const password = ref('')
const error = ref('')
const loading = ref(false)

async function submit() {
  if (loading.value) return
  if (!username.value.trim() || !password.value) {
    error.value = '请输入用户名和密码'
    return
  }
  loading.value = true
  error.value = ''
  try {
    await login(username.value.trim(), password.value)
    const next = route.query.redirect
    await router.replace(typeof next === 'string' && next.startsWith('/') && !next.startsWith('//') ? next : '/')
  } catch (cause) {
    error.value = cause instanceof TypeError ? '无法连接服务器，请稍后重试'
      : cause instanceof Error ? cause.message : '登录失败'
  } finally {
    password.value = ''
    loading.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-card" aria-labelledby="login-heading">
      <div class="login-brand">
        <img class="brand-icon" :src="pplIcon" alt="" width="32" height="32" />
        PPL ERP
      </div>
      <h1 id="login-heading">登录工作台</h1>
      <ElAlert v-if="sessionNotice && !error" :title="sessionNotice" type="warning" :closable="false" show-icon />
      <ElForm label-position="top" @submit.prevent="submit">
        <ElFormItem label="用户名" for="login-username">
          <ElInput id="login-username" v-model="username" name="username" autocomplete="username"
                   :prefix-icon="User" maxlength="64" placeholder="输入用户名" />
        </ElFormItem>
        <ElFormItem label="密码" for="login-password">
          <ElInput id="login-password" v-model="password" name="password" autocomplete="current-password"
                   :prefix-icon="Lock" type="password" maxlength="128" show-password placeholder="输入密码" />
        </ElFormItem>
        <ElAlert v-if="error" :title="error" type="error" :closable="false" show-icon />
        <ElButton class="login-submit" type="primary" native-type="submit" :loading="loading">登录</ElButton>
      </ElForm>
    </section>
  </main>
</template>

<style scoped>
.login-page {
  display: grid;
  min-height: 100vh;
  place-items: center;
  padding: 24px;
  background: radial-gradient(ellipse at 50% 0, #dce9ff, transparent 60%), #f4f6fa;
}
.login-card {
  width: min(100%, 410px);
  padding: clamp(22px, 5vw, 36px);
  border: 1px solid #e1e8f2;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 14px 48px #233c6815;
}
.login-brand { display: flex; align-items: center; gap: 10px; font-weight: 700; letter-spacing: .04em; }
h1 { margin: 25px 0 20px; font-size: 25px; }
.login-submit { width: 100%; margin-top: 8px; }
.el-alert { margin-bottom: 14px; }
</style>
