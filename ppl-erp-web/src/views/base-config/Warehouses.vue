<script setup lang="ts">
import { reactive } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElOption,
  ElPagination, ElSelect, ElSwitch, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import type { BaseConfigFilter } from '../../api/baseConfig'
import { warehousesApi } from '../../api/warehouses'
import type { Warehouse } from '../../api/warehouses'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { useBaseConfig } from './useBaseConfig'

const filters = reactive<BaseConfigFilter>({ keyword: '', disabled: false })
const fields = reactive({ code: '', name: '', factory: '', city: '', warehouseManaged: false })
const rules: FormRules<typeof fields> = {
  code: [{ required: true, whitespace: true, message: '请输入代码', trigger: 'blur' }],
  name: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: warehousesApi,
  rowLabel: (row) => row.name,
  title: '仓库',
  filename: '仓库.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({ ...fields }),
  resetFields(row) {
    Object.assign(fields, {
      code: row?.code ?? '',
      name: row?.name ?? '',
      factory: row?.factory ?? '',
      city: row?.city ?? '',
      warehouseManaged: row?.warehouseManaged ?? false,
    })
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
      <h1 id="page-title">仓库</h1>
      <ElButton v-if="canWrite('warehouses')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选仓库" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="输入代码、名称、工厂或城市" clearable maxlength="120" />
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
        <h2>仓库列表</h2>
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
          aria-label="仓库列表"
        
          @row-dblclick="(row) => openEditor(row as Warehouse)"
        >
          <ElTableColumn prop="code" label="代码" width="90" show-overflow-tooltip />
          <ElTableColumn prop="name" label="名称" min-width="180" show-overflow-tooltip />
          <ElTableColumn prop="factory" label="工厂" min-width="92" show-overflow-tooltip />
          <ElTableColumn prop="city" label="城市" min-width="92" show-overflow-tooltip />
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('warehouses') || actionInProgress"
                @change="changeRow(row as Warehouse)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="仓库管理" width="96">
            <template #default="{ row }">{{ row.warehouseManaged ? '是' : '否' }}</template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="168">
            <template #default="{ row }">{{ row.updatedAt.slice(0, 19).replace('T', ' ') }}</template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('warehouses') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as Warehouse)">详情</ElButton>
              <ElButton v-if="canWrite('warehouses')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as Warehouse, true)" @dblclick.stop>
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
      :title="editingId === undefined ? '新增仓库' : canWrite('warehouses') ? '编辑仓库' : '仓库详情'"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('warehouses'))" @submit.prevent="(editingId === undefined || canWrite('warehouses')) && save()">
        <ElFormItem label="代码" prop="code">
          <ElInput v-model.trim="fields.code" maxlength="32" />
        </ElFormItem>
        <ElFormItem label="名称" prop="name">
          <ElInput v-model.trim="fields.name" maxlength="120" />
        </ElFormItem>
        <ElFormItem label="工厂">
          <ElInput v-model.trim="fields.factory" maxlength="64" />
        </ElFormItem>
        <ElFormItem label="城市">
          <ElInput v-model.trim="fields.city" maxlength="64" />
        </ElFormItem>
        <ElFormItem label="仓库管理">
          <ElSwitch v-model="fields.warehouseManaged" active-text="是" inactive-text="否" />
        </ElFormItem>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('warehouses') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('warehouses')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
