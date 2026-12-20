<script setup lang="ts">
import { reactive } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElOption,
  ElPagination, ElSelect, ElSwitch, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import type { BaseConfigFilter } from '../../api/baseConfig'
import { customersApi } from '../../api/customers'
import type { Customer } from '../../api/customers'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { useBaseConfig } from './useBaseConfig'

const filters = reactive<BaseConfigFilter>({ keyword: '', disabled: false })
const customerFields = [
  { key: 'code', label: '代码', limit: 32, width: 100 },
  { key: 'name', label: '名称', limit: 120, width: 155 },
  { key: 'alternateName', label: '名称(2)', limit: 120, width: 185 },
  { key: 'countryCode', label: '国家', limit: 16, width: 85 },
  { key: 'city', label: '城市', limit: 80, width: 85 },
  { key: 'currencyCode', label: '货币', limit: 16, width: 85 },
  { key: 'parentCompany', label: '总公司', limit: 120, width: 140 },
  { key: 'paymentTerm', label: '付款期限', limit: 120, width: 145 },
  { key: 'priceTerm', label: '价格条款', limit: 120, width: 135 },
] as const

const emptyCustomer = {
  code: '',
  name: '',
  alternateName: '',
  countryCode: '',
  city: '',
  currencyCode: '',
  parentCompany: '',
  paymentTerm: '',
  priceTerm: '',
  disabled: false,
}
const fields = reactive({ ...emptyCustomer })
const rules: FormRules<typeof fields> = {
  code: [{ required: true, whitespace: true, message: '请输入代码', trigger: 'blur' }],
  name: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: customersApi,
  rowLabel: (row) => `${row.name}（${row.code}）`,
  title: '客户',
  filename: '客户.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({ ...fields }),
  resetFields(row) {
    for (const { key } of customerFields) fields[key] = row?.[key] ?? ''
    fields.disabled = row?.disabled ?? false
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
      <h1 id="page-title">客户</h1>
      <ElButton v-if="canWrite('customers')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选客户" @submit.prevent="applyFilters">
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
        <h2>客户列表</h2>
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
          aria-label="客户列表"
        
          @row-dblclick="(row) => openEditor(row as Customer)"
        >
          <ElTableColumn
            v-for="{ key, label, width } in customerFields"
            :key="key"
            :prop="key"
            :label="label"
            :min-width="width"
            show-overflow-tooltip
          />
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('customers') || actionInProgress"
                @change="changeRow(row as Customer)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="168">
            <template #default="{ row }">{{ row.updatedAt.slice(0, 19).replace('T', ' ') }}</template>
          </ElTableColumn>
          <ElTableColumn prop="updatedBy" label="最后修改人" min-width="115" show-overflow-tooltip />
          <ElTableColumn label="操作" :width="canWrite('customers') ? 116 : 76" fixed="right">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as Customer)">详情</ElButton>
              <ElButton v-if="canWrite('customers')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as Customer, true)" @dblclick.stop>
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
      :title="editingId === undefined ? '新增客户' : canWrite('customers') ? '编辑客户' : '客户详情'"
      width="min(720px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('customers'))" @submit.prevent="(editingId === undefined || canWrite('customers')) && save()">
        <div class="form-grid">
          <ElFormItem v-for="{ key, label, limit } in customerFields" :key="key" :label="label" :prop="key">
            <ElInput v-model.trim="fields[key]" :maxlength="limit" />
          </ElFormItem>
          <ElFormItem label="禁止" prop="disabled">
            <ElSwitch v-model="fields.disabled" inline-prompt active-text="是" inactive-text="否" />
          </ElFormItem>
        </div>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('customers') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('customers')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
