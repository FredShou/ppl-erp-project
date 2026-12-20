<script setup lang="ts">
import { reactive } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElOption,
  ElPagination, ElSelect, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import type { BaseConfigFilter } from '../../api/baseConfig'
import { portsApi } from '../../api/ports'
import type { PortFields, PortRecord } from '../../api/ports'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { useBaseConfig } from './useBaseConfig'

const filters = reactive<BaseConfigFilter>({ keyword: '', disabled: false })
const fields = reactive<PortFields>({ code: '', name: '' })

const rules: FormRules<typeof fields> = {
  code: [{ required: true, whitespace: true, message: '请输入代码', trigger: 'blur' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: portsApi,
  rowLabel: (row) => (row.name ? `${row.code} · ${row.name}` : row.code),
  title: '港口',
  filename: '港口.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({
    code: fields.code.trim(),
    name: fields.name.trim(),
  }),
  resetFields(row) {
    Object.assign(fields, {
      code: row?.code ?? '',
      name: row?.name ?? '',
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
      <h1 id="page-title">港口</h1>
      <ElButton v-if="canWrite('ports')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选港口" @submit.prevent="applyFilters">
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
        <h2>港口列表</h2>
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
          aria-label="港口列表"
        
          @row-dblclick="(row) => openEditor(row as PortRecord)"
        >
          <ElTableColumn prop="code" label="代码" width="140" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="record-code">{{ row.code }}</span>
            </template>
          </ElTableColumn>
          <ElTableColumn prop="name" label="名称" min-width="200" show-overflow-tooltip />
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('ports') || actionInProgress"
                @change="changeRow(row as PortRecord)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="172">
            <template #default="{ row }">
              {{ row.updatedAt ? row.updatedAt.slice(0, 19).replace('T', ' ') : '' }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('ports') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as PortRecord)">详情</ElButton>
              <ElButton v-if="canWrite('ports')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as PortRecord, true)" @dblclick.stop>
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
      :title="editingId === undefined ? '新增港口' : canWrite('ports') ? '编辑港口' : '港口详情'"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('ports'))" @submit.prevent="(editingId === undefined || canWrite('ports')) && save()">
        <ElFormItem label="代码" prop="code">
          <ElInput v-model.trim="fields.code" maxlength="32" placeholder="如 SHA、NB、LAX" />
        </ElFormItem>
        <ElFormItem label="名称" prop="name">
          <ElInput v-model.trim="fields.name" maxlength="120" placeholder="如 上海、宁波、LOS ANGELES" />
        </ElFormItem>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('ports') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('ports')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
