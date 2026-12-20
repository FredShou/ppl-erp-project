<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
  ElAlert, ElButton, ElEmpty, ElForm, ElFormItem, ElInput, ElMessage, ElMessageBox,
  ElOption, ElSelect, ElTable, ElTableColumn, ElTag, vLoading,
} from 'element-plus'
import { Document, FolderOpened, Plus } from '@element-plus/icons-vue'
import { securityApi } from '../../api/security'
import type { GroupDetails, ModulePermission, NamedEntry, RoleDetails, SalesGroupOption } from '../../api/security'
import { businessGroups, settingsGroups } from '../../settings'

interface PermissionTreeNode {
  id: string
  label: string
  kind: 'section' | 'group' | 'module'
  moduleKey?: string
  leafKeys: string[]
  children?: PermissionTreeNode[]
}

const props = defineProps<{ section: 'roles' | 'groups'; active: boolean }>()
const emit = defineEmits<{ 'show-user': [id: number] }>()
const isRole = computed(() => props.section === 'roles')
const subject = computed(() => isRole.value ? '角色' : '用户组')
const documentTypes = ['样板单', '报价单', '销售单', '购买合同', '生产单', '加工单', '批款管理', '物料单', '物料采购',
  '批号', '出料单', '船务文件', '质检单']
const records = ref<NamedEntry[]>([])
const modules = ref<ModulePermission[]>([])
const salesGroups = ref<SalesGroupOption[]>([])
const listError = ref('')
const editorError = ref('')
const loading = ref(false)
const saving = ref(false)
const opening = ref(false)
const editing = ref<number>()
const editingBuiltIn = ref(false)
const form = ref<{ name: string; description: string; rules: string[]; salesGroupIds: number[] }>()
const members = ref<RoleDetails['members'] | GroupDetails['members']>([])
const levels = reactive<Record<string, string>>({})
const original = ref('')

function formatSalesGroupLabel(item: SalesGroupOption) {
  const base = item.description ? `${item.code} - ${item.description}` : item.code
  return item.disabled ? `${base}（已停用）` : base
}

const moduleTree = computed<PermissionTreeNode[]>(() => {
  const byKey = new Map(modules.value.map((module) => [module.key, module]))
  const matched = new Set<string>()

  const buildGroupNodes = (
    sectionKey: string,
    sourceGroups: { title: string; routes: { path: string; meta: { title: string; permission?: string | string[] } }[] }[],
  ): PermissionTreeNode[] => {
    const nodes: PermissionTreeNode[] = []
    for (const group of sourceGroups) {
      const groupChildren: PermissionTreeNode[] = []
      for (const route of group.routes) {
        const permission = route.meta.permission
        if (typeof permission === 'string') {
          const mod = byKey.get(permission)
          if (!mod) continue
          matched.add(mod.key)
          groupChildren.push({
            id: `module:${mod.key}`,
            label: route.meta.title,
            kind: 'module',
            moduleKey: mod.key,
            leafKeys: [mod.key],
          })
        } else if (Array.isArray(permission)) {
          const subModules = permission
            .map((key) => byKey.get(key))
            .filter((mod): mod is ModulePermission => mod !== undefined)
          if (!subModules.length) continue
          for (const mod of subModules) matched.add(mod.key)
          if (subModules.length === 1) {
            groupChildren.push({
              id: `module:${subModules[0].key}`,
              label: route.meta.title,
              kind: 'module',
              moduleKey: subModules[0].key,
              leafKeys: [subModules[0].key],
            })
          } else {
            groupChildren.push({
              id: `page:${route.path}`,
              label: route.meta.title,
              kind: 'group',
              leafKeys: subModules.map((mod) => mod.key),
              children: subModules.map((mod) => ({
                id: `module:${mod.key}`,
                label: mod.label,
                kind: 'module',
                moduleKey: mod.key,
                leafKeys: [mod.key],
              })),
            })
          }
        }
      }
      if (groupChildren.length) {
        nodes.push({
          id: `group:${sectionKey}:${group.title}`,
          label: group.title,
          kind: 'group',
          leafKeys: groupChildren.flatMap((child) => child.leafKeys),
          children: groupChildren,
        })
      }
    }
    return nodes
  }

  const tree: PermissionTreeNode[] = []
  const catalogNodes = buildGroupNodes('catalog', businessGroups)
  if (catalogNodes.length) {
    tree.push({
      id: 'section:catalog',
      label: '目录',
      kind: 'section',
      leafKeys: catalogNodes.flatMap((node) => node.leafKeys),
      children: catalogNodes,
    })
  }

  const settingNodes = buildGroupNodes('settings', settingsGroups)
  if (settingNodes.length) {
    tree.push({
      id: 'section:settings',
      label: '系统设置',
      kind: 'section',
      leafKeys: settingNodes.flatMap((node) => node.leafKeys),
      children: settingNodes,
    })
  }

  const unmatched = modules.value.filter((mod) => !matched.has(mod.key))
  if (unmatched.length) {
    tree.push({
      id: 'section:other',
      label: '其他模块',
      kind: 'section',
      leafKeys: unmatched.map((mod) => mod.key),
      children: unmatched.map((mod) => ({
        id: `module:${mod.key}`,
        label: mod.label,
        kind: 'module',
        moduleKey: mod.key,
        leafKeys: [mod.key],
      })),
    })
  }

  return tree
})

function nodeLevel(node: PermissionTreeNode) {
  if (node.moduleKey) return levels[node.moduleKey] ?? 'none'
  const first = levels[node.leafKeys[0]] ?? 'none'
  return node.leafKeys.every((key) => (levels[key] ?? 'none') === first) ? first : ''
}

function setNodeLevel(node: PermissionTreeNode, value: string) {
  if (!value) return
  for (const key of node.leafKeys) {
    levels[key] = value
  }
}

function moduleRowClass({ row }: { row: PermissionTreeNode }) {
  return row.kind === 'module' ? '' : `permission-row--${row.kind}`
}

function values() {
  return isRole.value && form.value
    ? modules.value.flatMap((module) => {
      if (levels[module.key] === 'write') return [module.write]
      return levels[module.key] === 'read' ? [module.read] : []
    })
    : form.value?.rules ?? []
}

function snapshot() {
  return JSON.stringify({
    name: form.value?.name,
    description: form.value?.description,
    values: values(),
    salesGroupIds: isRole.value ? [] : [...(form.value?.salesGroupIds ?? [])].sort((a, b) => a - b),
  })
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
    } else {
      const [salesGroupOptions, groupDetails] = await Promise.all([
        securityApi.salesGroups(),
        id === undefined ? undefined : securityApi.group(id),
      ])
      salesGroups.value = salesGroupOptions
      details = groupDetails
    }
    form.value = {
      name: details?.name ?? '',
      description: details?.description ?? '',
      rules: details && 'documentTypes' in details ? details.documentTypes : [],
      salesGroupIds: details && 'salesGroupIds' in details ? details.salesGroupIds : [],
    }
    editing.value = id
    editingBuiltIn.value = Boolean(details && 'builtIn' in details && details.builtIn)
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
      : await securityApi.saveGroup({ ...fields, documentTypes: values(), salesGroupIds: form.value.salesGroupIds }, editing.value)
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
    editingBuiltIn.value = false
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
            <span class="security-item-tags">
              <ElTag v-if="isRole && entry.builtIn" type="warning" size="small">内置</ElTag>
              <ElTag v-for="code in (!isRole ? (entry.salesGroupCodes ?? []) : [])" :key="code" type="success" size="small">{{ code }}</ElTag>
              <ElTag type="info" size="small">{{ entry.memberCount }} 人</ElTag>
            </span>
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
            <ElButton v-if="editing !== undefined && !(isRole && editingBuiltIn)" type="danger" plain @click="remove">删除</ElButton>
            <ElButton type="primary" native-type="submit" :loading="saving">保存</ElButton>
          </div>
        </div>
        <div class="security-grid">
          <ElFormItem :label="`${subject}名称`" required>
            <ElInput v-model="form.name" maxlength="80" :disabled="isRole && editingBuiltIn" />
          </ElFormItem>
          <ElFormItem label="说明"><ElInput v-model="form.description" maxlength="255" /></ElFormItem>
        </div>

        <div class="security-section">
          <template v-if="isRole">
            <div class="security-heading"><h3>模块权限</h3></div>
            <ElTable :data="moduleTree" row-key="id" default-expand-all :indent="18" :row-class-name="moduleRowClass">
              <ElTableColumn label="模块" min-width="180">
                <template #default="{ row }">
                  <span class="permission-node" :class="`permission-node--${row.kind}`">
                    <FolderOpened v-if="row.kind === 'group'" class="permission-node-icon" aria-hidden="true" />
                    <Document v-else-if="row.kind === 'module'" class="permission-node-icon" aria-hidden="true" />
                    <span>{{ row.label }}</span>
                  </span>
                </template>
              </ElTableColumn>
              <ElTableColumn label="访问权限" min-width="155">
                <template #default="{ row }">
                  <ElSelect
                    :model-value="nodeLevel(row as PermissionTreeNode)"
                    :placeholder="row.kind === 'module' ? undefined : '部分权限'"
                    :aria-label="`${row.label}权限`"
                    @update:model-value="setNodeLevel(row as PermissionTreeNode, String($event))"
                  >
                    <ElOption label="无权限" value="none" />
                    <ElOption label="查看和导出" value="read" />
                    <ElOption label="查看和编辑" value="write" />
                  </ElSelect>
                </template>
              </ElTableColumn>
            </ElTable>
          </template>
          <template v-else>
            <ElFormItem label="关联销售分组">
              <ElSelect
                v-model="form.salesGroupIds"
                multiple
                filterable
                placeholder="选择关联的销售分组（如 T1）"
                no-data-text="请先在基础配置中建立销售分组"
              >
                <ElOption
                  v-for="sg in salesGroups"
                  :key="sg.id"
                  :label="formatSalesGroupLabel(sg)"
                  :value="sg.id"
                  :disabled="sg.disabled && !form.salesGroupIds.includes(sg.id)"
                />
              </ElSelect>
            </ElFormItem>
            <p class="security-note">关联销售分组后，该用户组成员在产品研发（样板单）中仅可查看和操作对应销售分组的数据；一个用户可关联多个用户组。</p>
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
