<script setup lang="ts">
import { reactive } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElOption,
  ElPagination, ElSelect, ElSwitch, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import type { BaseConfigFilter } from '../../api/baseConfig'
import { paymentMethodsApi } from '../../api/paymentMethods'
import type { PaymentMethod } from '../../api/paymentMethods'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { useBaseConfig } from './useBaseConfig'

const filters = reactive<BaseConfigFilter>({ keyword: '', disabled: false })
const fields = reactive({ description: '', letterOfCredit: false, paymentDays: '0' })
const rules: FormRules<typeof fields> = {
  description: [{ required: true, whitespace: true, message: '请输入描述', trigger: 'blur' }],
  paymentDays: [
    { required: true, message: '请输入付款周期', trigger: 'blur' },
    {
      validator: (_rule, value: string) => /^\d+$/.test(value) && Number(value) <= 2147483647,
      message: '付款周期须为 0 至 2147483647 之间的整数',
      trigger: 'blur',
    },
  ],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: paymentMethodsApi,
  rowLabel: (row) => row.description,
  title: '付款方式',
  filename: '付款方式.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({
    description: fields.description.trim(),
    letterOfCredit: fields.letterOfCredit,
    paymentDays: Number(fields.paymentDays),
  }),
  resetFields(row) {
    fields.description = row?.description ?? ''
    fields.letterOfCredit = row?.letterOfCredit ?? false
    fields.paymentDays = String(row?.paymentDays ?? 0)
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
      <h1 id="page-title">付款方式</h1>
      <ElButton v-if="canWrite('payment-methods')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选付款方式" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="输入描述" clearable maxlength="120" />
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
        <h2>付款方式列表</h2>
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
          aria-label="付款方式列表"
        
          @row-dblclick="(row) => openEditor(row as PaymentMethod)"
        >
          <ElTableColumn prop="description" label="描述" min-width="180" show-overflow-tooltip />
          <ElTableColumn label="信用证" width="86" align="center">
            <template #default="{ row }">{{ row.letterOfCredit ? '是' : '否' }}</template>
          </ElTableColumn>
          <ElTableColumn prop="paymentDays" label="付款周期（天）" width="124" align="right" />
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('payment-methods') || actionInProgress"
                @change="changeRow(row as PaymentMethod)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="168">
            <template #default="{ row }">{{ row.updatedAt.slice(0, 19).replace('T', ' ') }}</template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('payment-methods') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as PaymentMethod)">详情</ElButton>
              <ElButton v-if="canWrite('payment-methods')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as PaymentMethod, true)" @dblclick.stop>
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
      :title="editingId === undefined ? '新增付款方式' : canWrite('payment-methods') ? '编辑付款方式' : '付款方式详情'"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('payment-methods'))" @submit.prevent="(editingId === undefined || canWrite('payment-methods')) && save()">
        <ElFormItem label="描述" prop="description">
          <ElInput v-model.trim="fields.description" maxlength="120" />
        </ElFormItem>
        <div class="form-grid">
          <ElFormItem label="付款周期（天）" prop="paymentDays">
            <ElInput v-model.trim="fields.paymentDays" inputmode="numeric" maxlength="10" />
          </ElFormItem>
          <ElFormItem label="信用证" prop="letterOfCredit">
            <ElSwitch v-model="fields.letterOfCredit" inline-prompt active-text="是" inactive-text="否" />
          </ElFormItem>
        </div>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('payment-methods') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('payment-methods')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
