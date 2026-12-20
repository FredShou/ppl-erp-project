<script setup lang="ts">
import { computed, onActivated, onBeforeUnmount, onDeactivated, onMounted, ref } from 'vue'
import {
  ElButton,
  ElCheckbox,
  ElDialog,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
} from 'element-plus'
import {
  ArrowDown,
  ArrowUp,
  Brush,
  CopyDocument,
  DocumentCopy,
  Edit,
  Grid,
  Minus,
  MoreFilled,
  Picture,
  Plus,
  Refresh,
  ZoomIn,
} from '@element-plus/icons-vue'
import { sampleOrdersApi } from '../../api/sampleOrders'
import type { SampleOrderImageUploadResult } from '../../api/sampleOrders'
import { imageTypeOptions } from './sampleOrderModel'
import type { SampleOrderImageItem } from './sampleOrderModel'

const props = defineProps<{
  orderNo: string
  styleNo: string
  items: SampleOrderImageItem[]
}>()

const activeId = ref<string | null>(null)
const uploading = ref(false)
const viewMode = ref<'table' | 'grid'>('table')

const fileInputRef = ref<HTMLInputElement>()
const replaceInputRef = ref<HTMLInputElement>()

const editDialogOpen = ref(false)
const editForm = ref({
  id: '',
  name: '',
  remark: '',
  imageType: '<Undefined>',
  description: '',
  isDefault: false,
})

const libraryDialogOpen = ref(false)
const libraryLoading = ref(false)
const libraryItems = ref<SampleOrderImageUploadResult[]>([])

const previewOpen = ref(false)
const previewItem = ref<SampleOrderImageItem | null>(null)

const activeIndex = computed(() =>
  activeId.value ? props.items.findIndex((item) => item.id === activeId.value) : -1,
)

const activeItem = computed(() =>
  activeIndex.value >= 0 ? props.items[activeIndex.value] : null,
)

function buildDefaultName(seq: number, fallbackFilename?: string): string {
  const prefix = props.styleNo.trim() || props.orderNo.trim()
  if (prefix) {
    return `${prefix}-${seq}`
  }
  if (fallbackFilename) {
    const dot = fallbackFilename.lastIndexOf('.')
    return dot > 0 ? fallbackFilename.slice(0, dot) : fallbackFilename
  }
  return `IMG-${seq}`
}

function appendUploadedImage(uploaded: SampleOrderImageUploadResult, customName?: string) {
  const nextSeq = props.items.length + 1
  const name = customName?.trim() || buildDefaultName(nextSeq, uploaded.originalFilename)
  const item: SampleOrderImageItem = {
    id: `img-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    isDefault: props.items.length === 0,
    name,
    remark: '',
    objectKey: uploaded.objectKey,
    url: uploaded.url,
    imageType: '<Undefined>',
    description: name,
    selected: false,
    originalFilename: uploaded.originalFilename,
    size: uploaded.size,
  }
  props.items.push(item)
  activeId.value = item.id
}

async function uploadFiles(files: File[]) {
  const imageFiles = files.filter((file) => file.type.startsWith('image/') || /\.(png|jpe?g|gif|webp|bmp)$/i.test(file.name))
  if (!imageFiles.length) {
    ElMessage.warning('请选择 PNG、JPG、GIF、WEBP 或 BMP 格式的图片文件')
    return
  }
  uploading.value = true
  try {
    for (const file of imageFiles) {
      const uploaded = await sampleOrdersApi.uploadImage(file, props.orderNo, props.styleNo)
      appendUploadedImage(uploaded)
    }
    ElMessage.success(imageFiles.length === 1 ? '图片已上传至 MinIO' : `已上传 ${imageFiles.length} 张图片至 MinIO`)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '图片上传失败')
  } finally {
    uploading.value = false
  }
}

function triggerFilePick() {
  fileInputRef.value?.click()
}

async function onFileInputChange(event: Event) {
  const input = event.target as HTMLInputElement
  const files = input.files ? Array.from(input.files) : []
  input.value = ''
  if (files.length) {
    await uploadFiles(files)
  }
}

function triggerReplacePick() {
  if (!activeItem.value) {
    ElMessage.warning('请先选择要替换的图片行')
    return
  }
  replaceInputRef.value?.click()
}

async function safeDeleteMinioObject(objectKey: string, excludeId?: string) {
  if (!objectKey) return
  const stillReferenced = props.items.some((item) => item.id !== excludeId && item.objectKey === objectKey)
  if (stillReferenced) return
  try {
    await sampleOrdersApi.deleteImage(objectKey)
  } catch {
    // 忽略对象已不存在时的删除异常
  }
}

async function onReplaceInputChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  const target = activeItem.value
  if (!file || !target) return

  uploading.value = true
  try {
    const oldKey = target.objectKey
    const uploaded = await sampleOrdersApi.uploadImage(file, props.orderNo, props.styleNo)
    target.objectKey = uploaded.objectKey
    target.url = uploaded.url
    target.originalFilename = uploaded.originalFilename
    target.size = uploaded.size
    await safeDeleteMinioObject(oldKey, target.id)
    ElMessage.success('图片已替换并保存至 MinIO')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '替换图片失败')
  } finally {
    uploading.value = false
  }
}

async function pasteFromClipboard() {
  if (!navigator.clipboard?.read) {
    ElMessage.info('请直接按 Ctrl+V / Cmd+V 粘贴剪贴板中的图片')
    return
  }
  try {
    const clipboardItems = await navigator.clipboard.read()
    const files: File[] = []
    for (const item of clipboardItems) {
      const imageType = item.types.find((type) => type.startsWith('image/'))
      if (imageType) {
        const blob = await item.getType(imageType)
        const ext = imageType.split('/')[1]?.replace('jpeg', 'jpg') || 'png'
        files.push(new File([blob], `paste-${Date.now()}.${ext}`, { type: imageType }))
      }
    }
    if (!files.length) {
      ElMessage.warning('剪贴板中没有图片')
      return
    }
    await uploadFiles(files)
  } catch {
    ElMessage.info('无法读取剪贴板权限，请直接按 Ctrl+V / Cmd+V 粘贴图片')
  }
}

const panelRef = ref<HTMLElement | null>(null)
let pasteListenerBound = false

function bindPasteListener() {
  if (pasteListenerBound) return
  window.addEventListener('paste', onWindowPaste)
  pasteListenerBound = true
}

function unbindPasteListener() {
  if (!pasteListenerBound) return
  window.removeEventListener('paste', onWindowPaste)
  pasteListenerBound = false
}

async function onWindowPaste(event: ClipboardEvent) {
  if (!panelRef.value || panelRef.value.offsetParent === null) {
    return
  }
  const target = event.target as HTMLElement | null
  if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable)) {
    return
  }
  const items = event.clipboardData?.items
  if (!items) return
  const files: File[] = []
  for (const item of Array.from(items)) {
    if (item.type.startsWith('image/')) {
      const file = item.getAsFile()
      if (file) files.push(file)
    }
  }
  if (files.length) {
    event.preventDefault()
    await uploadFiles(files)
  }
}

onMounted(() => {
  bindPasteListener()
})

onActivated(() => {
  bindPasteListener()
})

onDeactivated(() => {
  unbindPasteListener()
})

onBeforeUnmount(() => {
  unbindPasteListener()
})

async function openLibraryDialog() {
  libraryDialogOpen.value = true
  libraryLoading.value = true
  try {
    libraryItems.value = await sampleOrdersApi.imageLibrary()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载图片库失败')
  } finally {
    libraryLoading.value = false
  }
}

function selectFromLibrary(entry: SampleOrderImageUploadResult) {
  appendUploadedImage(entry)
  libraryDialogOpen.value = false
  ElMessage.success('已从 MinIO 图片库添加图片')
}

function toggleDefault(row: SampleOrderImageItem, checked: boolean) {
  if (checked) {
    props.items.forEach((item) => {
      item.isDefault = item.id === row.id
    })
  } else {
    row.isDefault = false
  }
}

function openEditDialog(row?: SampleOrderImageItem) {
  const target = row ?? activeItem.value
  if (!target) {
    ElMessage.warning('请先选择一条图片记录')
    return
  }
  activeId.value = target.id
  editForm.value = {
    id: target.id,
    name: target.name,
    remark: target.remark,
    imageType: target.imageType || '<Undefined>',
    description: target.description,
    isDefault: target.isDefault,
  }
  editDialogOpen.value = true
}

function submitEditDialog() {
  const target = props.items.find((item) => item.id === editForm.value.id)
  if (!target) {
    editDialogOpen.value = false
    return
  }
  target.name = editForm.value.name.trim() || target.name
  target.remark = editForm.value.remark.trim()
  target.imageType = editForm.value.imageType || '<Undefined>'
  target.description = editForm.value.description.trim()
  toggleDefault(target, editForm.value.isDefault)
  editDialogOpen.value = false
}

async function deleteSelected() {
  const checkedRows = props.items.filter((item) => item.selected)
  const targets = checkedRows.length ? checkedRows : activeItem.value ? [activeItem.value] : []
  if (!targets.length) {
    ElMessage.warning('请先选择要删除的图片')
    return
  }
  const targetIds = new Set(targets.map((item) => item.id))
  const removedKeys = targets.map((item) => item.objectKey)
  for (let i = props.items.length - 1; i >= 0; i--) {
    if (targetIds.has(props.items[i].id)) {
      props.items.splice(i, 1)
    }
  }
  if (activeId.value && targetIds.has(activeId.value)) {
    activeId.value = props.items[0]?.id ?? null
  }
  if (props.items.length && !props.items.some((item) => item.isDefault)) {
    props.items[0].isDefault = true
  }
  for (const key of new Set(removedKeys)) {
    await safeDeleteMinioObject(key)
  }
  ElMessage.success('已删除所选图片')
}

async function clearAll() {
  if (!props.items.length) return
  try {
    await ElMessageBox.confirm('确定要清除当前样板单的全部图片并从 MinIO 删除吗？', '清除确认', {
      type: 'warning',
      confirmButtonText: '清除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  const keys = Array.from(new Set(props.items.map((item) => item.objectKey)))
  props.items.splice(0, props.items.length)
  activeId.value = null
  for (const key of keys) {
    await safeDeleteMinioObject(key)
  }
  ElMessage.success('已清除全部图片')
}

function copySelected() {
  const source = activeItem.value
  if (!source) {
    ElMessage.warning('请先选择要复制的图片记录')
    return
  }
  const nextSeq = props.items.length + 1
  const newName = buildDefaultName(nextSeq, source.originalFilename)
  const cloned: SampleOrderImageItem = {
    ...source,
    id: `img-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    isDefault: false,
    selected: false,
    name: newName,
    description: newName,
  }
  props.items.splice(activeIndex.value + 1, 0, cloned)
  activeId.value = cloned.id
}

function moveUp() {
  const idx = activeIndex.value
  if (idx <= 0) return
  const [item] = props.items.splice(idx, 1)
  props.items.splice(idx - 1, 0, item)
}

function moveDown() {
  const idx = activeIndex.value
  if (idx < 0 || idx >= props.items.length - 1) return
  const [item] = props.items.splice(idx, 1)
  props.items.splice(idx + 1, 0, item)
}

function openPreview(row?: SampleOrderImageItem) {
  const target = row ?? activeItem.value
  if (!target) {
    ElMessage.warning('请先选择要查看的图片')
    return
  }
  previewItem.value = target
  previewOpen.value = true
}

function handleOtherCommand(cmd: string) {
  if (cmd === 'select-all') {
    props.items.forEach((item) => {
      item.selected = true
    })
  } else if (cmd === 'unselect-all') {
    props.items.forEach((item) => {
      item.selected = false
    })
  } else if (cmd === 'download') {
    const target = activeItem.value
    if (!target) {
      ElMessage.warning('请先选择要下载的图片')
      return
    }
    const link = document.createElement('a')
    link.href = target.url
    link.download = target.originalFilename || `${target.name}.png`
    link.click()
  }
}

function formatFileSize(bytes?: number): string {
  if (!bytes) return ''
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}
</script>

<template>
  <div ref="panelRef" class="image-panel">
    <input
      ref="fileInputRef"
      type="file"
      accept="image/png,image/jpeg,image/gif,image/webp,image/bmp"
      multiple
      class="sr-only-input"
      @change="onFileInputChange"
    />
    <input
      ref="replaceInputRef"
      type="file"
      accept="image/png,image/jpeg,image/gif,image/webp,image/bmp"
      class="sr-only-input"
      @change="onReplaceInputChange"
    />

    <div class="image-toolbar" role="toolbar" aria-label="样板单图片操作栏">
      <div class="toolbar-group">
        <ElButton size="small" text class="btn-add" :icon="Plus" @click="openLibraryDialog">
          图片库
        </ElButton>
        <ElButton size="small" text class="btn-add" :icon="Plus" :loading="uploading" @click="triggerFilePick">
          图片文件
        </ElButton>
        <ElButton size="small" text :icon="DocumentCopy" :disabled="uploading" @click="pasteFromClipboard">
          粘贴
        </ElButton>
        <ElButton size="small" text class="btn-edit" :icon="Edit" @click="openEditDialog()">
          修改
        </ElButton>
        <ElButton size="small" text class="btn-replace" :icon="Refresh" :disabled="uploading" @click="triggerReplacePick">
          替换
        </ElButton>
        <ElButton size="small" text class="btn-delete" :icon="Minus" @click="deleteSelected">
          删除
        </ElButton>
        <ElButton size="small" text :icon="Brush" :disabled="!items.length" @click="clearAll">
          清除
        </ElButton>
        <ElDropdown trigger="click" @command="(cmd) => cmd === 'copy' && copySelected()">
          <ElButton size="small" text :icon="CopyDocument">
            复制
            <ArrowDown class="btn-caret" aria-hidden="true" />
          </ElButton>
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem command="copy">复制选中图片行</ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
        <ElDropdown trigger="click" @command="(cmd) => (viewMode = cmd)">
          <ElButton size="small" text :icon="Grid">
            视图
            <ArrowDown class="btn-caret" aria-hidden="true" />
          </ElButton>
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem command="table">表格视图</ElDropdownItem>
              <ElDropdownItem command="grid">缩略图视图</ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
        <ElDropdown trigger="click" @command="handleOtherCommand">
          <ElButton size="small" text :icon="MoreFilled">
            其它
            <ArrowDown class="btn-caret" aria-hidden="true" />
          </ElButton>
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem command="download">下载当前原图</ElDropdownItem>
              <ElDropdownItem command="select-all">全选</ElDropdownItem>
              <ElDropdownItem command="unselect-all">取消全选</ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
      </div>

      <div class="toolbar-right">
        <span class="toolbar-divider" aria-hidden="true" />
        <ElButton size="small" text :icon="ZoomIn" :disabled="!activeItem" @click="openPreview()">
          视图
        </ElButton>
        <ElButton size="small" text :icon="ArrowUp" :disabled="activeIndex <= 0" @click="moveUp">
          上移
        </ElButton>
        <ElButton
          size="small"
          text
          :icon="ArrowDown"
          :disabled="activeIndex < 0 || activeIndex >= items.length - 1"
          @click="moveDown"
        >
          下移
        </ElButton>
      </div>
    </div>

    <div v-if="viewMode === 'table'" class="image-table-wrap">
      <table class="image-table">
        <thead>
          <tr>
            <th class="col-default">默认</th>
            <th class="col-name">名称</th>
            <th class="col-remark">备注</th>
            <th class="col-preview">图片</th>
            <th class="col-type">图片类型</th>
            <th class="col-desc">图片描述</th>
            <th class="col-select">选择</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="row in items"
            :key="row.id"
            :class="{ 'is-selected': row.id === activeId }"
            @click="activeId = row.id"
            @dblclick="openEditDialog(row)"
          >
            <td class="col-default" @click.stop>
              <ElCheckbox
                :model-value="row.isDefault"
                @change="(val) => toggleDefault(row, Boolean(val))"
              />
            </td>
            <td class="col-name" :title="row.name">{{ row.name }}</td>
            <td class="col-remark" :title="row.remark">{{ row.remark }}</td>
            <td class="col-preview">
              <div class="thumb-box" @dblclick.stop="openPreview(row)">
                <img :src="row.url" :alt="row.name" class="thumb-img" />
              </div>
            </td>
            <td class="col-type">{{ row.imageType || '<Undefined>' }}</td>
            <td class="col-desc" :title="row.description">{{ row.description }}</td>
            <td class="col-select" @click.stop>
              <ElCheckbox v-model="row.selected" />
            </td>
          </tr>
        </tbody>
      </table>

      <div v-if="!items.length" class="empty-hint">
        <ElEmpty description="暂无样板单图片，可点击「图片文件」上传到 MinIO，或直接 Ctrl+V 粘贴图片" :image-size="64">
          <ElButton size="small" type="primary" :icon="Picture" :loading="uploading" @click="triggerFilePick">
            上传图片文件
          </ElButton>
        </ElEmpty>
      </div>
    </div>

    <div v-else class="image-grid-wrap">
      <div v-if="!items.length" class="empty-hint">
        <ElEmpty description="暂无样板单图片" :image-size="64" />
      </div>
      <div v-else class="image-grid">
        <div
          v-for="row in items"
          :key="row.id"
          class="image-card"
          :class="{ 'is-selected': row.id === activeId }"
          @click="activeId = row.id"
          @dblclick="openPreview(row)"
        >
          <div class="card-thumb">
            <img :src="row.url" :alt="row.name" />
          </div>
          <div class="card-meta">
            <div class="card-title">
              <span>{{ row.name }}</span>
              <span v-if="row.isDefault" class="default-tag">默认</span>
            </div>
            <div class="card-sub">{{ row.imageType || '<Undefined>' }}</div>
          </div>
        </div>
      </div>
    </div>

    <ElDialog v-model="editDialogOpen" title="修改图片信息" width="460px" destroy-on-close>
      <ElForm label-width="84px" size="small">
        <ElFormItem label="名称">
          <ElInput v-model="editForm.name" placeholder="请输入图片名称" />
        </ElFormItem>
        <ElFormItem label="图片类型">
          <ElSelect v-model="editForm.imageType" filterable allow-create default-first-option style="width: 100%">
            <ElOption v-for="opt in imageTypeOptions" :key="opt" :label="opt" :value="opt" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="图片描述">
          <ElInput v-model="editForm.description" placeholder="请输入图片描述" />
        </ElFormItem>
        <ElFormItem label="备注">
          <ElInput v-model="editForm.remark" type="textarea" :rows="2" placeholder="可选备注" />
        </ElFormItem>
        <ElFormItem label="默认图片">
          <ElCheckbox v-model="editForm.isDefault">设为默认图片</ElCheckbox>
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton size="small" @click="editDialogOpen = false">取消</ElButton>
        <ElButton size="small" type="primary" @click="submitEditDialog">确定</ElButton>
      </template>
    </ElDialog>

    <ElDialog v-model="libraryDialogOpen" title="MinIO 图片库" width="760px" destroy-on-close>
      <div v-if="libraryLoading" class="library-state">正在加载 MinIO 图片库...</div>
      <div v-else-if="!libraryItems.length" class="library-state">
        <ElEmpty description="MinIO 中暂无历史样板单图片" :image-size="60" />
      </div>
      <div v-else class="library-grid">
        <button
          v-for="entry in libraryItems"
          :key="entry.objectKey"
          type="button"
          class="library-card"
          @click="selectFromLibrary(entry)"
        >
          <div class="library-thumb">
            <img :src="entry.url" :alt="entry.originalFilename" />
          </div>
          <div class="library-name" :title="entry.objectKey">{{ entry.originalFilename }}</div>
          <div class="library-size">{{ formatFileSize(entry.size) }}</div>
        </button>
      </div>
    </ElDialog>

    <ElDialog
      v-model="previewOpen"
      :title="previewItem ? `图片预览 - ${previewItem.name}` : '图片预览'"
      width="720px"
      destroy-on-close
    >
      <div v-if="previewItem" class="preview-stage">
        <img :src="previewItem.url" :alt="previewItem.name" class="preview-img" />
        <div class="preview-caption">
          <span>对象路径：{{ previewItem.objectKey }}</span>
          <span v-if="previewItem.size">大小：{{ formatFileSize(previewItem.size) }}</span>
        </div>
      </div>
    </ElDialog>
  </div>
</template>

<style scoped>
.image-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  background: #fff;
}

.sr-only-input {
  display: none;
}

.image-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px;
  padding: 5px 10px;
  border-bottom: 1px solid #dce3ee;
  background: #f5f8fc;
}

.toolbar-group {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 1px;
}

.toolbar-right {
  display: inline-flex;
  align-items: center;
  gap: 1px;
  margin-left: auto;
}

.toolbar-divider {
  width: 1px;
  height: 18px;
  margin: 0 5px;
  background: #d3dce9;
}

.btn-caret {
  width: 11px;
  height: 11px;
  margin-left: 3px;
}

.btn-add :deep(.el-icon) { color: #16a34a; }
.btn-edit :deep(.el-icon) { color: #2563eb; }
.btn-replace :deep(.el-icon) { color: #0284c7; }
.btn-delete :deep(.el-icon) { color: #dc2626; }

.image-table-wrap {
  flex: 1;
  min-height: 0;
  overflow: auto;
  background: #fff;
}

.image-table {
  width: 100%;
  min-width: 820px;
  border-collapse: collapse;
  table-layout: fixed;
  font-size: 13px;
}

.image-table th {
  position: sticky;
  top: 0;
  z-index: 1;
  height: 28px;
  padding: 0 8px;
  border-right: 1px solid #d5dfec;
  border-bottom: 1px solid #c7d4e6;
  background: #f1f5fb;
  color: #263951;
  font-weight: 600;
  text-align: center;
  white-space: nowrap;
}

.image-table td {
  height: 120px;
  padding: 6px 10px;
  border-right: 1px solid #e2e8f1;
  border-bottom: 1px solid #e2e8f1;
  color: #18263c;
  vertical-align: middle;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.image-table tbody tr {
  cursor: pointer;
}

.image-table tbody tr:hover {
  background: #f6f9ff;
}

.image-table tbody tr.is-selected {
  background: #eaf3ff;
  outline: 1px solid #16a34a;
  outline-offset: -1px;
}

.col-default { width: 54px; text-align: center; }
.col-name { width: 128px; }
.col-remark { width: 200px; }
.col-preview { width: 220px; text-align: center; }
.col-type { width: 120px; }
.col-desc { width: 140px; }
.col-select { width: 56px; text-align: center; }

.thumb-box {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 104px;
}

.thumb-img {
  max-width: 100%;
  max-height: 104px;
  object-fit: contain;
  border-radius: 4px;
}

.empty-hint {
  display: grid;
  place-items: center;
  padding: 40px 16px;
}

.image-grid-wrap {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 14px;
  background: #f8fafd;
}

.image-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 12px;
}

.image-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid #dce3ee;
  border-radius: 8px;
  background: #fff;
  cursor: pointer;
}

.image-card.is-selected {
  border-color: #245bda;
  box-shadow: 0 0 0 2px rgba(36, 91, 218, 0.16);
}

.card-thumb {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 140px;
  padding: 8px;
  background: #fcfdff;
}

.card-thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.card-meta {
  padding: 8px 10px;
  border-top: 1px solid #eef2f7;
}

.card-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  color: #18263c;
  font-size: 13px;
  font-weight: 600;
}

.default-tag {
  padding: 1px 6px;
  border-radius: 4px;
  background: #e6effe;
  color: #1c4cc2;
  font-size: 11px;
}

.card-sub {
  margin-top: 2px;
  color: #64748b;
  font-size: 12px;
}

.library-state {
  padding: 28px 0;
  color: #64748b;
  text-align: center;
}

.library-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 10px;
  max-height: 420px;
  overflow: auto;
}

.library-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 8px;
  border: 1px solid #dce3ee;
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  text-align: center;
}

.library-card:hover {
  border-color: #245bda;
  background: #f5f9ff;
}

.library-thumb {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100px;
}

.library-thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.library-name {
  width: 100%;
  margin-top: 6px;
  overflow: hidden;
  color: #18263c;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.library-size {
  margin-top: 2px;
  color: #64748b;
  font-size: 11px;
}

.preview-stage {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}

.preview-img {
  max-width: 100%;
  max-height: 65vh;
  object-fit: contain;
  border: 1px solid #e2e8f1;
  border-radius: 6px;
}

.preview-caption {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 16px;
  color: #64748b;
  font-size: 12px;
}
</style>
