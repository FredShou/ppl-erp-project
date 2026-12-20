<script setup lang="ts">
import { computed, nextTick, onActivated, onBeforeUnmount, onDeactivated, onMounted, ref, watch } from 'vue'
import { ElButton, ElInput, ElMessage, ElPopover } from 'element-plus'
import { Close } from '@element-plus/icons-vue'
import { sampleOrdersApi } from '../../api/sampleOrders'
import {
  formatInstructionTypeDisplay,
  productionInstructionTypes,
} from './sampleOrderModel'
import type { SampleOrderInstructions } from './sampleOrderModel'

const props = defineProps<{
  instructionKey: string
  orderNo: string
  styleNo: string
  instructions: SampleOrderInstructions
}>()

const emit = defineEmits<{
  'select-instruction': [key: string]
}>()

const FONT_FAMILIES = [
  'Arial',
  '微软雅黑',
  '宋体',
  '黑体',
  '楷体',
  '仿宋',
  'Calibri',
  'Times New Roman',
  'Verdana',
  'Tahoma',
  'Courier New',
]

const FONT_SIZES = ['8', '9', '10', '11', '12', '14', '16', '18', '20', '22', '24', '28', '36', '48']

const COLOR_SWATCHES = [
  '#000000', '#334155', '#dc2626', '#ea580c', '#d97706', '#16a34a', '#0284c7', '#2563eb', '#7c3aed', '#db2777',
  '#ffffff', '#e2e8f0', '#fecaca', '#fed7aa', '#fef08a', '#bbf7d0', '#bae6fd', '#bfdbfe', '#ddd6fe', '#fbcfe8',
]

const HIGHLIGHT_SWATCHES = [
  'transparent', '#00ffff', '#ffff00', '#a7f3d0', '#bfdbfe', '#fecaca', '#fed7aa', '#e9d5ff', '#f1f5f9',
]

const editorRef = ref<HTMLDivElement>()
const imageInputRef = ref<HTMLInputElement>()
const uploadingImage = ref(false)

const currentFont = ref('Arial')
const currentFontSize = ref('12')
const textColor = ref('#1e293b')
const highlightColor = ref('#00ffff')
const textColorPopoverOpen = ref(false)
const highlightPopoverOpen = ref(false)

const activeFormat = ref({
  bold: false,
  italic: false,
  underline: false,
  alignLeft: true,
  alignCenter: false,
  alignRight: false,
  unorderedList: false,
})

const findOpen = ref(false)
const findQuery = ref('')
const findInputRef = ref<InstanceType<typeof ElInput>>()

let savedRange: Range | null = null
let syncingFromModel = false

const currentInstruction = computed(() =>
  productionInstructionTypes.find((item) => item.key === props.instructionKey) ?? productionInstructionTypes[0],
)

const instructionTypeDisplay = computed(() => formatInstructionTypeDisplay(currentInstruction.value))

const crossInstructionMatches = computed(() => {
  const q = findQuery.value.trim().toLowerCase()
  if (!q) return []
  return productionInstructionTypes
    .map((item) => {
      const html = props.instructions[item.key] || ''
      const plain = htmlToPlainText(html).toLowerCase()
      if (!plain) return null
      let count = 0
      let idx = 0
      while ((idx = plain.indexOf(q, idx)) !== -1) {
        count++
        idx += q.length
      }
      if (count === 0) return null
      return {
        key: item.key,
        code: item.code,
        label: item.label,
        count,
        isCurrent: item.key === props.instructionKey,
      }
    })
    .filter((entry): entry is NonNullable<typeof entry> => entry !== null)
})

const currentMatchCount = computed(() => {
  const matched = crossInstructionMatches.value.find((item) => item.isCurrent)
  return matched ? matched.count : 0
})

function htmlToPlainText(html: string): string {
  if (!html) return ''
  const div = document.createElement('div')
  div.innerHTML = html
  return (div.textContent || '').replace(/\u00a0/g, ' ')
}

function normalizeEditorHtml(raw: string): string {
  const trimmed = raw.trim()
  if (!trimmed || trimmed === '<br>' || trimmed === '<div><br></div>' || trimmed === '<p><br></p>') {
    return ''
  }
  return raw
}

function loadContentForKey(key: string) {
  const el = editorRef.value
  if (!el) return
  syncingFromModel = true
  el.innerHTML = props.instructions[key] || ''
  savedRange = null
  nextTick(() => {
    syncingFromModel = false
    updateToolbarState()
  })
}

function persistCurrentHtml() {
  if (syncingFromModel) return
  const el = editorRef.value
  if (!el) return
  const normalized = normalizeEditorHtml(el.innerHTML)
  if (normalized) {
    props.instructions[props.instructionKey] = normalized
  } else {
    delete props.instructions[props.instructionKey]
  }
}

watch(
  () => props.instructionKey,
  (nextKey) => {
    loadContentForKey(nextKey)
  },
)

function saveSelection() {
  const el = editorRef.value
  const sel = window.getSelection()
  if (!el || !sel || sel.rangeCount === 0) return
  const range = sel.getRangeAt(0)
  if (el.contains(range.commonAncestorContainer)) {
    savedRange = range.cloneRange()
  }
}

function restoreSelection(): boolean {
  const el = editorRef.value
  if (!el) return false
  el.focus()
  if (!savedRange) return false
  const sel = window.getSelection()
  if (!sel) return false
  try {
    sel.removeAllRanges()
    sel.addRange(savedRange)
    return true
  } catch {
    return false
  }
}

function updateToolbarState() {
  const el = editorRef.value
  const sel = window.getSelection()
  if (!el || !sel || sel.rangeCount === 0 || !el.contains(sel.anchorNode)) {
    return
  }
  try {
    activeFormat.value = {
      bold: document.queryCommandState('bold'),
      italic: document.queryCommandState('italic'),
      underline: document.queryCommandState('underline'),
      alignLeft: document.queryCommandState('justifyLeft') || (!document.queryCommandState('justifyCenter') && !document.queryCommandState('justifyRight')),
      alignCenter: document.queryCommandState('justifyCenter'),
      alignRight: document.queryCommandState('justifyRight'),
      unorderedList: document.queryCommandState('insertUnorderedList'),
    }
    const anchorEl = sel.anchorNode?.nodeType === Node.ELEMENT_NODE
      ? (sel.anchorNode as HTMLElement)
      : sel.anchorNode?.parentElement
    if (anchorEl && el.contains(anchorEl)) {
      const style = window.getComputedStyle(anchorEl)
      const primaryFont = style.fontFamily.split(',')[0]?.replace(/['"]/g, '').trim()
      if (primaryFont) {
        const matched = FONT_FAMILIES.find((f) => f.toLowerCase() === primaryFont.toLowerCase())
        if (matched) currentFont.value = matched
      }
      const px = parseFloat(style.fontSize)
      if (!Number.isNaN(px) && px > 0) {
        const pt = Math.round(px * 0.75)
        const nearest = FONT_SIZES.reduce((best, item) =>
          Math.abs(Number(item) - pt) < Math.abs(Number(best) - pt) ? item : best,
        )
        currentFontSize.value = nearest
      }
    }
  } catch {
    // Ignore selection query errors when detached
  }
}

function onSelectionChange() {
  saveSelection()
  updateToolbarState()
}

function execCommand(command: string, value?: string) {
  restoreSelection()
  document.execCommand(command, false, value)
  saveSelection()
  persistCurrentHtml()
  updateToolbarState()
}

function onSelectAll() {
  const el = editorRef.value
  if (!el) return
  el.focus()
  document.execCommand('selectAll', false)
  saveSelection()
  updateToolbarState()
}

function onCut() {
  restoreSelection()
  document.execCommand('cut')
  persistCurrentHtml()
}

function onCopy() {
  restoreSelection()
  document.execCommand('copy')
}

async function onPasteButton() {
  restoreSelection()
  try {
    if (navigator.clipboard?.readText) {
      const text = await navigator.clipboard.readText()
      if (text) {
        document.execCommand('insertText', false, text)
        persistCurrentHtml()
        return
      }
    }
  } catch {
    // Fallback below
  }
  ElMessage.info('请使用 Ctrl+V / ⌘+V 直接粘贴文本或图片')
}

function onUndo() {
  restoreSelection()
  document.execCommand('undo')
  persistCurrentHtml()
  updateToolbarState()
}

function onFontFamilyChange(event: Event) {
  const target = event.target as HTMLSelectElement
  const font = target.value
  currentFont.value = font
  execCommand('fontName', font)
}

function onFontSizeChange(event: Event) {
  const target = event.target as HTMLSelectElement
  const sizePt = target.value
  currentFontSize.value = sizePt
  restoreSelection()
  const el = editorRef.value
  if (!el) return
  const sel = window.getSelection()
  if (sel && sel.rangeCount > 0 && !sel.isCollapsed) {
    document.execCommand('fontSize', false, '7')
    const fonts = el.querySelectorAll('font[size="7"]')
    fonts.forEach((fontEl) => {
      const span = document.createElement('span')
      span.style.fontSize = `${sizePt}pt`
      span.innerHTML = fontEl.innerHTML
      fontEl.replaceWith(span)
    })
  } else {
    const span = document.createElement('span')
    span.style.fontSize = `${sizePt}pt`
    span.innerHTML = '\u200b'
    if (sel && sel.rangeCount > 0) {
      const range = sel.getRangeAt(0)
      range.insertNode(span)
      range.setStart(span.firstChild!, 1)
      range.collapse(true)
      sel.removeAllRanges()
      sel.addRange(range)
    }
  }
  saveSelection()
  persistCurrentHtml()
}

function applyTextColor(color: string) {
  textColor.value = color
  textColorPopoverOpen.value = false
  execCommand('foreColor', color)
}

function applyHighlightColor(color: string) {
  highlightColor.value = color === 'transparent' ? '#ffffff' : color
  highlightPopoverOpen.value = false
  execCommand('hiliteColor', color)
}

function triggerInsertImage() {
  saveSelection()
  imageInputRef.value?.click()
}

async function uploadAndInsertImage(file: File) {
  if (!file.type.startsWith('image/') && !/\.(png|jpe?g|gif|webp|bmp)$/i.test(file.name)) {
    ElMessage.warning('请选择 PNG、JPG、GIF、WEBP 或 BMP 格式的图片')
    return
  }
  uploadingImage.value = true
  try {
    const uploaded = await sampleOrdersApi.uploadImage(file, props.orderNo, props.styleNo)
    restoreSelection()
    const el = editorRef.value
    if (!el) return
    const imgHtml = `<img src="${uploaded.url}" alt="${uploaded.originalFilename || '图片'}" style="max-width:100%;height:auto;display:inline-block;vertical-align:middle;margin:4px 0;" />`
    document.execCommand('insertHTML', false, imgHtml)
    persistCurrentHtml()
    saveSelection()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '插入图片失败')
  } finally {
    uploadingImage.value = false
  }
}

async function onImageInputChange(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  for (const file of files) {
    await uploadAndInsertImage(file)
  }
}

async function onEditorPaste(event: ClipboardEvent) {
  const items = Array.from(event.clipboardData?.items ?? [])
  const imageItem = items.find((item) => item.type.startsWith('image/'))
  if (imageItem) {
    event.preventDefault()
    const file = imageItem.getAsFile()
    if (file) {
      await uploadAndInsertImage(file)
    }
  }
}

function toggleFindBar() {
  findOpen.value = !findOpen.value
  if (findOpen.value) {
    nextTick(() => {
      findInputRef.value?.focus()
    })
  }
}

function findNext(backwards = false) {
  const query = findQuery.value.trim()
  if (!query) return
  const el = editorRef.value
  if (!el) return
  const winFind = (window as unknown as { find?: (...args: unknown[]) => boolean }).find
  if (typeof winFind === 'function') {
    const found = winFind.call(window, query, false, backwards, true, false, false, false)
    if (!found) {
      ElMessage.info('当前指令中未找到匹配内容')
    }
    return
  }
  ElMessage.info(`当前指令匹配 ${currentMatchCount.value} 处`)
}

function jumpToInstruction(key: string) {
  emit('select-instruction', key)
  nextTick(() => {
    if (findQuery.value.trim()) {
      findNext(false)
    }
  })
}

let selectionListenerBound = false

function bindSelectionListener() {
  if (selectionListenerBound) return
  document.addEventListener('selectionchange', onSelectionChange)
  selectionListenerBound = true
}

function unbindSelectionListener() {
  if (!selectionListenerBound) return
  document.removeEventListener('selectionchange', onSelectionChange)
  selectionListenerBound = false
}

onMounted(() => {
  loadContentForKey(props.instructionKey)
  bindSelectionListener()
})

onActivated(() => {
  bindSelectionListener()
})

onDeactivated(() => {
  unbindSelectionListener()
})

onBeforeUnmount(() => {
  unbindSelectionListener()
})
</script>

<template>
  <div class="instruction-panel">
    <div class="instruction-type-bar">
      <label class="type-label">指令类型</label>
      <div class="type-select-mock" aria-label="指令类型">
        <span class="type-select-text">{{ instructionTypeDisplay }}</span>
        <svg class="type-select-caret" viewBox="0 0 12 12" aria-hidden="true">
          <path d="M2.5 4.25 6 7.75l3.5-3.5" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </div>
      <button
        type="button"
        class="find-trigger-btn"
        :class="{ 'is-active': findOpen }"
        title="查找指令内容"
        @click="toggleFindBar"
      >
        <svg class="glasses-icon" viewBox="0 0 24 24" aria-hidden="true">
          <circle cx="7" cy="14" r="3.5" fill="#93c5fd" stroke="#1e293b" stroke-width="1.6" />
          <circle cx="17" cy="14" r="3.5" fill="#93c5fd" stroke="#1e293b" stroke-width="1.6" />
          <path d="M10.5 14h3M3.5 13.5 6 8.5c.4-.8 1.2-1 2-.8M20.5 13.5 18 8.5c-.4-.8-1.2-1-2-.8" fill="none" stroke="#1e293b" stroke-width="1.6" stroke-linecap="round" />
        </svg>
        <span>查找</span>
      </button>
    </div>

    <div v-if="findOpen" class="find-bar">
      <ElInput
        ref="findInputRef"
        v-model="findQuery"
        size="small"
        clearable
        placeholder="输入关键词查找当前或全部生产指令..."
        class="find-input"
        @keyup.enter="findNext(false)"
      />
      <ElButton size="small" @click="findNext(true)">上一个</ElButton>
      <ElButton size="small" type="primary" plain @click="findNext(false)">下一个</ElButton>
      <span v-if="findQuery.trim()" class="find-stats">
        当前匹配 {{ currentMatchCount }} 处
      </span>
      <div v-if="crossInstructionMatches.length > 0" class="find-matches">
        <button
          v-for="m in crossInstructionMatches"
          :key="m.key"
          type="button"
          class="find-match-chip"
          :class="{ 'is-current': m.isCurrent }"
          @click="jumpToInstruction(m.key)"
        >
          ({{ m.code }}) {{ m.label }} ({{ m.count }})
        </button>
      </div>
      <button type="button" class="find-close-btn" aria-label="关闭查找" @click="findOpen = false">
        <Close />
      </button>
    </div>

    <div class="rtf-toolbar" role="toolbar" aria-label="富文本编辑工具栏">
      <!-- 全选 / 剪切 / 复制 / 粘贴 -->
      <button type="button" class="rtf-btn rtf-btn--select-all" title="全选 (Ctrl+A)" @mousedown.prevent @click="onSelectAll">
        <span class="select-all-glyph">A</span>
      </button>
      <button type="button" class="rtf-btn" title="剪切 (Ctrl+X)" @mousedown.prevent @click="onCut">
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <circle cx="5.2" cy="13.2" r="2.1" fill="none" stroke="currentColor" stroke-width="1.35" />
          <circle cx="12.8" cy="13.2" r="2.1" fill="none" stroke="currentColor" stroke-width="1.35" />
          <path d="M6.6 11.6 13.5 3.5M11.4 11.6 4.5 3.5" fill="none" stroke="currentColor" stroke-width="1.35" stroke-linecap="round" />
        </svg>
      </button>
      <button type="button" class="rtf-btn" title="复制 (Ctrl+C)" @mousedown.prevent @click="onCopy">
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <rect x="6" y="5.5" width="8" height="9.5" rx="1" fill="none" stroke="currentColor" stroke-width="1.35" />
          <path d="M11.5 5.5V3.8A1 1 0 0 0 10.5 2.8H4.5a1 1 0 0 0-1 1v8.2a1 1 0 0 0 1 1H6" fill="none" stroke="currentColor" stroke-width="1.35" />
        </svg>
      </button>
      <button type="button" class="rtf-btn" title="粘贴 (Ctrl+V)" @mousedown.prevent @click="onPasteButton">
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <rect x="4" y="4.2" width="10" height="11" rx="1.2" fill="none" stroke="currentColor" stroke-width="1.35" />
          <path d="M6.8 4.2V3.2a.9.9 0 0 1 .9-.9h2.6a.9.9 0 0 1 .9.9v1" fill="none" stroke="currentColor" stroke-width="1.35" />
          <path d="M6.8 8.5h4.4M6.8 11.2h4.4" fill="none" stroke="currentColor" stroke-width="1.25" stroke-linecap="round" />
        </svg>
      </button>

      <span class="rtf-divider" aria-hidden="true" />

      <!-- 撤销 -->
      <button type="button" class="rtf-btn" title="撤销 (Ctrl+Z)" @mousedown.prevent @click="onUndo">
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <path d="M6.2 6.8H3.5V4.1" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" />
          <path d="M3.8 6.8a5.5 5.5 0 1 1-.3 5.2" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" />
        </svg>
      </button>

      <span class="rtf-divider" aria-hidden="true" />

      <!-- 字体与字号 -->
      <div class="rtf-font-select-wrap" title="字体">
        <span class="tt-prefix" aria-hidden="true">T<small>T</small></span>
        <select
          class="rtf-select rtf-select--font"
          :value="currentFont"
          aria-label="字体"
          @mousedown="saveSelection"
          @change="onFontFamilyChange"
        >
          <option v-for="font in FONT_FAMILIES" :key="font" :value="font" :style="{ fontFamily: font }">
            {{ font }}
          </option>
        </select>
      </div>

      <select
        class="rtf-select rtf-select--size"
        :value="currentFontSize"
        title="字号"
        aria-label="字号"
        @mousedown="saveSelection"
        @change="onFontSizeChange"
      >
        <option v-for="sz in FONT_SIZES" :key="sz" :value="sz">{{ sz }}</option>
      </select>

      <!-- 加粗 / 斜体 / 下划线 -->
      <button
        type="button"
        class="rtf-btn rtf-btn--text"
        :class="{ 'is-active': activeFormat.bold }"
        title="加粗 (Ctrl+B)"
        @mousedown.prevent
        @click="execCommand('bold')"
      >
        <strong>B</strong>
      </button>
      <button
        type="button"
        class="rtf-btn rtf-btn--text"
        :class="{ 'is-active': activeFormat.italic }"
        title="斜体 (Ctrl+I)"
        @mousedown.prevent
        @click="execCommand('italic')"
      >
        <em>I</em>
      </button>
      <button
        type="button"
        class="rtf-btn rtf-btn--text"
        :class="{ 'is-active': activeFormat.underline }"
        title="下划线 (Ctrl+U)"
        @mousedown.prevent
        @click="execCommand('underline')"
      >
        <u>U</u>
      </button>

      <!-- 字体颜色 -->
      <ElPopover v-model:visible="textColorPopoverOpen" placement="bottom-start" :width="216" trigger="click">
        <template #reference>
          <button
            type="button"
            class="rtf-btn rtf-btn--color"
            title="字体颜色"
            @mousedown.prevent="saveSelection"
          >
            <span class="color-letter">A</span>
            <span class="color-bar" :style="{ backgroundColor: textColor }" />
          </button>
        </template>
        <div class="color-popover">
          <div class="color-popover-title">字体颜色</div>
          <div class="color-grid">
            <button
              v-for="color in COLOR_SWATCHES"
              :key="color"
              type="button"
              class="color-swatch"
              :style="{ backgroundColor: color }"
              :title="color"
              @mousedown.prevent
              @click="applyTextColor(color)"
            />
          </div>
          <label class="color-custom">
            <span>自定义</span>
            <input type="color" :value="textColor" @input="(e) => applyTextColor((e.target as HTMLInputElement).value)" />
          </label>
        </div>
      </ElPopover>

      <!-- 背景高亮颜色 -->
      <ElPopover v-model:visible="highlightPopoverOpen" placement="bottom-start" :width="206" trigger="click">
        <template #reference>
          <button
            type="button"
            class="rtf-btn rtf-btn--highlight"
            title="背景突出显示颜色"
            @mousedown.prevent="saveSelection"
          >
            <span class="highlight-box" :style="{ backgroundColor: highlightColor }" />
          </button>
        </template>
        <div class="color-popover">
          <div class="color-popover-title">背景高亮色</div>
          <div class="color-grid color-grid--highlight">
            <button
              v-for="color in HIGHLIGHT_SWATCHES"
              :key="color"
              type="button"
              class="color-swatch"
              :class="{ 'is-none': color === 'transparent' }"
              :style="{ backgroundColor: color === 'transparent' ? '#ffffff' : color }"
              :title="color === 'transparent' ? '无高亮' : color"
              @mousedown.prevent
              @click="applyHighlightColor(color)"
            >
              <span v-if="color === 'transparent'">×</span>
            </button>
          </div>
        </div>
      </ElPopover>

      <span class="rtf-divider" aria-hidden="true" />

      <!-- 左对齐 / 居中 / 右对齐 -->
      <button
        type="button"
        class="rtf-btn"
        :class="{ 'is-active': activeFormat.alignLeft }"
        title="左对齐"
        @mousedown.prevent
        @click="execCommand('justifyLeft')"
      >
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <path d="M3 4.5h12M3 7.5h8.5M3 10.5h12M3 13.5h8.5" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" />
        </svg>
      </button>
      <button
        type="button"
        class="rtf-btn"
        :class="{ 'is-active': activeFormat.alignCenter }"
        title="居中对齐"
        @mousedown.prevent
        @click="execCommand('justifyCenter')"
      >
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <path d="M3 4.5h12M4.8 7.5h8.4M3 10.5h12M4.8 13.5h8.4" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" />
        </svg>
      </button>
      <button
        type="button"
        class="rtf-btn"
        :class="{ 'is-active': activeFormat.alignRight }"
        title="右对齐"
        @mousedown.prevent
        @click="execCommand('justifyRight')"
      >
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <path d="M3 4.5h12M6.5 7.5H15M3 10.5h12M6.5 13.5H15" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" />
        </svg>
      </button>

      <span class="rtf-divider" aria-hidden="true" />

      <!-- 项目符号 -->
      <button
        type="button"
        class="rtf-btn"
        :class="{ 'is-active': activeFormat.unorderedList }"
        title="项目符号列表"
        @mousedown.prevent
        @click="execCommand('insertUnorderedList')"
      >
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <circle cx="4" cy="5" r="1.2" fill="currentColor" />
          <circle cx="4" cy="9" r="1.2" fill="currentColor" />
          <circle cx="4" cy="13" r="1.2" fill="currentColor" />
          <path d="M7.2 5H15M7.2 9H15M7.2 13H15" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" />
        </svg>
      </button>

      <span class="rtf-divider" aria-hidden="true" />

      <!-- 插入图片 -->
      <button
        type="button"
        class="rtf-btn rtf-btn--image"
        :disabled="uploadingImage"
        title="插入图片（也可直接 Ctrl+V 粘贴图片）"
        @mousedown.prevent
        @click="triggerInsertImage"
      >
        <svg viewBox="0 0 18 18" aria-hidden="true">
          <rect x="2.5" y="3.2" width="13" height="11.6" rx="1.4" fill="#e0f2fe" stroke="#2563eb" stroke-width="1.3" />
          <circle cx="6.2" cy="6.6" r="1.3" fill="#f59e0b" />
          <path d="M3.2 13.4 7.2 9.4l2.5 2.4 2-2 3.1 3.6Z" fill="#16a34a" />
        </svg>
      </button>
      <input
        ref="imageInputRef"
        type="file"
        accept="image/png,image/jpeg,image/gif,image/webp,image/bmp"
        multiple
        class="sr-only-input"
        @change="onImageInputChange"
      />
      <span v-if="uploadingImage" class="uploading-hint">正在上传图片...</span>
    </div>

    <div class="editor-canvas-wrap">
      <div
        ref="editorRef"
        class="editor-canvas"
        contenteditable="true"
        spellcheck="false"
        :data-placeholder="`在此输入「${currentInstruction.label}」内容，支持图文混排，点击顶部「保存」持久化...`"
        @input="persistCurrentHtml"
        @blur="persistCurrentHtml"
        @keyup="onSelectionChange"
        @mouseup="onSelectionChange"
        @paste="onEditorPaste"
      />
    </div>
  </div>
</template>

<style scoped>
.instruction-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  background: #fff;
}

.instruction-type-bar {
  display: flex;
  flex: none;
  align-items: center;
  gap: 14px;
  padding: 8px 14px;
  border-bottom: 1px solid #e2e8f1;
  background: #fff;
}

.type-label {
  flex: none;
  min-width: 64px;
  color: #18263c;
  font-size: 13px;
  font-weight: 500;
}

.type-select-mock {
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  width: 280px;
  max-width: 100%;
  height: 28px;
  padding: 0 8px 0 10px;
  border: 1px solid #d5dce6;
  border-radius: 3px;
  background: #f5f7fa;
  color: #6b7280;
  font-size: 13px;
  user-select: none;
}

.type-select-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.type-select-caret {
  width: 12px;
  height: 12px;
  flex: none;
  color: #9ca3af;
}

.find-trigger-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 28px;
  padding: 0 10px;
  border: 1px solid transparent;
  border-radius: 4px;
  background: transparent;
  color: #18263c;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: background-color 0.15s, border-color 0.15s;
}

.find-trigger-btn:hover,
.find-trigger-btn.is-active {
  border-color: #cbd5e1;
  background: #eef4ff;
  color: #1d4ed8;
}

.glasses-icon {
  width: 18px;
  height: 18px;
  flex: none;
}

.find-bar {
  display: flex;
  flex: none;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 6px 14px;
  border-bottom: 1px solid #e2e8f1;
  background: #f8fafd;
}

.find-input {
  width: 240px;
}

.find-stats {
  color: #475569;
  font-size: 12px;
}

.find-matches {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.find-match-chip {
  padding: 2px 8px;
  border: 1px solid #cbd5e1;
  border-radius: 12px;
  background: #fff;
  color: #334155;
  font-size: 12px;
  cursor: pointer;
}

.find-match-chip:hover {
  border-color: #3b82f6;
  color: #1d4ed8;
}

.find-match-chip.is-current {
  border-color: #2563eb;
  background: #eff6ff;
  color: #1d4ed8;
  font-weight: 600;
}

.find-close-btn {
  display: inline-grid;
  place-items: center;
  width: 22px;
  height: 22px;
  margin-left: auto;
  padding: 0;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: #64748b;
  cursor: pointer;
}

.find-close-btn:hover {
  background: #e2e8f0;
  color: #1e293b;
}

.find-close-btn svg {
  width: 13px;
  height: 13px;
}

.rtf-toolbar {
  display: flex;
  flex: none;
  flex-wrap: wrap;
  align-items: center;
  gap: 3px;
  padding: 5px 10px;
  border-bottom: 1px solid #d9e2ef;
  background: linear-gradient(180deg, #fafbfd 0%, #f1f5f9 100%);
}

.rtf-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 26px;
  height: 26px;
  padding: 0 5px;
  border: 1px solid transparent;
  border-radius: 3px;
  background: transparent;
  color: #1e293b;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: background-color 0.12s, border-color 0.12s;
}

.rtf-btn:hover:not(:disabled) {
  border-color: #cbd5e1;
  background: #e2e8f0;
}

.rtf-btn.is-active {
  border-color: #93c5fd;
  background: #dbeafe;
  color: #1d4ed8;
}

.rtf-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.rtf-btn svg {
  width: 16px;
  height: 16px;
}

.rtf-btn--select-all .select-all-glyph {
  color: #1e3a8a;
  font-family: Georgia, 'Times New Roman', serif;
  font-size: 16px;
  font-weight: 700;
  line-height: 1;
}

.rtf-btn--text {
  font-family: Georgia, 'Times New Roman', serif;
  font-size: 14px;
}

.rtf-btn--color {
  flex-direction: column;
  gap: 1px;
  padding: 2px 6px;
}

.color-letter {
  font-family: Georgia, 'Times New Roman', serif;
  font-size: 13px;
  font-weight: 700;
  line-height: 1;
}

.color-bar {
  width: 14px;
  height: 3px;
  border-radius: 1px;
}

.highlight-box {
  width: 13px;
  height: 13px;
  border: 1px solid #334155;
  border-radius: 1px;
}

.rtf-divider {
  width: 1px;
  height: 18px;
  margin: 0 4px;
  background: #cbd5e1;
}

.rtf-font-select-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
  height: 26px;
  border: 1px solid #cbd5e1;
  border-radius: 3px;
  background: #fff;
  padding-left: 6px;
}

.tt-prefix {
  color: #334155;
  font-family: Georgia, serif;
  font-size: 12px;
  font-weight: 700;
  line-height: 1;
  margin-right: 4px;
  user-select: none;
}

.tt-prefix small {
  font-size: 9px;
}

.rtf-select {
  height: 24px;
  border: 0;
  background: transparent;
  color: #18263c;
  font-size: 12px;
  outline: none;
  cursor: pointer;
}

.rtf-select--font {
  width: 132px;
  padding-right: 4px;
}

.rtf-select--size {
  width: 52px;
  height: 26px;
  padding: 0 4px;
  border: 1px solid #cbd5e1;
  border-radius: 3px;
  background: #fff;
}

.sr-only-input {
  display: none;
}

.uploading-hint {
  margin-left: 6px;
  color: #2563eb;
  font-size: 12px;
}

.color-popover-title {
  margin-bottom: 8px;
  color: #475569;
  font-size: 12px;
  font-weight: 600;
}

.color-grid {
  display: grid;
  grid-template-columns: repeat(10, 1fr);
  gap: 4px;
}

.color-grid--highlight {
  grid-template-columns: repeat(9, 1fr);
}

.color-swatch {
  display: grid;
  place-items: center;
  width: 16px;
  height: 16px;
  padding: 0;
  border: 1px solid #cbd5e1;
  border-radius: 2px;
  cursor: pointer;
}

.color-swatch:hover {
  transform: scale(1.15);
  border-color: #1d4ed8;
}

.color-swatch.is-none {
  color: #ef4444;
  font-size: 12px;
  line-height: 1;
}

.color-custom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid #e2e8f0;
  color: #475569;
  font-size: 12px;
}

.color-custom input[type='color'] {
  width: 28px;
  height: 20px;
  padding: 0;
  border: 1px solid #cbd5e1;
  background: transparent;
  cursor: pointer;
}

.editor-canvas-wrap {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  background: #fff;
}

.editor-canvas {
  min-height: 100%;
  padding: 14px 18px;
  color: #18263c;
  font-family: Arial, 'Microsoft YaHei', sans-serif;
  font-size: 12pt;
  line-height: 1.6;
  outline: none;
  word-break: break-word;
}

.editor-canvas:empty::before {
  content: attr(data-placeholder);
  color: #94a3b8;
  pointer-events: none;
}

.editor-canvas :deep(ul) {
  padding-left: 24px;
  margin: 6px 0;
  list-style-type: disc;
}

.editor-canvas :deep(ol) {
  padding-left: 24px;
  margin: 6px 0;
  list-style-type: decimal;
}

.editor-canvas :deep(img) {
  max-width: 100%;
  height: auto;
  border-radius: 2px;
}
</style>
