<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  ElAlert, ElButton, ElCheckbox, ElEmpty, ElForm, ElFormItem, ElInput, ElInputNumber, ElMessage,
  ElMessageBox, ElOption, ElPagination, ElSelect, ElTable, ElTableColumn, ElTag, vLoading,
} from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { securityApi } from '../../api/security'
import type { NamedEntry, UserForm, UserSummary } from '../../api/security'
import { canSuperAdmin, identity } from '../../auth'

const focusedUser = defineModel<number | undefined>('focusedUser')
const props = defineProps<{ active: boolean }>()
const keyword = ref('')
const page = ref(1)
const total = ref(0)
const rows = ref<UserSummary[]>([])
const listError = ref('')
const loading = ref(false)
let listRequest: AbortController | undefined

const form = ref<UserForm>()
const original = ref('')
const editing = ref<number>()
const superProfile = ref(false)
const roles = ref<NamedEntry[]>([])
const groups = ref<NamedEntry[]>([])
const editorError = ref('')
const opening = ref(false)
const saving = ref(false)
const signatureInput = ref<HTMLInputElement>()
const self = computed(() => editing.value === identity.value?.id)
const protectedProfile = computed(() => editing.value !== undefined && !self.value
  && (superProfile.value || (form.value?.administrator && !canSuperAdmin())))
const dirty = computed(() => form.value && JSON.stringify(form.value) !== original.value)

function message(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

async function loadList() {
  listRequest?.abort()
  const request = new AbortController()
  listRequest = request
  loading.value = true
  listError.value = ''
  try {
    const result = await securityApi.users(keyword.value.trim(), page.value, request.signal)
    if (request.signal.aborted) return
    const lastPage = Math.max(1, Math.ceil(result.total / 20))
    if (page.value > lastPage) {
      page.value = lastPage
      await loadList()
      return
    }
    rows.value = result.records
    total.value = result.total
  } catch (error) {
    if (!request.signal.aborted) listError.value = message(error, '用户列表加载失败')
  } finally {
    if (!request.signal.aborted) loading.value = false
  }
}

function search() {
  page.value = 1
  void loadList()
}

function emptyForm(): UserForm {
  return {
    username: '', displayName: '', company: '', department: '', email: '', phone: '',
    administrator: false, locked: false, webReports: false, signature: null, roleIds: [], groups: [],
  }
}

async function open(id?: number, force = false) {
  if (opening.value || (saving.value && !force)) return
  if (dirty.value && !force && !await ElMessageBox.confirm('放弃尚未保存的修改？', '切换用户', {
    type: 'warning', confirmButtonText: '放弃修改', cancelButtonText: '继续编辑',
  }).then(() => true, () => false)) return
  opening.value = true
  editorError.value = ''
  try {
    const [roleOptions, groupOptions, details] = await Promise.all([
      securityApi.entries('roles'), securityApi.entries('groups'),
      id === undefined ? undefined : securityApi.user(id),
    ])
    roles.value = roleOptions
    groups.value = groupOptions
    if (details) {
      const { id: userId, superAdministrator, ...profile } = details.profile
      editing.value = userId
      superProfile.value = superAdministrator
      form.value = { ...profile, roleIds: details.roleIds, groups: details.groups }
    } else {
      editing.value = undefined
      superProfile.value = false
      form.value = emptyForm()
    }
    original.value = JSON.stringify(form.value)
  } catch (error) {
    editorError.value = message(error, '用户资料加载失败')
  } finally {
    opening.value = false
  }
}

function setDefault(index: number, checked: boolean) {
  form.value?.groups.forEach((group, current) => { group.defaultGroup = checked && current === index })
}

function formatGroupLabel(group: NamedEntry) {
  return group.salesGroupCodes?.length ? `${group.name}（${group.salesGroupCodes.join('、')}）` : group.name
}

function loadSignature(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  const current = form.value
  input.value = ''
  if (!file || !current) return
  if (!['image/png', 'image/jpeg'].includes(file.type) || file.size > 512 * 1024) {
    editorError.value = '请选择 512 KB 以内的 PNG 或 JPEG 图片'
    return
  }
  const reader = new FileReader()
  reader.onload = () => {
    if (current === form.value && typeof reader.result === 'string') {
      form.value.signature = reader.result
      editorError.value = ''
    }
  }
  reader.onerror = () => { editorError.value = '电子签名读取失败' }
  reader.readAsDataURL(file)
}

async function save() {
  if (!form.value || protectedProfile.value || opening.value || saving.value) return
  const fields = form.value
  if (!fields.username.trim() || !fields.displayName.trim()) {
    editorError.value = '请输入用户名和用户名称'
    return
  }
  if (fields.groups.some((group) => group.groupId === undefined || !Number.isInteger(group.accessLevel))) {
    editorError.value = '请填写每一行的用户组和访问级别'
    return
  }
  saving.value = true
  editorError.value = ''
  try {
    const id = await securityApi.saveUser(fields, editing.value)
    original.value = JSON.stringify(fields)
    await Promise.all([loadList(), open(id ?? editing.value, true)])
    ElMessage.success('用户已保存')
  } catch (error) {
    editorError.value = message(error, '保存失败')
  } finally {
    saving.value = false
  }
}

async function resetPassword() {
  const id = editing.value
  if (!form.value || id === undefined || self.value || protectedProfile.value || saving.value || opening.value) return
  const confirmed = await ElMessageBox.confirm(
    `将「${form.value.username}」的密码重置为 123456 并结束其当前会话？`,
    '重置密码', { type: 'warning', confirmButtonText: '重置密码' },
  ).then(() => true, () => false)
  if (!confirmed) return
  saving.value = true
  editorError.value = ''
  try {
    await securityApi.resetUserPassword(id)
    ElMessage.success('密码已重置，用户下次登录时须修改密码')
  } catch (error) {
    editorError.value = message(error, '重置密码失败')
  } finally {
    saving.value = false
  }
}

async function remove() {
  const id = editing.value
  if (!form.value || id === undefined || self.value || protectedProfile.value || saving.value || opening.value) return
  const confirmed = await ElMessageBox.confirm(`删除用户「${form.value.username}」并结束其会话？`, '删除用户', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消',
  }).then(() => true, () => false)
  if (!confirmed) return
  saving.value = true
  editorError.value = ''
  try {
    await securityApi.deleteUser(id)
    form.value = undefined
    editing.value = undefined
    await loadList()
    ElMessage.success('用户已删除')
  } catch (error) {
    editorError.value = message(error, '删除失败')
  } finally {
    saving.value = false
  }
}

watch(focusedUser, (id) => {
  if (id !== undefined) {
    focusedUser.value = undefined
    void open(id)
  }
})
watch(() => props.active, async (active) => {
  if (!active || !form.value || opening.value || saving.value) return
  try {
    const [roleOptions, groupOptions] = await Promise.all([securityApi.entries('roles'), securityApi.entries('groups')])
    roles.value = roleOptions
    groups.value = groupOptions
  } catch (error) {
    editorError.value = message(error, '角色和用户组加载失败')
  }
})
onMounted(loadList)
onBeforeUnmount(() => listRequest?.abort())
</script>

<template>
  <div class="security-layout">
    <aside class="security-panel" aria-label="用户列表">
      <div class="security-heading">
        <h2>用户列表</h2>
        <ElButton type="primary" size="small" :icon="Plus" :disabled="opening || saving" @click="open()">新增</ElButton>
      </div>
      <form class="security-filter" @submit.prevent="search">
        <ElInput v-model="keyword" aria-label="用户名或用户名称" placeholder="用户名或名称" clearable maxlength="120" />
        <ElButton native-type="submit" :icon="Search" aria-label="查询用户" />
      </form>
      <ElAlert v-if="listError" class="security-feedback" :title="listError" type="error" :closable="false" />
      <ul v-loading="loading" class="security-items">
        <li v-for="row in rows" :key="row.id">
          <button type="button" :aria-pressed="editing === row.id" :disabled="opening || saving" @click="open(row.id)">
            <span class="security-item-name">{{ row.displayName }}<small>{{ row.username }}</small></span>
            <ElTag v-if="row.superAdministrator" type="warning" size="small">超级管理员</ElTag>
            <ElTag v-else-if="row.locked" type="info" size="small">锁定</ElTag>
            <ElTag v-else-if="row.administrator" size="small">普通管理员</ElTag>
          </button>
        </li>
      </ul>
      <p v-if="!rows.length && !loading && !listError" class="security-note">暂无用户</p>
      <ElPagination v-if="total > 20" class="security-pager" small layout="prev, pager, next"
                    :pager-count="3" :page-size="20" :total="total" v-model:current-page="page" @current-change="loadList" />
    </aside>

    <section v-loading="opening" class="security-panel" aria-label="用户资料">
      <ElAlert v-if="editorError" class="security-feedback" :title="editorError" type="error" :closable="false" show-icon />
      <ElEmpty v-if="!form" :description="opening ? '正在加载' : '选择用户或新建账号'" :image-size="80" />
      <ElForm v-else label-position="top" :disabled="saving || opening || protectedProfile" @submit.prevent="save">
        <div class="security-heading">
          <h2>{{ editing === undefined ? '新增用户' : '用户资料' }}</h2>
          <div v-if="!protectedProfile" class="security-actions">
            <ElButton v-if="editing !== undefined && !self" @click="resetPassword">重置密码</ElButton>
            <ElButton v-if="editing !== undefined && !self" type="danger" plain @click="remove">删除用户</ElButton>
            <ElButton type="primary" native-type="submit" :loading="saving">保存</ElButton>
          </div>
        </div>

        <div class="security-section profile-layout">
          <div class="security-grid">
            <ElFormItem label="用户名" required>
              <ElInput v-model="form.username" :disabled="editing !== undefined" maxlength="64" autocomplete="off" />
            </ElFormItem>
            <ElFormItem label="用户名称" required><ElInput v-model="form.displayName" maxlength="120" /></ElFormItem>
            <ElFormItem label="公司名称"><ElInput v-model="form.company" maxlength="120" /></ElFormItem>
            <ElFormItem label="部门"><ElInput v-model="form.department" maxlength="120" /></ElFormItem>
            <ElFormItem label="电子邮件">
              <ElInput v-model="form.email" type="email" maxlength="254"
                       :placeholder="editing === undefined ? '用于接收账号创建通知' : undefined" />
            </ElFormItem>
            <ElFormItem label="电话"><ElInput v-model="form.phone" type="tel" maxlength="40" /></ElFormItem>
            <ElFormItem label="账号选项">
              <div class="account-options">
                <ElCheckbox v-model="form.administrator" :disabled="self || !canSuperAdmin()">
                  {{ superProfile ? '超级管理员' : '普通管理员' }}
                </ElCheckbox>
                <ElCheckbox v-model="form.locked" :disabled="self">锁定</ElCheckbox>
                <ElCheckbox v-model="form.webReports">使用 Web 报表</ElCheckbox>
              </div>
            </ElFormItem>
          </div>

          <div class="signature">
            <h3>电子签名</h3>
            <div class="signature-preview">
              <img v-if="form.signature" :src="form.signature" alt="电子签名预览" />
              <span v-else>暂无签名</span>
            </div>
            <input ref="signatureInput" type="file" accept="image/png,image/jpeg" hidden @change="loadSignature" />
            <ElButton size="small" @click="signatureInput?.click()">载入</ElButton>
            <ElButton size="small" :disabled="!form.signature" @click="form.signature = null">清除</ElButton>
          </div>
        </div>

        <div class="security-section">
          <ElFormItem label="角色 / 安全设置">
            <ElSelect v-model="form.roleIds" multiple filterable placeholder="选择角色" no-data-text="请先建立角色">
              <ElOption v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
            </ElSelect>
          </ElFormItem>
        </div>

        <div class="security-section">
          <div class="security-heading">
            <h3>用户组访问权限</h3>
            <ElButton :icon="Plus" :disabled="!groups.length || form.groups.length >= groups.length"
                      @click="form.groups.push({ accessLevel: 10, defaultGroup: false })">添加用户组</ElButton>
          </div>
          <p v-if="!groups.length" class="security-note">请先在用户组中建立文档范围。</p>
          <ElTable :data="form.groups" empty-text="尚未分配用户组">
            <ElTableColumn label="用户组别" min-width="160">
              <template #default="{ row }">
                <ElSelect v-model="row.groupId" aria-label="用户组别" placeholder="请选择" filterable>
                  <ElOption v-for="group in groups" :key="group.id" :label="formatGroupLabel(group)" :value="group.id"
                            :disabled="form.groups.some((entry) => entry !== row && entry.groupId === group.id)" />
                </ElSelect>
              </template>
            </ElTableColumn>
            <ElTableColumn label="访问级别" min-width="130">
              <template #default="{ row }"><ElInputNumber v-model="row.accessLevel" aria-label="访问级别" :min="0" :max="99" :precision="0" size="small" /></template>
            </ElTableColumn>
            <ElTableColumn label="默认" width="60">
              <template #default="{ row, $index }">
                <ElCheckbox :model-value="row.defaultGroup" aria-label="默认用户组"
                            @update:model-value="(checked) => setDefault($index, checked === true)" />
              </template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="72">
              <template #default="{ $index }"><ElButton link type="danger" @click="form.groups.splice($index, 1)">移除</ElButton></template>
            </ElTableColumn>
          </ElTable>
        </div>
      </ElForm>
    </section>
  </div>
</template>

<style scoped src="./security.css"></style>
<style scoped>
.profile-layout { display: grid; grid-template-columns: minmax(0, 1fr) minmax(150px, 225px); gap: 20px; }
.signature h3 { margin: 0 0 8px; font-size: 14px; font-weight: 500; }
.signature-preview {
  display: grid; place-items: center; min-height: 112px; margin: 0 0 10px;
  border: 1px solid #e2e8f1; border-radius: 6px; color: #52657e; font-size: 13px;
}
.signature-preview img { width: 100%; height: 110px; object-fit: contain; padding: 6px; }
.account-options { display: flex; flex-wrap: wrap; gap: 0 12px; }
.account-options :deep(.el-checkbox) { margin-right: 0; }
@media (max-width: 1050px) {
  .profile-layout { grid-template-columns: minmax(0, 1fr); }
  .signature { max-width: 240px; }
}
</style>
