<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue'
import {
  ElAlert, ElButton, ElForm, ElFormItem, ElInput, ElMessage, ElOption,
  ElPagination, ElSelect, ElTable, ElTableColumn, ElTabPane, ElTabs, vLoading,
} from 'element-plus'
import { Download, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { materialsApi, planningLevelLabels } from '../../api/materials'
import type {
  MaterialFilter,
  MaterialItem,
  MaterialMajorCategory,
  MaterialOptions,
  MaterialPlanningLevel,
} from '../../api/materials'
import { useBaseConfig } from './useBaseConfig'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import MaterialEditorDialog from './MaterialEditorDialog.vue'

const activeCategory = ref<MaterialMajorCategory>('01')
const isFabricTab = computed(() => activeCategory.value === '01')

const filters = reactive<MaterialFilter>({
  keyword: '',
  majorCategory: '01',
  materialTypeId: undefined,
  planningLevel: undefined,
  disabled: false,
})

const planningLevelOptions = (
  Object.entries(planningLevelLabels) as Array<[MaterialPlanningLevel, string]>
).map(([value, label]) => ({ value, label }))

const options = shallowRef<MaterialOptions>({
  materialTypes: [],
  measurementUnits: [],
  customers: [],
  suppliers: [],
  currencies: [],
  zipperBrands: [],
  zipperMaterials: [],
})
const optionsLoading = ref(false)
const optionsError = ref('')
const syncingEs = ref(false)
let optionsRequest: AbortController | undefined

const filterMaterialTypes = computed(() => {
  const byCategory = options.value.materialTypes.filter(
    (item) => item.majorCategory === activeCategory.value,
  )
  const leafTypes = byCategory.filter((item) => item.leaf)
  return leafTypes.length > 0 ? leafTypes : byCategory
})

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId,
  applyFilters, changePage, openEditor, changeRow, exportRows, loadRows,
} = useBaseConfig({
  api: materialsApi,
  rowLabel: (row) => {
    const label = row.majorCategory === '01' ? row.description : row.specification
    return `${row.code}${label ? `（${label}）` : ''}`
  },
  title: '物料',
  filename: '物料.csv',
  getFilters: () => ({
    ...filters,
    majorCategory: activeCategory.value,
    keyword: filters.keyword.trim(),
  }),
  getFields: () => {
    throw new Error('MaterialEditorDialog handles saving')
  },
  resetFields: () => {},
})

async function loadOptions() {
  optionsRequest?.abort()
  const controller = new AbortController()
  optionsRequest = controller
  optionsLoading.value = true
  optionsError.value = ''
  try {
    const data = await materialsApi.options(controller.signal)
    if (!controller.signal.aborted) {
      options.value = data
    }
  } catch (error) {
    if (!controller.signal.aborted) {
      optionsError.value = error instanceof Error ? error.message : '基础字典加载失败'
    }
  } finally {
    if (!controller.signal.aborted) {
      optionsLoading.value = false
    }
  }
}

onMounted(() => {
  void loadOptions()
})

onBeforeUnmount(() => {
  optionsRequest?.abort()
})

function onCategoryChange(name: string | number) {
  activeCategory.value = name === '02' ? '02' : '01'
  filters.majorCategory = activeCategory.value
  filters.materialTypeId = undefined
  applyFilters()
}

function resetFilters() {
  Object.assign(filters, {
    keyword: '',
    majorCategory: activeCategory.value,
    materialTypeId: undefined,
    planningLevel: undefined,
    disabled: false,
  })
  applyFilters()
}

function formatType(row: MaterialItem) {
  if (!row.materialTypeCode && !row.materialTypeName) return '—'
  if (!row.materialTypeCode) return row.materialTypeName
  return `(${row.materialTypeCode}) -- ${row.materialTypeName}`
}

function formatUnit(code?: string, name?: string) {
  if (!code && !name) return '—'
  if (!code) return name || '—'
  if (!name) return code
  return `(${code}) -- ${name}`
}

function formatPlanningLevel(level?: MaterialPlanningLevel) {
  return level ? (planningLevelLabels[level] ?? level) : '—'
}

function onEditorSaved(savedCategory: MaterialMajorCategory) {
  if (savedCategory !== activeCategory.value) {
    activeCategory.value = savedCategory
    filters.majorCategory = savedCategory
    filters.materialTypeId = undefined
    applyFilters()
    return
  }
  void loadRows()
}

async function syncEsIndex() {
  if (syncingEs.value) return
  syncingEs.value = true
  try {
    const result = await materialsApi.syncEs(true)
    ElMessage.success(`已同步 ${result.syncedCount} 条物料到 ES 索引（耗时 ${result.durationMs}ms）`)
    void loadRows()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '同步 ES 索引失败')
  } finally {
    syncingEs.value = false
  }
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">物料配置</h1>
      <ElButton v-if="canWrite('materials')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElTabs v-model="activeCategory" class="category-tabs" @tab-change="onCategoryChange">
        <ElTabPane label="面料" name="01" />
        <ElTabPane label="辅料" name="02" />
      </ElTabs>

      <ElAlert v-if="optionsError" type="warning" :closable="false" show-icon class="feedback">
        {{ optionsError }}
        <ElButton link type="primary" @click="loadOptions">重试</ElButton>
      </ElAlert>

      <ElForm class="filters" :inline="true" aria-label="筛选物料" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput
            v-model="filters.keyword"
            :placeholder="isFabricTab ? '输入物料编号、描述或成份' : '输入物料编号、规格、品牌或材质'"
            clearable
            maxlength="120"
          />
        </ElFormItem>
        <ElFormItem label="物料种类">
          <ElSelect
            v-model="filters.materialTypeId"
            placeholder="全部种类"
            clearable
            filterable
            :value-on-clear="undefined"
          >
            <ElOption
              v-for="item in filterMaterialTypes"
              :key="item.id"
              :label="`${item.pathName} (${item.codePrefix || item.code})`"
              :value="item.id"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="计划等级">
          <ElSelect v-model="filters.planningLevel" placeholder="全部等级" clearable :value-on-clear="undefined">
            <ElOption
              v-for="item in planningLevelOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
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
        <div class="toolbar-heading">
          <h2>{{ isFabricTab ? '面料列表' : '辅料列表' }}</h2>
          <span v-if="!isFabricTab" class="accessory-note">注：辅料的长度和颜色是可变的</span>
        </div>
        <div class="toolbar-actions">
          <ElButton
            v-if="canWrite('materials')"
            :icon="Refresh"
            :loading="syncingEs"
            @click="syncEsIndex"
          >
            同步 ES 索引
          </ElButton>
          <ElButton :icon="Download" :loading="exporting" :disabled="!total || loading" @click="exportRows">
            导出 CSV
          </ElButton>
        </div>
      </div>

      <div ref="tableArea" class="table-area">
        <ElAlert v-if="loadError" type="error" :title="loadError" :closable="false" show-icon class="feedback" />
        <ElTable
          v-else
          :key="activeCategory"
          v-loading="loading"
          :data="rows"
          :empty-text="isFabricTab ? '暂无符合条件的面料' : '暂无符合条件的辅料'"
          row-key="id"
          table-layout="fixed"
          aria-label="物料列表"
          @row-dblclick="(row) => openEditor(row as MaterialItem)"
        >
          <ElTableColumn prop="code" label="物料编号" min-width="120" show-overflow-tooltip>
            <template #default="{ row }"><span class="record-code">{{ row.code }}</span></template>
          </ElTableColumn>
          <ElTableColumn label="物料种类" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ formatType(row as MaterialItem) }}</template>
          </ElTableColumn>
          <template v-if="isFabricTab">
            <ElTableColumn prop="description" label="描述(织法 供应商编号)" min-width="190" show-overflow-tooltip>
              <template #default="{ row }">{{ row.description || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="edgeToEdgeWidth" label="边到边门幅" min-width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.edgeToEdgeWidth || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="cuttableWidth" label="可裁门幅" min-width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.cuttableWidth || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="composition" label="成份" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ row.composition || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="gramWeight" label="克重" min-width="100" show-overflow-tooltip>
              <template #default="{ row }">{{ row.gramWeight || '—' }}</template>
            </ElTableColumn>
          </template>
          <template v-else>
            <ElTableColumn prop="specification" label="规格" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">{{ row.specification || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="zipperBrand" label="品牌" min-width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ row.zipperBrand || '—' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="zipperMaterial" label="材质" min-width="96" show-overflow-tooltip>
              <template #default="{ row }">{{ row.zipperMaterial || '—' }}</template>
            </ElTableColumn>
          </template>
          <ElTableColumn label="物料清单单位" min-width="116" show-overflow-tooltip>
            <template #default="{ row }">{{ formatUnit(row.bomUnitCode, row.bomUnitName) }}</template>
          </ElTableColumn>
          <ElTableColumn label="采购单位" min-width="110" show-overflow-tooltip>
            <template #default="{ row }">{{ formatUnit(row.purchaseUnitCode, row.purchaseUnitName) }}</template>
          </ElTableColumn>
          <ElTableColumn label="库存单位" min-width="110" show-overflow-tooltip>
            <template #default="{ row }">{{ formatUnit(row.inventoryUnitCode, row.inventoryUnitName) }}</template>
          </ElTableColumn>
          <ElTableColumn label="计划等级" min-width="116" show-overflow-tooltip>
            <template #default="{ row }">{{ formatPlanningLevel(row.planningLevel) }}</template>
          </ElTableColumn>
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('materials') || actionInProgress"
                @change="changeRow(row as MaterialItem)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn prop="updatedBy" label="经办人" width="96" show-overflow-tooltip>
            <template #default="{ row }">{{ row.updatedBy || '—' }}</template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="164">
            <template #default="{ row }">
              {{ row.updatedAt ? row.updatedAt.slice(0, 19).replace('T', ' ') : '—' }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('materials') ? 116 : 76" fixed="right">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as MaterialItem)">详情</ElButton>
              <ElButton v-if="canWrite('materials')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as MaterialItem, true)" @dblclick.stop>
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

    <MaterialEditorDialog
      v-model:open="editorOpen"
      :editing-id="editingId"
      :readonly="editingId !== undefined && !canWrite('materials')"
      :default-major-category="activeCategory"
      :options="options"
      :options-loading="optionsLoading"
      @saved="onEditorSaved"
    />
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
<style scoped>
.category-tabs {
  margin-bottom: 12px;
}

.category-tabs :deep(.el-tabs__header) {
  margin-bottom: 0;
}

.toolbar-heading {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.accessory-note {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
