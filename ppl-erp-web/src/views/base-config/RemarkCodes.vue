<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput,
  ElMessage, ElMessageBox, ElPagination, ElTable, ElTableColumn, ElTag, vLoading,
} from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { ArrowDown, ArrowRight, Download, Plus, Printer, Search } from '@element-plus/icons-vue'
import { remarkCodesApi } from '../../api/remarkCodes'
import type { RemarkCode, RemarkCodeFields, RemarkTypeTreeOption } from '../../api/remarkCodes'
import { formatRemarkCategoryLabel } from '../../api/remarkTypes'
import type { RemarkTypeCategory } from '../../api/remarkTypes'
import { canWrite } from '../../auth'

const categoryGroups: { key: RemarkTypeCategory; label: string }[] = [
  { key: 'SYSTEM', label: '系统定义' },
  { key: 'PRDT INST', label: '生产指令' },
]

const expandedGroups = reactive<Record<RemarkTypeCategory, boolean>>({
  SYSTEM: true,
  'PRDT INST': true,
})

const treeKeyword = ref('')
const typeOptions = shallowRef<RemarkTypeTreeOption[]>([])
const typesLoading = ref(false)
const typesError = ref('')
const selectedTypeId = ref<number>()

const keyword = ref('')
let appliedKeyword = ''

const rows = shallowRef<RemarkCode[]>([])
const page = ref(1)
const size = ref(20)
const total = ref(0)
const loading = ref(false)
const loadError = ref('')
const exporting = ref(false)
const actionInProgress = ref(false)

let typesRequest: AbortController | undefined
let listRequest: AbortController | undefined
let unmounted = false

const editorOpen = ref(false)
const editingId = ref<number>()
const editor = ref<FormInstance>()
const saving = ref(false)
const formError = ref('')

const fields = reactive<RemarkCodeFields>({
  remarkTypeId: 0,
  code: '',
  content: '',
})

const rules: FormRules<typeof fields> = {
  code: [{ required: true, whitespace: true, message: '请输入代码', trigger: 'blur' }],
  content: [{ required: true, whitespace: true, message: '请输入备注内容', trigger: 'blur' }],
}

const selectedType = computed(() =>
  typeOptions.value.find((item) => item.id === selectedTypeId.value),
)

const groupedTypes = computed(() => {
  const q = treeKeyword.value.trim().toLowerCase()
  return categoryGroups.map((group) => {
    const items = typeOptions.value.filter((item) => {
      if (item.category !== group.key) return false
      if (!q) return true
      return item.description.toLowerCase().includes(q) || item.code.toLowerCase().includes(q)
    })
    return { ...group, items }
  })
})

onMounted(() => {
  void loadTypes(true)
})

onBeforeUnmount(() => {
  unmounted = true
  typesRequest?.abort()
  listRequest?.abort()
})

async function loadTypes(selectInitial = false) {
  if (unmounted) return
  typesRequest?.abort()
  const controller = new AbortController()
  typesRequest = controller
  typesLoading.value = true
  typesError.value = ''

  try {
    const list = await remarkCodesApi.listTypes(controller.signal)
    if (controller.signal.aborted) return
    typeOptions.value = list

    if (selectInitial || !list.some((item) => item.id === selectedTypeId.value)) {
      const firstSystem = list.find((item) => item.category === 'SYSTEM' && !item.disabled)
      const firstAny = firstSystem ?? list.find((item) => !item.disabled) ?? list[0]
      selectedTypeId.value = firstAny?.id
      page.value = 1
      await loadRows()
    }
  } catch (error) {
    if (!controller.signal.aborted) {
      typeOptions.value = []
      typesError.value = errorMessage(error, '备注类型加载失败')
    }
  } finally {
    if (!controller.signal.aborted) typesLoading.value = false
  }
}

async function loadRows() {
  if (unmounted) return
  if (selectedTypeId.value === undefined) {
    rows.value = []
    total.value = 0
    return
  }
  listRequest?.abort()
  const controller = new AbortController()
  listRequest = controller
  loading.value = true
  loadError.value = ''

  try {
    const result = await remarkCodesApi.list(
      { remarkTypeId: selectedTypeId.value, keyword: appliedKeyword },
      page.value,
      size.value,
      controller.signal,
    )
    if (controller.signal.aborted) return
    const lastPage = Math.max(1, Math.ceil(result.total / size.value))
    if (page.value > lastPage) {
      page.value = lastPage
      await loadRows()
      return
    }
    rows.value = result.records
    total.value = result.total
  } catch (error) {
    if (!controller.signal.aborted) {
      rows.value = []
      total.value = 0
      loadError.value = errorMessage(error, '备注代码加载失败')
    }
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

function selectType(type: RemarkTypeTreeOption) {
  if (selectedTypeId.value === type.id) return
  selectedTypeId.value = type.id
  keyword.value = ''
  appliedKeyword = ''
  page.value = 1
  void loadRows()
}

function toggleGroup(key: RemarkTypeCategory) {
  expandedGroups[key] = !expandedGroups[key]
}

function applyFilters() {
  appliedKeyword = keyword.value.trim()
  page.value = 1
  void loadRows()
}

function resetFilters() {
  keyword.value = ''
  applyFilters()
}

function changePage(current: number) {
  if (current === page.value) return
  page.value = current
  void loadRows()
}

function openEditor(row?: RemarkCode) {
  const currentType = selectedType.value
  if (!currentType) return
  editingId.value = row?.id
  formError.value = ''
  Object.assign(fields, {
    remarkTypeId: row?.remarkTypeId ?? currentType.id,
    code: row?.code ?? '',
    content: row?.content ?? '',
  })
  editorOpen.value = true
}

async function save() {
  if (!editor.value || saving.value) return
  saving.value = true
  formError.value = ''
  try {
    if (!await editor.value.validate().catch(() => false)) return
    await remarkCodesApi.save(
      {
        remarkTypeId: fields.remarkTypeId,
        code: fields.code.trim(),
        content: fields.content.trim(),
      },
      editingId.value,
    )
    editorOpen.value = false
    ElMessage.success('已保存')
    await Promise.all([loadRows(), loadTypes(false)])
  } catch (error) {
    formError.value = errorMessage(error, '保存失败')
  } finally {
    saving.value = false
  }
}

async function deleteRow(row: RemarkCode) {
  if (actionInProgress.value) return
  actionInProgress.value = true
  try {
    const confirmed = await ElMessageBox.confirm(
      `确定删除备注代码「${row.code}」？`,
      '删除备注代码',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    ).then(() => true, () => false)
    if (!confirmed) return

    await remarkCodesApi.remove(row.id)
    ElMessage.success('已删除')
    await Promise.all([loadRows(), loadTypes(false)])
  } catch (error) {
    ElMessage.error(errorMessage(error, '删除失败'))
  } finally {
    actionInProgress.value = false
  }
}

async function exportRows() {
  if (selectedTypeId.value === undefined) return
  exporting.value = true
  try {
    const data = await remarkCodesApi.export({
      remarkTypeId: selectedTypeId.value,
      keyword: appliedKeyword,
    })
    const url = URL.createObjectURL(data)
    const link = document.createElement('a')
    link.href = url
    link.download = `${selectedType.value?.description ?? '备注代码'}.csv`
    link.click()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch (error) {
    ElMessage.error(errorMessage(error, '导出失败'))
  } finally {
    exporting.value = false
  }
}

function printCurrentTable() {
  window.print()
}

function errorMessage(error: unknown, fallback: string) {
  if (error instanceof TypeError) return '无法连接服务，请检查后端是否已启动'
  return error instanceof Error ? error.message : fallback
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">备注代码维护</h1>
      <ElButton
        v-if="canWrite('remark-codes')"
        type="primary"
        :icon="Plus"
        :disabled="!selectedType || selectedType.disabled"
        @click="openEditor()"
      >
        新增
      </ElButton>
    </div>

    <div class="remark-workspace">
      <aside class="remark-tree-panel" aria-label="备注类型树">
        <div class="tree-panel-header">
          <h2>备注类型</h2>
          <ElInput
            v-model="treeKeyword"
            size="small"
            placeholder="筛选备注类型"
            clearable
            maxlength="60"
          />
        </div>

        <div v-loading="typesLoading" class="tree-scroll">
          <ElAlert v-if="typesError" type="error" :title="typesError" :closable="false" show-icon />
          <template v-else>
            <div v-for="group in groupedTypes" :key="group.key" class="tree-group">
              <button
                type="button"
                class="tree-group-toggle"
                :aria-expanded="expandedGroups[group.key]"
                @click="toggleGroup(group.key)"
              >
                <component :is="expandedGroups[group.key] ? ArrowDown : ArrowRight" class="tree-caret" />
                <span class="tree-group-title">{{ group.label }}</span>
                <span class="tree-group-count">{{ group.items.length }}</span>
              </button>

              <ul v-show="expandedGroups[group.key]" class="tree-items">
                <li v-for="item in group.items" :key="item.id">
                  <button
                    type="button"
                    class="tree-node"
                    :class="{
                      'is-active': item.id === selectedTypeId,
                      'is-disabled': item.disabled,
                    }"
                    @click="selectType(item)"
                  >
                    <span class="tree-node-name" :title="`${item.description} (${item.code})`">
                      {{ item.description }}
                    </span>
                    <span class="tree-node-meta">
                      <span v-if="item.disabled" class="tree-disabled-tag">停</span>
                      <span v-if="item.codeCount > 0" class="tree-count-badge">{{ item.codeCount }}</span>
                    </span>
                  </button>
                </li>
                <li v-if="group.items.length === 0" class="tree-empty">无匹配项</li>
              </ul>
            </div>
          </template>
        </div>
      </aside>

      <div class="config-panel remark-detail-panel">
        <div class="detail-header">
          <div class="detail-title-wrap">
            <h2>{{ selectedType ? selectedType.description : '请选择左侧备注类型' }}</h2>
            <template v-if="selectedType">
              <ElTag size="small" :type="selectedType.category === 'SYSTEM' ? 'warning' : 'primary'" effect="light">
                {{ formatRemarkCategoryLabel(selectedType.category) }} · {{ selectedType.code }}
              </ElTag>
              <ElTag v-if="selectedType.disabled" size="small" type="info" effect="light">
                已禁止
              </ElTag>
            </template>
          </div>
          <div class="detail-actions">
            <ElButton :icon="Printer" :disabled="!selectedType" @click="printCurrentTable">打印</ElButton>
            <ElButton :icon="Download" :loading="exporting" :disabled="!total || loading" @click="exportRows">
              导出 CSV
            </ElButton>
          </div>
        </div>

        <ElForm class="filters" :inline="true" aria-label="筛选备注代码" @submit.prevent="applyFilters">
          <ElFormItem label="关键词">
            <ElInput v-model="keyword" placeholder="输入代码或备注内容" clearable maxlength="120" />
          </ElFormItem>
          <div class="filter-actions">
            <ElButton :icon="Search" native-type="submit" type="primary" :disabled="!selectedType">查询</ElButton>
            <ElButton :disabled="!selectedType" @click="resetFilters">重置</ElButton>
          </div>
        </ElForm>

        <div class="table-area remark-table-area">
          <ElAlert v-if="loadError" type="error" :title="loadError" :closable="false" show-icon class="feedback" />
          <ElTable
            v-else
            v-loading="loading"
            :data="rows"
            empty-text="暂无可显示的数据"
            row-key="id"
            height="100%"
            table-layout="fixed"
            aria-label="备注代码列表"
            @row-dblclick="(row) => openEditor(row as RemarkCode)"
          >
            <ElTableColumn prop="code" label="代码" width="148" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="record-code">{{ row.code }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="content" label="备注" min-width="260">
              <template #default="{ row }">
                <div class="remark-content-cell" :title="row.content">{{ row.content }}</div>
              </template>
            </ElTableColumn>
            <ElTableColumn label="最后修改日期" width="168">
              <template #default="{ row }">
                {{ row.updatedAt ? row.updatedAt.slice(0, 19).replace('T', ' ') : '' }}
              </template>
            </ElTableColumn>
            <ElTableColumn label="操作" :width="canWrite('remark-codes') ? 124 : 76">
              <template #default="{ row }">
                <ElButton link type="primary" @click="openEditor(row as RemarkCode)">详情</ElButton>
                <ElButton v-if="canWrite('remark-codes')" link type="danger" :disabled="actionInProgress" @click.stop="deleteRow(row as RemarkCode)" @dblclick.stop>
                  删除
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
        </div>

        <footer class="table-footer">
          <ElPagination
            :current-page="page"
            :page-size="size"
            :total="total"
            :pager-count="5"
            layout="total, prev, pager, next"
            size="small"
            background
            @update:current-page="changePage"
          />
        </footer>
      </div>
    </div>

    <ElDialog
      v-model="editorOpen"
      :title="editingId === undefined ? '新增备注代码' : canWrite('remark-codes') ? '修改备注代码' : '备注代码详情'"
      width="min(560px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('remark-codes'))" @submit.prevent="(editingId === undefined || canWrite('remark-codes')) && save()">
        <ElFormItem label="备注类型">
          <ElInput
            :model-value="selectedType ? `${selectedType.description}（${selectedType.code}）` : ''"
            disabled
          />
        </ElFormItem>
        <ElFormItem label="代码" prop="code">
          <ElInput v-model.trim="fields.code" maxlength="32" placeholder="请输入备注代码" />
        </ElFormItem>
        <ElFormItem label="备注" prop="content">
          <ElInput
            v-model="fields.content"
            type="textarea"
            :rows="5"
            maxlength="2000"
            show-word-limit
            placeholder="请输入备注内容"
          />
        </ElFormItem>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('remark-codes') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('remark-codes')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
<style scoped>
.remark-workspace {
  display: flex;
  flex: 1;
  min-height: 0;
  gap: 14px;
}

.remark-tree-panel {
  display: flex;
  flex-direction: column;
  width: 264px;
  flex: none;
  border: 1px solid #e2e8f1;
  border-radius: 10px;
  background: #fff;
  overflow: hidden;
}

.tree-panel-header {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px 14px;
  border-bottom: 1px solid #e8edf4;
  background: #f8fafd;
}

.tree-panel-header h2 {
  margin: 0;
  font-size: 14px;
  font-weight: 650;
  color: #263951;
}

.tree-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 8px 6px 12px;
}

.tree-group + .tree-group {
  margin-top: 6px;
}

.tree-group-toggle {
  display: flex;
  align-items: center;
  width: 100%;
  gap: 6px;
  padding: 6px 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #263951;
  font-size: 13px;
  font-weight: 650;
  text-align: left;
  cursor: pointer;
}

.tree-group-toggle:hover {
  background: #f3f6fb;
}

.tree-caret {
  width: 14px;
  height: 14px;
  color: #6b7c93;
  flex: none;
}

.tree-group-title {
  flex: 1;
}

.tree-group-count {
  font-size: 12px;
  font-weight: 500;
  color: #8a99ad;
}

.tree-items {
  list-style: none;
  margin: 2px 0 0;
  padding: 0 0 0 14px;
}

.tree-node {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  padding: 6px 10px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #33455d;
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.12s ease, color 0.12s ease;
}

.tree-node:hover {
  background: #f2f6fc;
  color: #1f4f96;
}

.tree-node.is-active {
  background: #e8f1ff;
  color: #184a94;
  font-weight: 600;
}

.tree-node.is-disabled {
  color: #93a1b5;
}

.tree-node-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tree-node-meta {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex: none;
}

.tree-disabled-tag {
  padding: 0 4px;
  border-radius: 4px;
  background: #eef2f7;
  color: #7d8ca1;
  font-size: 11px;
  line-height: 16px;
}

.tree-count-badge {
  min-width: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: #eef3fa;
  color: #4c6484;
  font-size: 11px;
  line-height: 16px;
  text-align: center;
}

.tree-node.is-active .tree-count-badge {
  background: #cfe1ff;
  color: #16458a;
}

.tree-empty {
  padding: 6px 10px;
  font-size: 12px;
  color: #8f9eb3;
}

.remark-detail-panel {
  min-width: 0;
}

.detail-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-bottom: 12px;
  border-bottom: 1px solid #e8edf4;
  margin-bottom: 12px;
}

.detail-title-wrap {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.detail-title-wrap h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 650;
  color: #22344b;
}

.detail-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.remark-table-area {
  margin-top: 10px;
}

.remark-detail-panel :deep(.el-table__cell) {
  height: auto;
  padding: 6px 0;
}

.remark-content-cell {
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.45;
  max-height: 4.35em;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
}

@media (max-width: 820px) {
  .remark-workspace {
    flex-direction: column;
  }

  .remark-tree-panel {
    width: 100%;
    max-height: 240px;
  }
}

@media print {
  .page-heading,
  .remark-tree-panel,
  .detail-actions,
  .filters,
  .table-footer {
    display: none !important;
  }

  .remark-detail-panel {
    border: 0;
    padding: 0;
  }
}
</style>
