<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElMessage, ElMessageBox,
  ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { processVocabulariesApi, vocabularyOptionLabels } from '../../api/processVocabularies'
import type { VocabularyOption, VocabularyOptionCategory, VocabularyOptionForm } from '../../api/processVocabularies'
import StatusSwitch from '../../components/StatusSwitch.vue'

const open = defineModel<boolean>({ required: true })
const props = defineProps<{ options: VocabularyOption[]; loading: boolean; loadError: string }>()
const emit = defineEmits<{ refresh: [] }>()
const category = ref<VocabularyOptionCategory>('MACHINE_TYPE')
const search = ref('')
const editing = ref(false)
const editingId = ref<number>()
const busy = ref(false)
const actionError = ref('')
const draft = reactive<VocabularyOptionForm>({ category: category.value, value: '', note: '' })
const maxLength = computed(() => category.value === 'MACHINE_TYPE' ? 120 : 16)
const visibleOptions = computed(() => {
  const term = search.value.trim().toLowerCase()
  return props.options.filter(option => option.category === category.value && option.value.toLowerCase().includes(term))
})

function selectCategory(value: VocabularyOptionCategory) {
  category.value = value
  search.value = ''
  resetEditor()
}

function editOption(option?: VocabularyOption) {
  editingId.value = option?.id
  Object.assign(draft, { category: category.value, value: option?.value ?? '', note: option?.note ?? '' })
  actionError.value = ''
  editing.value = true
}

function resetEditor() {
  editing.value = false
  actionError.value = ''
}

async function runAction(action: () => Promise<void>, success: string) {
  if (busy.value) return
  busy.value = true
  actionError.value = ''
  try {
    await action()
    resetEditor()
    emit('refresh')
    ElMessage.success(success)
  } catch (error) {
    actionError.value = error instanceof Error && !(error instanceof TypeError) ? error.message : '操作失败，请重试'
  } finally {
    busy.value = false
  }
}

function save() {
  const value = draft.value.trim()
  if (!value) {
    actionError.value = '请输入枚举值'
    return
  }
  void runAction(() => processVocabulariesApi.saveOption({ ...draft, value }, editingId.value), '已保存枚举值')
}

function toggle(option: VocabularyOption) {
  return runAction(
    () => processVocabulariesApi.setOptionDisabled(option.id, !option.disabled),
    option.disabled ? '已启用' : '已停用',
  )
}

async function remove(option: VocabularyOption) {
  const confirmed = await ElMessageBox.confirm(`确定删除「${option.value}」？`, '删除枚举值', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消',
  }).then(() => true, () => false)
  if (confirmed) await runAction(() => processVocabulariesApi.removeOption(option.id), '已删除')
}
</script>

<template>
  <ElDialog v-model="open" title="枚举维护" width="min(760px, calc(100% - 24px))"
    :close-on-click-modal="false" :close-on-press-escape="!busy" :show-close="!busy" @closed="resetEditor">
    <div class="catalog-toolbar">
      <div class="category-tabs" role="group" aria-label="枚举类别">
        <ElButton v-for="(label, key) in vocabularyOptionLabels" :key="key"
          :type="category === key ? 'primary' : 'default'" :aria-pressed="category === key"
          :disabled="busy" @click="selectCategory(key)">{{ label }}</ElButton>
      </div>
      <ElInput v-model="search" placeholder="搜索枚举值" aria-label="搜索枚举值" clearable />
      <ElButton :icon="Plus" :disabled="busy || loading || !!loadError" @click="editOption()">新增枚举值</ElButton>
    </div>

    <div v-if="loadError" class="catalog-error" role="status">
      {{ loadError }} <ElButton link type="primary" @click="emit('refresh')">重试</ElButton>
    </div>
    <ElAlert v-if="actionError" class="catalog-error" type="error" :title="actionError" :closable="false" show-icon />

    <ElForm v-if="editing" class="catalog-editor" :model="draft" label-position="top" :disabled="busy" @submit.prevent="save">
      <ElFormItem :label="vocabularyOptionLabels[category]" prop="value" required>
        <ElInput v-model="draft.value" :maxlength="maxLength" />
      </ElFormItem>
      <ElFormItem label="备注" prop="note"><ElInput v-model="draft.note" maxlength="200" /></ElFormItem>
      <div class="form-actions">
        <ElButton @click="resetEditor">取消</ElButton>
        <ElButton type="primary" native-type="submit" :loading="busy">保存</ElButton>
      </div>
    </ElForm>

    <ElTable v-loading="loading" :data="visibleOptions" row-key="id" max-height="420" empty-text="暂无枚举值" aria-label="枚举值列表" @row-dblclick="(row) => !busy && !loading && editOption(row as VocabularyOption)">
      <ElTableColumn prop="value" label="枚举值" min-width="175" />
      <ElTableColumn prop="note" label="备注" min-width="200" />
      <ElTableColumn label="状态" width="84" align="center">
        <template #default="{ row }">
          <StatusSwitch
            :model-value="!row.disabled"
            :disabled="busy || loading"
            @change="toggle(row as VocabularyOption)"
          />
        </template>
      </ElTableColumn>
      <ElTableColumn label="操作" width="116">
        <template #default="{ row }">
          <div class="catalog-actions">
            <ElButton link type="primary" :disabled="busy || loading" @click="editOption(row as VocabularyOption)">详情</ElButton>
            <ElButton link type="danger" :disabled="busy || loading" @click.stop="remove(row as VocabularyOption)" @dblclick.stop>删除</ElButton>
          </div>
        </template>
      </ElTableColumn>
    </ElTable>
  </ElDialog>
</template>

<style scoped>
.catalog-toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 12px; }
.category-tabs, .catalog-actions, .form-actions { display: flex; gap: 8px; }
.catalog-toolbar :deep(.el-input) { flex: 1; min-width: 120px; }
.category-tabs :deep(.el-button + .el-button), .catalog-actions :deep(.el-button + .el-button),
.form-actions :deep(.el-button + .el-button) { margin-left: 0; }
.catalog-editor { display: grid; grid-template-columns: minmax(120px, 1fr) minmax(140px, 1.5fr) auto; gap: 12px; align-items: end; padding: 12px; margin-bottom: 12px; background: #f3f6fb; border-radius: 6px; }
.catalog-editor :deep(.el-form-item) { margin: 0; }
.catalog-error { margin-bottom: 12px; }
@media (max-width: 640px) { .catalog-editor { grid-template-columns: 1fr; } }
</style>
