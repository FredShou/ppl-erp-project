<script setup lang="ts">
import { computed, reactive, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElMessage, ElMessageBox,
  ElOption, ElPagination, ElSelect, ElTabPane, ElTable, ElTableColumn, ElTabs, ElTag, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search, Upload } from '@element-plus/icons-vue'
import { businessPartnersApi, partnerKind, partnerKinds } from '../../api/businessPartners'
import type {
  BusinessPartner, PartnerCompanyFields, PartnerDetails, PartnerFilter, PartnerImportResult, PartnerKind,
  PartnerRoleFields,
} from '../../api/businessPartners'
import { canRead, canWrite } from '../../auth'
import PartnerRoleFieldsForm from './PartnerRoleFields.vue'
import { useBaseConfig } from './useBaseConfig'

const route = useRoute()
const visibleKinds = partnerKinds.filter(({ key }) => key !== 'BANK')
const readableKinds = computed(() => visibleKinds.filter(({ module }) => canRead(module)))
const writableKinds = computed(() => visibleKinds.filter(({ module }) => canWrite(module)))
function visibleRoles<T extends { kind: PartnerKind }>(roles: T[]) {
  return roles.filter(({ kind }) => kind !== 'BANK')
}
const getLinkedKind = () => readableKinds.value.find(({ key }) => key === route.query.kind)?.key
const filters = reactive<PartnerFilter>({ keyword: '', kind: getLinkedKind(), disabled: false })

const companyFields = [
  { key: 'code', label: '代码', limit: 32 },
  { key: 'name', label: '名称', limit: 120 },
  { key: 'alternateName', label: '名称(2)', limit: 120 },
  { key: 'countryCode', label: '国家 / 地区', limit: 16 },
  { key: 'city', label: '城市', limit: 80 },
  { key: 'currencyCode', label: '货币', limit: 16 },
  { key: 'parentCompany', label: '总公司', limit: 120 },
] as const

const company = reactive<PartnerCompanyFields>({
  code: '', name: '', alternateName: '', countryCode: '', city: '', currencyCode: '', parentCompany: '',
})
function emptyRole(kind?: PartnerKind): PartnerRoleFields {
  return {
    kind, disabled: false, paymentTerm: '', priceTerm: '', accountNumber: '', bankName: '',
    internationalCode: '', taxNumber: '', hasImage: false,
  }
}

const initialRole = ref(emptyRole())
const rules: FormRules<PartnerCompanyFields & { role?: PartnerKind }> = {
  code: [{ required: true, whitespace: true, message: '请输入代码', trigger: 'blur' }],
  name: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
  role: [{ required: true, message: '请选择身份', trigger: 'change' }],
}
const editorModel = computed(() => ({ ...company, role: initialRole.value.kind }))
const detail = shallowRef<PartnerDetails>()
const openingId = ref<number>()
const editorTab = ref('company')
const roleForm = ref(emptyRole())
const addingRole = ref(false)
const roleBusy = ref(false)
const roleError = ref('')
const detailRoles = computed(() => visibleRoles(detail.value?.roles ?? []))
const selectedRole = computed(() => detailRoles.value.find(({ kind }) => kind === roleForm.value.kind))
const availableKinds = computed(() => writableKinds.value.filter(({ key }) =>
  !detail.value?.roles.some(({ kind }) => kind === key),
))
const canEditRole = computed(() => !!roleForm.value.kind && canWrite(partnerKind(roleForm.value.kind).module))

const {
  tableArea, rows, page, size, total, loading, loadError, exporting,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, exportRows, loadRows,
} = useBaseConfig({
  api: businessPartnersApi,
  rowLabel: (row) => `${row.name}（${row.code}）`,
  title: '往来单位',
  filename: '往来单位.csv',
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim() }),
  getFields: () => ({ company: { ...company }, role: { ...initialRole.value } }),
  resetFields(row) {
    for (const { key } of companyFields) company[key] = (row && detail.value?.company[key]) || ''
    const defaultKind = writableKinds.value.find(({ key }) => key === filters.kind)?.key
    initialRole.value = emptyRole(defaultKind ?? (writableKinds.value.length === 1 ? writableKinds.value[0].key : undefined))
  },
})

watch(() => route.query.kind, () => {
  filters.kind = getLinkedKind()
  applyFilters()
})

function resetFilters() {
  Object.assign(filters, { keyword: '', kind: undefined, disabled: false })
  applyFilters()
}

function createPartner() {
  detail.value = undefined
  editorTab.value = 'company'
  openEditor()
}

async function openPartner(row: BusinessPartner) {
  if (openingId.value !== undefined) return
  openingId.value = row.id
  try {
    detail.value = await businessPartnersApi.detail(row.id)
    editorTab.value = 'company'
    selectRole(detailRoles.value.find(({ kind }) => kind === filters.kind)?.kind ?? detailRoles.value[0]?.kind)
    openEditor(row)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '单位资料加载失败')
  } finally {
    openingId.value = undefined
  }
}

function selectRole(kind?: PartnerKind) {
  addingRole.value = false
  roleError.value = ''
  const role = detailRoles.value.find((item) => item.kind === kind)
  roleForm.value = role ? { ...role } : emptyRole()
}

function startRole() {
  addingRole.value = true
  roleError.value = ''
  roleForm.value = emptyRole(availableKinds.value.length === 1 ? availableKinds.value[0].key : undefined)
}

async function saveRole() {
  const id = editingId.value
  const kind = roleForm.value.kind
  if (id === undefined || !kind || !canEditRole.value || roleBusy.value) return
  roleBusy.value = true
  roleError.value = ''
  try {
    await businessPartnersApi.saveRole(id, roleForm.value, addingRole.value)
    addingRole.value = false
    await loadRows()
    detail.value = await businessPartnersApi.detail(id)
    selectRole(kind)
    ElMessage.success('身份已保存')
  } catch (error) {
    roleError.value = error instanceof Error ? error.message : '身份保存失败'
  } finally {
    roleBusy.value = false
  }
}

async function removeRole() {
  const id = editingId.value
  const role = selectedRole.value
  if (id === undefined || !role || !canEditRole.value || roleBusy.value) return
  roleBusy.value = true
  roleError.value = ''
  try {
    const confirmed = await ElMessageBox.confirm(
      `确定删除「${company.name}」的${partnerKind(role.kind).label}身份？删除最后一个身份时同时移除此单位。`,
      '删除身份',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    ).then(() => true, () => false)
    if (!confirmed) return
    await businessPartnersApi.removeRole(id, role.kind)
    if (detail.value?.roles.length === 1) {
      editorOpen.value = false
    } else {
      detail.value = await businessPartnersApi.detail(id)
      selectRole(detailRoles.value[0]?.kind)
    }
    ElMessage.success('身份已删除')
    await loadRows()
  } catch (error) {
    roleError.value = error instanceof Error ? error.message : '身份删除失败'
  } finally {
    roleBusy.value = false
  }
}

const importOpen = ref(false)
const importing = ref(false)
const files = shallowRef<File[]>([])
const importError = ref('')
const importResult = shallowRef<PartnerImportResult>()

function openImport() {
  files.value = []
  importError.value = ''
  importResult.value = undefined
  importOpen.value = true
}

function pickFiles(event: Event) {
  files.value = Array.from((event.target as HTMLInputElement).files ?? [])
  importResult.value = undefined
  importError.value = files.value.length > 6 ? '每次最多导入 6 份文件' : ''
}

async function importFiles() {
  if (!files.value.length || files.value.length > 6 || importing.value) return
  importing.value = true
  importError.value = ''
  importResult.value = undefined
  try {
    importResult.value = await businessPartnersApi.importWorkbooks(files.value)
    files.value = []
    await loadRows()
  } catch (error) {
    importError.value = error instanceof Error ? error.message : '导入失败'
  } finally {
    importing.value = false
  }
}

function roleLabels(row: BusinessPartner) {
  return visibleRoles(row.roles).map((role) => `${partnerKind(role.kind).label}${role.disabled ? '（已停用）' : ''}`).join('、')
}

function audit(at: string, by: string) {
  return [at.slice(0, 19).replace('T', ' '), by].filter(Boolean).join(' · ')
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">往来单位</h1>
      <div v-if="writableKinds.length" class="heading-actions">
        <ElButton :icon="Upload" @click="openImport">导入 Excel</ElButton>
        <ElButton type="primary" :icon="Plus" @click="createPartner">新增单位</ElButton>
      </div>
    </div>

    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选往来单位" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput v-model="filters.keyword" placeholder="输入代码或名称" clearable maxlength="120" />
        </ElFormItem>
        <ElFormItem label="身份">
          <ElSelect v-model="filters.kind" class="kind-filter" placeholder="全部身份" clearable :value-on-clear="undefined">
            <ElOption v-for="kind in readableKinds" :key="kind.key" :label="kind.label" :value="kind.key" />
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
        <h2>单位列表</h2>
        <ElButton :icon="Download" :loading="exporting" :disabled="!total || loading" @click="exportRows">
          导出 CSV
        </ElButton>
      </div>

      <div ref="tableArea" class="table-area">
        <ElAlert v-if="loadError" type="error" :title="loadError" :closable="false" show-icon class="feedback" />
        <ElTable v-else v-loading="loading" :data="rows" row-key="id" table-layout="fixed"
                 empty-text="暂无符合条件的单位" aria-label="往来单位列表"
                 @row-dblclick="(row) => openPartner(row as BusinessPartner)">
          <ElTableColumn prop="code" label="代码" width="100" show-overflow-tooltip />
          <ElTableColumn prop="name" label="名称" min-width="165" show-overflow-tooltip />
          <ElTableColumn prop="alternateName" label="名称(2)" min-width="165" show-overflow-tooltip />
          <ElTableColumn label="身份" min-width="245" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="role-tags" :title="roleLabels(row as BusinessPartner)" :aria-label="roleLabels(row as BusinessPartner)">
                <ElTag v-for="role in visibleRoles((row as BusinessPartner).roles).slice(0, 3)" :key="role.kind" size="small"
                       :type="role.disabled ? 'info' : 'primary'" :effect="role.disabled ? 'plain' : 'light'">
                  {{ partnerKind(role.kind).label }}{{ role.disabled ? ' · 停用' : '' }}
                </ElTag>
                <ElTag v-if="visibleRoles((row as BusinessPartner).roles).length > 3" size="small" type="info" effect="plain">
                  +{{ visibleRoles((row as BusinessPartner).roles).length - 3 }}
                </ElTag>
              </span>
            </template>
          </ElTableColumn>
          <ElTableColumn prop="countryCode" label="国家 / 地区" width="105" show-overflow-tooltip />
          <ElTableColumn prop="city" label="城市" width="80" show-overflow-tooltip />
          <ElTableColumn prop="currencyCode" label="货币" width="80" show-overflow-tooltip />
          <ElTableColumn label="操作" width="82" fixed="right">
            <template #default="{ row }">
              <ElButton link type="primary" :loading="openingId === row.id" @click="openPartner(row as BusinessPartner)">
                详情
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>
      </div>
      <footer class="table-footer">
        <ElPagination :current-page="page" :page-size="size" :total="total" :pager-count="5"
                      layout="total, prev, pager, next" background size="small" @update:current-page="changePage" />
      </footer>
    </div>

    <ElDialog v-model="editorOpen" :title="editingId === undefined ? '新增单位' : detail?.company.name"
              width="min(680px, calc(100% - 32px))" :close-on-click-modal="false"
              :close-on-press-escape="!saving && !roleBusy" :show-close="!saving && !roleBusy" destroy-on-close>
      <ElTabs v-model="editorTab" :class="{ 'new-unit': editingId === undefined }">
        <ElTabPane label="基本资料" name="company" :disabled="roleBusy">
          <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
          <ElAlert v-if="detail && !detail.canEditCompany" title="修改基本资料需要该单位所有身份的维护权限"
                   type="info" :closable="false" show-icon class="feedback" />
          <ElForm ref="editor" :model="editorModel" :rules="rules" label-position="top"
                  :disabled="saving" @submit.prevent="(!detail || detail.canEditCompany) && save()">
            <div class="form-grid">
              <ElFormItem v-for="{ key, label, limit } in companyFields" :key="key" :label="label" :prop="key">
                <ElInput v-model.trim="company[key]" :maxlength="limit" :readonly="detail?.canEditCompany === false" />
              </ElFormItem>
              <template v-if="editingId === undefined">
                <ElFormItem label="身份" prop="role">
                  <ElSelect :model-value="initialRole.kind" placeholder="请选择身份"
                            @update:model-value="initialRole = emptyRole($event)">
                    <ElOption v-for="kind in writableKinds" :key="kind.key" :label="kind.label" :value="kind.key" />
                  </ElSelect>
                </ElFormItem>
                <PartnerRoleFieldsForm v-model="initialRole" />
              </template>
            </div>
            <p v-if="detail" class="audit">最后修改 {{ audit(detail.company.updatedAt, detail.company.updatedBy) }}</p>
            <div class="editor-actions">
              <ElButton :disabled="saving" @click="editorOpen = false">{{ detail?.canEditCompany === false ? '关闭' : '取消' }}</ElButton>
              <ElButton v-if="!detail || detail.canEditCompany" type="primary" native-type="submit" :loading="saving">
                {{ detail ? '保存基本资料' : '保存单位' }}
              </ElButton>
            </div>
          </ElForm>
        </ElTabPane>
        <ElTabPane v-if="detail" label="身份资料" name="roles" :disabled="saving">
          <div class="role-toolbar">
            <ElSelect :model-value="selectedRole?.kind && !addingRole ? selectedRole.kind : undefined"
                      aria-label="选择现有身份" placeholder="选择现有身份" :disabled="roleBusy"
                      @update:model-value="selectRole($event)">
              <ElOption v-for="role in detailRoles" :key="role.kind" :value="role.kind"
                        :label="partnerKind(role.kind).label + (role.disabled ? '（已停用）' : '')" />
            </ElSelect>
            <ElButton v-if="availableKinds.length && !addingRole" :icon="Plus" :disabled="roleBusy" @click="startRole">
              添加身份
            </ElButton>
          </div>
          <ElAlert v-if="roleError" type="error" :title="roleError" :closable="false" show-icon class="feedback" />
          <ElForm v-if="selectedRole || addingRole" label-position="top"
                  :disabled="roleBusy || (!addingRole && !canEditRole)" @submit.prevent="saveRole">
            <div class="form-grid">
              <ElFormItem v-if="addingRole" label="新增身份" required>
                <ElSelect :model-value="roleForm.kind" placeholder="请选择身份"
                          @update:model-value="roleForm = emptyRole($event)">
                  <ElOption v-for="kind in availableKinds" :key="kind.key" :label="kind.label" :value="kind.key" />
                </ElSelect>
              </ElFormItem>
              <PartnerRoleFieldsForm v-model="roleForm" />
            </div>
            <p v-if="selectedRole && !addingRole" class="audit">
              最后修改 {{ audit(selectedRole.updatedAt, selectedRole.updatedBy) }}
            </p>
            <div v-if="canEditRole || addingRole" class="editor-actions role-actions">
              <ElButton v-if="!addingRole" type="danger" plain :disabled="roleBusy" @click="removeRole">删除身份</ElButton>
              <ElButton v-else :disabled="roleBusy" @click="selectRole(detailRoles[0]?.kind)">取消</ElButton>
              <ElButton type="primary" native-type="submit" :disabled="!roleForm.kind" :loading="roleBusy">保存身份</ElButton>
            </div>
          </ElForm>
        </ElTabPane>
      </ElTabs>
    </ElDialog>

    <ElDialog v-model="importOpen" title="导入往来单位" width="min(530px, calc(100% - 32px))"
              :close-on-click-modal="!importing" :close-on-press-escape="!importing" :show-close="!importing" destroy-on-close>
      <form class="import-form" @submit.prevent="importFiles">
        <template v-if="!importResult">
          <p>可多选原系统导出的 Excel 文件。已有单位和身份的资料会保留。</p>
          <label for="partner-workbooks">选择导出文件（.xlsx）</label>
          <input id="partner-workbooks" type="file" accept=".xlsx" multiple :disabled="importing" @change="pickFiles" />
        </template>
        <ElAlert v-if="importError" type="error" :title="importError" :closable="false" show-icon />
        <template v-if="importResult">
          <ElAlert type="success" title="导入完成" :closable="false" show-icon />
          <p>新增 {{ importResult.newCompanies }} 个单位、{{ importResult.newRoles }} 个身份，跳过 {{ importResult.skipped }} 条已有身份。</p>
          <div v-if="importResult.conflicts.length" class="import-conflicts">
            <ElAlert type="warning" :closable="false" show-icon
                     :title="`${importResult.conflicts.length} 条记录的代码对应不同名称，请核对原表`" />
            <ul>
              <li v-for="(source, index) in importResult.conflicts.slice(0, 10)" :key="index">{{ source }}</li>
            </ul>
          </div>
        </template>
        <div class="editor-actions">
          <ElButton :disabled="importing" @click="importOpen = false">{{ importResult ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="!importResult" type="primary" native-type="submit" :disabled="!files.length || files.length > 6"
                    :loading="importing">导入</ElButton>
        </div>
      </form>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
<style scoped>
.heading-actions, .role-toolbar, .role-tags { display: flex; align-items: center; gap: 6px; }
.filters :deep(.el-select.kind-filter) { width: 150px; }
.role-tags { width: max-content; max-width: 100%; overflow: hidden; }
.role-tags :deep(.el-tag) { flex-shrink: 0; }
.role-toolbar { margin-bottom: 16px; gap: 12px; }
.role-toolbar :deep(.el-select) { width: min(250px, 100%); }
.new-unit :deep(.el-tabs__header) { display: none; }
.audit { color: var(--el-text-color-secondary); font-size: 13px; margin: 0; }
.role-actions { justify-content: space-between; }
.import-form { display: grid; gap: 12px; }
.import-form p { margin: 0; }
.import-conflicts ul { margin-block: 8px 0; }

@media (max-width: 520px) {
  .heading-actions { flex-wrap: wrap; justify-content: flex-end; }
  .heading-actions :deep(.el-button + .el-button) { margin-left: 0; }
  .filters :deep(.el-select.kind-filter) { width: 100%; }
}
</style>
