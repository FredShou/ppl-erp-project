<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElMessage, ElMessageBox,
  ElOption, ElRadioButton, ElRadioGroup, ElSelect, ElTable, ElTableColumn, ElTag,
  ElTreeSelect, vLoading,
} from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { DCaret, Download, Plus, Search } from '@element-plus/icons-vue'
import {
  formatMajorCategory,
  levelLabel,
  levelShortLabel,
  majorCategoryOptions,
  materialTypesApi,
} from '../../api/materialTypes'
import type {
  MaterialTypeFields,
  MaterialTypeFilter,
  MaterialTypeNode,
} from '../../api/materialTypes'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { canWrite } from '../../auth'

const filters = reactive<MaterialTypeFilter>({
  keyword: '',
  level: undefined,
  majorCategory: undefined,
  disabled: false,
})

let appliedFilters: MaterialTypeFilter = { keyword: '', disabled: false }

const treeRows = shallowRef<MaterialTypeNode[]>([])
const parentOptions = shallowRef<MaterialTypeNode[]>([])
const total = ref(0)
const level1Count = ref(0)
const level2Count = ref(0)
const loading = ref(false)
const loadError = ref('')
const exporting = ref(false)
const actionInProgress = ref(false)
const reordering = ref(false)
const expandAll = ref(true)
const tableRenderKey = ref(0)

const draggingRow = ref<MaterialTypeNode>()
const dropTargetId = ref<number>()
const dropPosition = ref<'before' | 'after'>('after')

let listRequest: AbortController | undefined
let unmounted = false

const editorOpen = ref(false)
const editingId = ref<number>()
const editor = ref<FormInstance>()
const saving = ref(false)
const formError = ref('')
const prefixTouched = ref(false)

const fields = reactive<MaterialTypeFields>({
  parentId: null,
  code: '',
  codePrefix: '',
  name: '',
  name2: '',
  majorCategory: '01',
  disabled: false,
})

const rules: FormRules<typeof fields> = {
  majorCategory: [{ required: true, message: '请选择大类', trigger: 'change' }],
  code: [
    { required: true, message: '请输入分类代码', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_-]{1,32}$/,
      message: '代码须为 1 至 32 个英文字母、数字、短横线或下划线',
      trigger: 'blur',
    },
  ],
  codePrefix: [
    {
      pattern: /^$|^[A-Za-z0-9_-]{1,32}$/,
      message: '物料编号开头须为 1 至 32 个英文字母、数字、短横线或下划线',
      trigger: 'blur',
    },
  ],
  name: [{ required: true, whitespace: true, message: '请输入分类名称', trigger: 'blur' }],
}

interface ParentSelectOption {
  value: number
  label: string
  level: number
  disabled: boolean
  children?: ParentSelectOption[]
}

const parentSelectData = computed<ParentSelectOption[]>(() => {
  const excludedIds = new Set<number>()
  if (editingId.value !== undefined) {
    collectSelfAndDescendants(treeRows.value, editingId.value, excludedIds)
  }
  const mapNode = (node: MaterialTypeNode): ParentSelectOption => ({
    value: node.id,
    label: `${formatMajorCategory(node.majorCategory)} · ${node.code} · ${node.name}`,
    level: node.level,
    disabled: excludedIds.has(node.id),
    children: node.children?.length ? node.children.map(mapNode) : undefined,
  })
  return parentOptions.value.map(mapNode)
})

const selectedParentNode = computed(() =>
  fields.parentId == null ? undefined : findNodeById(parentOptions.value, fields.parentId),
)

const computedTargetLevel = computed(() => (fields.parentId == null ? 1 : 2))

const normalizedCodePrefix = computed(() => fields.codePrefix.trim().toUpperCase())

const canDragReorder = computed(() => canWrite('material-types') && !loading.value && !reordering.value)

function onParentChange(parentId: number | null | undefined) {
  fields.parentId = parentId ?? null
  if (fields.parentId != null) {
    const parent = findNodeById(parentOptions.value, fields.parentId)
    if (parent?.majorCategory) {
      fields.majorCategory = parent.majorCategory
    }
  }
}

function onCodeInput(value: string) {
  const upper = value.toUpperCase()
  fields.code = upper
  if (editingId.value === undefined && !prefixTouched.value) {
    fields.codePrefix = upper.trim()
  }
}

function onCodePrefixInput(value: string) {
  prefixTouched.value = true
  fields.codePrefix = value.toUpperCase()
}

function syncPrefixFromCode() {
  prefixTouched.value = true
  fields.codePrefix = fields.code.trim().toUpperCase()
}

function collectSelfAndDescendants(nodes: MaterialTypeNode[], targetId: number, out: Set<number>) {
  for (const node of nodes) {
    if (node.id === targetId) {
      addSubtree(node, out)
      return
    }
    if (node.children?.length) {
      collectSelfAndDescendants(node.children, targetId, out)
    }
  }
}

function addSubtree(node: MaterialTypeNode, out: Set<number>) {
  out.add(node.id)
  for (const child of node.children ?? []) {
    addSubtree(child, out)
  }
}

function findNodeById(nodes: MaterialTypeNode[], id: number): MaterialTypeNode | undefined {
  for (const node of nodes) {
    if (node.id === id) return node
    if (node.children?.length) {
      const found = findNodeById(node.children, id)
      if (found) return found
    }
  }
  return undefined
}

function levelTagType(level: number) {
  return level === 1 ? 'primary' : 'success'
}

function majorCategoryTagType(code: string) {
  return code === '01' ? 'primary' : 'warning'
}

function rowClassName({ row }: { row: MaterialTypeNode }) {
  const classes: string[] = []
  if (!row.matched) classes.push('ancestor-context-row')
  if (draggingRow.value?.id === row.id) classes.push('is-dragging-row')
  if (dropTargetId.value === row.id) {
    classes.push(dropPosition.value === 'before' ? 'drop-target-before' : 'drop-target-after')
  }
  return classes.join(' ')
}

function onDragStart(event: DragEvent, row: MaterialTypeNode) {
  if (!canDragReorder.value) {
    event.preventDefault()
    return
  }
  draggingRow.value = row
  dropTargetId.value = undefined
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('text/plain', String(row.id))
  }
}

function resolveTargetRowFromEvent(event: DragEvent): { row: MaterialTypeNode; tr: HTMLElement } | undefined {
  const target = event.target as HTMLElement | null
  const tr = target?.closest('tr.el-table__row') as HTMLElement | null
  if (!tr) return undefined
  const handle = tr.querySelector<HTMLElement>('[data-row-id]')
  if (!handle?.dataset.rowId) return undefined
  const id = Number(handle.dataset.rowId)
  if (!Number.isFinite(id)) return undefined
  const row = findNodeById(treeRows.value, id)
  return row ? { row, tr } : undefined
}

function onTableDragOver(event: DragEvent) {
  const source = draggingRow.value
  if (!source) return
  const resolved = resolveTargetRowFromEvent(event)
  if (!resolved || resolved.row.id === source.id || resolved.row.parentId !== source.parentId) {
    dropTargetId.value = undefined
    return
  }
  event.preventDefault()
  if (event.dataTransfer) {
    event.dataTransfer.dropEffect = 'move'
  }
  const rect = resolved.tr.getBoundingClientRect()
  dropTargetId.value = resolved.row.id
  dropPosition.value = event.clientY < rect.top + rect.height / 2 ? 'before' : 'after'
}

function onTableDragLeave(event: DragEvent) {
  const currentTarget = event.currentTarget as HTMLElement | null
  const related = event.relatedTarget as Node | null
  if (currentTarget && related && currentTarget.contains(related)) return
  dropTargetId.value = undefined
}

async function onTableDrop(event: DragEvent) {
  const source = draggingRow.value
  const targetId = dropTargetId.value
  const position = dropPosition.value
  onDragEnd()
  if (!source || targetId === undefined || source.id === targetId) return
  event.preventDefault()

  const parentId = source.parentId ?? null
  const siblings = parentId === null
    ? [...treeRows.value]
    : [...(findNodeById(treeRows.value, parentId)?.children ?? [])]

  const fromIndex = siblings.findIndex((item) => item.id === source.id)
  const rawTargetIndex = siblings.findIndex((item) => item.id === targetId)
  if (fromIndex < 0 || rawTargetIndex < 0) return

  const [moved] = siblings.splice(fromIndex, 1)
  if (!moved) return
  let insertIndex = siblings.findIndex((item) => item.id === targetId)
  if (insertIndex < 0) return
  if (position === 'after') {
    insertIndex += 1
  }
  if (insertIndex === fromIndex) return
  siblings.splice(insertIndex, 0, moved)

  // Optimistic update
  if (parentId === null) {
    treeRows.value = siblings
  } else {
    treeRows.value = treeRows.value.map((root) =>
      root.id === parentId ? { ...root, children: siblings } : root,
    )
  }

  reordering.value = true
  try {
    await materialTypesApi.reorder(parentId, siblings.map((item) => item.id))
    ElMessage.success('顺序已更新')
  } catch (error) {
    ElMessage.error(errorMessage(error, '更新顺序失败'))
    await loadTree()
  } finally {
    reordering.value = false
  }
}

function onDragEnd() {
  draggingRow.value = undefined
  dropTargetId.value = undefined
}

onMounted(() => {
  void loadTree()
})

onBeforeUnmount(() => {
  unmounted = true
  listRequest?.abort()
})

async function loadTree() {
  if (unmounted) return
  listRequest?.abort()
  const request = new AbortController()
  listRequest = request
  loading.value = true
  loadError.value = ''

  try {
    const result = await materialTypesApi.tree(appliedFilters, request.signal)
    if (request.signal.aborted) return
    treeRows.value = result.records
    total.value = result.total
    level1Count.value = result.level1Count
    level2Count.value = result.level2Count
  } catch (error) {
    if (!request.signal.aborted) {
      treeRows.value = []
      total.value = 0
      level1Count.value = 0
      level2Count.value = 0
      loadError.value = errorMessage(error, '列表加载失败')
    }
  } finally {
    if (!request.signal.aborted) loading.value = false
  }
}

async function loadParents() {
  try {
    parentOptions.value = await materialTypesApi.parents()
  } catch {
    parentOptions.value = []
  }
}

function applyFilters() {
  appliedFilters = {
    keyword: filters.keyword.trim(),
    level: filters.level,
    majorCategory: filters.majorCategory,
    disabled: filters.disabled,
  }
  expandAll.value = true
  tableRenderKey.value += 1
  void loadTree()
}

function resetFilters() {
  Object.assign(filters, {
    keyword: '',
    level: undefined,
    majorCategory: undefined,
    disabled: false,
  })
  applyFilters()
}

function toggleExpandAll(expanded: boolean) {
  expandAll.value = expanded
  tableRenderKey.value += 1
}

async function openEditor(row?: MaterialTypeNode, parentForCreate?: MaterialTypeNode) {
  editingId.value = row?.id
  formError.value = ''
  prefixTouched.value = Boolean(row)
  if (row) {
    Object.assign(fields, {
      parentId: row.parentId,
      code: row.code,
      codePrefix: row.codePrefix ?? '',
      name: row.name,
      name2: row.name2,
      majorCategory: row.majorCategory === '01' ? '01' : '02',
      disabled: row.disabled,
    })
  } else {
    Object.assign(fields, {
      parentId: parentForCreate?.id ?? null,
      code: '',
      codePrefix: '',
      name: '',
      name2: '',
      majorCategory: parentForCreate ? (parentForCreate.majorCategory === '01' ? '01' : '02') : '01',
      disabled: false,
    })
  }
  await loadParents()
  editorOpen.value = true
}

async function save() {
  if (!editor.value || saving.value) return
  saving.value = true
  formError.value = ''
  try {
    if (!await editor.value.validate().catch(() => false)) return
    const payload: MaterialTypeFields = {
      parentId: fields.parentId ?? null,
      code: fields.code.trim().toUpperCase(),
      codePrefix: fields.codePrefix.trim().toUpperCase(),
      name: fields.name.trim(),
      name2: fields.name2.trim(),
      majorCategory: fields.majorCategory === '01' ? '01' : '02',
      disabled: fields.disabled,
    }
    await materialTypesApi.save(payload, editingId.value)
    editorOpen.value = false
    ElMessage.success('已保存')
    await loadTree()
  } catch (error) {
    formError.value = errorMessage(error, '保存失败')
  } finally {
    saving.value = false
  }
}

async function changeRow(row: MaterialTypeNode, remove = false) {
  if (actionInProgress.value) return
  actionInProgress.value = true
  const action = remove ? '删除' : row.disabled ? '启用' : '停用'
  try {
    const confirmed = await ElMessageBox.confirm(
      `确定${action}「${row.name}（${row.code}）」？`,
      `${action}物料种类`,
      { type: 'warning', confirmButtonText: action, cancelButtonText: '取消' },
    ).then(() => true, () => false)
    if (!confirmed) return

    if (remove) {
      await materialTypesApi.remove(row.id)
    } else {
      await materialTypesApi.setDisabled(row.id, !row.disabled)
    }
    ElMessage.success(`已${action}`)
    await loadTree()
  } catch (error) {
    ElMessage.error(errorMessage(error, `${action}失败`))
  } finally {
    actionInProgress.value = false
  }
}

async function exportRows() {
  exporting.value = true
  try {
    const data = await materialTypesApi.exportWorkbook(appliedFilters)
    const url = URL.createObjectURL(data)
    const link = document.createElement('a')
    link.href = url
    link.download = '物料种类.xlsx'
    link.click()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch (error) {
    ElMessage.error(errorMessage(error, '导出失败'))
  } finally {
    exporting.value = false
  }
}

function errorMessage(error: unknown, fallback: string) {
  if (error instanceof TypeError) return '无法连接服务，请检查后端是否已启动'
  return error instanceof Error ? error.message : fallback
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">物料种类</h1>
      <ElButton v-if="canWrite('material-types')" type="primary" :icon="Plus" @click="openEditor()">
        新增分类
      </ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选物料种类" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="代码 / 编号开头 / 名称" clearable maxlength="120" />
        </ElFormItem>
        <ElFormItem label="大类">
          <ElSelect v-model="filters.majorCategory" placeholder="全部大类" clearable :value-on-clear="undefined">
            <ElOption v-for="item in majorCategoryOptions" :key="item.value" :label="item.label" :value="item.value" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="层级">
          <ElSelect v-model="filters.level" placeholder="全部层级" clearable :value-on-clear="undefined">
            <ElOption label="一级分类" :value="1" />
            <ElOption label="二级细分" :value="2" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="状态">
          <ElSelect v-model="filters.disabled" placeholder="全部状态" clearable :value-on-clear="undefined">
            <ElOption label="已启用" :value="false" />
            <ElOption label="已停用" :value="true" />
          </ElSelect>
        </ElFormItem>
        <div class="filter-actions">
          <ElButton :icon="Search" native-type="submit" type="primary">查询</ElButton>
          <ElButton @click="resetFilters">重置</ElButton>
        </div>
      </ElForm>

      <div class="table-toolbar">
        <div class="toolbar-title">
          <h2>物料种类列表</h2>
          <span class="level-summary">
            共 {{ total }} 项（一级 {{ level1Count }} · 二级 {{ level2Count }}）
          </span>
          <span v-if="canWrite('material-types')" class="drag-hint">按住左侧图标可拖动调整同级顺序</span>
        </div>
        <div class="toolbar-actions">
          <ElButton size="small" @click="toggleExpandAll(true)">全部展开</ElButton>
          <ElButton size="small" @click="toggleExpandAll(false)">全部收起</ElButton>
          <ElButton :icon="Download" :loading="exporting" :disabled="!total || loading" @click="exportRows">
            导出 Excel
          </ElButton>
        </div>
      </div>

      <div
        class="table-area"
        @dragover="onTableDragOver"
        @dragleave="onTableDragLeave"
        @drop="onTableDrop"
      >
        <ElAlert v-if="loadError" type="error" :title="loadError" :closable="false" show-icon class="feedback" />
        <ElTable
          v-else
          :key="tableRenderKey"
          v-loading="loading || reordering"
          :data="treeRows"
          empty-text="暂无符合条件的记录"
          row-key="id"
          height="100%"
          :default-expand-all="expandAll"
          :tree-props="{ children: 'children' }"
          :row-class-name="rowClassName"
          aria-label="物料种类列表"
          @row-dblclick="(row) => openEditor(row as MaterialTypeNode)"
        >
          <ElTableColumn label="代码 / 层级" min-width="200" fixed="left" show-overflow-tooltip>
            <template #default="{ row }">
              <span
                v-if="canWrite('material-types')"
                class="drag-handle"
                :data-row-id="row.id"
                :draggable="canDragReorder"
                title="按住拖动调整同级顺序"
                @dragstart="onDragStart($event, row as MaterialTypeNode)"
                @dragend="onDragEnd"
              >
                <DCaret class="drag-icon" />
              </span>
              <ElTag :type="levelTagType(row.level)" size="small" effect="plain" class="level-tag">
                {{ levelShortLabel(row.level) }}
              </ElTag>
              <span class="record-code">{{ row.code }}</span>
            </template>
          </ElTableColumn>

          <ElTableColumn prop="name" label="名称" min-width="150" show-overflow-tooltip />

          <ElTableColumn label="大类" width="100" align="center">
            <template #default="{ row }">
              <ElTag :type="majorCategoryTagType(row.majorCategory)" size="small" effect="light">
                {{ formatMajorCategory(row.majorCategory) }}
              </ElTag>
            </template>
          </ElTableColumn>

          <ElTableColumn label="物料编号开头" width="160" show-overflow-tooltip>
            <template #default="{ row }">
              <span v-if="row.codePrefix" class="prefix-badge">
                <strong>{{ row.codePrefix }}</strong><span class="prefix-sample">-0001</span>
              </span>
              <span v-else class="muted-dash">-</span>
            </template>
          </ElTableColumn>

          <ElTableColumn prop="name2" label="英文 / 简称" min-width="140" show-overflow-tooltip />

          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('material-types') || actionInProgress"
                @change="changeRow(row as MaterialTypeNode)"
              />
            </template>
          </ElTableColumn>

          <ElTableColumn label="最后修改日期" width="166">
            <template #default="{ row }">{{ row.updatedAt ? row.updatedAt.slice(0, 19).replace('T', ' ') : '' }}</template>
          </ElTableColumn>

          <ElTableColumn label="操作" :width="canWrite('material-types') ? 180 : 76" fixed="right">
            <template #default="{ row }">
              <ElButton
                v-if="canWrite('material-types') && row.level < 2"
                link
                type="primary"
                @click.stop="openEditor(undefined, row as MaterialTypeNode)"
                @dblclick.stop
              >
                新增下级
              </ElButton>
              <ElButton link type="primary" @click="openEditor(row as MaterialTypeNode)">详情</ElButton>
              <ElButton v-if="canWrite('material-types')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as MaterialTypeNode, true)" @dblclick.stop>
                删除
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>
      </div>
    </div>

    <ElDialog
      v-model="editorOpen"
      :title="editingId === undefined ? '新增物料种类' : canWrite('material-types') ? '编辑物料种类' : '物料种类详情'"
      width="min(620px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('material-types'))" @submit.prevent="(editingId === undefined || canWrite('material-types')) && save()">
        <div class="editor-card">
          <div class="form-grid">
            <ElFormItem label="大类" prop="majorCategory">
              <ElRadioGroup v-model="fields.majorCategory" :disabled="Boolean(selectedParentNode)">
                <ElRadioButton v-for="item in majorCategoryOptions" :key="item.value" :value="item.value">
                  {{ item.label }}
                </ElRadioButton>
              </ElRadioGroup>
            </ElFormItem>
            <ElFormItem label="当前层级">
              <div class="target-level-box">
                <ElTag :type="levelTagType(computedTargetLevel)" effect="light">
                  {{ levelLabel(computedTargetLevel) }}
                </ElTag>
                <span class="target-level-hint">一级分类 → 二级细分</span>
              </div>
            </ElFormItem>
          </div>

          <ElFormItem label="上级分类（留空为一级分类）" prop="parentId">
            <ElTreeSelect
              :model-value="fields.parentId"
              :data="parentSelectData"
              check-strictly
              clearable
              filterable
              default-expand-all
              placeholder="不选则为一级分类"
              style="width: 100%"
              @update:model-value="onParentChange"
            />
          </ElFormItem>

          <div class="form-grid">
            <ElFormItem label="分类名称" prop="name">
              <ElInput v-model.trim="fields.name" maxlength="120" placeholder="如 梭织、针织、缝线、拉链" />
            </ElFormItem>
            <ElFormItem label="分类代码" prop="code">
              <ElInput
                :model-value="fields.code"
                maxlength="32"
                placeholder="如 WO / KN / LN / JG"
                @update:model-value="onCodeInput"
              />
            </ElFormItem>
          </div>

          <div class="prefix-section">
            <ElFormItem label="物料编号开头" prop="codePrefix" class="prefix-field">
              <div class="prefix-input-row">
                <ElInput
                  :model-value="fields.codePrefix"
                  maxlength="32"
                  clearable
                  placeholder="如 WO / KN / LN / JG（分组节点可留空）"
                  @update:model-value="onCodePrefixInput"
                />
                <ElButton
                  v-if="fields.code && fields.codePrefix !== fields.code.trim().toUpperCase()"
                  size="small"
                  @click="syncPrefixFromCode"
                >
                  同分类代码
                </ElButton>
              </div>
              <div class="prefix-preview">
                <template v-if="normalizedCodePrefix">
                  <span>新增该种类物料时的默认编号格式：</span>
                  <code class="prefix-example">{{ normalizedCodePrefix }}-0001</code>
                </template>
                <span v-else class="prefix-empty-hint">
                  留空表示仅作分类分组，不自动生成物料编号开头
                </span>
              </div>
            </ElFormItem>
          </div>

          <ElFormItem label="英文 / 简称" prop="name2">
            <ElInput v-model.trim="fields.name2" maxlength="120" placeholder="选填，如 Woven / Threads" />
          </ElFormItem>
        </div>

        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('material-types') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('material-types')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
<style scoped>
.toolbar-title {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 10px;
}

.level-summary {
  font-size: 13px;
  color: #5b6d85;
}

.drag-hint {
  font-size: 12px;
  color: #7c8da5;
}

.toolbar-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

.drag-handle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  margin-right: 4px;
  vertical-align: middle;
  border-radius: 4px;
  color: #8a9bb2;
  cursor: grab;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.drag-handle:hover {
  background-color: #eef4fe;
  color: #2563eb;
}

.drag-handle:active {
  cursor: grabbing;
}

.drag-icon {
  width: 14px;
  height: 14px;
}

.level-tag {
  margin-right: 6px;
}

.muted-dash {
  color: #9aa8bc;
}

.config-panel :deep(.ancestor-context-row) {
  background-color: #fafcff;
  color: #6b7c93;
}

.config-panel :deep(.is-dragging-row) {
  opacity: 0.45;
}

.config-panel :deep(.drop-target-before td) {
  box-shadow: inset 0 2px 0 0 #2563eb;
}

.config-panel :deep(.drop-target-after td) {
  box-shadow: inset 0 -2px 0 0 #2563eb;
}

.target-level-box {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 32px;
}

.target-level-hint {
  font-size: 12px;
  color: #6b7c93;
}

.prefix-badge {
  display: inline-flex;
  align-items: center;
  padding: 1px 8px;
  border-radius: 4px;
  background: #eef4fe;
  color: #1d4ed8;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12.5px;
}

.prefix-sample {
  color: #64748b;
  font-weight: 400;
}

.editor-card {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.prefix-section {
  margin: 4px 0 10px;
  padding: 12px 14px 4px;
  border: 1px solid #d7e3f7;
  border-radius: 8px;
  background: #f7faff;
}

.prefix-field {
  margin-bottom: 8px;
}

.prefix-input-row {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
}

.prefix-preview {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 6px;
  font-size: 12px;
  color: #4b5d75;
}

.prefix-example {
  padding: 1px 8px;
  border-radius: 4px;
  background: #e0ecff;
  color: #1e40af;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-weight: 600;
}

.prefix-empty-hint {
  color: #7c8da5;
}
</style>
