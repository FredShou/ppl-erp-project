<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElInputNumber, ElOption,
  ElPagination, ElSelect, ElTable, ElTableColumn, ElTag, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import { listSizeGroups, sizesApi } from '../../api/sizes'
import type { SizeFields, SizeFilter, SizeRecord } from '../../api/sizes'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { useBaseConfig } from './useBaseConfig'

const filters = reactive<SizeFilter>({ keyword: '', groupCode: undefined, disabled: false })
const fields = reactive<SizeFields>({ groupCode: 'A', code: '', seqNo: 1 })
const groupOptions = ref<string[]>(['A', 'B', 'C', 'D', 'E'])

const rules: FormRules<typeof fields> = {
  groupCode: [{ required: true, whitespace: true, message: '请输入组合', trigger: 'change' }],
  code: [{ required: true, whitespace: true, message: '请输入尺码', trigger: 'blur' }],
  seqNo: [{ required: true, type: 'number', message: '请输入序列号', trigger: 'change' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save: saveBase, changeRow: changeRowBase, exportRows,
} = useBaseConfig({
  api: sizesApi,
  rowLabel: (row) => `${row.groupCode} · ${row.code}`,
  title: '尺码',
  filename: '尺码.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({
    groupCode: fields.groupCode.trim(),
    code: fields.code.trim(),
    seqNo: fields.seqNo,
  }),
  resetFields(row) {
    Object.assign(fields, {
      groupCode: row?.groupCode ?? filters.groupCode ?? groupOptions.value[0] ?? 'A',
      code: row?.code ?? '',
      seqNo: row?.seqNo ?? 1,
    })
  },
})

async function loadGroups() {
  try {
    const groups = await listSizeGroups()
    if (groups.length) groupOptions.value = groups
  } catch {
    // Keep existing options if group list fails to load
  }
}

async function save() {
  await saveBase()
  if (!editorOpen.value) void loadGroups()
}

async function changeRow(row: SizeRecord, remove = false) {
  await changeRowBase(row, remove)
  if (remove) void loadGroups()
}

function resetFilters() {
  Object.assign(filters, { keyword: '', groupCode: undefined, disabled: false })
  applyFilters()
}

onMounted(() => {
  void loadGroups()
})
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">尺码</h1>
      <ElButton v-if="canWrite('sizes')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选尺码" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="输入组合或尺码" clearable maxlength="120" />
        </ElFormItem>
        <ElFormItem label="组合">
          <ElSelect v-model="filters.groupCode" placeholder="全部组合" clearable :value-on-clear="undefined" style="width: 140px">
            <ElOption v-for="group in groupOptions" :key="group" :label="`组合 ${group}`" :value="group" />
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
        <h2>尺码列表</h2>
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
          aria-label="尺码列表"
        
          @row-dblclick="(row) => openEditor(row as SizeRecord)"
        >
          <ElTableColumn label="组合" width="120" show-overflow-tooltip>
            <template #default="{ row }">
              <ElTag size="small" effect="light">{{ row.groupCode }}</ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn prop="code" label="尺码" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="record-code">{{ row.code }}</span>
            </template>
          </ElTableColumn>
          <ElTableColumn prop="seqNo" label="序列号" width="110" align="right" />
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('sizes') || actionInProgress"
                @change="changeRow(row as SizeRecord)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="172">
            <template #default="{ row }">
              {{ row.updatedAt ? row.updatedAt.slice(0, 19).replace('T', ' ') : '' }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('sizes') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as SizeRecord)">详情</ElButton>
              <ElButton v-if="canWrite('sizes')" link type="danger" :disabled="actionInProgress" @click.stop="changeRow(row as SizeRecord, true)" @dblclick.stop>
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
      :title="editingId === undefined ? '新增尺码' : canWrite('sizes') ? '编辑尺码' : '尺码详情'"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm ref="editor" :model="fields" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !canWrite('sizes'))" @submit.prevent="(editingId === undefined || canWrite('sizes')) && save()">
        <ElFormItem label="组合" prop="groupCode">
          <ElSelect
            v-model="fields.groupCode"
            filterable
            allow-create
            default-first-option
            placeholder="选择或输入组合（如 A、B、C）"
            style="width: 100%"
          >
            <ElOption v-for="group in groupOptions" :key="group" :label="group" :value="group" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="尺码" prop="code">
          <ElInput v-model.trim="fields.code" maxlength="32" placeholder="如 XS、M、36、70B" />
        </ElFormItem>
        <ElFormItem label="序列号" prop="seqNo">
          <ElInputNumber v-model="fields.seqNo" :min="0" :max="999999" :precision="0" controls-position="right" style="width: 100%" />
        </ElFormItem>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">{{ editingId !== undefined && !canWrite('sizes') ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="editingId === undefined || canWrite('sizes')" type="primary" native-type="submit" :loading="saving">保存</ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
