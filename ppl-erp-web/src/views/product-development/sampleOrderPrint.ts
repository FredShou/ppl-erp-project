import type { MaterialDetail } from '../../api/materials'
import type {
  BomItem,
  SampleOrderFormData,
  SampleOrderImageItem,
  SampleOrderInstructions,
  SampleStyleFormData,
  StyleColorItem,
} from './sampleOrderModel'
import {
  formatColorDisplay,
  normalizeZipperOpenCloseTypes,
  productionInstructionTypes,
} from './sampleOrderModel'

export type PrintFormat = 'PDF' | 'HTML'
export type PrintLanguage = 'zh-CN' | 'en-US'

export interface SampleOrderPrintOptions {
  format: PrintFormat
  language: PrintLanguage
  fontFamily: string
  companyTitle: string
  showLogo: boolean
  showQuantityDetails: boolean
  showSizeBreakdown: boolean
}

export interface SampleOrderPrintSource {
  form: SampleOrderFormData
  style: SampleStyleFormData
  bomItems: BomItem[]
  images: SampleOrderImageItem[]
  instructions: SampleOrderInstructions
  customerLabel?: string
  sampleTypeLabel?: string
}

export interface MaterialSpecInfo {
  composition: string
  gramWeight: string
  widthOrSpec: string
}

export interface PrintInstructionBlock {
  key: string
  code: string
  label: string
  html: string
}

export const COMPANY_TITLE_PRESETS = [
  '上海晓宇商贸有限公司',
  'PREMIERE PACIFIQUE LTD.',
  '上海晓宇服饰有限公司',
]

export const DEFAULT_PRINT_FONT = '"Microsoft YaHei", "PingFang SC", sans-serif'

export const PRINT_FONT_OPTIONS = [
  { label: '微软雅黑 (默认)', value: DEFAULT_PRINT_FONT },
  { label: '宋体 (SimSun)', value: '"SimSun", "Songti SC", "STSong", serif' },
  { label: '黑体 (SimHei)', value: '"SimHei", "Heiti SC", sans-serif' },
  { label: 'Arial', value: 'Arial, "Microsoft YaHei", "PingFang SC", sans-serif' },
]

const STORAGE_KEY = 'ppl-erp:sample-order-print-options:v2'

export function createDefaultPrintOptions(): SampleOrderPrintOptions {
  return {
    format: 'PDF',
    language: 'zh-CN',
    fontFamily: DEFAULT_PRINT_FONT,
    companyTitle: COMPANY_TITLE_PRESETS[0],
    showLogo: true,
    showQuantityDetails: true,
    showSizeBreakdown: true,
  }
}

export function loadSavedPrintOptions(): SampleOrderPrintOptions {
  const defaults = createDefaultPrintOptions()
  if (typeof window === 'undefined') return defaults
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return defaults
    const parsed = JSON.parse(raw) as Partial<SampleOrderPrintOptions>
    return {
      ...defaults,
      format: parsed.format === 'HTML' ? 'HTML' : 'PDF',
      language: parsed.language === 'en-US' ? 'en-US' : 'zh-CN',
      fontFamily: typeof parsed.fontFamily === 'string' && parsed.fontFamily.trim()
        ? parsed.fontFamily
        : defaults.fontFamily,
      companyTitle: typeof parsed.companyTitle === 'string' && parsed.companyTitle.trim()
        ? parsed.companyTitle.trim()
        : defaults.companyTitle,
      showLogo: typeof parsed.showLogo === 'boolean' ? parsed.showLogo : defaults.showLogo,
      showQuantityDetails: typeof parsed.showQuantityDetails === 'boolean'
        ? parsed.showQuantityDetails
        : defaults.showQuantityDetails,
      showSizeBreakdown: typeof parsed.showSizeBreakdown === 'boolean'
        ? parsed.showSizeBreakdown
        : defaults.showSizeBreakdown,
    }
  } catch {
    return defaults
  }
}

export function savePrintOptions(options: SampleOrderPrintOptions): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(options))
  } catch {
    // Ignore storage quota errors
  }
}

export function getPrintLabels(language: PrintLanguage) {
  if (language === 'en-US') {
    return {
      docTitle: 'Sample Order Notice',
      sampleOrderNo: 'Sample No.',
      styleNo: 'Style No.',
      styleDesc: 'Style Desc.',
      styleDetailDesc: 'Detail Desc.',
      patternMaker: 'Pattern Maker',
      technician: 'Technician',
      sampleType: 'Sample Type',
      deliveryDate: 'Delivery Date',
      merchandiser: 'Merchandiser',
      customerStyleNo: 'Cust. Style No.',
      customer: 'Customer',
      quantitySection: 'Quantity Breakdown',
      color: 'Color',
      subtotal: 'Subtotal',
      total: 'Total',
      bomSection: 'Bill of Materials',
      materialName: 'Material Name',
      position: 'Position',
      composition: 'Composition',
      gramWeight: 'Weight',
      widthOrSpec: 'Width / Spec',
      consumption: 'Consumption',
      materialColor: 'Material Color',
      remark: 'Remark',
      instructionSection: 'Instructions',
      sizeBreakdownSection: 'Material Size Breakdown',
      breakdownMaterialName: 'Material Name',
      detailImagesSection: 'Detail Images',
      sizeChartSection: 'Size Spec Chart',
      measurementPart: 'Measurement Point',
      measurementMethod: 'Method',
      tolerance: 'Tol (±)',
      emptyQuantity: 'No quantity breakdown data',
      emptyBom: 'No BOM items',
      emptySizeBreakdown: 'No material size breakdown data',
      emptyInstruction: 'No special instructions',
      emptyDetailImages: 'No detail images attached',
      preparedBy: 'Prepared By',
      reviewedBy: 'Reviewed By',
      printDate: 'Print Time',
      pageOf: (current: number, total: number) => `Page ${current} of ${total}`,
    }
  }
  return {
    docTitle: '打样通知单',
    sampleOrderNo: '板单编号',
    styleNo: '款式编号',
    styleDesc: '款式描述',
    styleDetailDesc: '款式详述',
    patternMaker: '版　　师',
    technician: '工 艺 员',
    sampleType: '样板类型',
    deliveryDate: '交　　期',
    merchandiser: '外 销 员',
    customerStyleNo: '客户款号',
    customer: '客　　户',
    quantitySection: '件数明细',
    color: '颜色',
    subtotal: '小计',
    total: '合计',
    bomSection: '物料清单',
    materialName: '物料品名',
    position: '部位',
    composition: '成分',
    gramWeight: '克重',
    widthOrSpec: '门幅 or规格',
    consumption: '用量',
    materialColor: '物料颜色',
    remark: '备注',
    instructionSection: '说明',
    sizeBreakdownSection: '物料配码表',
    breakdownMaterialName: '物料名称',
    detailImagesSection: '细节图片',
    sizeChartSection: '尺码表',
    measurementPart: '量度部位',
    measurementMethod: '量度方法',
    tolerance: '公差(±)',
    emptyQuantity: '暂无件数明细数据',
    emptyBom: '暂无物料清单数据',
    emptySizeBreakdown: '暂无物料配码数据',
    emptyInstruction: '暂无说明内容',
    emptyDetailImages: '暂无细节图片',
    preparedBy: '制单',
    reviewedBy: '审核',
    printDate: '打印日期',
    pageOf: (current: number, total: number) => `第${current}页共${total}页`,
  }
}

export function formatPrintDeliveryDate(raw: string): string {
  const value = (raw || '').trim()
  if (!value) return ''
  const match = value.match(/^(\d{4})[-/](\d{1,2})[-/](\d{1,2})/)
  if (!match) return value
  const [, year, month, day] = match
  return `${day.padStart(2, '0')}/${month.padStart(2, '0')}/${year}`
}

export function formatPrintTodayDateTime(date = new Date()): string {
  const day = String(date.getDate()).padStart(2, '0')
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const year = date.getFullYear()
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  const seconds = String(date.getSeconds()).padStart(2, '0')
  return `${day}/${month}/${year} ${hours}:${minutes}:${seconds}`
}

export function formatPrintColorHeader(item: StyleColorItem): string {
  const parts = [item.color.trim(), item.color2.trim(), item.colorExt.trim()].filter(Boolean)
  return parts.join(' ') || formatColorDisplay(item)
}

export function parseQuantityNumber(raw: string | undefined): number {
  if (!raw) return 0
  const n = Number(String(raw).trim())
  return Number.isFinite(n) ? n : 0
}

export function formatNumberCompact(value: number): string {
  if (!Number.isFinite(value)) return '0'
  return Number.isInteger(value) ? String(value) : String(Number(value.toFixed(2)))
}

function extractLabeledSegment(text: string, labels: string[]): string {
  if (!text) return ''
  for (const label of labels) {
    const regex = new RegExp(`${label}\\s*[:：]\\s*([^;；\\n]+)`)
    const match = text.match(regex)
    if (match?.[1]?.trim()) {
      return match[1].trim()
    }
  }
  return ''
}

export function resolveMaterialSpecInfo(
  item: BomItem,
  materialMap: Record<string, MaterialDetail>,
): MaterialSpecInfo {
  const detail =
    (item.materialId != null ? materialMap[`id:${item.materialId}`] : undefined) ??
    (item.materialNo.trim() ? materialMap[`code:${item.materialNo.trim()}`] : undefined)

  const detailText = item.detailDescription || detail?.detailDescription || ''

  const composition =
    detail?.composition?.trim() ||
    extractLabeledSegment(detailText, ['成份', '成分'])

  const gramWeight =
    detail?.gramWeight?.trim() ||
    extractLabeledSegment(detailText, ['克重'])

  const zipperOpenClose = normalizeZipperOpenCloseTypes(item).join('+')
  const zipperParts = [
    item.zipperSpec && item.zipperSpec !== '#' ? item.zipperSpec.trim() : '',
    item.zipperSliderModel?.trim() || '',
    zipperOpenClose,
    item.zipperOpenWay?.trim() || '',
  ].filter(Boolean)

  const widthOrSpec =
    detail?.edgeToEdgeWidth?.trim() ||
    detail?.cuttableWidth?.trim() ||
    detail?.specification?.trim() ||
    item.materialSize?.trim() ||
    extractLabeledSegment(detailText, ['边到边门幅', '可用门幅', '门幅', '规格']) ||
    (item.materialType === 'ZP' && zipperParts.length > 0 ? zipperParts.join(' ') : '')

  return {
    composition,
    gramWeight,
    widthOrSpec,
  }
}

export function resolveBomConsumption(item: BomItem): string {
  const qty = (item.consumption || '').trim()
  const unit = (item.consumptionUnit || '').trim()
  if (qty && unit) return `${qty} ${unit}`
  if (qty) return qty
  if (unit) return unit
  if (item.sizeVariation && item.materialSizes && item.materialSizes.length > 0) {
    const withQty = item.materialSizes.filter((s) => s.consumption?.trim())
    if (withQty.length > 0) {
      return withQty.map((s) => `${s.garmentSize}:${s.consumption.trim()}`).join(' / ')
    }
  }
  return ''
}

export function resolveBomColorCell(item: BomItem, garmentColor: StyleColorItem): string {
  const display = formatColorDisplay(garmentColor).trim()
  const header = formatPrintColorHeader(garmentColor).trim()
  const baseColor = garmentColor.color.trim()

  if (item.colorGroupMappings && item.colorGroupMappings.length > 0) {
    const matched = item.colorGroupMappings.find((row) => {
      if (row.garmentColorId && row.garmentColorId === garmentColor.id) return true
      const target = row.garmentColor.trim()
      return target === display || target === header || target === baseColor
    })
    if (matched?.materialColor?.trim()) {
      return matched.materialColor.trim()
    }
  }

  if (item.zipperColorMappings && item.zipperColorMappings.length > 0) {
    const matched = item.zipperColorMappings.find((row) => {
      const target = row.garmentColor.trim()
      return target === display || target === header || target === baseColor
    })
    if (matched) {
      const parts = [
        matched.teethColor?.trim() ? `牙:${matched.teethColor.trim()}` : '',
        matched.tapeColorCode?.trim() || matched.tapeColorName?.trim()
          ? `布带:${[matched.tapeColorCode?.trim(), matched.tapeColorName?.trim()].filter(Boolean).join(' ')}`
          : '',
      ].filter(Boolean)
      if (parts.length > 0) return parts.join(' / ')
    }
  }

  return (item.materialColor || '').trim()
}

export function resolveCoverImage(images: SampleOrderImageItem[]): SampleOrderImageItem | null {
  if (!images.length) return null
  return (
    images.find((img) => img.isDefault && img.url) ??
    images.find((img) => img.imageType === '款式图' && img.url) ??
    images.find((img) => Boolean(img.url)) ??
    null
  )
}

export function resolveDetailImages(images: SampleOrderImageItem[]): SampleOrderImageItem[] {
  const cover = resolveCoverImage(images)
  const valid = images.filter((img) => Boolean(img.url))
  const explicitDetails = valid.filter(
    (img) => img.id !== cover?.id && (img.imageType === '细节图' || img.imageType === '工艺图' || img.imageType === '辅料图' || img.imageType === '色卡图'),
  )
  if (explicitDetails.length > 0) return explicitDetails
  return valid.filter((img) => img.id !== cover?.id)
}

export function sanitizeInstructionHtml(raw: string): string {
  if (!raw || !raw.trim()) return ''
  if (typeof document === 'undefined') {
    return raw.replace(/<script[\s\S]*?>[\s\S]*?<\/script>/gi, '')
  }
  const template = document.createElement('template')
  template.innerHTML = raw
  const blockedTags = new Set(['SCRIPT', 'STYLE', 'IFRAME', 'OBJECT', 'EMBED', 'FORM', 'INPUT', 'BUTTON', 'LINK', 'META'])

  const walk = (node: Node) => {
    const children = Array.from(node.childNodes)
    for (const child of children) {
      if (child.nodeType === Node.ELEMENT_NODE) {
        const el = child as Element
        if (blockedTags.has(el.tagName)) {
          el.remove()
          continue
        }
        for (const attr of Array.from(el.attributes)) {
          const name = attr.name.toLowerCase()
          const val = attr.value.trim().toLowerCase()
          if (name.startsWith('on') || val.startsWith('javascript:') || val.startsWith('vbscript:')) {
            el.removeAttribute(attr.name)
          }
        }
        walk(el)
      }
    }
  }
  walk(template.content)
  return template.innerHTML.trim()
}

function hasVisibleHtmlContent(html: string): boolean {
  if (!html) return false
  if (/<img\b/i.test(html)) return true
  const stripped = html
    .replace(/<[^>]+>/g, '')
    .replace(/&nbsp;/gi, ' ')
    .trim()
  return stripped.length > 0
}

export function collectInstructionBlocks(instructions: SampleOrderInstructions): PrintInstructionBlock[] {
  const blocks: PrintInstructionBlock[] = []
  const seen = new Set<string>()

  for (const item of productionInstructionTypes) {
    seen.add(item.key)
    const sanitized = sanitizeInstructionHtml(instructions[item.key] || '')
    if (hasVisibleHtmlContent(sanitized)) {
      blocks.push({
        key: item.key,
        code: item.code,
        label: item.label,
        html: sanitized,
      })
    }
  }

  for (const [key, raw] of Object.entries(instructions)) {
    if (seen.has(key)) continue
    const sanitized = sanitizeInstructionHtml(raw || '')
    if (hasVisibleHtmlContent(sanitized)) {
      blocks.push({
        key,
        code: '',
        label: key,
        html: sanitized,
      })
    }
  }

  return blocks
}

export function getPrintDocumentTitle(source: SampleOrderPrintSource, options: SampleOrderPrintOptions): string {
  const labels = getPrintLabels(options.language)
  const parts = [
    source.form.sampleOrderNo.trim(),
    (source.style.styleNo || source.form.code).trim(),
    labels.docTitle,
  ].filter(Boolean)
  return parts.join('_') || labels.docTitle
}

export function buildStandalonePrintHtml(sheetHtml: string, title: string, fontFamily: string): string {
  const resolvedFont = fontFamily || DEFAULT_PRINT_FONT
  const safeTitle = title
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')

  const baseTag =
    typeof window !== 'undefined' && window.location?.origin
      ? `\n  <base href="${window.location.origin.replace(/"/g, '&quot;')}/" />`
      : ''

  return `<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />${baseTag}
  <title>${safeTitle}</title>
  <style>
    @page {
      size: A4 portrait;
      margin: 0;
    }
    * {
      box-sizing: border-box;
      -webkit-print-color-adjust: exact !important;
      print-color-adjust: exact !important;
    }
    html, body {
      margin: 0;
      padding: 0;
      background: #ffffff;
      color: #111111;
      font-family: ${resolvedFont};
      font-size: 12px;
      line-height: 1.45;
    }
    .print-pages {
      display: block;
      margin: 0;
      padding: 0;
    }
    .print-page {
      width: 210mm;
      height: 295mm;
      padding: 10mm;
      margin: 0 auto;
      background: #ffffff;
      color: #111111;
      font-family: ${resolvedFont};
      display: flex;
      flex-direction: column;
      overflow: hidden;
      break-inside: avoid;
      page-break-inside: avoid;
    }
    .print-page + .print-page {
      break-before: page;
      page-break-before: always;
    }
    .sheet-page-body {
      flex: 1;
      min-height: 0;
      overflow: hidden;
    }
    @media print {
      html, body {
        width: 210mm;
        margin: 0 !important;
        padding: 0 !important;
        background: #ffffff !important;
      }
      .print-page {
        width: 210mm;
        height: 295mm;
        margin: 0 !important;
        box-shadow: none !important;
      }
    }
    @media screen {
      body {
        background: #cbd5e1;
        padding: 16px 0;
      }
      .print-page {
        box-shadow: 0 4px 20px rgba(15, 23, 42, 0.16);
        margin-bottom: 16px;
      }
      .print-page:last-child {
        margin-bottom: 0;
      }
    }
    .sheet-header {
      display: grid;
      grid-template-columns: minmax(0, 1fr) 172px;
      gap: 12px;
      align-items: start;
      margin-bottom: 6px;
    }
    .sheet-title-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      margin-bottom: 8px;
      min-height: 36px;
    }
    .sheet-title {
      margin: 0;
      font-size: 20px;
      font-weight: 500;
      letter-spacing: 0.5px;
      color: #111111;
      line-height: 1.25;
    }
    .sheet-brand {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      flex-shrink: 0;
    }
    .sheet-brand-text {
      font-size: 8px;
      font-weight: 700;
      letter-spacing: 0.4px;
      color: #1e3a5f;
      font-family: Arial, sans-serif;
    }
    .sheet-brand-logo {
      width: 34px;
      height: 34px;
      object-fit: contain;
      display: block;
    }
    .sheet-meta-grid {
      display: grid;
      grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
      gap: 3px 18px;
      font-size: 12px;
      line-height: 1.65;
    }
    .sheet-meta-item {
      display: flex;
      align-items: baseline;
      gap: 4px;
      min-width: 0;
    }
    .sheet-meta-label {
      flex-shrink: 0;
      color: #111111;
      white-space: nowrap;
    }
    .sheet-meta-value {
      color: #111111;
      word-break: break-word;
    }
    .sheet-meta-value--style-no {
      color: #c81e1e;
      font-weight: 700;
    }
    .sheet-cover-box {
      width: 172px;
      height: 120px;
      border: 1px solid #d1d5db;
      background: #ffffff;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 4px;
      overflow: hidden;
    }
    .sheet-cover-img {
      max-width: 100%;
      max-height: 100%;
      object-fit: contain;
      display: block;
    }
    .sheet-cover-empty {
      color: #9ca3af;
      font-size: 11px;
    }
    .sheet-divider {
      border-top: 2px solid #000000;
      border-bottom: 1px solid #000000;
      height: 4px;
      margin: 6px 0 10px;
    }
    .sheet-section {
      margin-bottom: 12px;
    }
    .sheet-section-title {
      margin: 0 0 4px;
      font-size: 13px;
      font-weight: 600;
      color: #111111;
      line-height: 1.4;
    }
    .sheet-table {
      width: 100%;
      max-width: 100%;
      border-collapse: collapse;
      table-layout: fixed;
      font-size: 10.5px;
      line-height: 1.35;
    }
    .sheet-table--compact {
      width: auto;
      min-width: 55%;
      max-width: 100%;
      table-layout: auto;
    }
    .sheet-table--breakdown {
      width: 100%;
      max-width: 100%;
      table-layout: fixed;
    }
    .sheet-table--dense {
      font-size: 9.5px;
    }
    .sheet-table th,
    .sheet-table td {
      border: 1px solid #000000;
      padding: 3px 4px;
      text-align: center;
      vertical-align: middle;
      word-break: break-word;
      overflow-wrap: anywhere;
    }
    .sheet-table thead th {
      background: #ffe699;
      font-weight: 600;
      color: #111111;
    }
    .sheet-table td.is-left,
    .sheet-table th.is-left {
      text-align: left;
    }
    .sheet-table tr.is-subtotal td {
      font-weight: 600;
      background: #fffdf5;
    }
    .sheet-table tr {
      break-inside: avoid;
      page-break-inside: avoid;
    }
    .sheet-empty-cell {
      color: #6b7280;
      padding: 8px;
    }
    .sheet-instructions-table {
      width: 100%;
      border-collapse: collapse;
      font-size: 11.5px;
      line-height: 1.55;
      color: #111111;
    }
    .sheet-instructions-table td {
      border: 1px solid #000000;
      padding: 5px 8px 10px;
      text-align: left;
      vertical-align: top;
      word-break: break-word;
    }
    .sheet-instructions-table tr {
      break-inside: avoid;
      page-break-inside: avoid;
    }
    .sheet-instructions-box {
      border: 1px solid #000000;
      padding: 8px 10px;
      min-height: 44px;
      font-size: 11.5px;
      line-height: 1.55;
      color: #111111;
    }
    .sheet-instruction-heading {
      font-weight: 500;
      margin-bottom: 10px;
      color: #111111;
    }
    .sheet-instruction-body {
      word-break: break-word;
    }
    .sheet-instruction-body p {
      margin: 0 0 3px;
    }
    .sheet-instruction-body img {
      max-width: 100%;
      height: auto;
      display: block;
      margin: 4px 0;
    }
    .sheet-footer {
      flex-shrink: 0;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 16px;
      margin-top: auto;
      padding-top: 8px;
      font-size: 11px;
      color: #111111;
    }
    .sheet-footer-item {
      white-space: nowrap;
    }
    .sheet-footer-right {
      display: inline-flex;
      align-items: center;
      gap: 20px;
    }
    .sheet-detail-images {
      display: grid;
      grid-template-columns: repeat(3, minmax(0, 1fr));
      gap: 8px;
    }
    .sheet-detail-card {
      border: 1px solid #000000;
      padding: 6px;
      background: #ffffff;
      break-inside: avoid;
      page-break-inside: avoid;
    }
    .sheet-detail-img-wrap {
      height: 130px;
      display: flex;
      align-items: center;
      justify-content: center;
      overflow: hidden;
      margin-bottom: 4px;
    }
    .sheet-detail-img {
      max-width: 100%;
      max-height: 100%;
      object-fit: contain;
      display: block;
    }
    .sheet-detail-caption {
      font-size: 10.5px;
      color: #111111;
      text-align: center;
      border-top: 1px solid #e5e7eb;
      padding-top: 3px;
      word-break: break-word;
    }
    .sheet-detail-remark {
      font-size: 10px;
      color: #4b5563;
      text-align: center;
      margin-top: 2px;
    }
  </style>
</head>
<body>
  ${sheetHtml}
</body>
</html>`
}
