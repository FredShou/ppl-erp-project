<script setup lang="ts">
import { reactive } from 'vue'
import {
  ElAlert, ElButton, ElDatePicker, ElDialog, ElForm, ElFormItem, ElInput, ElOption,
  ElPagination, ElSelect, ElSwitch, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import type { BaseConfigFilter } from '../../api/baseConfig'
import { currenciesApi } from '../../api/currencies'
import type { Currency, CurrencyFields } from '../../api/currencies'
import { useBaseConfig } from './useBaseConfig'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'

const filters = reactive<BaseConfigFilter>({ keyword: '', disabled: false })
const emptyFields: CurrencyFields = { code: '', name: '', hasCent: false, exchangeRate: '', exchangeDate: '' }
const fields = reactive<CurrencyFields>({ ...emptyFields })
const rules: FormRules<CurrencyFields> = {
  code: [
    { required: true, message: '请输入代码', trigger: 'blur' },
    { pattern: /^[A-Za-z]{3}$/, message: '代码须为 3 个英文字母', trigger: 'blur' },
  ],
  name: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
  exchangeRate: [
    { required: true, message: '请输入汇率', trigger: 'blur' },
    {
      pattern: /^(?=.*[1-9])\d{1,12}(?:\.\d{1,6})?$/,
      message: '汇率须大于 0，最多 12 位整数和 6 位小数',
      trigger: 'blur',
    },
  ],
  exchangeDate: [{ required: true, message: '请选择兑换日期', trigger: 'change' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: currenciesApi,
  rowLabel: (row) => `${row.name}（${row.code}）`,
  title: '货币',
  filename: '货币.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({ ...fields, code: fields.code.toUpperCase(), name: fields.name.trim() }),
  resetFields(row) {
    fields.code = row?.code ?? emptyFields.code
    fields.name = row?.name ?? emptyFields.name
    fields.hasCent = row?.hasCent ?? emptyFields.hasCent
    fields.exchangeRate = row?.exchangeRate ?? emptyFields.exchangeRate
    fields.exchangeDate = row?.exchangeDate ?? emptyFields.exchangeDate
  },
})

function resetFilters() {
  Object.assign(filters, { keyword: '', disabled: false })
  applyFilters()
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">货币配置</h1>
      <ElButton v-if="canWrite('currencies')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选货币" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="输入代码或名称" clearable maxlength="120" />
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
        <h2>货币列表</h2>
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
          aria-label="货币列表"
        
          @row-dblclick="(row) => openEditor(row as Currency)"
        >
          <ElTableColumn prop="code" label="代码" min-width="76" show-overflow-tooltip>
            <template #default="{ row }"><span class="record-code">{{ row.code }}</span></template>
          </ElTableColumn>
          <ElTableColumn prop="name" label="名称" min-width="180" show-overflow-tooltip />
          <ElTableColumn label="有辅币" width="78" align="center">
            <template #default="{ row }">{{ row.hasCent ? '是' : '否' }}</template>
          </ElTableColumn>
          <ElTableColumn prop="exchangeRate" label="汇率" min-width="112" align="right" show-overflow-tooltip />
          <ElTableColumn prop="exchangeDate" label="兑换日期" width="114" />
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('currencies') || actionInProgress"
                @change="changeRow(row as Currency)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="168">
            <template #default="{ row }">{{ row.updatedAt.slice(0, 19).replace('T', ' ') }}</template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('currencies') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as Currency)">详情</ElButton>
              <ElButton v-if="canWrite('currencies')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as Currency, true)" @dblclick.stop>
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
      :title="editingId === undefined ? '新增货币' : canWrite('currencies') ? '编辑货币' : '货币详情'"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('currencies'))" @submit.prevent="(editingId === undefined || canWrite('currencies')) && save()">
        <div class="form-grid">
          <ElFormItem label="代码" prop="code">
            <ElInput v-model.trim="fields.code" maxlength="3" />
          </ElFormItem>
          <ElFormItem label="名称" prop="name">
            <ElInput v-model="fields.name" maxlength="120" />
          </ElFormItem>
          <ElFormItem label="汇率" prop="exchangeRate">
            <ElInput v-model.trim="fields.exchangeRate" inputmode="decimal" maxlength="19" placeholder="最多 6 位小数" />
          </ElFormItem>
          <ElFormItem label="兑换日期" prop="exchangeDate">
            <ElDatePicker
              v-model="fields.exchangeDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择日期"
            />
          </ElFormItem>
          <ElFormItem label="有辅币" prop="hasCent">
            <ElSwitch v-model="fields.hasCent" inline-prompt active-text="是" inactive-text="否" />
          </ElFormItem>
        </div>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('currencies') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('currencies')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
