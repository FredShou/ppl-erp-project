<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import pplIconUrl from '../../assets/ppl-icon.png'
import type { MaterialDetail } from '../../api/materials'
import {
  collectInstructionBlocks,
  DEFAULT_PRINT_FONT,
  formatNumberCompact,
  formatPrintColorHeader,
  formatPrintDeliveryDate,
  formatPrintTodayDateTime,
  getPrintLabels,
  parseQuantityNumber,
  resolveBomColorCell,
  resolveBomConsumption,
  resolveCoverImage,
  resolveMaterialSpecInfo,
} from './sampleOrderPrint'
import type { SampleOrderPrintOptions, SampleOrderPrintSource } from './sampleOrderPrint'

const props = defineProps<{
  source: SampleOrderPrintSource
  options: SampleOrderPrintOptions
  materialMap: Record<string, MaterialDetail>
}>()

const emit = defineEmits<{
  'update:page-count': [count: number]
}>()

const pagesRef = ref<HTMLElement>()
const measureHostRef = ref<HTMLElement>()
const printDateTime = ref(formatPrintTodayDateTime())

const labels = computed(() => getPrintLabels(props.options.language))
const resolvedFont = computed(() => props.options.fontFamily || DEFAULT_PRINT_FONT)

const form = computed(() => props.source.form)
const style = computed(() => props.source.style)
const bomItems = computed(() => props.source.bomItems)

const coverImage = computed(() => resolveCoverImage(props.source.images))
const instructionBlocks = computed(() => collectInstructionBlocks(props.source.instructions))

const displayStyleNo = computed(() => style.value.styleNo.trim() || form.value.code.trim())
const displayStyleDesc = computed(() => style.value.description.trim() || form.value.styleName.trim())
const displayStyleDetailDesc = computed(
  () => style.value.detailDescription.trim() || style.value.description.trim() || form.value.styleName.trim(),
)
const displaySampleType = computed(
  () => props.source.sampleTypeLabel?.trim() || form.value.sampleType.trim(),
)
const displayCustomer = computed(
  () => props.source.customerLabel?.trim() || form.value.customer.trim(),
)
const displayDeliveryDate = computed(() => formatPrintDeliveryDate(form.value.deliveryDate))
const preparedByName = computed(() => form.value.createdBy.trim() || form.value.updatedBy.trim())

const quantityTotalsBySize = computed(() => {
  const totals: Record<string, number> = {}
  for (const size of style.value.sizes) {
    let sum = 0
    for (const color of style.value.colors) {
      sum += parseQuantityNumber(style.value.quantities[color.id]?.[size.id])
    }
    totals[size.id] = sum
  }
  return totals
})

const bomRows = computed(() =>
  bomItems.value.map((item) => {
    const specs = resolveMaterialSpecInfo(item, props.materialMap)
    return {
      item,
      materialName: item.description.trim() || item.materialNo.trim() || '-',
      position: item.position.trim() || item.usage.trim(),
      composition: specs.composition,
      gramWeight: specs.gramWeight,
      widthOrSpec: specs.widthOrSpec,
      consumption: resolveBomConsumption(item),
      colorCells: style.value.colors.map((color) => resolveBomColorCell(item, color)),
      fallbackColor: item.materialColor.trim(),
      remark: item.remark.trim(),
    }
  }),
)

const bomSizeVariationBaseRows = computed(() =>
  bomItems.value
    .filter((item) => item.sizeVariation && item.materialSizes && item.materialSizes.length > 0)
    .map((item) => ({
      item,
      materialName: item.description.trim() || item.materialNo.trim() || '-',
      position: item.position.trim() || item.usage.trim(),
    })),
)

const breakdownSizes = computed(() => {
  if (style.value.sizes.length > 0) {
    return style.value.sizes.map((s) => s.size)
  }
  const set = new Set<string>()
  for (const row of bomSizeVariationBaseRows.value) {
    for (const ms of row.item.materialSizes ?? []) {
      if (ms.garmentSize.trim()) set.add(ms.garmentSize.trim())
    }
  }
  return Array.from(set)
})

const bomIsDense = computed(() => style.value.colors.length >= 4)

const bomColWidths = computed(() => {
  const colorCount = Math.max(style.value.colors.length, 1)
  if (colorCount >= 4) {
    const colorEach = `${(38 / colorCount).toFixed(2)}%`
    return {
      materialName: '13%',
      position: '7%',
      composition: '8%',
      gramWeight: '6%',
      widthOrSpec: '9%',
      consumption: '8%',
      colorEach,
      remark: '11%',
    }
  }
  const colorTotal = colorCount === 1 ? 16 : colorCount === 2 ? 26 : 33
  const colorEach = `${(colorTotal / colorCount).toFixed(2)}%`
  const remarkPct = colorCount === 1 ? 16 : colorCount === 2 ? 12 : 10
  const materialPct = colorCount === 1 ? 18 : colorCount === 2 ? 15 : 13
  const fixedUsed = materialPct + 8 + 9 + 7 + 10 + 8 + colorTotal + remarkPct
  const adjust = 100 - fixedUsed
  return {
    materialName: `${materialPct + adjust}%`,
    position: '8%',
    composition: '9%',
    gramWeight: '7%',
    widthOrSpec: '10%',
    consumption: '8%',
    colorEach,
    remark: `${remarkPct}%`,
  }
})

const breakdownColWidths = computed(() => {
  const sizeCount = Math.max(breakdownSizes.value.length, 1)
  const namePct = sizeCount >= 7 ? 20 : 24
  const posPct = sizeCount >= 7 ? 11 : 13
  const sizeEach = `${((100 - namePct - posPct) / sizeCount).toFixed(2)}%`
  return {
    materialName: `${namePct}%`,
    position: `${posPct}%`,
    sizeEach,
  }
})

function sliceBreakdownRows(start: number, end: number) {
  const slice = bomSizeVariationBaseRows.value.slice(start, end).map((row) => ({
    ...row,
    materialRowSpan: 1,
  }))
  for (let i = 0; i < slice.length; ) {
    let j = i + 1
    while (j < slice.length && slice[j].materialName === slice[i].materialName) {
      slice[j].materialRowSpan = 0
      j++
    }
    slice[i].materialRowSpan = j - i
    i = j
  }
  return slice
}

function getBomSizeCellText(item: (typeof bomItems.value)[number], garmentSize: string): string {
  const matched = (item.materialSizes ?? []).find((row) => row.garmentSize.trim() === garmentSize.trim())
  if (!matched) return ''
  return matched.spec.trim() || matched.consumption.trim()
}

function getQuantityCell(colorId: string, sizeId: string): string {
  return (style.value.quantities[colorId]?.[sizeId] ?? '').trim()
}

type SectionKind = 'quantity' | 'bom' | 'breakdown' | 'instructions'

interface PageSectionSlice {
  kind: SectionKind
  rowStart: number
  rowEnd: number
  isEmpty: boolean
  continued: boolean
}

function buildFallbackSinglePage(): PageSectionSlice[][] {
  const blocks: PageSectionSlice[] = []
  if (props.options.showQuantityDetails) {
    const hasQty = style.value.colors.length > 0 && style.value.sizes.length > 0
    blocks.push({
      kind: 'quantity',
      rowStart: 0,
      rowEnd: hasQty ? style.value.colors.length + 1 : 0,
      isEmpty: !hasQty,
      continued: false,
    })
  }
  blocks.push({
    kind: 'bom',
    rowStart: 0,
    rowEnd: bomRows.value.length,
    isEmpty: bomRows.value.length === 0,
    continued: false,
  })
  if (props.options.showSizeBreakdown) {
    const hasBd = bomSizeVariationBaseRows.value.length > 0 && breakdownSizes.value.length > 0
    blocks.push({
      kind: 'breakdown',
      rowStart: 0,
      rowEnd: hasBd ? bomSizeVariationBaseRows.value.length : 0,
      isEmpty: !hasBd,
      continued: false,
    })
  }
  blocks.push({
    kind: 'instructions',
    rowStart: 0,
    rowEnd: instructionBlocks.value.length,
    isEmpty: instructionBlocks.value.length === 0,
    continued: false,
  })
  return [blocks]
}

const paginatedPages = ref<PageSectionSlice[][]>(buildFallbackSinglePage())

const pageCount = computed(() => paginatedPages.value.length)

watch(
  pageCount,
  (count) => {
    emit('update:page-count', count)
  },
  { immediate: true },
)

let paginateTimer: ReturnType<typeof setTimeout> | null = null

function measureSectionHeights(host: HTMLElement, kind: SectionKind) {
  const sec = host.querySelector<HTMLElement>(`[data-measure-section="${kind}"]`)
  if (!sec) return null
  const titleEl = sec.querySelector<HTMLElement>('[data-measure-title]')
  const theadEl = sec.querySelector<HTMLElement>('[data-measure-thead]')
  const emptyEl = sec.querySelector<HTMLElement>('[data-measure-empty]')
  const rowEls = Array.from(sec.querySelectorAll<HTMLElement>('[data-measure-row]'))

  const titleHeight = titleEl ? titleEl.getBoundingClientRect().height + 4 : 0
  const theadHeight = theadEl ? theadEl.getBoundingClientRect().height : 0
  const emptyHeight = emptyEl ? emptyEl.getBoundingClientRect().height : 0
  const rowHeights = rowEls.map((el) => Math.ceil(el.getBoundingClientRect().height))

  return {
    headHeight: Math.ceil(titleHeight + theadHeight),
    emptyHeight: Math.ceil(emptyHeight),
    rowHeights,
  }
}

function runPagination() {
  const host = measureHostRef.value
  if (!host) {
    paginatedPages.value = buildFallbackSinglePage()
    return
  }

  const ruler = host.querySelector<HTMLElement>('[data-measure-ruler]')
  const headerEl = host.querySelector<HTMLElement>('[data-measure-header]')
  const footerEl = host.querySelector<HTMLElement>('[data-measure-footer]')
  if (!ruler || !headerEl || !footerEl) {
    paginatedPages.value = buildFallbackSinglePage()
    return
  }

  const rulerStyle = window.getComputedStyle(ruler)
  const padTop = parseFloat(rulerStyle.paddingTop) || 0
  const padBottom = parseFloat(rulerStyle.paddingBottom) || 0
  const innerPageHeight = ruler.getBoundingClientRect().height - padTop - padBottom
  const headerHeight = headerEl.getBoundingClientRect().height
  const footerHeight = footerEl.getBoundingClientRect().height

  const SAFETY_MARGIN = 10
  const SECTION_GAP = 12
  const maxBodyHeight = Math.max(180, Math.floor(innerPageHeight - headerHeight - footerHeight - SAFETY_MARGIN))

  const orderedKinds: SectionKind[] = []
  if (props.options.showQuantityDetails) orderedKinds.push('quantity')
  orderedKinds.push('bom')
  if (props.options.showSizeBreakdown) orderedKinds.push('breakdown')
  orderedKinds.push('instructions')

  const pages: PageSectionSlice[][] = [[]]
  let usedHeight = 0

  const startNewPage = () => {
    pages.push([])
    usedHeight = 0
  }

  for (const kind of orderedKinds) {
    const metrics = measureSectionHeights(host, kind)
    if (!metrics) continue

    const { headHeight, emptyHeight, rowHeights } = metrics

    if (rowHeights.length === 0) {
      const blockHeight = headHeight + emptyHeight
      if (usedHeight > 0 && usedHeight + blockHeight > maxBodyHeight) {
        startNewPage()
      }
      pages[pages.length - 1].push({
        kind,
        rowStart: 0,
        rowEnd: 0,
        isEmpty: true,
        continued: false,
      })
      usedHeight += blockHeight + SECTION_GAP
      continue
    }

    let cursor = 0
    while (cursor < rowHeights.length) {
      const firstRowHeight = rowHeights[cursor]
      if (usedHeight > 0 && usedHeight + headHeight + firstRowHeight > maxBodyHeight) {
        startNewPage()
      }

      let end = cursor + 1
      let sliceHeight = headHeight + firstRowHeight

      while (end < rowHeights.length && usedHeight + sliceHeight + rowHeights[end] <= maxBodyHeight) {
        sliceHeight += rowHeights[end]
        end++
      }

      pages[pages.length - 1].push({
        kind,
        rowStart: cursor,
        rowEnd: end,
        isEmpty: false,
        continued: cursor > 0,
      })
      usedHeight += sliceHeight + SECTION_GAP
      cursor = end

      if (cursor < rowHeights.length) {
        startNewPage()
      }
    }
  }

  paginatedPages.value = pages.length > 0 ? pages : [[]]
}

function schedulePagination() {
  if (paginateTimer) clearTimeout(paginateTimer)
  paginateTimer = setTimeout(() => {
    paginateTimer = null
    void nextTick(() => {
      runPagination()
    })
  }, 40)
}

function onMeasureImageLoad() {
  schedulePagination()
}

watch(
  () => [props.source, props.options, props.materialMap],
  () => {
    printDateTime.value = formatPrintTodayDateTime()
    schedulePagination()
  },
  { deep: true },
)

onMounted(() => {
  printDateTime.value = formatPrintTodayDateTime()
  schedulePagination()
})

onBeforeUnmount(() => {
  if (paginateTimer) clearTimeout(paginateTimer)
})

function refreshPrintTime() {
  printDateTime.value = formatPrintTodayDateTime()
}

function getSheetOuterHtml(): string {
  return pagesRef.value?.outerHTML ?? ''
}

defineExpose({
  getSheetOuterHtml,
  refreshPrintTime,
  pageCount,
})
</script>

<template>
  <div class="print-sheet-wrapper">
    <!-- Hidden A4 Measurement Host (same width & font for accurate pagination) -->
    <div
      ref="measureHostRef"
      class="measure-host"
      aria-hidden="true"
      :style="{ fontFamily: resolvedFont }"
    >
      <div class="measure-a4-ruler" data-measure-ruler />

      <div data-measure-header>
        <header class="sheet-header">
          <div class="sheet-header-main">
            <div class="sheet-title-row">
              <h1 class="sheet-title">
                {{ options.companyTitle ? `${options.companyTitle} ${labels.docTitle}` : labels.docTitle }}
              </h1>
              <div v-if="options.showLogo" class="sheet-brand">
                <span class="sheet-brand-text">PREMIERE</span>
                <img :src="pplIconUrl" alt="" class="sheet-brand-logo" @load="onMeasureImageLoad" />
                <span class="sheet-brand-text">PACIFIQUE</span>
              </div>
            </div>
            <div class="sheet-meta-grid">
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.sampleOrderNo }}：</span>
                <span class="sheet-meta-value">{{ form.sampleOrderNo || '' }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.sampleType }}：</span>
                <span class="sheet-meta-value">{{ displaySampleType }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.styleNo }}：</span>
                <span class="sheet-meta-value sheet-meta-value--style-no">{{ displayStyleNo }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.deliveryDate }}：</span>
                <span class="sheet-meta-value">{{ displayDeliveryDate }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.styleDesc }}：</span>
                <span class="sheet-meta-value">{{ displayStyleDesc }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.merchandiser }}：</span>
                <span class="sheet-meta-value">{{ form.merchandiser || '' }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.styleDetailDesc }}：</span>
                <span class="sheet-meta-value">{{ displayStyleDetailDesc }}</span>
              </div>
              <div class="sheet-meta-item" />
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.patternMaker }}：</span>
                <span class="sheet-meta-value">{{ form.patternMaker || '' }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.customerStyleNo }}：</span>
                <span class="sheet-meta-value">{{ style.customerStyleNo || '' }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.technician }}：</span>
                <span class="sheet-meta-value">{{ style.technician || '' }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.customer }}：</span>
                <span class="sheet-meta-value">{{ displayCustomer }}</span>
              </div>
            </div>
          </div>
          <div class="sheet-cover-box">
            <img
              v-if="coverImage"
              :src="coverImage.url"
              alt=""
              class="sheet-cover-img"
              @load="onMeasureImageLoad"
            />
            <span v-else class="sheet-cover-empty">暂无款式图</span>
          </div>
        </header>
        <div class="sheet-divider" />
      </div>

      <!-- Measure: 件数明细 -->
      <section v-if="options.showQuantityDetails" data-measure-section="quantity" class="sheet-section">
        <h2 data-measure-title class="sheet-section-title">{{ labels.quantitySection }}</h2>
        <table class="sheet-table sheet-table--compact">
          <thead data-measure-thead>
            <tr>
              <th>{{ labels.color }}</th>
              <th v-for="size in style.sizes" :key="size.id">{{ size.size }}</th>
            </tr>
          </thead>
          <tbody>
            <template v-if="style.colors.length > 0 && style.sizes.length > 0">
              <tr v-for="color in style.colors" :key="color.id" data-measure-row>
                <td>{{ formatPrintColorHeader(color) }}</td>
                <td v-for="size in style.sizes" :key="size.id">{{ getQuantityCell(color.id, size.id) }}</td>
              </tr>
              <tr data-measure-row class="is-subtotal">
                <td>{{ labels.subtotal }}</td>
                <td v-for="size in style.sizes" :key="size.id">
                  {{ formatNumberCompact(quantityTotalsBySize[size.id] ?? 0) }}
                </td>
              </tr>
            </template>
            <tr v-else data-measure-empty>
              <td :colspan="Math.max(style.sizes.length + 1, 2)" class="sheet-empty-cell">
                {{ labels.emptyQuantity }}
              </td>
            </tr>
          </tbody>
        </table>
      </section>

      <!-- Measure: 物料清单 -->
      <section data-measure-section="bom" class="sheet-section">
        <h2 data-measure-title class="sheet-section-title">{{ labels.bomSection }}</h2>
        <table class="sheet-table" :class="{ 'sheet-table--dense': bomIsDense }">
          <colgroup>
            <col :style="{ width: bomColWidths.materialName }" />
            <col :style="{ width: bomColWidths.position }" />
            <col :style="{ width: bomColWidths.composition }" />
            <col :style="{ width: bomColWidths.gramWeight }" />
            <col :style="{ width: bomColWidths.widthOrSpec }" />
            <col :style="{ width: bomColWidths.consumption }" />
            <template v-if="style.colors.length > 0">
              <col v-for="color in style.colors" :key="color.id" :style="{ width: bomColWidths.colorEach }" />
            </template>
            <col v-else :style="{ width: bomColWidths.colorEach }" />
            <col :style="{ width: bomColWidths.remark }" />
          </colgroup>
          <thead data-measure-thead>
            <tr>
              <th>{{ labels.materialName }}</th>
              <th>{{ labels.position }}</th>
              <th>{{ labels.composition }}</th>
              <th>{{ labels.gramWeight }}</th>
              <th>{{ labels.widthOrSpec }}</th>
              <th>{{ labels.consumption }}</th>
              <template v-if="style.colors.length > 0">
                <th v-for="color in style.colors" :key="color.id">
                  {{ formatPrintColorHeader(color) }}
                </th>
              </template>
              <th v-else>{{ labels.materialColor }}</th>
              <th>{{ labels.remark }}</th>
            </tr>
          </thead>
          <tbody>
            <template v-if="bomRows.length > 0">
              <tr v-for="row in bomRows" :key="row.item.id" data-measure-row>
                <td>{{ row.materialName }}</td>
                <td>{{ row.position }}</td>
                <td>{{ row.composition }}</td>
                <td>{{ row.gramWeight }}</td>
                <td>{{ row.widthOrSpec }}</td>
                <td>{{ row.consumption }}</td>
                <template v-if="style.colors.length > 0">
                  <td v-for="(colorVal, idx) in row.colorCells" :key="idx">{{ colorVal }}</td>
                </template>
                <td v-else>{{ row.fallbackColor }}</td>
                <td class="is-left">{{ row.remark }}</td>
              </tr>
            </template>
            <tr v-else data-measure-empty>
              <td :colspan="7 + Math.max(style.colors.length, 1)" class="sheet-empty-cell">
                {{ labels.emptyBom }}
              </td>
            </tr>
          </tbody>
        </table>
      </section>

      <!-- Measure: 物料配码表 -->
      <section v-if="options.showSizeBreakdown" data-measure-section="breakdown" class="sheet-section">
        <h2 data-measure-title class="sheet-section-title">{{ labels.sizeBreakdownSection }}</h2>
        <table class="sheet-table sheet-table--breakdown">
          <colgroup>
            <col :style="{ width: breakdownColWidths.materialName }" />
            <col :style="{ width: breakdownColWidths.position }" />
            <col v-for="sz in breakdownSizes" :key="sz" :style="{ width: breakdownColWidths.sizeEach }" />
          </colgroup>
          <thead data-measure-thead>
            <tr>
              <th>{{ labels.breakdownMaterialName }}</th>
              <th>{{ labels.position }}</th>
              <th v-for="sz in breakdownSizes" :key="sz">{{ sz }}</th>
            </tr>
          </thead>
          <tbody>
            <template v-if="bomSizeVariationBaseRows.length > 0 && breakdownSizes.length > 0">
              <tr v-for="row in bomSizeVariationBaseRows" :key="row.item.id" data-measure-row>
                <td>{{ row.materialName }}</td>
                <td>{{ row.position }}</td>
                <td v-for="sz in breakdownSizes" :key="sz">{{ getBomSizeCellText(row.item, sz) }}</td>
              </tr>
            </template>
            <tr v-else data-measure-empty>
              <td :colspan="Math.max(breakdownSizes.length + 2, 3)" class="sheet-empty-cell">
                {{ labels.emptySizeBreakdown }}
              </td>
            </tr>
          </tbody>
        </table>
      </section>

      <!-- Measure: 说明 -->
      <section data-measure-section="instructions" class="sheet-section">
        <h2 data-measure-title class="sheet-section-title">{{ labels.instructionSection }}</h2>
        <table class="sheet-instructions-table">
          <tbody>
            <template v-if="instructionBlocks.length > 0">
              <tr v-for="block in instructionBlocks" :key="block.key" data-measure-row>
                <td>
                  <div class="sheet-instruction-heading">{{ block.label }}</div>
                  <!-- eslint-disable-next-line vue/no-v-html -->
                  <div class="sheet-instruction-body" v-html="block.html" />
                </td>
              </tr>
            </template>
            <tr v-else data-measure-empty>
              <td class="sheet-empty-cell">{{ labels.emptyInstruction }}</td>
            </tr>
          </tbody>
        </table>
      </section>

      <footer data-measure-footer class="sheet-footer">
        <span class="sheet-footer-item">{{ labels.preparedBy }}：{{ preparedByName }}</span>
        <span class="sheet-footer-item">{{ labels.reviewedBy }}：</span>
        <div class="sheet-footer-right">
          <span class="sheet-footer-item">{{ labels.printDate }}：{{ printDateTime }}</span>
          <span class="sheet-footer-item">{{ labels.pageOf(1, 1) }}</span>
        </div>
      </footer>
    </div>

    <!-- Visible Paginated A4 Pages (WYSIWYG for both Preview and Print) -->
    <div ref="pagesRef" class="print-pages">
      <article
        v-for="(pageBlocks, pageIdx) in paginatedPages"
        :key="pageIdx"
        class="print-page"
        :style="{ fontFamily: resolvedFont }"
      >
        <!-- Repeated Header on EVERY Page -->
        <header class="sheet-header">
          <div class="sheet-header-main">
            <div class="sheet-title-row">
              <h1 class="sheet-title">
                {{ options.companyTitle ? `${options.companyTitle} ${labels.docTitle}` : labels.docTitle }}
              </h1>
              <div v-if="options.showLogo" class="sheet-brand">
                <span class="sheet-brand-text">PREMIERE</span>
                <img :src="pplIconUrl" alt="Logo" class="sheet-brand-logo" />
                <span class="sheet-brand-text">PACIFIQUE</span>
              </div>
            </div>

            <div class="sheet-meta-grid">
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.sampleOrderNo }}：</span>
                <span class="sheet-meta-value">{{ form.sampleOrderNo || '' }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.sampleType }}：</span>
                <span class="sheet-meta-value">{{ displaySampleType }}</span>
              </div>

              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.styleNo }}：</span>
                <span class="sheet-meta-value sheet-meta-value--style-no">{{ displayStyleNo }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.deliveryDate }}：</span>
                <span class="sheet-meta-value">{{ displayDeliveryDate }}</span>
              </div>

              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.styleDesc }}：</span>
                <span class="sheet-meta-value">{{ displayStyleDesc }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.merchandiser }}：</span>
                <span class="sheet-meta-value">{{ form.merchandiser || '' }}</span>
              </div>

              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.styleDetailDesc }}：</span>
                <span class="sheet-meta-value">{{ displayStyleDetailDesc }}</span>
              </div>
              <div class="sheet-meta-item" />

              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.patternMaker }}：</span>
                <span class="sheet-meta-value">{{ form.patternMaker || '' }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.customerStyleNo }}：</span>
                <span class="sheet-meta-value">{{ style.customerStyleNo || '' }}</span>
              </div>

              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.technician }}：</span>
                <span class="sheet-meta-value">{{ style.technician || '' }}</span>
              </div>
              <div class="sheet-meta-item">
                <span class="sheet-meta-label">{{ labels.customer }}：</span>
                <span class="sheet-meta-value">{{ displayCustomer }}</span>
              </div>
            </div>
          </div>

          <div class="sheet-cover-box">
            <img
              v-if="coverImage"
              :src="coverImage.url"
              :alt="coverImage.name || displayStyleNo || '款式图'"
              class="sheet-cover-img"
            />
            <span v-else class="sheet-cover-empty">暂无款式图</span>
          </div>
        </header>

        <div class="sheet-divider" aria-hidden="true" />

        <!-- Paginated Page Body -->
        <div class="sheet-page-body">
          <template v-for="(slice, sIdx) in pageBlocks" :key="`${slice.kind}-${sIdx}`">
            <!-- 件数明细 -->
            <section v-if="slice.kind === 'quantity'" class="sheet-section">
              <h2 class="sheet-section-title">{{ labels.quantitySection }}</h2>
              <table class="sheet-table sheet-table--compact">
                <thead>
                  <tr>
                    <th>{{ labels.color }}</th>
                    <th v-for="size in style.sizes" :key="size.id">
                      {{ size.size }}
                    </th>
                  </tr>
                </thead>
                <tbody>
                  <template v-if="!slice.isEmpty">
                    <tr
                      v-for="color in style.colors.slice(slice.rowStart, Math.min(slice.rowEnd, style.colors.length))"
                      :key="color.id"
                    >
                      <td>{{ formatPrintColorHeader(color) }}</td>
                      <td v-for="size in style.sizes" :key="size.id">
                        {{ getQuantityCell(color.id, size.id) }}
                      </td>
                    </tr>
                    <tr v-if="slice.rowEnd > style.colors.length" class="is-subtotal">
                      <td>{{ labels.subtotal }}</td>
                      <td v-for="size in style.sizes" :key="size.id">
                        {{ formatNumberCompact(quantityTotalsBySize[size.id] ?? 0) }}
                      </td>
                    </tr>
                  </template>
                  <tr v-else>
                    <td :colspan="Math.max(style.sizes.length + 1, 2)" class="sheet-empty-cell">
                      {{ labels.emptyQuantity }}
                    </td>
                  </tr>
                </tbody>
              </table>
            </section>

            <!-- 物料清单 -->
            <section v-else-if="slice.kind === 'bom'" class="sheet-section">
              <h2 class="sheet-section-title">{{ labels.bomSection }}</h2>
              <table class="sheet-table" :class="{ 'sheet-table--dense': bomIsDense }">
                <colgroup>
                  <col :style="{ width: bomColWidths.materialName }" />
                  <col :style="{ width: bomColWidths.position }" />
                  <col :style="{ width: bomColWidths.composition }" />
                  <col :style="{ width: bomColWidths.gramWeight }" />
                  <col :style="{ width: bomColWidths.widthOrSpec }" />
                  <col :style="{ width: bomColWidths.consumption }" />
                  <template v-if="style.colors.length > 0">
                    <col v-for="color in style.colors" :key="color.id" :style="{ width: bomColWidths.colorEach }" />
                  </template>
                  <col v-else :style="{ width: bomColWidths.colorEach }" />
                  <col :style="{ width: bomColWidths.remark }" />
                </colgroup>
                <thead>
                  <tr>
                    <th>{{ labels.materialName }}</th>
                    <th>{{ labels.position }}</th>
                    <th>{{ labels.composition }}</th>
                    <th>{{ labels.gramWeight }}</th>
                    <th>{{ labels.widthOrSpec }}</th>
                    <th>{{ labels.consumption }}</th>
                    <template v-if="style.colors.length > 0">
                      <th v-for="color in style.colors" :key="color.id">
                        {{ formatPrintColorHeader(color) }}
                      </th>
                    </template>
                    <th v-else>{{ labels.materialColor }}</th>
                    <th>{{ labels.remark }}</th>
                  </tr>
                </thead>
                <tbody>
                  <template v-if="!slice.isEmpty">
                    <tr v-for="row in bomRows.slice(slice.rowStart, slice.rowEnd)" :key="row.item.id">
                      <td>{{ row.materialName }}</td>
                      <td>{{ row.position }}</td>
                      <td>{{ row.composition }}</td>
                      <td>{{ row.gramWeight }}</td>
                      <td>{{ row.widthOrSpec }}</td>
                      <td>{{ row.consumption }}</td>
                      <template v-if="style.colors.length > 0">
                        <td v-for="(colorVal, idx) in row.colorCells" :key="idx">
                          {{ colorVal }}
                        </td>
                      </template>
                      <td v-else>{{ row.fallbackColor }}</td>
                      <td class="is-left">{{ row.remark }}</td>
                    </tr>
                  </template>
                  <tr v-else>
                    <td :colspan="7 + Math.max(style.colors.length, 1)" class="sheet-empty-cell">
                      {{ labels.emptyBom }}
                    </td>
                  </tr>
                </tbody>
              </table>
            </section>

            <!-- 物料配码表 -->
            <section v-else-if="slice.kind === 'breakdown'" class="sheet-section">
              <h2 class="sheet-section-title">{{ labels.sizeBreakdownSection }}</h2>
              <table class="sheet-table sheet-table--breakdown">
                <colgroup>
                  <col :style="{ width: breakdownColWidths.materialName }" />
                  <col :style="{ width: breakdownColWidths.position }" />
                  <col v-for="sz in breakdownSizes" :key="sz" :style="{ width: breakdownColWidths.sizeEach }" />
                </colgroup>
                <thead>
                  <tr>
                    <th>{{ labels.breakdownMaterialName }}</th>
                    <th>{{ labels.position }}</th>
                    <th v-for="sz in breakdownSizes" :key="sz">{{ sz }}</th>
                  </tr>
                </thead>
                <tbody>
                  <template v-if="!slice.isEmpty">
                    <tr
                      v-for="row in sliceBreakdownRows(slice.rowStart, slice.rowEnd)"
                      :key="row.item.id"
                    >
                      <td v-if="row.materialRowSpan > 0" :rowspan="row.materialRowSpan">
                        {{ row.materialName }}
                      </td>
                      <td>{{ row.position }}</td>
                      <td v-for="sz in breakdownSizes" :key="sz">
                        {{ getBomSizeCellText(row.item, sz) }}
                      </td>
                    </tr>
                  </template>
                  <tr v-else>
                    <td :colspan="Math.max(breakdownSizes.length + 2, 3)" class="sheet-empty-cell">
                      {{ labels.emptySizeBreakdown }}
                    </td>
                  </tr>
                </tbody>
              </table>
            </section>

            <!-- 说明 -->
            <section v-else-if="slice.kind === 'instructions'" class="sheet-section">
              <h2 class="sheet-section-title">{{ labels.instructionSection }}</h2>
              <table class="sheet-instructions-table">
                <tbody>
                  <template v-if="!slice.isEmpty">
                    <tr
                      v-for="block in instructionBlocks.slice(slice.rowStart, slice.rowEnd)"
                      :key="block.key"
                    >
                      <td>
                        <div class="sheet-instruction-heading">{{ block.label }}</div>
                        <!-- eslint-disable-next-line vue/no-v-html -->
                        <div class="sheet-instruction-body" v-html="block.html" />
                      </td>
                    </tr>
                  </template>
                  <tr v-else>
                    <td class="sheet-empty-cell">{{ labels.emptyInstruction }}</td>
                  </tr>
                </tbody>
              </table>
            </section>
          </template>
        </div>

        <!-- Repeated Footer on EVERY Page -->
        <footer class="sheet-footer">
          <span class="sheet-footer-item">{{ labels.preparedBy }}：{{ preparedByName }}</span>
          <span class="sheet-footer-item">{{ labels.reviewedBy }}：</span>
          <div class="sheet-footer-right">
            <span class="sheet-footer-item">{{ labels.printDate }}：{{ printDateTime }}</span>
            <span class="sheet-footer-item">{{ labels.pageOf(pageIdx + 1, paginatedPages.length) }}</span>
          </div>
        </footer>
      </article>
    </div>
  </div>
</template>

<style scoped>
.print-sheet-wrapper {
  position: relative;
}

.measure-host {
  position: fixed;
  left: -99999px;
  top: 0;
  width: 210mm;
  padding: 10mm;
  box-sizing: border-box;
  visibility: hidden;
  pointer-events: none;
  font-size: 12px;
  line-height: 1.45;
  z-index: -1;
}

.measure-a4-ruler {
  position: absolute;
  left: 0;
  top: 0;
  width: 210mm;
  height: 295mm;
  padding: 10mm;
  box-sizing: border-box;
  pointer-events: none;
}

.print-pages {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.print-page {
  width: 210mm;
  height: 295mm;
  padding: 10mm;
  background: #ffffff;
  color: #111111;
  font-size: 12px;
  line-height: 1.45;
  box-shadow: 0 4px 20px rgba(15, 23, 42, 0.16);
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.sheet-page-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.sheet-header {
  flex-shrink: 0;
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
  box-sizing: border-box;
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
  flex-shrink: 0;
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

.sheet-empty-cell {
  color: #6b7280;
  padding: 8px;
  text-align: center;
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

.sheet-instruction-body :deep(p) {
  margin: 0 0 3px;
}

.sheet-instruction-body :deep(img) {
  max-width: 100%;
  height: auto;
  display: block;
  margin: 4px 0;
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
</style>
