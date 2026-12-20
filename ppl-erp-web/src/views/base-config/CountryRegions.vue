<script setup lang="ts">
import { reactive } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput,
  ElOption, ElPagination, ElSelect, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import { countryRegionsApi } from '../../api/countryRegions'
import type { CountryRegion, CountryRegionFields, CountryRegionFilter } from '../../api/countryRegions'
import { useBaseConfig } from './useBaseConfig'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'

const filters = reactive<CountryRegionFilter>({ keyword: '', region: '', disabled: false })
const fields = reactive<CountryRegionFields>({ code: '', name: '', region: '', countryCode: '' })
const rules: FormRules<CountryRegionFields> = {
  code: [{ required: true, whitespace: true, message: '请输入代码', trigger: 'blur' }],
  name: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: countryRegionsApi,
  rowLabel: (row) => `${row.name}（${row.code}）`,
  title: '国家/地区',
  filename: '国家地区.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim(), region: filters.region.trim() }),
  getFields: () => ({
    code: fields.code.trim(),
    name: fields.name.trim(),
    region: fields.region.trim(),
    countryCode: fields.countryCode.trim(),
  }),
  resetFields(row) {
    fields.code = row?.code ?? ''
    fields.name = row?.name ?? ''
    fields.region = row?.region ?? ''
    fields.countryCode = row?.countryCode ?? ''
  },
})

function resetFilters() {
  Object.assign(filters, { keyword: '', region: '', disabled: false })
  applyFilters()
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">国家/地区配置</h1>
      <ElButton v-if="canWrite('country-regions')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选国家/地区" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="输入代码或名称" clearable maxlength="120" />
        </ElFormItem>
        <ElFormItem label="地区">
          <ElInput v-model="filters.region" placeholder="输入地区" clearable maxlength="64" />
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
        <h2>国家/地区列表</h2>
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
          aria-label="国家/地区列表"
        
          @row-dblclick="(row) => openEditor(row as CountryRegion)"
        >
          <ElTableColumn prop="code" label="代码" min-width="100" show-overflow-tooltip>
            <template #default="{ row }"><span class="record-code">{{ row.code }}</span></template>
          </ElTableColumn>
          <ElTableColumn prop="name" label="名称" min-width="190" show-overflow-tooltip />
          <ElTableColumn prop="region" label="地区" min-width="105" show-overflow-tooltip>
            <template #default="{ row }">{{ row.region || '—' }}</template>
          </ElTableColumn>
          <ElTableColumn prop="countryCode" label="国家代码" min-width="108" show-overflow-tooltip>
            <template #default="{ row }">{{ row.countryCode || '—' }}</template>
          </ElTableColumn>
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('country-regions') || actionInProgress"
                @change="changeRow(row as CountryRegion)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="180">
            <template #default="{ row }">{{ row.updatedAt.slice(0, 19).replace('T', ' ') }}</template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('country-regions') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as CountryRegion)">详情</ElButton>
              <ElButton v-if="canWrite('country-regions')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as CountryRegion, true)" @dblclick.stop>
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
      :title="editingId === undefined ? '新增国家/地区' : canWrite('country-regions') ? '编辑国家/地区' : '国家/地区详情'"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('country-regions'))" @submit.prevent="(editingId === undefined || canWrite('country-regions')) && save()">
        <div class="form-grid">
          <ElFormItem label="代码" prop="code">
            <ElInput v-model="fields.code" maxlength="32" />
          </ElFormItem>
          <ElFormItem label="名称" prop="name">
            <ElInput v-model="fields.name" maxlength="120" />
          </ElFormItem>
          <ElFormItem label="地区" prop="region">
            <ElInput v-model="fields.region" maxlength="64" />
          </ElFormItem>
          <ElFormItem label="国家代码" prop="countryCode">
            <ElInput v-model="fields.countryCode" maxlength="32" />
          </ElFormItem>
        </div>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('country-regions') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('country-regions')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
