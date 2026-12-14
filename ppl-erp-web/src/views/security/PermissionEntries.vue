<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
  ElAlert, ElButton, ElEmpty, ElForm, ElFormItem, ElInput, ElMessage, ElMessageBox,
  ElOption, ElSelect, ElTable, ElTableColumn, ElTag, vLoading,
} from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { securityApi } from '../../api/security'
import type { GroupDetails, ModulePermission, NamedEntry, RoleDetails } from '../../api/security'

const props = defineProps<{ section: 'roles' | 'groups'; active: boolean }>()
const emit = defineEmits<{ 'show-user': [id: number] }>()
const isRole = computed(() => props.section === 'roles')
const subject = computed(() => isRole.value ? '角色' : '用户组')
const documentTypes = ['样板单', '报价单', '销售单', '购买合同', '生产单', '加工单', '批款管理', '物料单', '物料采购',
  '批号', '出料单', '船务文件', '质检单']
const records = ref<NamedEntry[]>([])
const modules = ref<ModulePermission[]>([])
const listError = ref('')
const editorError = ref('')
const loading = ref(false)
const saving = ref(false)
const opening = ref(false)
const editing = ref<number>()
const form = ref<{ name: string; description: string; rules: string[] }>()
const members = ref<RoleDetails['members'] | GroupDetails['members']>([])
const levels = reactive<Record<string, string>>({})
const original = ref('')

function values() {
  return isRole.value && form.value
    ? modules.value.flatMap((module) => {
      if (levels[module.key] === 'write') return [module.write]
      return levels[module.key] === 'read' ? [module.read] : []
    })
    : form.value?.rules ?? []
}

function snapshot() {
  return JSON.stringify({ name: form.value?.name, description: form.value?.description, values: values() })
}

async function loadList() {
  loading.value = true
  listError.value = ''
  try {
    records.value = await securityApi.entries(props.section)
  } catch (error) {
    listError.value = error instanceof Error ? error.message : '配置加载失败'
  } finally {
    loading.value = false
  }
}

async function open(id?: number, force = false) {
  if (opening.value || (saving.value && !force)) return
  if (!force && form.value && snapshot() !== original.value && !await ElMessageBox.confirm(
    '放弃尚未保存的修改？', '切换配置',
    { type: 'warning', confirmButtonText: '放弃修改', cancelButtonText: '继续编辑' },
  ).then(() => true, () => false)) return
  opening.value = true
  editorError.value = ''
  try {
    let details: RoleDetails | GroupDetails | undefined
    if (isRole.value) {
      const [catalog, role] = await Promise.all([securityApi.modules(), id === undefined ? undefined : securityApi.role(id)])
      modules.value = catalog
      details = role
      for (const module of catalog) {
        levels[module.key] = role?.permissions.includes(module.write) ? 'write'
          : role?.permissions.includes(module.read) ? 'read' : 'none'
      }
    } else if (id !== undefined) {
      details = await securityApi.group(id)
    }
    form.value = {
      name: details?.name ?? '', description: details?.description ?? '',
      rules: details && 'documentTypes' in details ? details.documentTypes : [],
    }
    editing.value = id
    members.value = details?.members ?? []
    original.value = snapshot()
  } catch (error) {
    editorError.value = error instanceof Error ? error.message : '配置加载失败'
  } finally {
    opening.value = false
  }
}

async function save() {
  if (!form.value || opening.value || saving.value) return
  if (!form.value.name.trim()) {
    editorError.value = `请输入${subject.value}名称`
    return
  }
  saving.value = true
  editorError.value = ''
  const fields = { name: form.value.name, description: form.value.description }
  try {
    const id = isRole.value
      ? await securityApi.saveRole({ ...fields, permissions: values() }, editing.value)
      : await securityApi.saveGroup({ ...fields, documentTypes: values() }, editing.value)
    original.value = snapshot()
    await Promise.all([loadList(), open(id, true)])
    ElMessage.success('配置已保存')
  } catch (error) {
    editorError.value = error instanceof Error ? error.message : '保存失败'
  } finally {
    saving.value = false
  }
}

async function remove() {
  const id = editing.value
  if (id === undefined || !form.value || opening.value || saving.value) return
  if (!await ElMessageBox.confirm(`删除${subject.value}「${form.value.name}」？`, '删除配置', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消',
  }).then(() => true, () => false)) return
  saving.value = true
  editorError.value = ''
  try {
    await securityApi.deleteEntry(props.section, id)
    form.value = undefined
    editing.value = undefined
    await loadList()
    ElMessage.success('配置已删除')
  } catch (error) {
    editorError.value = error instanceof Error ? error.message : '删除失败'
  } finally {
    saving.value = false
  }
}

watch(() => props.active, (active) => {
  if (!active) return
  void loadList()
  if (editing.value !== undefined && snapshot() === original.value) void open(editing.value)
}, { immediate: true })
</script>

<template>
  <div class="security-layout">
    <aside class="security-panel" :aria-label="`${subject}列表`">
      <div class="security-heading">
        <h2>{{ subject }}列表</h2>
        <ElButton type="primary" size="small" :icon="Plus" :disabled="saving || opening" @click="open()">新增</ElButton>
      </div>
      <ElAlert v-if="listError" class="security-feedback" :title="listError" type="error" :closable="false" show-icon />
      <ul v-loading="loading" class="security-items">
        <li v-for="entry in records" :key="entry.id">
          <button type="button" :aria-pressed="editing === entry.id" :disabled="saving || opening" @click="open(entry.id)">
            <span class="security-item-name">{{ entry.name }}</span>
            <ElTag type="info" size="small">{{ entry.memberCount }} 人</ElTag>
          </button>
        </li>
      </ul>
      <p v-if="!records.length && !loading && !listError" class="security-note">暂无{{ subject }}</p>
    </aside>

    <section v-loading="opening" class="security-panel" :aria-label="`${subject}配置`">
      <ElAlert v-if="editorError" class="security-feedback" :title="editorError" type="error" :closable="false" show-icon />
      <ElEmpty v-if="!form" :description="`选择或新增${subject}`" :image-size="80" />
      <ElForm v-else label-position="top" :disabled="opening || saving" @submit.prevent="save">
        <div class="security-heading">
          <h2>{{ editing === undefined ? '新增' : '编辑' }}{{ subject }}</h2>
          <div class="security-actions">
            <ElButton v-if="editing !== undefined" type="danger" plain @click="remove">删除</ElButton>
            <ElButton type="primary" native-type="submit" :loading="saving">保存</ElButton>
          </div>
        </div>
        <div class="security-grid">
          <ElFormItem :label="`${subject}名称`" required><ElInput v-model="form.name" maxlength="80" /></ElFormItem>
          <ElFormItem label="说明"><ElInput v-model="form.description" maxlength="255" /></ElFormItem>
        </div>

        <div class="security-section">
          <template v-if="isRole">
            <div class="security-heading"><h3>模块权限</h3></div>
            <ElTable :data="modules">
              <ElTableColumn prop="label" label="模块" min-width="115" />
              <ElTableColumn label="访问权限" min-width="155">
                <template #default="{ row }">
                  <ElSelect v-model="levels[row.key]" :aria-label="`${row.label}权限`">
                    <ElOption label="无权限" value="none" />
                    <ElOption label="查看和导出" value="read" />
                    <ElOption label="查看和编辑" value="write" />
                  </ElSelect>
                </template>
              </ElTableColumn>
            </ElTable>
          </template>
          <template v-else>
            <ElFormItem label="文档类型">
              <ElSelect v-model="form.rules" multiple filterable allow-create default-first-option placeholder="选择或输入文档类型">
                <ElOption v-for="type in documentTypes" :key="type" :label="type" :value="type" />
              </ElSelect>
            </ElFormItem>
            <p class="security-note">文档访问范围由对应业务模块接入后执行。</p>
          </template>
        </div>

        <div v-if="editing !== undefined" class="security-section">
          <div class="security-heading"><h3>成员</h3></div>
          <p class="security-note">在用户资料中分配{{ subject }}。</p>
          <ElTable :data="members" empty-text="暂无成员" max-height="320">
            <ElTableColumn label="用户名" min-width="105">
              <template #default="{ row }"><ElButton link type="primary" @click="emit('show-user', row.id)">{{ row.username }}</ElButton></template>
            </ElTableColumn>
            <ElTableColumn label="用户名称" prop="displayName" min-width="110" />
            <ElTableColumn v-if="!isRole" label="访问级别" prop="accessLevel" width="96" />
            <ElTableColumn v-if="!isRole" label="默认" width="78">
              <template #default="{ row }">{{ row.defaultGroup ? '是' : '—' }}</template>
            </ElTableColumn>
          </ElTable>
        </div>
      </ElForm>
    </section>
  </div>
</template>

<style scoped src="./security.css"></style>
