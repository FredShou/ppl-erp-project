<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import {
  ElButton,
  ElDialog,
  ElInput,
  ElMessage,
  ElOption,
  ElPagination,
  ElRadioButton,
  ElRadioGroup,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
  vLoading,
} from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import type {
  MaterialDetail,
  MaterialItem,
  MaterialMajorCategory,
  MaterialTypeOption,
} from '../../api/materials'
import { sampleOrdersApi } from '../../api/sampleOrders'

const open = defineModel<boolean>('open', { required: true })

const props = withDefaults(
  defineProps<{
    materialTypes: MaterialTypeOption[]
    initialKeyword?: string
    initialMaterialTypeCode?: string
    selectedMaterialId?: number | null
    multiple?: boolean
  }>(),
  {
    initialKeyword: '',
    initialMaterialTypeCode: '',
    selectedMaterialId: null,
    multiple: false,
  },
)

const emit = defineEmits<{
  select: [material: MaterialDetail]
  selectMultiple: [materials: MaterialDetail[]]
}>()

const filters = reactive<{
  majorCategory: '' | MaterialMajorCategory
  materialTypeId: number | undefined
  keyword: string
}>({
  majorCategory: '',
  materialTypeId: undefined,
  keyword: '',
})

const rows = ref<MaterialItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const loading = ref(false)
const confirming = ref(false)
const currentRow = ref<MaterialItem | null>(null)
const selectedRows = ref<MaterialItem[]>([])
let listController: AbortController | undefined

const availableMaterialTypes = computed(() => {
  const enabled = props.materialTypes.filter((item) => !item.disabled)
  const byCategory = filters.majorCategory
    ? enabled.filter((item) => item.majorCategory === filters.majorCategory)
    : enabled
  const leaves = byCategory.filter((item) => item.leaf)
  return leaves.length > 0 ? leaves : byCategory
})

const isFabricCategory = computed(() => filters.majorCategory === '01')
const isAccessoryCategory = computed(() => filters.majorCategory === '02')

const keywordPlaceholder = computed(() => {
  if (isFabricCategory.value) return '输入物料编号、描述或成份'
  if (isAccessoryCategory.value) return '输入物料编号、规格、品牌或材质'
  return '输入物料编号、描述、成份、规格、品牌或材质'
})

const canConfirm = computed(() => {
  if (confirming.value) return false
  return props.multiple ? selectedRows.value.length > 0 : currentRow.value !== null
})

watch(open, (visible) => {
  if (!visible) {
    listController?.abort()
    return
  }
  filters.majorCategory = ''
  filters.materialTypeId = undefined
  filters.keyword = props.initialKeyword?.trim() || ''
  if (!filters.keyword && props.initialMaterialTypeCode?.trim()) {
    const matchedType = props.materialTypes.find(
      (item) => !item.disabled && item.code.toUpperCase() === props.initialMaterialTypeCode.trim().toUpperCase(),
    )
    if (matchedType) {
      filters.majorCategory = matchedType.majorCategory
      filters.materialTypeId = matchedType.id
    }
  }
  page.value = 1
  currentRow.value = null
  selectedRows.value = []
  void loadMaterials()
})

onBeforeUnmount(() => {
  listController?.abort()
})

async function loadMaterials() {
  listController?.abort()
  const controller = new AbortController()
  listController = controller
  loading.value = true
  try {
    const result = await sampleOrdersApi.listMaterials(
      {
        keyword: filters.keyword.trim(),
        majorCategory: filters.majorCategory || undefined,
        materialTypeId: filters.materialTypeId,
        disabled: false,
      },
      page.value,
      size.value,
      controller.signal,
    )
    if (controller.signal.aborted) return
    rows.value = result.records
    total.value = result.total
    if (!props.multiple) {
      const preselected =
        result.records.find((item) => item.id === props.selectedMaterialId) ?? null
      currentRow.value = preselected
    }
  } catch (error) {
    if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : '加载物料列表失败')
  } finally {
    if (listController === controller) {
      loading.value = false
    }
  }
}

function onCategoryChange() {
  filters.materialTypeId = undefined
  page.value = 1
  void loadMaterials()
}

function onSearch() {
  page.value = 1
  void loadMaterials()
}

function onReset() {
  filters.majorCategory = ''
  filters.materialTypeId = undefined
  filters.keyword = ''
  page.value = 1
  void loadMaterials()
}

function onPageChange(nextPage: number) {
  page.value = nextPage
  void loadMaterials()
}

function onSizeChange(nextSize: number) {
  size.value = nextSize
  page.value = 1
  void loadMaterials()
}

function onRowClick(row: MaterialItem) {
  if (!props.multiple) {
    currentRow.value = row
  }
}

function onSelectionChange(selection: MaterialItem[]) {
  selectedRows.value = selection
}

async function confirmSingle(row: MaterialItem) {
  if (confirming.value) return
  confirming.value = true
  try {
    const detail = await sampleOrdersApi.materialDetail(row.id)
    emit('select', detail)
    open.value = false
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '读取物料详情失败')
  } finally {
    confirming.value = false
  }
}

async function onConfirm() {
  if (props.multiple) {
    if (!selectedRows.value.length || confirming.value) return
    confirming.value = true
    try {
      const details = await Promise.all(
        selectedRows.value.map((row) => sampleOrdersApi.materialDetail(row.id)),
      )
      emit('selectMultiple', details)
      open.value = false
    } catch (error) {
      ElMessage.error(error instanceof Error ? error.message : '读取物料详情失败')
    } finally {
      confirming.value = false
    }
    return
  }

  if (!currentRow.value) {
    ElMessage.warning('请先选择一条物料记录')
    return
  }
  await confirmSingle(currentRow.value)
}

function onRowDblClick(row: MaterialItem) {
  if (props.multiple) return
  currentRow.value = row
  void confirmSingle(row)
}

function formatSummary(row: MaterialItem): string {
  return row.majorCategory === '01'
    ? row.description || row.specification || '—'
    : row.specification || row.description || '—'
}

function formatMaterialType(row: MaterialItem): string {
  if (!row.materialTypeCode && !row.materialTypeName) return '—'
  if (!row.materialTypeCode) return row.materialTypeName
  return `${row.materialTypeCode} - ${row.materialTypeName}`
}

function rowClassName({ row }: { row: MaterialItem }): string {
  if (!props.multiple && currentRow.value?.id === row.id) {
    return 'is-picked-row'
  }
  return ''
}
</script>

<template>
  <ElDialog
    v-model="open"
    :title="multiple ? '从物料库导入物料' : '选择物料'"
    width="min(960px, 94vw)"
    top="5vh"
    append-to-body
    destroy-on-close
    class="material-picker-dialog"
  >
    <div class="picker-body">
      <div class="picker-toolbar">
        <ElRadioGroup v-model="filters.majorCategory" size="small" @change="onCategoryChange">
          <ElRadioButton value="">全部</ElRadioButton>
          <ElRadioButton value="01">面料</ElRadioButton>
          <ElRadioButton value="02">辅料</ElRadioButton>
        </ElRadioGroup>

        <ElSelect
          v-model="filters.materialTypeId"
          size="small"
          clearable
          filterable
          placeholder="全部物料种类"
          class="picker-type-select"
          @change="onSearch"
        >
          <ElOption
            v-for="item in availableMaterialTypes"
            :key="item.id"
            :label="`${item.code} - ${item.name}`"
            :value="item.id"
          />
        </ElSelect>

        <ElInput
          v-model="filters.keyword"
          size="small"
          clearable
          :placeholder="keywordPlaceholder"
          class="picker-keyword-input"
          @keyup.enter="onSearch"
          @clear="onSearch"
        />

        <ElButton size="small" type="primary" :icon="Search" @click="onSearch">查询</ElButton>
        <ElButton size="small" @click="onReset">重置</ElButton>
      </div>

      <div v-loading="loading" class="picker-table-wrap">
        <ElTable
          :key="filters.majorCategory || 'all'"
          :data="rows"
          size="small"
          border
          height="380"
          :row-class-name="rowClassName"
          :empty-text="isFabricCategory ? '暂无匹配的启用面料' : isAccessoryCategory ? '暂无匹配的启用辅料' : '暂无匹配的启用物料'"
          @row-click="onRowClick"
          @row-dblclick="onRowDblClick"
          @selection-change="onSelectionChange"
        >
          <ElTableColumn v-if="multiple" type="selection" width="42" align="center" />
          <ElTableColumn prop="code" label="物料编号" width="128" fixed="left">
            <template #default="{ row }">
              <span class="material-code-cell">{{ row.code }}</span>
            </template>
          </ElTableColumn>
          <ElTableColumn label="大类" width="68" align="center">
            <template #default="{ row }">
              <ElTag size="small" :type="row.majorCategory === '01' ? 'primary' : 'success'" effect="plain">
                {{ row.majorCategory === '01' ? '面料' : '辅料' }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn label="物料种类" width="132" show-overflow-tooltip>
            <template #default="{ row }">{{ formatMaterialType(row as MaterialItem) }}</template>
          </ElTableColumn>

          <template v-if="isAccessoryCategory">
            <ElTableColumn prop="specification" label="规格" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">{{ row.specification || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="zipperBrand" label="品牌" width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ row.zipperBrand || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="zipperMaterial" label="材质" width="100" show-overflow-tooltip>
              <template #default="{ row }">{{ row.zipperMaterial || '—' }}</template>
            </ElTableColumn>
          </template>

          <template v-else-if="isFabricCategory">
            <ElTableColumn prop="description" label="描述(织法 供应商编号)" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">{{ row.description || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="edgeToEdgeWidth" label="边到边门幅" width="100" show-overflow-tooltip>
              <template #default="{ row }">{{ row.edgeToEdgeWidth || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="cuttableWidth" label="可裁门幅" width="100" show-overflow-tooltip>
              <template #default="{ row }">{{ row.cuttableWidth || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="composition" label="成份" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ row.composition || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="gramWeight" label="克重" width="90" show-overflow-tooltip>
              <template #default="{ row }">{{ row.gramWeight || '—' }}</template>
            </ElTableColumn>
          </template>

          <template v-else>
            <ElTableColumn label="描述 / 规格" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ formatSummary(row as MaterialItem) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="zipperBrand" label="品牌" width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.zipperBrand || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="zipperMaterial" label="材质" width="84" show-overflow-tooltip>
              <template #default="{ row }">{{ row.zipperMaterial || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="cuttableWidth" label="可裁门幅" width="96" show-overflow-tooltip>
              <template #default="{ row }">{{ row.cuttableWidth || row.edgeToEdgeWidth || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="composition" label="成份" width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.composition || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="gramWeight" label="克重" width="86" show-overflow-tooltip>
              <template #default="{ row }">{{ row.gramWeight || '—' }}</template>
            </ElTableColumn>
          </template>
        </ElTable>
      </div>

      <div class="picker-pagination">
        <span class="picker-hint">
          <template v-if="multiple">已勾选 {{ selectedRows.length }} 条物料</template>
          <template v-else-if="currentRow">当前选中：{{ currentRow.code }}（双击行可直接确认）</template>
          <template v-else>单击选择物料，双击行可直接确认关联</template>
        </span>
        <ElPagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          :page-sizes="[20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          size="small"
          background
          @current-change="onPageChange"
          @size-change="onSizeChange"
        />
      </div>
    </div>

    <template #footer>
      <div class="picker-footer">
        <ElButton size="small" @click="open = false">取消</ElButton>
        <ElButton
          size="small"
          type="primary"
          :loading="confirming"
          :disabled="!canConfirm"
          @click="onConfirm"
        >
          {{ multiple ? `导入选中 (${selectedRows.length})` : '确定关联' }}
        </ElButton>
      </div>
    </template>
  </ElDialog>
</template>

<style scoped>
.picker-body {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.picker-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.picker-type-select {
  width: 170px;
}

.picker-keyword-input {
  flex: 1;
  min-width: 200px;
}

.picker-table-wrap :deep(.el-table__row) {
  cursor: pointer;
}

.picker-table-wrap :deep(.is-picked-row > td.el-table__cell) {
  background: #e6f0ff !important;
}

.material-code-cell {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-weight: 600;
  color: #1d4ed8;
}

.picker-pagination {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.picker-hint {
  color: #4b5d75;
  font-size: 12.5px;
}

.picker-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
