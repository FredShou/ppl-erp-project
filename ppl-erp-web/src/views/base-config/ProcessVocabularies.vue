<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElOption,
  ElPagination, ElSelect, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import { processVocabulariesApi, vocabularyOptionLabels } from '../../api/processVocabularies'
import type {
  ProcessVocabulary, ProcessVocabularyDraft, ProcessVocabularyFields, ProcessVocabularyFilter,
  ProcessVocabularySection, ProcessVocabularySource,
  VocabularyOption, VocabularyOptionCategory,
} from '../../api/processVocabularies'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { useBaseConfig } from './useBaseConfig'
import ProcessVocabularyOptions from './ProcessVocabularyOptions.vue'

const workbookPages = [
  '上+拉筒', '间明线+压缉+暗间+叠间+叠压', '合、包缝合、拼接', '拷边+收省+褶', '缉转',
  '小烫', '专机', '洗水唛、主标、挂耳', '分料', '手工', '走定、走封、固定', '落、明落', '刀车、带线刀车',
]
const examplePage = '上+拉筒'
const examplePart = '上领'
const examplePageParts = [
  examplePart, '上/夹上门筒', '上拉链（裤）+袋口', '上拉链（上衣拉链组装+0.2 下摆拼块+0.3 落样点一端拉链位+0.25）',
  '上平袖', '上插肩袖', '上圆袖', '包缝上袖', '上袖口+袖英+脚英', '夹上袖口+袖英', '夹上袖衩', '上下摆', '上腰', '其它',
  '门里襟', '前后浪', '袋布', '侧缝+其它', '袖衩+袖缝+袖笼+袖口', '直缝（单层）', '直缝（双层）', '环口缉明线',
  '卷边压脚+鱼骨', '棉绳', '落',
]
const filters = reactive<ProcessVocabularyFilter>({
  keyword: '', sourcePage: examplePage, processGroup: '', machineType: '', disabled: false,
})
const sections = shallowRef<ProcessVocabularySection[]>([])
const sectionsError = ref(false)
let sectionsRequest: AbortController | undefined
const pages = computed(() => [...new Set([...workbookPages, ...sections.value.map((section) => section.processType)])])
const parts = computed(() => partsFor(filters.sourcePage))

const optionFields = [
  { field: 'machineType', category: 'MACHINE_TYPE' },
  { field: 'fabricLevel', category: 'FABRIC_LEVEL' },
  { field: 'processGrade', category: 'PROCESS_GRADE' },
] as const
const options = shallowRef<VocabularyOption[]>([])
const optionsOpen = ref(false)
const optionsLoading = ref(false)
const optionsError = ref('')
let optionsRequest: AbortController | undefined

const sources = shallowRef<ProcessVocabularySource[]>([])
const sourcesLoading = ref(false)
const sourcesError = ref('')
const sourceQuery = ref('')
const selectedSourceName = ref('')
const selectedSourceId = ref<number | null>(null)
const legacyName = ref('')
let sourceRequest: AbortController | undefined

const emptyDraft: ProcessVocabularyDraft = {
  standardTimeId: null, processType: '', processGroup: '', machineType: '', fabricLevel: '', processGrade: '',
  gstMinutes: '', tovValue: '', unitPrice: '',
}
const draft = reactive<ProcessVocabularyDraft>({ ...emptyDraft })
const editorParts = computed(() => partsFor(draft.processType))
const rules: FormRules<ProcessVocabularyDraft> = {
  processType: [{ required: true, whitespace: true, max: 120, message: '请选择或输入工序页签（最多 120 字）', trigger: 'change' }],
  processGroup: [{ required: true, whitespace: true, max: 120, message: '请选择或输入部位（最多 120 字）', trigger: 'change' }],
  standardTimeId: [{ required: true, type: 'number', message: '请从工序大类中选择工序', trigger: 'change' }],
  machineType: [{ required: true, message: '请选择机器类型', trigger: 'change' }],
  fabricLevel: [{ required: true, message: '请选择面料等级', trigger: 'change' }],
  processGrade: [{ required: true, message: '请选择工序等级', trigger: 'change' }],
  gstMinutes: [
    { required: true, message: '请输入 GST 时间', trigger: 'blur' },
    { pattern: /^(?:0|[1-9]\d{0,7})(?:\.\d{1,2})?$/, message: '请输入 0 至 99999999.99 之间的数字', trigger: 'blur' },
  ],
  tovValue: [{ pattern: /^(?:0|[1-9]\d{0,7})(?:\.\d{1,2})?$/, message: '请输入非负数字，最多 2 位小数', trigger: 'blur' }],
  unitPrice: [{ pattern: /^(?:0|[1-9]\d{0,7})(?:\.\d{1,2})?$/, message: '请输入非负数字，最多 2 位小数', trigger: 'blur' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: processVocabulariesApi,
  rowLabel: (row) => row.description,
  title: '工序词库',
  filename: '工序词库.csv',
  getFilters: () => ({
    ...filters,
    keyword: filters.keyword.trim(),
    machineType: filters.machineType.trim(),
  }),
  getFields: (): ProcessVocabularyFields => ({
    standardTimeId: draft.standardTimeId,
    processType: draft.processType.trim(),
    processGroup: draft.processGroup.trim(),
    machineType: draft.machineType.trim(),
    fabricLevel: draft.fabricLevel.trim(),
    processGrade: draft.processGrade.trim(),
    gstMinutes: Number(draft.gstMinutes),
    tovValue: optionalNumber(draft.tovValue),
    unitPrice: optionalNumber(draft.unitPrice),
  }),
  resetFields(row) {
    selectedSourceId.value = row?.standardTimeId ?? null
    selectedSourceName.value = selectedSourceId.value === null ? '' : row?.description ?? ''
    legacyName.value = row && selectedSourceId.value === null ? row.description : ''
    Object.assign(draft, row ? {
      standardTimeId: selectedSourceId.value,
      processType: row.processType,
      processGroup: row.processGroup,
      machineType: row.machineType,
      fabricLevel: row.fabricLevel,
      processGrade: row.processGrade,
      gstMinutes: row.gstMinutes,
      tovValue: row.tovValue ?? '',
      unitPrice: row.unitPrice ?? '',
    } : { ...emptyDraft, processType: filters.sourcePage, processGroup: filters.processGroup })
  },
})

onMounted(() => {
  void loadSections()
  void loadOptions()
})
onBeforeUnmount(() => {
  sectionsRequest?.abort()
  sourceRequest?.abort()
  optionsRequest?.abort()
})

async function loadOptions() {
  optionsRequest?.abort()
  const request = new AbortController()
  optionsRequest = request
  optionsLoading.value = true
  optionsError.value = ''
  try {
    const result = await processVocabulariesApi.options(request.signal)
    if (!request.signal.aborted) options.value = result
  } catch {
    if (!request.signal.aborted) optionsError.value = '枚举值加载失败'
  } finally {
    if (!request.signal.aborted) optionsLoading.value = false
  }
}

function activeOptions(category: VocabularyOptionCategory) {
  return options.value.filter(option => option.category === category && !option.disabled)
}

function partsFor(processType: string) {
  const names = sections.value
    .filter((section) => !processType || section.processType === processType)
    .map((section) => section.processGroup)
    .filter(Boolean)
  return [...new Set(processType === examplePage ? [...examplePageParts, ...names] : names)]
}

async function loadSections() {
  sectionsRequest?.abort()
  const request = new AbortController()
  sectionsRequest = request
  try {
    const result = await processVocabulariesApi.sections(request.signal)
    if (!request.signal.aborted) {
      sections.value = result
      sectionsError.value = false
    }
  } catch {
    if (!request.signal.aborted) sectionsError.value = true
  }
}

function selectPage(value: string) {
  filters.sourcePage = value
  filters.processGroup = ''
  applyFilters()
}

function selectPart(value: string) {
  filters.processGroup = value
  applyFilters()
}

function editVocabulary(row?: ProcessVocabulary) {
  sources.value = []
  openEditor(row)
  if (canWrite('process-vocabularies')) {
    void searchSources('')
  }
}

async function searchSources(keyword: string) {
  sourceRequest?.abort()
  const request = new AbortController()
  sourceRequest = request
  sourceQuery.value = keyword
  sourcesLoading.value = true
  sourcesError.value = ''
  try {
    const matches = await processVocabulariesApi.sources(keyword, request.signal)
    if (!request.signal.aborted) sources.value = matches
  } catch (error) {
    if (request.signal.aborted) return
    sources.value = []
    sourcesError.value = error instanceof Error && !(error instanceof TypeError) ? error.message : '工序大类加载失败'
  } finally {
    if (!request.signal.aborted) sourcesLoading.value = false
  }
}

function selectSource(id: number | null) {
  const source = sources.value.find((option) => option.id === id)
  if (source && id !== selectedSourceId.value) draft.gstMinutes = source.gstMinutes
  selectedSourceName.value = source?.processName ?? ''
  selectedSourceId.value = id
}

async function saveVocabulary() {
  await save()
  if (!editorOpen.value) void loadSections()
}

async function deleteVocabulary(row: ProcessVocabulary) {
  await changeRow(row, true)
  void loadSections()
}

function optionalNumber(value: string) {
  return value.trim() === '' ? null : Number(value)
}

function formatDecimal(value: string | null) {
  if (value === null || value === '') return '—'
  const normalized = value.includes('.') ? value.replace(/0+$/, '').replace(/\.$/, '') : value
  return normalized || '0'
}

function resetFilters() {
  Object.assign(filters, { keyword: '', machineType: '', disabled: false })
  applyFilters()
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">工序词库配置</h1>
      <div v-if="canWrite('process-vocabularies')" class="heading-actions">
        <ElButton @click="optionsOpen = true">枚举维护</ElButton>
        <ElButton type="primary" :icon="Plus" @click="editVocabulary()">新增工序</ElButton>
      </div>
    </div>

    <div class="config-panel">
      <div class="page-tabs" role="group" aria-label="工序页签">
        <button type="button" :aria-pressed="filters.sourcePage === ''" @click="selectPage('')">全部页签</button>
        <button v-for="name in pages" :key="name" type="button" :aria-pressed="filters.sourcePage === name" @click="selectPage(name)">
          {{ name }}
        </button>
      </div>
      <div v-if="sectionsError" class="section-error" role="status">
        工序页签和部位加载失败
        <ElButton link type="primary" @click="loadSections">重试</ElButton>
      </div>

      <ElForm class="filters" :inline="true" aria-label="筛选工序词库" @submit.prevent="applyFilters">
        <ElFormItem label="部位">
          <ElSelect v-model="filters.processGroup" filterable clearable :value-on-clear="''" placeholder="全部部位" @change="selectPart">
            <ElOption v-for="part in parts" :key="part" :label="part" :value="part" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="搜索工序名称" clearable maxlength="120" />
        </ElFormItem>
        <ElFormItem label="机器类型">
          <ElInput v-model="filters.machineType" placeholder="输入机器类型" clearable maxlength="120" />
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
        <h2>{{ filters.processGroup || filters.sourcePage || '全部页签' }} · 工序</h2>
        <ElButton :icon="Download" :loading="exporting" :disabled="!total || loading" @click="exportRows">
          导出 CSV
        </ElButton>
      </div>

      <div ref="tableArea" class="table-area">
        <ElAlert v-if="loadError" type="error" :title="loadError" :closable="false" show-icon class="feedback" />
        <ElTable
          v-else
          v-loading="loading"
          :data="rows"
          empty-text="当前范围暂无工序"
          row-key="id"
          table-layout="fixed"
          aria-label="工序词库列表"
          @row-dblclick="(row) => editVocabulary(row as ProcessVocabulary)"
        >
          <ElTableColumn v-if="!filters.sourcePage" prop="processType" label="页签" width="128" show-overflow-tooltip />
          <ElTableColumn prop="processGroup" label="部位" width="95" show-overflow-tooltip>
            <template #default="{ row }">{{ row.processGroup || '—' }}</template>
          </ElTableColumn>
          <ElTableColumn prop="description" label="工序" min-width="220" show-overflow-tooltip />
          <ElTableColumn prop="machineType" label="机器类型" width="112" show-overflow-tooltip />
          <ElTableColumn prop="fabricLevel" label="面料等级" width="84" align="center" />
          <ElTableColumn prop="processGrade" label="工序等级" width="84" align="center" />
          <ElTableColumn label="GST（分钟）" width="110" align="right">
            <template #default="{ row }">{{ formatDecimal(row.gstMinutes) }}</template>
          </ElTableColumn>
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('process-vocabularies') || actionInProgress"
                @change="changeRow(row as ProcessVocabulary)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('process-vocabularies') ? 116 : 76" fixed="right">
            <template #default="{ row }">
              <div class="row-actions">
                <ElButton link type="primary" @click="editVocabulary(row as ProcessVocabulary)">详情</ElButton>
                <ElButton v-if="canWrite('process-vocabularies')" link type="danger" :disabled="actionInProgress" @click.stop="deleteVocabulary(row as ProcessVocabulary)" @dblclick.stop>
                  删除
                </ElButton>
              </div>
            </template>
          </ElTableColumn>
        </ElTable>
      </div>

      <details v-if="filters.sourcePage === examplePage && (!filters.processGroup || filters.processGroup === examplePart)" class="example">
        <summary>查看 Excel 示例 · 上领</summary>
        <div class="example-scroll">
          <table aria-label="上领工序 Excel 示例">
            <thead>
              <tr><th>部位</th><th>工序</th><th>机器类型</th><th>面料等级</th><th>工序等级</th><th>GST（分钟）</th></tr>
            </thead>
            <tbody>
              <tr><td>上领</td><td>上里领一段（7cm)2条*1</td><td>电脑平车</td><td>L</td><td>B</td><td>0.66</td></tr>
              <tr><td>上领</td><td>上里领一段（12cm)2条*1</td><td>电脑平车</td><td>L</td><td>B</td><td>0.70</td></tr>
            </tbody>
          </table>
        </div>
      </details>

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

    <ProcessVocabularyOptions v-model="optionsOpen" :options="options" :loading="optionsLoading"
      :load-error="optionsError" @refresh="loadOptions" />

    <ElDialog
      v-model="editorOpen"
      :title="editingId === undefined ? '新增工序' : canWrite('process-vocabularies') ? '编辑工序' : '工序详情'"
      width="min(780px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="draft" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('process-vocabularies'))" @submit.prevent="(editingId === undefined || canWrite('process-vocabularies')) && saveVocabulary()">
        <div class="form-grid">
          <ElFormItem label="工序页签" prop="processType">
            <ElSelect v-model="draft.processType" filterable allow-create default-first-option placeholder="选择或输入页签" @change="draft.processGroup = ''">
              <ElOption v-for="name in pages" :key="name" :label="name" :value="name" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="部位" prop="processGroup">
            <ElSelect v-model="draft.processGroup" filterable allow-create default-first-option placeholder="选择或输入部位">
              <ElOption v-for="part in editorParts" :key="part" :label="part" :value="part" />
            </ElSelect>
          </ElFormItem>
        </div>
        <ElFormItem label="工序（来自工序大类）" prop="standardTimeId">
          <ElSelect
            v-model="draft.standardTimeId"
            filterable remote
            :remote-method="searchSources"
            :loading="sourcesLoading"
            no-data-text="未找到可用工序"
            placeholder="搜索工序名称、来源文件或 Sheet"
            @change="selectSource"
          >
            <ElOption v-if="selectedSourceId !== null && !sources.some((source) => source.id === selectedSourceId)"
              :label="selectedSourceName" :value="selectedSourceId" />
            <ElOption v-for="source in sources" :key="source.id" :label="source.processName" :value="source.id" class="source-option">
              <span>{{ source.processName }}</span>
              <small>{{ source.sourceFileName }} / {{ source.sheetName }} · 版本 {{ source.variantNo }} · {{ source.gstMinutes }} 分钟</small>
            </ElOption>
          </ElSelect>
          <div v-if="legacyName" class="field-note">历史工序「{{ legacyName }}」，保存前请选择对应的工序大类配置。</div>
          <div v-if="sourcesError" class="section-error" role="status">
            {{ sourcesError }} <ElButton link type="primary" @click="searchSources(sourceQuery)">重试</ElButton>
          </div>
        </ElFormItem>
        <div v-if="optionsError" class="section-error" role="status">
          {{ optionsError }} <ElButton link type="primary" @click="loadOptions">重试</ElButton>
        </div>
        <div class="vocabulary-form-grid">
          <ElFormItem v-for="{ field, category } in optionFields" :key="field" :label="vocabularyOptionLabels[category]" :prop="field">
            <ElSelect v-model="draft[field]" filterable :loading="optionsLoading" :disabled="!!optionsError"
              :placeholder="`选择${vocabularyOptionLabels[category]}`" no-data-text="暂无已启用枚举值">
              <ElOption v-if="draft[field] && !activeOptions(category).some(option => option.value === draft[field])"
                :label="`${draft[field]}（历史值）`" :value="draft[field]" disabled />
              <ElOption v-for="option in activeOptions(category)" :key="option.id" :label="option.value" :value="option.value" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="GST 时间（分钟）" prop="gstMinutes"><ElInput v-model.trim="draft.gstMinutes" inputmode="decimal" maxlength="11" placeholder="从工序带入，可调整" /></ElFormItem>
          <ElFormItem label="TOV 值（分）" prop="tovValue"><ElInput v-model.trim="draft.tovValue" inputmode="decimal" maxlength="11" /></ElFormItem>
          <ElFormItem label="单价" prop="unitPrice"><ElInput v-model.trim="draft.unitPrice" inputmode="decimal" maxlength="11" /></ElFormItem>
        </div>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('process-vocabularies') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('process-vocabularies')" type="primary" native-type="submit" :loading="saving" :disabled="optionsLoading || !!optionsError">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
<style scoped>
.heading-actions { display: flex; flex: none; }
.page-tabs { display: flex; flex-wrap: wrap; gap: 6px; overflow-x: auto; padding: 1px 1px 10px; margin-bottom: 12px; border-bottom: 1px solid #e8edf4; }
.page-tabs button { flex: none; padding: 7px 12px; border: 1px solid transparent; border-radius: 6px; background: transparent; color: #475a73; font: inherit; font-size: 13px; cursor: pointer; }
.page-tabs button:hover { background: #f3f6fb; }
.page-tabs button[aria-pressed="true"] { background: #edf4ff; border-color: #cedff9; color: #234779; font-weight: 650; }
.table-toolbar h2 { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.row-actions { display: inline-flex; align-items: center; gap: 8px; }
.row-actions :deep(.el-button + .el-button) { margin-left: 0; }
.example { flex: none; margin-top: 8px; border-top: 1px solid #e8edf4; padding-top: 8px; font-size: 13px; color: #475a73; }
.example summary { width: fit-content; cursor: pointer; }
.example-scroll { overflow-x: auto; }
.example table { margin-top: 8px; border-collapse: collapse; text-align: left; white-space: nowrap; }
.example td, .example th { padding: 5px 12px; border-bottom: 1px solid #e8edf4; }
.example th { background: #f3f6fb; }
.section-error { font-size: 13px; color: var(--el-color-danger); }
.field-note { color: #475a73; font-size: 13px; line-height: 1.5; margin-top: 6px; }
.source-option { height: auto; line-height: 1.45; padding-block: 7px; }
.source-option span, .source-option small { display: block; overflow: hidden; text-overflow: ellipsis; }
.source-option small { color: #64748b; font-size: 12px; }
.vocabulary-form-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); column-gap: 16px; }
@media (max-width: 680px) { .vocabulary-form-grid { grid-template-columns: 1fr 1fr; } }
@media (max-width: 900px) { .page-tabs { flex-wrap: nowrap; } }
@media (max-width: 480px) { .vocabulary-form-grid { grid-template-columns: 1fr; } }
</style>
