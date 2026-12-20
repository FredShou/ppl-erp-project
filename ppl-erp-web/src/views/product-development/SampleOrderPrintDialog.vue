<script setup lang="ts">
import { computed, nextTick, reactive, ref, watch } from 'vue'
import {
  ElButton,
  ElCheckbox,
  ElDialog,
  ElMessage,
  ElOption,
  ElSelect,
  ElTooltip,
} from 'element-plus'
import {
  Download,
  Printer,
  RefreshRight,
  View,
  ZoomIn,
  ZoomOut,
} from '@element-plus/icons-vue'
import type { MaterialDetail } from '../../api/materials'
import { sampleOrdersApi } from '../../api/sampleOrders'
import SampleOrderPrintSheet from './SampleOrderPrintSheet.vue'
import {
  buildStandalonePrintHtml,
  COMPANY_TITLE_PRESETS,
  createDefaultPrintOptions,
  getPrintDocumentTitle,
  loadSavedPrintOptions,
  PRINT_FONT_OPTIONS,
  savePrintOptions,
} from './sampleOrderPrint'
import type { SampleOrderPrintOptions, SampleOrderPrintSource } from './sampleOrderPrint'

const props = defineProps<{
  modelValue: boolean
  source: SampleOrderPrintSource | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (val: boolean) => emit('update:modelValue', val),
})

const options = reactive<SampleOrderPrintOptions>(loadSavedPrintOptions())
const sheetCompRef = ref<InstanceType<typeof SampleOrderPrintSheet>>()
const zoom = ref(0.82)
const totalPages = ref(1)
const enriching = ref(false)
const printing = ref(false)

const materialMap = reactive<Record<string, MaterialDetail>>({})
const resolvedCustomerLabel = ref('')
const resolvedSampleTypeLabel = ref('')

const effectiveSource = computed<SampleOrderPrintSource | null>(() => {
  if (!props.source) return null
  return {
    ...props.source,
    customerLabel: props.source.customerLabel?.trim() || resolvedCustomerLabel.value || props.source.form.customer,
    sampleTypeLabel:
      props.source.sampleTypeLabel?.trim() || resolvedSampleTypeLabel.value || props.source.form.sampleType,
  }
})

const companyOptions = computed(() => {
  const list = [...COMPANY_TITLE_PRESETS]
  if (options.companyTitle.trim() && !list.includes(options.companyTitle.trim())) {
    list.unshift(options.companyTitle.trim())
  }
  return list
})

const zoomPercent = computed(() => `${Math.round(zoom.value * 100)}%`)

const dialogTitle = computed(() => {
  const orderNo = props.source?.form.sampleOrderNo?.trim()
  return orderNo ? `打样通知单(竖打) - ${orderNo}` : '打样通知单(竖打)'
})

watch(
  () => ({ ...options }),
  (val) => {
    savePrintOptions(val)
  },
  { deep: true },
)

watch(
  () => [props.modelValue, props.source] as const,
  ([open, source]) => {
    if (open && source) {
      void enrichPrintSource(source)
    }
  },
  { immediate: true },
)

async function enrichPrintSource(source: SampleOrderPrintSource) {
  enriching.value = true
  resolvedCustomerLabel.value = source.customerLabel?.trim() || ''
  resolvedSampleTypeLabel.value = source.sampleTypeLabel?.trim() || ''

  const tasks: Promise<void>[] = []

  // Enrich BOM materials for composition / gramWeight / width
  const seenIds = new Set<number>()
  const seenCodes = new Set<string>()
  for (const item of source.bomItems) {
    if (item.materialId != null && !materialMap[`id:${item.materialId}`] && !seenIds.has(item.materialId)) {
      seenIds.add(item.materialId)
      const id = item.materialId
      tasks.push(
        sampleOrdersApi
          .materialDetail(id)
          .then((detail) => {
            materialMap[`id:${id}`] = detail
            if (detail.code?.trim()) {
              materialMap[`code:${detail.code.trim()}`] = detail
            }
          })
          .catch(() => {
            // Fall back to BOM item fields
          }),
      )
    } else if (
      item.materialId == null &&
      item.materialNo?.trim() &&
      !materialMap[`code:${item.materialNo.trim()}`] &&
      !seenCodes.has(item.materialNo.trim())
    ) {
      const code = item.materialNo.trim()
      seenCodes.add(code)
      tasks.push(
        sampleOrdersApi
          .materialByCode(code)
          .then((detail) => {
            materialMap[`code:${code}`] = detail
            if (detail.id != null) {
              materialMap[`id:${detail.id}`] = detail
            }
          })
          .catch(() => {
            // Fall back to BOM item fields
          }),
      )
    }
  }

  // Enrich customer display name if not provided
  if (!source.customerLabel?.trim() && source.form.customer?.trim()) {
    const customerCode = source.form.customer.trim()
    tasks.push(
      sampleOrdersApi
        .partnerOptions('CUSTOMER', customerCode, 20)
        .then((list) => {
          const matched = list.find((p) => p.code.trim() === customerCode)
          if (matched?.name?.trim()) {
            resolvedCustomerLabel.value = matched.name.trim()
          }
        })
        .catch(() => {}),
    )
  }

  // Enrich sample type description if not provided
  if (!source.sampleTypeLabel?.trim() && source.form.sampleType?.trim()) {
    const sampleTypeCode = source.form.sampleType.trim()
    tasks.push(
      sampleOrdersApi
        .sampleTypeOptions()
        .then((list) => {
          const matched = list.find((s) => s.code.trim() === sampleTypeCode)
          if (matched?.description?.trim()) {
            resolvedSampleTypeLabel.value = matched.description.trim()
          }
        })
        .catch(() => {}),
    )
  }

  try {
    await Promise.all(tasks)
  } finally {
    enriching.value = false
  }
}

async function buildPrintHtml(): Promise<{ html: string; title: string } | null> {
  if (!effectiveSource.value || !sheetCompRef.value) {
    ElMessage.warning('打印内容尚未就绪')
    return null
  }
  sheetCompRef.value.refreshPrintTime()
  await nextTick()
  const sheetHtml = sheetCompRef.value.getSheetOuterHtml()
  if (!sheetHtml) {
    ElMessage.warning('无法获取打印预览内容')
    return null
  }
  const title = getPrintDocumentTitle(effectiveSource.value, options)
  const html = buildStandalonePrintHtml(sheetHtml, title, options.fontFamily)
  return { html, title }
}

function waitForImages(doc: Document): Promise<void> {
  const imgs = Array.from(doc.querySelectorAll('img'))
  if (!imgs.length) return Promise.resolve()
  return Promise.all(
    imgs.map(
      (img) =>
        new Promise<void>((resolve) => {
          if (img.complete) {
            resolve()
            return
          }
          const done = () => {
            img.removeEventListener('load', done)
            img.removeEventListener('error', done)
            resolve()
          }
          img.addEventListener('load', done)
          img.addEventListener('error', done)
          setTimeout(done, 4000)
        }),
    ),
  ).then(() => undefined)
}

async function triggerPrint() {
  if (printing.value) return
  const built = await buildPrintHtml()
  if (!built) return

  printing.value = true
  const iframe = document.createElement('iframe')
  iframe.style.position = 'fixed'
  iframe.style.right = '0'
  iframe.style.bottom = '0'
  iframe.style.width = '0'
  iframe.style.height = '0'
  iframe.style.border = '0'
  iframe.setAttribute('aria-hidden', 'true')
  document.body.appendChild(iframe)

  try {
    const win = iframe.contentWindow
    const doc = iframe.contentDocument
    if (!win || !doc) {
      ElMessage.error('浏览器不支持打印预览框架')
      return
    }
    doc.open()
    doc.write(built.html)
    doc.close()

    await waitForImages(doc)
    await new Promise((resolve) => setTimeout(resolve, 120))

    const prevTitle = document.title
    document.title = built.title
    win.focus()
    win.print()
    setTimeout(() => {
      document.title = prevTitle
    }, 300)
  } finally {
    printing.value = false
    setTimeout(() => {
      iframe.remove()
    }, 1500)
  }
}

async function onOpenStandalonePreview() {
  const built = await buildPrintHtml()
  if (!built) return
  const blob = new Blob([built.html], { type: 'text/html;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const popup = window.open(url, '_blank', 'noopener,noreferrer')
  if (!popup) {
    ElMessage.warning('浏览器拦截了新窗口，请允许弹窗或直接使用右侧实时预览')
    URL.revokeObjectURL(url)
    return
  }
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}

async function onExport() {
  if (options.format === 'PDF') {
    await triggerPrint()
    return
  }
  const built = await buildPrintHtml()
  if (!built) return
  const blob = new Blob([built.html], { type: 'text/html;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `${built.title}.html`
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 5000)
  ElMessage.success(`已导出 ${built.title}.html`)
}

function onResetOptions() {
  Object.assign(options, createDefaultPrintOptions())
}

function adjustZoom(delta: number) {
  const next = Math.min(1.25, Math.max(0.5, Number((zoom.value + delta).toFixed(2))))
  zoom.value = next
}
</script>

<template>
  <ElDialog
    v-model="visible"
    :title="dialogTitle"
    width="1160px"
    top="3vh"
    class="sample-print-dialog"
    destroy-on-close
    append-to-body
  >
    <div class="print-workspace">
      <!-- Top Toolbar (Modeled after classic ERP print bar) -->
      <div class="print-toolbar" role="toolbar" aria-label="打印工具栏">
        <div class="toolbar-actions">
          <ElTooltip content="在新窗口打开打印预览" placement="bottom">
            <ElButton size="small" :icon="View" @click="onOpenStandalonePreview">
              预览
            </ElButton>
          </ElTooltip>
          <ElTooltip
            :content="options.format === 'PDF' ? '通过打印对话框另存为 PDF' : '导出为独立 HTML 文件'"
            placement="bottom"
          >
            <ElButton size="small" :icon="Download" @click="onExport">
              {{ options.format === 'PDF' ? '导出 PDF' : '导出 HTML' }}
            </ElButton>
          </ElTooltip>
          <ElButton
            size="small"
            type="primary"
            :icon="Printer"
            :loading="printing"
            @click="triggerPrint"
          >
            打印
          </ElButton>
        </div>

        <span class="toolbar-sep" aria-hidden="true" />

        <div class="toolbar-selectors">
          <label class="toolbar-field">
            <span class="toolbar-field-label">格式</span>
            <ElSelect v-model="options.format" size="small" style="width: 96px">
              <ElOption label="PDF" value="PDF" />
              <ElOption label="HTML" value="HTML" />
            </ElSelect>
          </label>

          <label class="toolbar-field">
            <span class="toolbar-field-label">语言</span>
            <ElSelect v-model="options.language" size="small" style="width: 112px">
              <ElOption label="简体中文" value="zh-CN" />
              <ElOption label="English" value="en-US" />
            </ElSelect>
          </label>

          <label class="toolbar-field">
            <span class="toolbar-field-label">字体</span>
            <ElSelect v-model="options.fontFamily" size="small" style="width: 176px">
              <ElOption
                v-for="font in PRINT_FONT_OPTIONS"
                :key="font.label"
                :label="font.label"
                :value="font.value"
              />
            </ElSelect>
          </label>
        </div>

        <div class="toolbar-zoom">
          <span class="page-count-badge">共 {{ totalPages }} 页</span>
          <span class="toolbar-sep" aria-hidden="true" />
          <ElButton size="small" text :icon="ZoomOut" title="缩小预览" @click="adjustZoom(-0.1)" />
          <span class="zoom-label">{{ zoomPercent }}</span>
          <ElButton size="small" text :icon="ZoomIn" title="放大预览" @click="adjustZoom(0.1)" />
          <ElTooltip content="恢复默认打印选项" placement="bottom">
            <ElButton size="small" text :icon="RefreshRight" @click="onResetOptions" />
          </ElTooltip>
        </div>
      </div>

      <!-- Main Split: Left Config + Right Live A4 Preview -->
      <div class="print-body">
        <aside class="print-config-pane" aria-label="打印配置">
          <fieldset class="config-group">
            <legend class="config-group-title">区间</legend>
            <div class="config-field">
              <label class="config-label">公司台头</label>
              <ElSelect
                v-model="options.companyTitle"
                size="small"
                filterable
                allow-create
                default-first-option
                clearable
                placeholder="选择或输入公司台头"
                class="config-select"
              >
                <ElOption
                  v-for="title in companyOptions"
                  :key="title"
                  :label="title"
                  :value="title"
                />
              </ElSelect>
            </div>
            <div class="config-checkbox-row">
              <ElCheckbox v-model="options.showLogo">显示公司 Logo</ElCheckbox>
            </div>
          </fieldset>

          <fieldset class="config-group">
            <legend class="config-group-title">选项</legend>
            <div class="config-checkbox-list">
              <ElCheckbox v-model="options.showQuantityDetails">
                是否打印样衣件数明细
              </ElCheckbox>
              <ElCheckbox v-model="options.showSizeBreakdown">
                是否打印配码表
              </ElCheckbox>
            </div>
          </fieldset>

          <div class="config-tip">
            <p><strong>纸张方向：</strong>A4 竖打 (210 × 297 mm)</p>
            <p v-if="enriching" class="config-tip-loading">正在同步物料成分、克重与门幅信息...</p>
            <p v-else>点击「打印」或「导出 PDF」后，可在系统打印对话框中选择打印机或「另存为 PDF」。</p>
          </div>
        </aside>

        <section class="print-preview-pane" aria-label="打样通知单预览">
          <div class="preview-scroll">
            <div
              v-if="effectiveSource"
              class="preview-stage"
              :style="{ zoom: String(zoom) }"
            >
              <SampleOrderPrintSheet
                ref="sheetCompRef"
                :source="effectiveSource"
                :options="options"
                :material-map="materialMap"
                @update:page-count="totalPages = $event"
              />
            </div>
          </div>
        </section>
      </div>
    </div>
  </ElDialog>
</template>

<style scoped>
.sample-print-dialog :deep(.el-dialog__body) {
  padding: 0;
}

.print-workspace {
  display: flex;
  flex-direction: column;
  height: 78vh;
  min-height: 540px;
  background: #f3f4f6;
}

.print-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
  padding: 8px 14px;
  background: #f8fafc;
  border-bottom: 1px solid #d8dee6;
}

.toolbar-actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.toolbar-sep {
  width: 1px;
  height: 20px;
  background: #d1d5db;
}

.toolbar-selectors {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.toolbar-field {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #334155;
}

.toolbar-field-label {
  white-space: nowrap;
}

.toolbar-zoom {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.page-count-badge {
  font-size: 12px;
  font-weight: 500;
  color: #334155;
  padding: 2px 8px;
  border-radius: 3px;
  background: #e2e8f0;
  font-variant-numeric: tabular-nums;
}

.zoom-label {
  min-width: 40px;
  text-align: center;
  font-size: 12px;
  color: #475569;
  font-variant-numeric: tabular-nums;
}

.print-body {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
}

.print-config-pane {
  padding: 12px;
  background: #f8fafc;
  border-right: 1px solid #d8dee6;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.config-group {
  margin: 0;
  padding: 10px 12px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  background: #ffffff;
}

.config-group-title {
  padding: 0 6px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}

.config-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.config-label {
  font-size: 12px;
  color: #475569;
}

.config-select {
  width: 100%;
}

.config-checkbox-row {
  margin-top: 8px;
}

.config-checkbox-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.config-checkbox-list :deep(.el-checkbox) {
  height: auto;
  margin-right: 0;
}

.config-tip {
  margin-top: auto;
  padding: 10px 12px;
  border-radius: 4px;
  background: #eff6ff;
  border: 1px solid #bfdbfe;
  font-size: 12px;
  line-height: 1.5;
  color: #1e3a8a;
}

.config-tip p {
  margin: 0;
}

.config-tip p + p {
  margin-top: 4px;
}

.config-tip-loading {
  color: #0369a1;
  font-weight: 500;
}

.print-preview-pane {
  min-width: 0;
  min-height: 0;
  background: #cbd5e1;
  display: flex;
  flex-direction: column;
}

.preview-scroll {
  flex: 1;
  overflow: auto;
  padding: 18px 20px 36px;
  display: flex;
  justify-content: center;
  align-items: flex-start;
}

.preview-stage {
  display: inline-block;
  margin-bottom: 24px;
}
</style>
