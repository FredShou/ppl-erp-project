<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElAlert, ElButton, ElForm, ElFormItem, ElInput } from 'element-plus'
import { changePassword } from '../auth'

const saving = defineModel<boolean>('saving', { required: true })
const props = defineProps<{ initial?: boolean }>()
const emit = defineEmits<{ changed: [] }>()
const error = ref('')
const fields = reactive({ current: '', newPassword: '', confirmation: '' })
const requirements = '新密码须为 9 至 128 个字符，并包含英文字母和数字'

async function submit() {
  if (saving.value) return
  error.value = ''
  if (!props.initial && !fields.current) {
    error.value = '请输入当前密码'
    return
  }
  if (fields.newPassword.length < 9 || !/[A-Za-z]/.test(fields.newPassword) || !/[0-9]/.test(fields.newPassword)) {
    error.value = requirements
    return
  }
  if (fields.newPassword !== fields.confirmation) {
    error.value = '两次输入的新密码须一致'
    return
  }
  saving.value = true
  try {
    await changePassword(fields.newPassword, props.initial ? undefined : fields.current)
    emit('changed')
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '修改密码失败'
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <ElForm label-position="top" :disabled="saving" @submit.prevent="submit">
    <ElFormItem v-if="!initial" label="当前密码" for="current-password">
      <ElInput id="current-password" v-model="fields.current" type="password" autocomplete="current-password" maxlength="128" />
    </ElFormItem>
    <ElFormItem label="新密码" for="new-password">
      <ElInput id="new-password" v-model="fields.newPassword" type="password" autocomplete="new-password"
               maxlength="128" aria-describedby="password-requirements" />
      <p id="password-requirements">{{ requirements }}</p>
    </ElFormItem>
    <ElFormItem label="确认密码" for="confirm-password">
      <ElInput id="confirm-password" v-model="fields.confirmation" type="password" autocomplete="new-password" maxlength="128" />
    </ElFormItem>
    <ElAlert v-if="error" :title="error" type="error" :closable="false" show-icon />
    <div class="password-actions">
      <slot name="secondary" />
      <ElButton type="primary" native-type="submit" :loading="saving">保存并重新登录</ElButton>
    </div>
  </ElForm>
</template>

<style scoped>
#password-requirements { margin: 5px 0 0; color: var(--el-text-color-regular); font-size: 13px; line-height: 1.5; }
.password-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; margin-top: 18px; }
</style>
