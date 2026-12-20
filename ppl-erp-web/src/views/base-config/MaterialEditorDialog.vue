<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
  ElAlert, ElButton, ElCheckbox, ElDialog, ElForm, ElFormItem, ElInput, ElInputNumber,
  ElMessage, ElOption, ElRadioButton, ElRadioGroup, ElSelect, ElTag, vLoading,
} from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Check, Close, Delete, Picture, Upload } from '@element-plus/icons-vue'
import {
  materialsApi,
  planningLevelLabels,
  ZIPPER_BRAND_OPTIONS,
  ZIPPER_MATERIAL_OPTIONS,
} from '../../api/materials'
import type {
  MaterialDetail,
  MaterialFields,
  MaterialMajorCategory,
  MaterialOptions,
  MaterialPlanningLevel,
  MaterialUnitOption,
} from '../../api/materials'

const open = defineModel<boolean>('open', { required: true })

const props = defineProps<{
  editingId?: number
  readonly?: boolean
  defaultMajorCategory: MaterialMajorCategory
  options: MaterialOptions
  optionsLoading: boolean
}>()

const emit = defineEmits<{
  saved: [majorCategory: MaterialMajorCategory]
}>()

const selectedMajorCategory = ref<MaterialMajorCategory>('01')
const formRef = ref<FormInstance>()
const fileInputRef = ref<HTMLInputElement>()
const loadingDetail = ref(false)
const saving = ref(false)
const uploadingImage = ref(false)
const loadingPreviewCode = ref(false)
const formError = ref('')
const imageUrl = ref('')
const updatedBy = ref('')
const updatedAt = ref('')
const previewCode = ref('')
let nextCodeRequest: AbortController | undefined

const isCreate = computed(() => props.editingId === undefined)
const isFabric = computed(() => selectedMajorCategory.value === '01')

const fields = reactive<MaterialFields>(createEmptyFields())

function createEmptyFields(): MaterialFields {
  return {
    materialTypeId: null,
    code: '',
    description: '',
    edgeToEdgeWidth: '',
    cuttableWidth: '',
    composition: '',
    gramWeight: '',
    specification: '',
    zipperBrand: '',
    zipperMaterial: '',
    bomUnitId: null,
    purchaseUnitId: null,
    inventoryUnitId: null,
    planningLevel: 'WORK_ORDER',
    deliveryDays: null,
    oneTimeReceipt: false,
    underReceiptPercent: null,
    overReceiptPercent: null,
    detailDescription: '',
    imageObjectKey: '',
    attributes: {},
  }
}

const rules: FormRules<MaterialFields> = {
  materialTypeId: [{ required: true, message: '请选择物料种类', trigger: 'change' }],
  planningLevel: [{ required: true, message: '请选择计划等级', trigger: 'change' }],
}

const planningLevelOptions = (
  Object.entries(planningLevelLabels) as Array<[MaterialPlanningLevel, string]>
).map(([value, label]) => ({ value, label }))

function selectableUnits(currentId: number | null) {
  return props.options.measurementUnits.filter((unit) => !unit.disabled || unit.id === currentId)
}

function formatUnitOptionLabel(unit: MaterialUnitOption) {
  return `(${unit.code}) -- ${unit.name}${unit.disabled ? '（已停用）' : ''}`
}

// Prefer leaf material types belonging to the active major category (面料 01 / 辅料 02)
const selectableMaterialTypes = computed(() => {
  const byCategory = props.options.materialTypes.filter(
    (item) => item.majorCategory === selectedMajorCategory.value,
  )
  const leafTypes = byCategory.filter((item) => item.leaf)
  const list = leafTypes.length > 0 ? leafTypes : byCategory
  return list.filter((item) => !item.disabled || item.id === fields.materialTypeId)
})

const selectedMaterialType = computed(() =>
  props.options.materialTypes.find((item) => item.id === fields.materialTypeId),
)

const isZipper = computed(() => {
  if (isFabric.value) return false
  const type = selectedMaterialType.value
  if (!type) return false
  const code = (type.code || '').trim().toUpperCase()
  const prefix = (type.codePrefix || '').trim().toUpperCase()
  const name = (type.name || '').trim()
  return code === 'ZP' || prefix === 'ZP' || name.includes('拉链')
})

const zipperBrandOptions = computed(() =>
  props.options.zipperBrands && props.options.zipperBrands.length > 0
    ? props.options.zipperBrands
    : [...ZIPPER_BRAND_OPTIONS],
)

const zipperMaterialOptions = computed(() =>
  props.options.zipperMaterials && props.options.zipperMaterials.length > 0
    ? props.options.zipperMaterials
    : [...ZIPPER_MATERIAL_OPTIONS],
)

watch(isZipper, (zipper) => {
  if (!zipper) {
    fields.zipperBrand = ''
    fields.zipperMaterial = ''
  }
})

watch(selectedMajorCategory, (category) => {
  if (!open.value || !isCreate.value) return
  if (selectedMaterialType.value && selectedMaterialType.value.majorCategory !== category) {
    fields.materialTypeId = null
    previewCode.value = ''
    nextCodeRequest?.abort()
  }
})

watch(
  () => fields.materialTypeId,
  async (typeId) => {
    if (!open.value || !isCreate.value) return
    nextCodeRequest?.abort()
    previewCode.value = ''
    if (typeId == null) {
      loadingPreviewCode.value = false
      return
    }

    const controller = new AbortController()
    nextCodeRequest = controller
    loadingPreviewCode.value = true
    try {
      const suggested = await materialsApi.nextCode(typeId, controller.signal)
      if (!controller.signal.aborted) {
        previewCode.value = suggested
      }
    } catch {
      if (!controller.signal.aborted) {
        const prefix = (
          selectedMaterialType.value?.codePrefix || selectedMaterialType.value?.code || ''
        ).trim().toUpperCase()
        previewCode.value = prefix ? `${prefix}-0001` : ''
      }
    } finally {
      if (!controller.signal.aborted) {
        loadingPreviewCode.value = false
      }
    }
  },
)

watch(
  [open, () => props.editingId],
  async ([isOpen, id], _, onCleanup) => {
    if (!isOpen) return
    formError.value = ''
    resetToEmpty()
    selectedMajorCategory.value = props.defaultMajorCategory

    if (id === undefined) {
      return
    }

    const controller = new AbortController()
    onCleanup(() => controller.abort())
    loadingDetail.value = true
    try {
      const detail = await materialsApi.detail(id, controller.signal)
      if (!controller.signal.aborted) {
        applyDetail(detail)
      }
    } catch (error) {
      if (!controller.signal.aborted) {
        formError.value = error instanceof Error ? error.message : '加载物料详情失败'
      }
    } finally {
      if (!controller.signal.aborted) {
        loadingDetail.value = false
      }
    }
  },
)

function resetToEmpty() {
  nextCodeRequest?.abort()
  loadingPreviewCode.value = false
  Object.assign(fields, createEmptyFields())
  imageUrl.value = ''
  updatedBy.value = ''
  updatedAt.value = ''
  previewCode.value = ''
}

function applyDetail(detail: MaterialDetail) {
  selectedMajorCategory.value = detail.majorCategory === '01' ? '01' : '02'
  fields.materialTypeId = detail.materialTypeId
  fields.code = detail.code
  fields.description = detail.description ?? ''
  fields.edgeToEdgeWidth = detail.edgeToEdgeWidth ?? ''
  fields.cuttableWidth = detail.cuttableWidth ?? ''
  fields.composition = detail.composition ?? ''
  fields.gramWeight = detail.gramWeight ?? ''
  fields.specification = detail.specification ?? ''
  fields.zipperBrand = detail.zipperBrand ?? ''
  fields.zipperMaterial = detail.zipperMaterial ?? ''
  fields.bomUnitId = detail.bomUnitId
  fields.purchaseUnitId = detail.purchaseUnitId
  fields.inventoryUnitId = detail.inventoryUnitId
  fields.planningLevel = detail.planningLevel ?? 'WORK_ORDER'
  fields.deliveryDays = detail.deliveryDays
  fields.oneTimeReceipt = Boolean(detail.oneTimeReceipt)
  fields.underReceiptPercent = detail.underReceiptPercent
  fields.overReceiptPercent = detail.overReceiptPercent
  fields.detailDescription = detail.detailDescription ?? ''
  fields.imageObjectKey = detail.imageObjectKey ?? ''
  fields.attributes = { ...(detail.attributes ?? {}) }
  imageUrl.value = detail.imageUrl ?? ''
  updatedBy.value = detail.updatedBy ?? ''
  updatedAt.value = detail.updatedAt ?? ''
}

function triggerImagePicker() {
  fileInputRef.value?.click()
}

async function onImageFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return

  uploadingImage.value = true
  formError.value = ''
  try {
    const result = await materialsApi.uploadImage(file, fields.code)
    fields.imageObjectKey = result.objectKey
    imageUrl.value = result.url
    ElMessage.success('图片已上传')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '图片上传失败')
  } finally {
    uploadingImage.value = false
  }
}

function clearImage() {
  fields.imageObjectKey = ''
  imageUrl.value = ''
}

function formatDateTime(value: string) {
  if (!value) return '—'
  return value.slice(0, 19).replace('T', ' ').replace(/-/g, '/')
}

async function submit() {
  if (props.readonly || !formRef.value || saving.value) return
  saving.value = true
  formError.value = ''
  try {
    const valid = await formRef.value.validate().catch(() => false)
    if (!valid) {
      return
    }
    const payload: MaterialFields = {
      ...fields,
      code: isCreate.value ? '' : fields.code.trim().toUpperCase(),
      description: isFabric.value ? fields.description.trim() : '',
      edgeToEdgeWidth: isFabric.value ? fields.edgeToEdgeWidth.trim() : '',
      cuttableWidth: isFabric.value ? fields.cuttableWidth.trim() : '',
      composition: isFabric.value ? fields.composition.trim() : '',
      gramWeight: isFabric.value ? fields.gramWeight.trim() : '',
      specification: isFabric.value ? '' : fields.specification.trim(),
      zipperBrand: isZipper.value ? fields.zipperBrand.trim() : '',
      zipperMaterial: isZipper.value ? fields.zipperMaterial.trim() : '',
      detailDescription: fields.detailDescription.trim(),
    }
    const saved = await materialsApi.saveDetail(payload, props.editingId)
    open.value = false
    ElMessage.success(isCreate.value && saved?.code ? `已新增物料：${saved.code}` : '已保存')
    emit('saved', selectedMajorCategory.value)
  } catch (error) {
    formError.value = error instanceof Error ? error.message : '保存失败'
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <ElDialog
    v-model="open"
    :title="isCreate ? (isFabric ? '新增面料' : '新增辅料') : props.readonly ? (isFabric ? '面料详情' : '辅料详情') : (isFabric ? '编辑面料' : '编辑辅料')"
    width="min(760px, calc(100% - 24px))"
    top="4vh"
    :close-on-click-modal="false"
    :close-on-press-escape="!saving"
    :show-close="!saving"
    destroy-on-close
    class="material-dialog"
  >
    <div v-loading="loadingDetail || optionsLoading">
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />

      <ElForm
        ref="formRef"
        :model="fields"
        :rules="rules"
        label-width="108px"
        label-position="left"
        :disabled="saving || props.readonly"
        @submit.prevent="!props.readonly && submit()"
      >
        <div class="general-top">
              <div class="general-fields">
                <ElFormItem label="物料大类">
                  <ElRadioGroup v-if="isCreate" v-model="selectedMajorCategory" size="small">
                    <ElRadioButton value="01">面料</ElRadioButton>
                    <ElRadioButton value="02">辅料</ElRadioButton>
                  </ElRadioGroup>
                  <ElTag v-else :type="isFabric ? 'primary' : 'warning'" effect="light">
                    {{ isFabric ? '面料' : '辅料' }}
                  </ElTag>
                </ElFormItem>

                <ElFormItem label="物料种类" prop="materialTypeId">
                  <ElSelect
                    v-model="fields.materialTypeId"
                    :placeholder="isFabric ? '请选择面料种类' : '请选择辅料种类'"
                    filterable
                    class="full-width"
                  >
                    <ElOption
                      v-for="item in selectableMaterialTypes"
                      :key="item.id"
                      :label="`${item.pathName} (${item.codePrefix || item.code})${item.disabled ? '（已停用）' : ''}`"
                      :value="item.id"
                    >
                      <div class="unit-option">
                        <span>{{ item.pathName }}</span>
                        <ElTag v-if="item.codePrefix || item.code" size="small" type="primary" effect="plain">
                          {{ item.codePrefix || item.code }}-
                        </ElTag>
                      </div>
                    </ElOption>
                  </ElSelect>
                </ElFormItem>

                <ElFormItem label="物料编号" prop="code">
                  <ElInput
                    v-if="isCreate"
                    :model-value="previewCode"
                    disabled
                    :placeholder="
                      fields.materialTypeId
                        ? (loadingPreviewCode ? '正在计算编号...' : '保存时由后台自动生成')
                        : '选择物料种类后由后台自动生成'
                    "
                  />
                  <ElInput v-else :model-value="fields.code" disabled />
                  <div v-if="isCreate" class="code-prefix-hint">
                    <template v-if="previewCode">
                      新增序号由后台自动生成，预计编号：<code>{{ previewCode }}</code>
                    </template>
                    <template v-else>
                      新增序号由后台按所选种类自动生成
                    </template>
                  </div>
                </ElFormItem>
              </div>

              <div class="image-panel">
                <div class="image-box" :class="{ 'is-readonly': props.readonly }" v-loading="uploadingImage" @click="!props.readonly && triggerImagePicker()">
                  <img v-if="imageUrl" :src="imageUrl" alt="物料图片" class="image-preview" />
                  <div v-else class="image-placeholder">
                    <Picture class="placeholder-icon" />
                    <span>图片</span>
                    <small v-if="!props.readonly">点击上传</small>
                  </div>
                </div>
                <input
                  v-if="!props.readonly"
                  ref="fileInputRef"
                  type="file"
                  accept="image/png,image/jpeg,image/gif,image/webp,image/bmp"
                  class="hidden-file-input"
                  @change="onImageFileChange"
                />
                <div v-if="!props.readonly" class="image-actions">
                  <ElButton size="small" :icon="Upload" :loading="uploadingImage" @click="triggerImagePicker">
                    {{ imageUrl ? '更换' : '上传图片' }}
                  </ElButton>
                  <ElButton v-if="imageUrl" size="small" type="danger" plain :icon="Delete" @click="clearImage">
                    清除
                  </ElButton>
                </div>
              </div>
            </div>

            <fieldset v-if="isFabric" class="purchase-group">
              <legend>面料属性</legend>
              <ElFormItem label="描述(织法 供应商编号)" prop="description" label-width="148px" class="attr-full-row">
                <ElInput
                  v-model="fields.description"
                  maxlength="255"
                  placeholder="输入织法、供应商编号等描述"
                />
              </ElFormItem>
              <div class="purchase-grid">
                <ElFormItem label="边到边门幅" prop="edgeToEdgeWidth">
                  <ElInput v-model="fields.edgeToEdgeWidth" maxlength="100" placeholder="输入边到边门幅" />
                </ElFormItem>
                <ElFormItem label="可裁门幅" prop="cuttableWidth">
                  <ElInput v-model="fields.cuttableWidth" maxlength="100" placeholder="输入可裁门幅" />
                </ElFormItem>
                <ElFormItem label="成份" prop="composition">
                  <ElInput v-model="fields.composition" maxlength="255" placeholder="输入成份，如 100%棉" />
                </ElFormItem>
                <ElFormItem label="克重" prop="gramWeight">
                  <ElInput v-model="fields.gramWeight" maxlength="100" placeholder="输入克重，如 260g/m²" />
                </ElFormItem>
              </div>
            </fieldset>

            <fieldset v-else class="purchase-group">
              <legend>辅料属性</legend>
              <ElFormItem label="规格" prop="specification" class="attr-full-row">
                <ElInput v-model="fields.specification" maxlength="255" placeholder="输入辅料规格" />
                <div class="code-prefix-hint">注：辅料的长度和颜色是可变的</div>
              </ElFormItem>
              <div v-if="isZipper" class="purchase-grid">
                <ElFormItem label="品牌" prop="zipperBrand">
                  <ElSelect
                    v-model="fields.zipperBrand"
                    placeholder="请选择拉链品牌"
                    filterable
                    clearable
                    class="full-width"
                  >
                    <ElOption
                      v-for="brand in zipperBrandOptions"
                      :key="brand"
                      :label="brand"
                      :value="brand"
                    />
                  </ElSelect>
                </ElFormItem>
                <ElFormItem label="材质" prop="zipperMaterial">
                  <ElSelect
                    v-model="fields.zipperMaterial"
                    placeholder="请选择拉链材质"
                    clearable
                    class="full-width"
                  >
                    <ElOption
                      v-for="material in zipperMaterialOptions"
                      :key="material"
                      :label="material"
                      :value="material"
                    />
                  </ElSelect>
                </ElFormItem>
              </div>
            </fieldset>

            <fieldset class="purchase-group">
              <legend>单位与计划配置</legend>
              <div class="purchase-grid">
                <ElFormItem label="物料清单单位" prop="bomUnitId">
                  <ElSelect
                    v-model="fields.bomUnitId"
                    placeholder="请选择物料清单单位"
                    filterable
                    clearable
                    :value-on-clear="null"
                    class="full-width"
                  >
                    <ElOption
                      v-for="unit in selectableUnits(fields.bomUnitId)"
                      :key="unit.id"
                      :label="formatUnitOptionLabel(unit)"
                      :value="unit.id"
                    >
                      <div class="unit-option">
                        <span>{{ formatUnitOptionLabel(unit) }}</span>
                        <ElTag v-if="unit.unitTypeLabel" size="small" type="info" effect="plain">
                          {{ unit.unitTypeLabel }}
                        </ElTag>
                      </div>
                    </ElOption>
                  </ElSelect>
                </ElFormItem>

                <ElFormItem label="采购单位" prop="purchaseUnitId">
                  <ElSelect
                    v-model="fields.purchaseUnitId"
                    placeholder="请选择采购单位"
                    filterable
                    clearable
                    :value-on-clear="null"
                    class="full-width"
                  >
                    <ElOption
                      v-for="unit in selectableUnits(fields.purchaseUnitId)"
                      :key="unit.id"
                      :label="formatUnitOptionLabel(unit)"
                      :value="unit.id"
                    >
                      <div class="unit-option">
                        <span>{{ formatUnitOptionLabel(unit) }}</span>
                        <ElTag v-if="unit.unitTypeLabel" size="small" type="info" effect="plain">
                          {{ unit.unitTypeLabel }}
                        </ElTag>
                      </div>
                    </ElOption>
                  </ElSelect>
                </ElFormItem>

                <ElFormItem label="库存单位" prop="inventoryUnitId">
                  <ElSelect
                    v-model="fields.inventoryUnitId"
                    placeholder="请选择库存单位"
                    filterable
                    clearable
                    :value-on-clear="null"
                    class="full-width"
                  >
                    <ElOption
                      v-for="unit in selectableUnits(fields.inventoryUnitId)"
                      :key="unit.id"
                      :label="formatUnitOptionLabel(unit)"
                      :value="unit.id"
                    >
                      <div class="unit-option">
                        <span>{{ formatUnitOptionLabel(unit) }}</span>
                        <ElTag v-if="unit.unitTypeLabel" size="small" type="info" effect="plain">
                          {{ unit.unitTypeLabel }}
                        </ElTag>
                      </div>
                    </ElOption>
                  </ElSelect>
                </ElFormItem>

                <ElFormItem label="计划等级" prop="planningLevel">
                  <ElSelect
                    v-model="fields.planningLevel"
                    placeholder="请选择计划等级"
                    class="full-width"
                  >
                    <ElOption
                      v-for="item in planningLevelOptions"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </div>
            </fieldset>

            <fieldset class="purchase-group">
              <legend>采购相关信息</legend>
              <div class="purchase-grid">
                <ElFormItem label="一次收货" prop="oneTimeReceipt">
                  <ElCheckbox v-model="fields.oneTimeReceipt">启用一次收货</ElCheckbox>
                </ElFormItem>

                <ElFormItem label="少收百分比" prop="underReceiptPercent">
                  <ElInputNumber
                    v-model="fields.underReceiptPercent"
                    :min="0"
                    :max="100"
                    :precision="2"
                    controls-position="right"
                    placeholder="0 ~ 100"
                    class="full-width"
                  />
                </ElFormItem>

                <ElFormItem label="超收百分比" prop="overReceiptPercent">
                  <ElInputNumber
                    v-model="fields.overReceiptPercent"
                    :min="0"
                    :max="100"
                    :precision="2"
                    controls-position="right"
                    placeholder="0 ~ 100"
                    class="full-width"
                  />
                </ElFormItem>
              </div>
            </fieldset>

            <div class="detail-desc-block">
              <label class="detail-desc-label">详述</label>
              <ElInput
                v-model="fields.detailDescription"
                type="textarea"
                :rows="4"
                maxlength="4000"
                show-word-limit
                placeholder="输入物料详细说明"
              />
            </div>
      </ElForm>
    </div>

    <template #footer>
      <div class="dialog-footer-bar">
        <div class="audit-meta">
          <span>经办人：{{ updatedBy || '—' }}</span>
          <span>最后修改日期：{{ formatDateTime(updatedAt) }}</span>
        </div>
        <div class="footer-buttons">
          <ElButton v-if="!props.readonly" type="primary" :icon="Check" :loading="saving" @click="submit">确定</ElButton>
          <ElButton :icon="Close" :disabled="saving" @click="open = false">{{ props.readonly ? '关闭' : '取消' }}</ElButton>
        </div>
      </div>
    </template>
  </ElDialog>
</template>

<style scoped>
.feedback {
  margin-bottom: 12px;
}

.full-width {
  width: 100%;
}

.general-top {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 210px;
  gap: 18px;
  align-items: start;
}

.general-fields :deep(.el-form-item) {
  margin-bottom: 12px;
}

.unit-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
}

.code-prefix-hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.4;
  color: var(--el-text-color-secondary);
}

.code-prefix-hint code {
  padding: 0 5px;
  border-radius: 3px;
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}

.image-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.image-box {
  height: 156px;
  border: 1px solid var(--el-border-color);
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.2s ease;
}

.image-box:hover:not(.is-readonly) {
  border-color: var(--el-color-primary);
}

.image-box.is-readonly {
  cursor: default;
}

.image-preview {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.image-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: var(--el-text-color-secondary);
  font-size: 14px;
}

.image-placeholder small {
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}

.placeholder-icon {
  width: 28px;
  height: 28px;
}

.hidden-file-input {
  display: none;
}

.image-actions {
  display: flex;
  justify-content: center;
  gap: 8px;
}

.purchase-group {
  margin: 8px 0 14px;
  padding: 12px 14px 4px;
  border: 1px solid var(--el-border-color-light);
  border-radius: 6px;
}

.purchase-group legend {
  padding: 0 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.purchase-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px 20px;
}

.purchase-grid :deep(.el-form-item) {
  margin-bottom: 10px;
}

.attr-full-row {
  margin-bottom: 10px;
}

.detail-desc-block {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.detail-desc-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--el-text-color-regular);
}

.dialog-footer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.audit-meta {
  display: flex;
  gap: 16px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  flex-wrap: wrap;
}

.footer-buttons {
  display: flex;
  gap: 8px;
  margin-left: auto;
}

@media (max-width: 680px) {
  .general-top,
  .purchase-grid {
    grid-template-columns: 1fr;
  }

  .image-box {
    height: 180px;
  }
}
</style>
