<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElOption,
  ElPagination, ElSelect, ElSwitch, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import { measurementUnitsApi, unitTypeLabels } from '../../api/measurementUnits'
import type {
  MeasurementUnit, MeasurementUnitFields, MeasurementUnitFilter, MeasurementUnitOption,
} from '../../api/measurementUnits'
import { useBaseConfig } from './useBaseConfig'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'

const filters = reactive<MeasurementUnitFilter>({ keyword: '', disabled: false })
const fields = reactive<MeasurementUnitFields>({
  code: '', name: '', unitType: undefined, baseUnit: false, ratio: '', minorUnitId: null, displayFormat: false,
})
const rules: FormRules<MeasurementUnitFields> = {
  code: [
    { required: true, message: '请输入代码', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9]{1,16}$/, message: '代码须为 1 至 16 个英文字母或数字', trigger: 'blur' },
  ],
  name: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
  unitType: [{ required: true, message: '请选择单位类型', trigger: 'change' }],
  ratio: [
    { required: true, message: '请输入比率', trigger: 'blur' },
    {
      pattern: /^(?=.*[1-9])\d{1,12}(?:\.\d{1,6})?$/,
      message: '比率须大于 0，最多 12 位整数和 6 位小数',
      trigger: 'blur',
    },
  ],
  minorUnitId: [{ required: true, message: '请选择小数单位', trigger: 'change' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: measurementUnitsApi,
  rowLabel: (row) => `${row.name}（${row.code}）`,
  title: '度量单位',
  filename: '度量单位.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({
    ...fields,
    code: fields.code.toUpperCase(),
    name: fields.name.trim(),
    ratio: fields.baseUnit ? '1' : fields.ratio,
    minorUnitId: fields.baseUnit ? null : fields.minorUnitId,
  }),
  resetFields(row) {
    fields.code = row?.code ?? ''
    fields.name = row?.name ?? ''
    fields.unitType = row?.unitType
    fields.baseUnit = row?.baseUnit ?? false
    fields.ratio = row ? formatRatio(row.ratio) : ''
    fields.minorUnitId = row?.minorUnitId ?? null
    fields.displayFormat = row?.displayFormat ?? false
  },
})

const minorUnitOptions = ref<MeasurementUnitOption[]>([])
const loadingOptions = ref(false)
const optionsError = ref('')
const optionsRetry = ref(0)

watch([editorOpen, () => fields.unitType, () => fields.baseUnit, optionsRetry],
  async ([open, unitType, baseUnit], _, onCleanup) => {
    minorUnitOptions.value = []
    optionsError.value = ''
    loadingOptions.value = false
    if (!open || !unitType || baseUnit) return

    const request = new AbortController()
    onCleanup(() => request.abort())
    loadingOptions.value = true
    try {
      const options = await measurementUnitsApi.options(unitType, request.signal)
      if (!request.signal.aborted) {
        minorUnitOptions.value = options.filter((option) => option.id !== editingId.value)
      }
    } catch (error) {
      if (!request.signal.aborted) {
        optionsError.value = error instanceof Error ? error.message : '小数单位加载失败'
      }
    } finally {
      if (!request.signal.aborted) loadingOptions.value = false
    }
  },
)

function formatRatio(value: string) {
  return value.includes('.') ? value.replace(/0+$/, '').replace(/\.$/, '') : value
}

function resetFilters() {
  Object.assign(filters, { keyword: '', disabled: false, unitType: undefined })
  applyFilters()
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">度量单位配置</h1>
      <ElButton v-if="canWrite('measurement-units')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选度量单位" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="输入代码或名称" clearable maxlength="120" />
        </ElFormItem>
        <ElFormItem label="单位类型">
          <ElSelect v-model="filters.unitType" placeholder="全部类型" clearable :value-on-clear="undefined">
            <ElOption v-for="(label, value) in unitTypeLabels" :key="value" :label="label" :value="value" />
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
        <h2>度量单位列表</h2>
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
          empty-text="暂无符合条件的记录"
          row-key="id"
          table-layout="fixed"
          aria-label="度量单位列表"
        
          @row-dblclick="(row) => openEditor(row as MeasurementUnit)"
        >
          <ElTableColumn prop="code" label="代码" min-width="76" show-overflow-tooltip>
            <template #default="{ row }"><span class="record-code">{{ row.code }}</span></template>
          </ElTableColumn>
          <ElTableColumn prop="name" label="名称" min-width="180" show-overflow-tooltip />
          <ElTableColumn label="单位类型" width="90">
            <template #default="{ row }">{{ unitTypeLabels[(row as MeasurementUnit).unitType] }}</template>
          </ElTableColumn>
          <ElTableColumn label="基本单位" width="90" align="center">
            <template #default="{ row }">{{ row.baseUnit ? '是' : '否' }}</template>
          </ElTableColumn>
          <ElTableColumn label="比率" min-width="112" align="right" show-overflow-tooltip>
            <template #default="{ row }">{{ formatRatio(row.ratio) }}</template>
          </ElTableColumn>
          <ElTableColumn prop="minorUnitCode" label="小数单位" min-width="95" show-overflow-tooltip />
          <ElTableColumn label="显示格式" width="90" align="center">
            <template #default="{ row }">{{ row.displayFormat ? '是' : '否' }}</template>
          </ElTableColumn>
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('measurement-units') || actionInProgress"
                @change="changeRow(row as MeasurementUnit)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="168">
            <template #default="{ row }">{{ row.updatedAt.slice(0, 19).replace('T', ' ') }}</template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('measurement-units') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as MeasurementUnit)">详情</ElButton>
              <ElButton v-if="canWrite('measurement-units')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as MeasurementUnit, true)" @dblclick.stop>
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

    <ElDialog
      v-model="editorOpen"
      :title="editingId === undefined ? '新增度量单位' : canWrite('measurement-units') ? '编辑度量单位' : '度量单位详情'"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElAlert v-if="optionsError" type="error" :closable="false" show-icon class="feedback">
        {{ optionsError }} <ElButton link type="primary" @click="optionsRetry++">重试</ElButton>
      </ElAlert>
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('measurement-units'))" @submit.prevent="(editingId === undefined || canWrite('measurement-units')) && save()">
        <div class="form-grid">
          <ElFormItem label="代码" prop="code">
            <ElInput v-model.trim="fields.code" maxlength="16" />
          </ElFormItem>
          <ElFormItem label="名称" prop="name">
            <ElInput v-model="fields.name" maxlength="120" />
          </ElFormItem>
          <ElFormItem label="单位类型" prop="unitType">
            <ElSelect v-model="fields.unitType" placeholder="选择单位类型" @change="fields.minorUnitId = null">
              <ElOption v-for="(label, value) in unitTypeLabels" :key="value" :label="label" :value="value" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="基本单位" prop="baseUnit">
            <ElSwitch v-model="fields.baseUnit" inline-prompt active-text="是" inactive-text="否" />
          </ElFormItem>
          <template v-if="fields.baseUnit">
            <ElFormItem key="base-ratio" label="比率">
              <ElInput model-value="1" readonly />
            </ElFormItem>
            <ElFormItem key="base-minor" label="小数单位">
              <ElInput :model-value="fields.code.toUpperCase()" placeholder="与本单位代码相同" readonly />
            </ElFormItem>
          </template>
          <template v-else>
            <ElFormItem key="ratio" label="比率" prop="ratio">
              <ElInput v-model.trim="fields.ratio" inputmode="decimal" maxlength="19" placeholder="最多 6 位小数" />
            </ElFormItem>
            <ElFormItem key="minor" label="小数单位" prop="minorUnitId">
              <ElSelect
                v-model="fields.minorUnitId"
                :placeholder="fields.unitType ? '选择同类型单位' : '先选择单位类型'"
                :disabled="!fields.unitType || Boolean(optionsError)"
                :loading="loadingOptions"
                filterable
              >
                <ElOption
                  v-for="option in minorUnitOptions"
                  :key="option.id"
                  :label="`${option.code} · ${option.name}${option.disabled ? '（已停用）' : ''}`"
                  :value="option.id"
                />
              </ElSelect>
            </ElFormItem>
          </template>
          <ElFormItem label="显示格式" prop="displayFormat">
            <ElSwitch v-model="fields.displayFormat" inline-prompt active-text="是" inactive-text="否" />
          </ElFormItem>
        </div>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('measurement-units') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('measurement-units')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
