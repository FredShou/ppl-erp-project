<script setup lang="ts">
import { reactive } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElOption,
  ElPagination, ElSelect, ElSwitch, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import type { BaseConfigFilter } from '../../api/baseConfig'
import { garmentTypesApi } from '../../api/garmentTypes'
import type { GarmentType } from '../../api/garmentTypes'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { useBaseConfig } from './useBaseConfig'

const filters = reactive<BaseConfigFilter>({ keyword: '', disabled: false })
const fields = reactive({ code: '', description: '', disabled: false, defaultSmv: '0' })
const rules: FormRules<typeof fields> = {
  code: [
    { required: true, message: '请输入代码', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9]{1,16}$/, message: '代码须为 1 至 16 个英文字母或数字', trigger: 'blur' },
  ],
  description: [{ required: true, whitespace: true, message: '请输入描述', trigger: 'blur' }],
  defaultSmv: [
    { required: true, message: '请输入默认SMV', trigger: 'blur' },
    {
      pattern: /^\d{1,10}(?:\.\d{1,6})?$/,
      message: '默认SMV须非负，最多 10 位整数和 6 位小数',
      trigger: 'blur',
    },
  ],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: garmentTypesApi,
  rowLabel: (row) => `${row.description}（${row.code}）`,
  title: '成衣类型',
  filename: '成衣类型.xlsx',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({
    code: fields.code.toUpperCase(),
    description: fields.description.trim(),
    disabled: fields.disabled,
    defaultSmv: fields.defaultSmv,
  }),
  resetFields(row) {
    fields.code = row?.code ?? ''
    fields.description = row?.description ?? ''
    fields.disabled = row?.disabled ?? false
    fields.defaultSmv = formatSmv(row?.defaultSmv ?? '0')
  },
})

function formatSmv(value: string) {
  return value.includes('.') ? value.replace(/0+$/, '').replace(/\.$/, '') : value
}

function resetFilters() {
  Object.assign(filters, { keyword: '', disabled: false })
  applyFilters()
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">成衣类型</h1>
      <ElButton v-if="canWrite('garment-types')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选成衣类型" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="输入代码或描述" clearable maxlength="120" />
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
        <h2>成衣类型列表</h2>
        <ElButton :icon="Download" :loading="exporting" :disabled="!total || loading" @click="exportRows">
          导出 Excel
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
          aria-label="成衣类型列表"
        
          @row-dblclick="(row) => openEditor(row as GarmentType)"
        >
          <ElTableColumn prop="code" label="代码" min-width="76" show-overflow-tooltip />
          <ElTableColumn prop="description" label="描述" min-width="180" show-overflow-tooltip />
          <ElTableColumn label="默认SMV" width="150" align="right">
            <template #default="{ row }">{{ formatSmv(row.defaultSmv) }}</template>
          </ElTableColumn>
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('garment-types') || actionInProgress"
                @change="changeRow(row as GarmentType)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="168">
            <template #default="{ row }">{{ row.updatedAt.slice(0, 19).replace('T', ' ') }}</template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('garment-types') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as GarmentType)">详情</ElButton>
              <ElButton v-if="canWrite('garment-types')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as GarmentType, true)" @dblclick.stop>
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
      :title="editingId === undefined ? '新增成衣类型' : canWrite('garment-types') ? '编辑成衣类型' : '成衣类型详情'"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('garment-types'))" @submit.prevent="(editingId === undefined || canWrite('garment-types')) && save()">
        <ElFormItem label="代码" prop="code">
          <ElInput v-model.trim="fields.code" maxlength="16" />
        </ElFormItem>
        <ElFormItem label="描述" prop="description">
          <ElInput v-model.trim="fields.description" maxlength="120" />
        </ElFormItem>
        <div class="form-grid">
          <ElFormItem label="默认SMV" prop="defaultSmv">
            <ElInput v-model.trim="fields.defaultSmv" inputmode="decimal" maxlength="17" />
          </ElFormItem>
          <ElFormItem label="禁止" prop="disabled">
            <ElSwitch v-model="fields.disabled" inline-prompt active-text="是" inactive-text="否" />
          </ElFormItem>
        </div>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('garment-types') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('garment-types')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
