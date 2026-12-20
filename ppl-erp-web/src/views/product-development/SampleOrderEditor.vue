<script setup lang="ts">
import { computed, onActivated, onBeforeUnmount, onDeactivated, onMounted, reactive, ref } from 'vue'
import {
  ElButton,
  ElCascader,
  ElDatePicker,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElEmpty,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElTree,
} from 'element-plus'
import {
  ArrowDown,
  Close,
  CopyDocument,
  Delete,
  Document,
  FolderOpened,
  List,
  Memo,
  Picture,
  Postcard,
  Printer,
  Right,
  Select,
  Suitcase,
  Tickets,
} from '@element-plus/icons-vue'
import { partnerKind } from '../../api/businessPartners'
import { ApiError } from '../../api/http'
import { sampleOrdersApi } from '../../api/sampleOrders'
import type {
  SampleOrderConflictPayload,
  SampleOrderCurrencyOption,
  SampleOrderDetail,
  SampleOrderPartnerKind,
  SampleOrderPartnerOption,
  SampleOrderPersonnelOptions,
  SampleOrderSalesGroupOption,
  SampleOrderSampleTypeOption,
  SampleOrderSeasonOption,
} from '../../api/sampleOrders'
import SampleOrderBomPanel from './SampleOrderBomPanel.vue'
import SampleOrderChangeLogDialog from './SampleOrderChangeLogDialog.vue'
import SampleOrderConflictDialog from './SampleOrderConflictDialog.vue'
import SampleOrderImagePanel from './SampleOrderImagePanel.vue'
import SampleOrderInstructionPanel from './SampleOrderInstructionPanel.vue'
import SampleOrderPrintDialog from './SampleOrderPrintDialog.vue'
import SampleOrderStylePanel from './SampleOrderStylePanel.vue'
import type { SampleOrderPrintSource } from './sampleOrderPrint'
import {
  applyConflictResolutions,
  applyDetailToTab,
  buildSampleOrderTree,
  defaultExpandedTreeKeys,
  formatDateYmd,
  formatPersonnelLabel,
  normalizeDetailSnapshot,
  personnelOptionValue,
} from './sampleOrderModel'
import type { ConflictChoice, SampleOrderTab, TreeNodeItem } from './sampleOrderModel'

const props = withDefaults(
  defineProps<{
    tab: SampleOrderTab
    active?: boolean
  }>(),
  {
    active: true,
  },
)

const isMacPlatform =
  typeof navigator !== 'undefined' && /Mac|iPhone|iPad|iPod/i.test(navigator.platform || navigator.userAgent)
const saveShortcutLabel = isMacPlatform ? '⌘S' : 'Ctrl+S'
const printShortcutLabel = isMacPlatform ? '⌘P' : 'Ctrl+P'

const emit = defineEmits<{
  cancel: [tabId: string]
  saved: [detail: SampleOrderDetail]
  deleted: [tabId: string]
}>()

const saveMode = ref<'save' | 'draft' | null>(null)
const saving = computed(() => saveMode.value !== null)
const deleting = ref(false)
const printDialogVisible = ref(false)
const changeLogVisible = ref(false)
const conflictVisible = ref(false)
const conflictPayload = ref<SampleOrderConflictPayload | null>(null)
const conflictDraftMode = ref(false)
const resolvingConflict = ref(false)
const changeLogOrderLabel = computed(() => {
  const orderNo = form.value.sampleOrderNo.trim()
  if (orderNo) return orderNo
  return props.tab.orderId ? `暂存 #${props.tab.orderId}` : ''
})

const form = computed(() => props.tab.form)
const isDraftOrder = computed(() => !form.value.sampleOrderNo.trim() && form.value.orderStatus === '暂存')
const canSaveDraft = computed(() => !form.value.sampleOrderNo.trim())
const treeData = computed(() =>
  buildSampleOrderTree(
    form.value.sampleOrderNo.trim() || (isDraftOrder.value ? '<暂存>' : '<UNTITLED>'),
    props.tab.style.styleNo,
  ),
)
const treeRef = ref<InstanceType<typeof ElTree>>()
const seasonGroups = ref<SampleOrderSeasonOption[]>([])

const seasonCascaderOptions = computed(() =>
  seasonGroups.value.map((group) => ({
    value: group.seasonCode,
    label: group.seasonCode,
    children: group.options.map((code) => ({
      value: code,
      label: code,
    })),
  })),
)

const seasonCascaderProps = {
  expandTrigger: 'hover' as const,
  emitPath: false,
}

type OrderPartnerKind = SampleOrderPartnerKind

const orderPartnerKinds: OrderPartnerKind[] = ['CUSTOMER', 'AGENT', 'MANUFACTURER']
const PARTNER_PAGE_SIZE = 100

const partnerOptions = reactive<Record<OrderPartnerKind, SampleOrderPartnerOption[]>>({
  CUSTOMER: [],
  AGENT: [],
  MANUFACTURER: [],
})
const initialPartnerOptions: Record<OrderPartnerKind, SampleOrderPartnerOption[]> = {
  CUSTOMER: [],
  AGENT: [],
  MANUFACTURER: [],
}
const partnerLoaded: Record<OrderPartnerKind, boolean> = {
  CUSTOMER: false,
  AGENT: false,
  MANUFACTURER: false,
}
const partnerLoading = reactive<Record<OrderPartnerKind, boolean>>({
  CUSTOMER: false,
  AGENT: false,
  MANUFACTURER: false,
})
const partnerControllers: Partial<Record<OrderPartnerKind, AbortController>> = {}
const partnerSearchTimers: Partial<Record<OrderPartnerKind, ReturnType<typeof setTimeout>>> = {}

const currencies = ref<SampleOrderCurrencyOption[]>([])
const currencyLoading = ref(false)
let currencyController: AbortController | undefined

const salesGroups = ref<SampleOrderSalesGroupOption[]>([])
const salesGroupLoading = ref(false)
let salesGroupController: AbortController | undefined

const sampleTypes = ref<SampleOrderSampleTypeOption[]>([])
const sampleTypeLoading = ref(false)
let sampleTypeController: AbortController | undefined

const personnelOptions = reactive<SampleOrderPersonnelOptions>({
  merchandisers: [],
  patternMakers: [],
  technicians: [],
  buyers: [],
})
const personnelLoading = ref(false)
let personnelController: AbortController | undefined

async function fetchPersonnelOptions() {
  personnelController?.abort()
  const controller = new AbortController()
  personnelController = controller
  personnelLoading.value = true
  try {
    const result = await sampleOrdersApi.personnelOptions(controller.signal)
    if (controller.signal.aborted) return
    personnelOptions.merchandisers = result.merchandisers
    personnelOptions.patternMakers = result.patternMakers
    personnelOptions.technicians = result.technicians
    personnelOptions.buyers = result.buyers
  } catch (error) {
    if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : '加载订单角色人员失败')
  } finally {
    if (personnelController === controller) {
      personnelLoading.value = false
    }
  }
}

function formatCurrencyLabel(currency: SampleOrderCurrencyOption): string {
  const code = currency.code.trim()
  const name = currency.name.trim()
  if (!name || name === code) return code
  return `${code} - ${name}`
}

function formatSalesGroupLabel(group: SampleOrderSalesGroupOption): string {
  const code = group.code.trim()
  const description = group.description.trim()
  if (!description || description === code) return code
  return `${code} - ${description}`
}

function formatSampleTypeLabel(sampleType: SampleOrderSampleTypeOption): string {
  const code = sampleType.code.trim()
  const description = sampleType.description.trim()
  if (!description || description === code) return code
  return `${code} - ${description}`
}

async function fetchSampleTypes() {
  sampleTypeController?.abort()
  const controller = new AbortController()
  sampleTypeController = controller
  sampleTypeLoading.value = true
  try {
    const result = await sampleOrdersApi.sampleTypeOptions(controller.signal)
    if (controller.signal.aborted) return
    sampleTypes.value = result
  } catch (error) {
    if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : '加载样板类型配置失败')
  } finally {
    if (sampleTypeController === controller) {
      sampleTypeLoading.value = false
    }
  }
}

async function fetchSalesGroups() {
  salesGroupController?.abort()
  const controller = new AbortController()
  salesGroupController = controller
  salesGroupLoading.value = true
  try {
    const result = await sampleOrdersApi.salesGroupOptions(controller.signal)
    if (controller.signal.aborted) return
    salesGroups.value = result
    if (!props.tab.orderId && !form.value.groupName.trim() && result.length === 1) {
      form.value.groupName = result[0].code
    }
  } catch (error) {
    if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : '加载销售分组配置失败')
  } finally {
    if (salesGroupController === controller) {
      salesGroupLoading.value = false
    }
  }
}

async function fetchCurrencies() {
  currencyController?.abort()
  const controller = new AbortController()
  currencyController = controller
  currencyLoading.value = true
  try {
    const records = await sampleOrdersApi.currencyOptions(controller.signal)
    if (controller.signal.aborted) return
    currencies.value = records
  } catch (error) {
    if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : '加载货币配置失败')
  } finally {
    if (currencyController === controller) {
      currencyLoading.value = false
    }
  }
}

function formatPartnerLabel(partner: SampleOrderPartnerOption): string {
  const code = partner.code.trim()
  const name = partner.name.trim()
  if (!name || name === code) return code
  return `${code} - ${name}`
}

async function fetchPartnerOptions(kind: OrderPartnerKind, keyword = '', isInitial = false) {
  partnerControllers[kind]?.abort()
  const controller = new AbortController()
  partnerControllers[kind] = controller
  partnerLoading[kind] = true
  try {
    const records = await sampleOrdersApi.partnerOptions(
      kind,
      keyword.trim(),
      PARTNER_PAGE_SIZE,
      controller.signal,
    )
    if (controller.signal.aborted) return
    partnerOptions[kind] = records
    if (isInitial) {
      initialPartnerOptions[kind] = records
      partnerLoaded[kind] = true
    }
  } catch (error) {
    if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : `加载${partnerKind(kind).label}数据失败`)
  } finally {
    if (partnerControllers[kind] === controller) {
      partnerLoading[kind] = false
    }
  }
}

function searchPartners(kind: OrderPartnerKind, keyword: string) {
  const timer = partnerSearchTimers[kind]
  if (timer !== undefined) {
    clearTimeout(timer)
    delete partnerSearchTimers[kind]
  }
  const trimmed = keyword.trim()
  if (!trimmed) {
    partnerControllers[kind]?.abort()
    partnerLoading[kind] = false
    if (partnerLoaded[kind]) {
      partnerOptions[kind] = initialPartnerOptions[kind]
    } else {
      void fetchPartnerOptions(kind, '', true)
    }
    return
  }
  partnerSearchTimers[kind] = setTimeout(() => {
    delete partnerSearchTimers[kind]
    void fetchPartnerOptions(kind, trimmed)
  }, 200)
}

let isDeactivated = false

async function loadReferenceOptions() {
  void Promise.all([
    ...orderPartnerKinds.map((kind) => fetchPartnerOptions(kind, '', true)),
    fetchCurrencies(),
    fetchSalesGroups(),
    fetchSampleTypes(),
    fetchPersonnelOptions(),
  ])
  try {
    seasonGroups.value = await sampleOrdersApi.seasonOptions()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载季节配置失败')
  }
}

function abortPendingRequests() {
  for (const kind of orderPartnerKinds) {
    const timer = partnerSearchTimers[kind]
    if (timer !== undefined) {
      clearTimeout(timer)
      delete partnerSearchTimers[kind]
    }
    partnerControllers[kind]?.abort()
  }
  currencyController?.abort()
  salesGroupController?.abort()
  sampleTypeController?.abort()
  personnelController?.abort()
}

function hasOpenModal(): boolean {
  if (changeLogVisible.value || conflictVisible.value) return true
  if (typeof document === 'undefined') return false
  const overlays = document.querySelectorAll<HTMLElement>('.el-overlay')
  for (const overlay of overlays) {
    if (window.getComputedStyle(overlay).display !== 'none') {
      return true
    }
  }
  return false
}

function onEditorKeydown(event: KeyboardEvent) {
  if (!props.active || isDeactivated) return
  if (event.isComposing || event.altKey || event.shiftKey) return
  if (!(event.metaKey || event.ctrlKey)) return
  const key = event.key.toLowerCase()
  if (key !== 's' && key !== 'p') return
  if (hasOpenModal()) return

  event.preventDefault()
  if (key === 's') {
    if (!saving.value && !deleting.value) {
      onSave()
    }
    return
  }
  if (key === 'p') {
    onPrint()
  }
}

onMounted(() => {
  window.addEventListener('keydown', onEditorKeydown)
  void loadReferenceOptions()
})

onActivated(() => {
  if (!isDeactivated) return
  isDeactivated = false
  window.addEventListener('keydown', onEditorKeydown)
  void loadReferenceOptions()
})

onDeactivated(() => {
  isDeactivated = true
  window.removeEventListener('keydown', onEditorKeydown)
  abortPendingRequests()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onEditorKeydown)
  abortPendingRequests()
})

function findNodePath(nodes: TreeNodeItem[], key: string, trail: string[] = []): string[] | null {
  for (const node of nodes) {
    const nextTrail = [...trail, node.label]
    if (node.key === key) return nextTrail
    if (node.children) {
      const found = findNodePath(node.children, key, nextTrail)
      if (found) return found
    }
  }
  return null
}

const activeNodePath = computed(() => {
  const path = findNodePath(treeData.value, props.tab.activeNodeKey)
  return path ? path.join('\\') : '<UNTITLED>'
})

const operatorSummary = computed(() => {
  const user = form.value.createdBy || 'FRED'
  const today = form.value.createdAt ? form.value.createdAt.slice(0, 10) : formatDateYmd(new Date())
  const updatedBy = form.value.updatedBy || user
  const updatedDate = form.value.updatedAt ? form.value.updatedAt.slice(0, 10) : today
  return `经办人: ${user} ${today}. 最后修改: ${updatedBy} ${updatedDate}`
})

function findNodeByKey(nodes: TreeNodeItem[], key: string): TreeNodeItem | undefined {
  for (const node of nodes) {
    if (node.key === key) return node
    if (node.children) {
      const found = findNodeByKey(node.children, key)
      if (found) return found
    }
  }
  return undefined
}

const activeNode = computed(() => findNodeByKey(treeData.value, props.tab.activeNodeKey) ?? treeData.value[0])

function onNodeClick(data: TreeNodeItem) {
  props.tab.activeNodeKey = data.key
}

function onSelectInstruction(key: string) {
  props.tab.activeNodeKey = key
  treeRef.value?.setCurrentKey(key)
}

function onCurrencyChange(code?: string) {
  if (!code) {
    form.value.exchangeRate = ''
    return
  }
  const matched = currencies.value.find((item) => item.code === code)
  if (matched) {
    form.value.exchangeRate = String(matched.exchangeRate ?? '')
  }
}

function isConflictPayload(data: unknown): data is SampleOrderConflictPayload {
  if (!data || typeof data !== 'object') return false
  const candidate = data as Partial<SampleOrderConflictPayload>
  return Boolean(candidate.latest && candidate.mergedDraft && Array.isArray(candidate.conflicts))
}

function handleSaveSuccess(saved: SampleOrderDetail, draft: boolean, hadOrderNo: boolean, fromConflict = false) {
  const operator = props.tab.form.updatedBy || props.tab.form.createdBy || 'FRED'
  applyDetailToTab(props.tab, saved, operator)
  const orderLabel = saved.form.sampleOrderNo || `暂存 #${saved.id}`
  if (fromConflict) {
    ElMessage.success(`样板单 ${orderLabel} 冲突已解决并合并保存成功`)
  } else if (saved.merged) {
    const other = saved.mergedWithOperator?.trim() || '其他用户'
    ElMessage.success(`已自动合并 ${other} 的修改并保存样板单 ${orderLabel}`)
  } else if (draft) {
    ElMessage.success('暂存成功')
  } else {
    ElMessage.success(
      hadOrderNo
        ? `样板单 ${saved.form.sampleOrderNo} 保存成功`
        : `保存成功，样板单编号：${saved.form.sampleOrderNo}`,
    )
  }
  emit('saved', saved)
}

async function submitSampleOrder(draft: boolean) {
  if (saving.value) return
  if (!draft && !form.value.season.trim()) {
    ElMessage.warning('请选择季节')
    return
  }
  saveMode.value = draft ? 'draft' : 'save'
  try {
    const hadOrderNo = Boolean(props.tab.form.sampleOrderNo.trim())
    const payload = {
      form: props.tab.form,
      style: props.tab.style,
      bomItems: props.tab.bomItems,
      images: props.tab.images,
      instructions: props.tab.instructions,
      draft,
      ...(props.tab.orderId
        ? {
            baseVersion: props.tab.version,
            base: props.tab.baseSnapshot ?? null,
          }
        : {}),
    }
    const saved = props.tab.orderId
      ? await sampleOrdersApi.update(props.tab.orderId, payload)
      : await sampleOrdersApi.create(payload)
    handleSaveSuccess(saved, draft, hadOrderNo)
  } catch (error) {
    if (error instanceof ApiError && error.code === 409 && isConflictPayload(error.data)) {
      if (error.data.conflicts.length > 0) {
        conflictPayload.value = error.data
        conflictDraftMode.value = draft
        conflictVisible.value = true
      } else {
        const operator = props.tab.form.updatedBy || props.tab.form.createdBy || 'FRED'
        applyDetailToTab(props.tab, error.data.latest, operator)
        ElMessage.warning(error.message || '样板单已被其他人更新，已为你刷新到最新版本')
      }
      return
    }
    ElMessage.error(error instanceof Error ? error.message : draft ? '暂存样板单失败' : '保存样板单失败')
  } finally {
    saveMode.value = null
  }
}

async function onResolveConflict(choices: Record<string, ConflictChoice>) {
  if (!props.tab.orderId || !conflictPayload.value || resolvingConflict.value) return
  resolvingConflict.value = true
  try {
    const operator = props.tab.form.updatedBy || props.tab.form.createdBy || 'FRED'
    const hadOrderNo = Boolean(conflictPayload.value.latest.form.sampleOrderNo.trim())
    const resolvedSnapshot = applyConflictResolutions(
      conflictPayload.value.mergedDraft,
      props.tab,
      conflictPayload.value.conflicts,
      choices,
      operator,
    )
    const baseSnapshot = normalizeDetailSnapshot(conflictPayload.value.latest, operator)
    const saved = await sampleOrdersApi.update(props.tab.orderId, {
      ...resolvedSnapshot,
      draft: conflictDraftMode.value,
      baseVersion: conflictPayload.value.latest.version,
      base: baseSnapshot,
    })
    conflictVisible.value = false
    conflictPayload.value = null
    handleSaveSuccess(saved, conflictDraftMode.value, hadOrderNo, true)
  } catch (error) {
    if (error instanceof ApiError && error.code === 409 && isConflictPayload(error.data)) {
      conflictPayload.value = error.data
      ElMessage.warning('合并期间又有新的修改，请重新确认冲突项')
      return
    }
    ElMessage.error(error instanceof Error ? error.message : '合并保存失败')
  } finally {
    resolvingConflict.value = false
  }
}

function onUseLatestFromConflict() {
  if (!conflictPayload.value) return
  const operator = props.tab.form.updatedBy || props.tab.form.createdBy || 'FRED'
  applyDetailToTab(props.tab, conflictPayload.value.latest, operator)
  conflictVisible.value = false
  conflictPayload.value = null
  ElMessage.info('已放弃本地冲突修改并加载服务器最新版本')
}

function onSave() {
  void submitSampleOrder(false)
}

const printSource = computed<SampleOrderPrintSource>(() => {
  const customerCode = form.value.customer.trim()
  const matchedCustomer = partnerOptions.CUSTOMER.find((p) => p.code.trim() === customerCode)
  const sampleTypeCode = form.value.sampleType.trim()
  const matchedSampleType = sampleTypes.value.find((s) => s.code.trim() === sampleTypeCode)
  return {
    form: props.tab.form,
    style: props.tab.style,
    bomItems: props.tab.bomItems,
    images: props.tab.images,
    instructions: props.tab.instructions,
    customerLabel: matchedCustomer?.name?.trim() || '',
    sampleTypeLabel: matchedSampleType?.description?.trim() || '',
  }
})

function onPrint() {
  printDialogVisible.value = true
}

function onSaveDraft() {
  void submitSampleOrder(true)
}

async function onDelete() {
  if (!props.tab.orderId || deleting.value) return
  const orderLabel = props.tab.form.sampleOrderNo || `暂存 #${props.tab.orderId}`
  try {
    await ElMessageBox.confirm(
      `确定删除样板单「${orderLabel}」吗？删除后无法恢复。`,
      '确认删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  deleting.value = true
  try {
    await sampleOrdersApi.remove(props.tab.orderId)
    ElMessage.success('样板单已删除')
    emit('deleted', props.tab.id)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '删除样板单失败')
  } finally {
    deleting.value = false
  }
}

function onCancel() {
  emit('cancel', props.tab.id)
}

function onToolbarNotice(label: string) {
  ElMessage.info(`「${label}」功能将在后续接入`)
}

function onOpenChangeLogs() {
  if (!props.tab.orderId) {
    ElMessage.info('样板单尚未保存，暂无改动日志')
    return
  }
  changeLogVisible.value = true
}
</script>

<template>
  <div class="sample-editor">
    <div class="editor-toolbar" role="toolbar" aria-label="样板单操作栏">
      <div class="toolbar-group">
        <ElButton
          size="small"
          text
          :icon="Printer"
          :title="`打印 (${printShortcutLabel})`"
          @click="onPrint"
        >
          打印
          <kbd class="shortcut-hint">{{ printShortcutLabel }}</kbd>
        </ElButton>
        <ElButton
          size="small"
          type="primary"
          plain
          :icon="Select"
          :loading="saveMode === 'save'"
          :disabled="saveMode === 'draft'"
          :title="`保存 (${saveShortcutLabel})`"
          @click="onSave"
        >
          保存
          <kbd class="shortcut-hint">{{ saveShortcutLabel }}</kbd>
        </ElButton>
        <ElButton
          v-if="canSaveDraft"
          size="small"
          type="warning"
          plain
          :icon="Document"
          :loading="saveMode === 'draft'"
          :disabled="saveMode === 'save'"
          @click="onSaveDraft"
        >
          暂存
        </ElButton>
        <ElButton size="small" text :icon="Close" @click="onCancel">取消</ElButton>
        <ElButton
          size="small"
          text
          :icon="Tickets"
          :disabled="!tab.orderId"
          @click="onOpenChangeLogs"
        >
          改动日志
        </ElButton>
      </div>

      <span class="toolbar-divider" aria-hidden="true" />

      <div class="toolbar-group">
        <ElButton size="small" text :icon="Memo" @click="onToolbarNotice('说明')">说明</ElButton>
        <ElDropdown trigger="click" @command="onToolbarNotice">
          <ElButton size="small" text :icon="CopyDocument">
            复制
            <ArrowDown class="btn-caret" aria-hidden="true" />
          </ElButton>
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem command="复制当前样板单">复制当前样板单</ElDropdownItem>
              <ElDropdownItem command="从历史样板单复制">从历史样板单复制</ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
        <ElButton
          size="small"
          text
          :icon="Delete"
          :disabled="!tab.orderId"
          :loading="deleting"
          @click="onDelete"
        >
          移除
        </ElButton>
      </div>

      <span class="toolbar-divider" aria-hidden="true" />

      <div class="toolbar-group">
        <ElButton size="small" text :icon="FolderOpened" @click="onToolbarNotice('文件管理')">文件管理</ElButton>
      </div>
    </div>

    <div class="editor-body">
      <aside class="tree-pane" aria-label="样板单结构树">
        <div class="tree-pane-header">样板单</div>
        <div class="tree-pane-scroll">
          <ElTree
            ref="treeRef"
            :data="treeData"
            node-key="key"
            :default-expanded-keys="defaultExpandedTreeKeys"
            :current-node-key="tab.activeNodeKey"
            :expand-on-click-node="false"
            highlight-current
            @node-click="onNodeClick"
          >
            <template #default="{ data }">
              <span class="tree-node-label" :class="`is-${data.kind}`">
                <Suitcase v-if="data.kind === 'root'" class="tree-icon icon-root" aria-hidden="true" />
                <span v-else-if="data.kind === 'style'" class="shirt-badge" aria-hidden="true">衣</span>
                <List v-else-if="data.kind === 'bom'" class="tree-icon icon-bom" aria-hidden="true" />
                <Picture v-else-if="data.kind === 'image'" class="tree-icon icon-image" aria-hidden="true" />
                <Memo v-else-if="data.kind === 'instruction-group'" class="tree-icon icon-group" aria-hidden="true" />
                <Document v-else class="tree-icon icon-doc" aria-hidden="true" />
                <span class="tree-text">{{ data.label }}</span>
                <span
                  v-if="data.kind === 'instruction' && tab.instructions[data.key]"
                  class="instruction-filled-dot"
                  title="已填写内容"
                  aria-hidden="true"
                />
              </span>
            </template>
          </ElTree>
        </div>
      </aside>

      <section class="detail-pane">
        <header class="detail-header">
          <span class="detail-title">{{ activeNodePath }}</span>
          <span v-if="tab.activeNodeKey === 'root'" class="detail-meta" :title="operatorSummary">
            {{ operatorSummary }}
          </span>
        </header>

        <div v-if="tab.activeNodeKey === 'root'" class="form-scroll">
          <div class="form-sheet">
            <div class="field-row field-row--pair">
              <label class="field-label">样板单</label>
              <div class="field-control field-control--with-indicator">
                <Right class="required-pointer" aria-hidden="true" />
                <ElInput
                  v-model="form.sampleOrderNo"
                  class="required-highlight sample-order-no-input"
                  size="small"
                  disabled
                  placeholder="保存后由系统自动生成"
                />
              </div>
              <label class="field-label field-label--right">组别</label>
              <div class="field-control">
                <ElSelect
                  v-model="form.groupName"
                  size="small"
                  clearable
                  filterable
                  :loading="salesGroupLoading"
                  placeholder=""
                >
                  <ElOption
                    v-for="item in salesGroups"
                    :key="item.code"
                    :label="formatSalesGroupLabel(item)"
                    :value="item.code"
                  />
                </ElSelect>
              </div>
            </div>

            <div class="field-row field-row--pair">
              <label class="field-label">订单日期</label>
              <div class="field-control">
                <ElDatePicker
                  v-model="form.orderDate"
                  type="date"
                  size="small"
                  value-format="YYYY/MM/DD"
                  format="YYYY/MM/DD"
                  :clearable="true"
                />
              </div>
              <label class="field-label field-label--right">季节</label>
              <div class="field-control">
                <ElCascader
                  v-model="form.season"
                  class="required-highlight"
                  :options="seasonCascaderOptions"
                  :props="seasonCascaderProps"
                  :show-all-levels="false"
                  size="small"
                  clearable
                  filterable
                  placeholder=""
                />
              </div>
            </div>

            <div class="field-row field-row--pair">
              <label class="field-label">编号</label>
              <div class="field-control">
                <ElInput v-model="form.code" size="small" />
              </div>
              <label class="field-label field-label--right">式样</label>
              <div class="field-control">
                <ElInput v-model="form.styleName" size="small" />
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">客户</label>
              <div class="field-control field-control--customer">
                <ElSelect
                  v-model="form.customer"
                  size="small"
                  clearable
                  filterable
                  remote
                  remote-show-suffix
                  :loading="partnerLoading.CUSTOMER"
                  :remote-method="(query: string) => searchPartners('CUSTOMER', query)"
                  placeholder=""
                >
                  <ElOption
                    v-for="item in partnerOptions.CUSTOMER"
                    :key="item.id"
                    :label="formatPartnerLabel(item)"
                    :value="item.code"
                  />
                </ElSelect>
                <ElButton
                  size="small"
                  class="customer-lookup-btn"
                  :icon="Postcard"
                  title="查看客户资料"
                  @click="onToolbarNotice('客户资料快捷查看')"
                />
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">代理商</label>
              <div class="field-control">
                <ElSelect
                  v-model="form.agent"
                  size="small"
                  clearable
                  filterable
                  remote
                  remote-show-suffix
                  :loading="partnerLoading.AGENT"
                  :remote-method="(query: string) => searchPartners('AGENT', query)"
                  placeholder=""
                >
                  <ElOption
                    v-for="item in partnerOptions.AGENT"
                    :key="item.id"
                    :label="formatPartnerLabel(item)"
                    :value="item.code"
                  />
                </ElSelect>
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">厂商</label>
              <div class="field-control">
                <ElSelect
                  v-model="form.factory"
                  size="small"
                  clearable
                  filterable
                  remote
                  remote-show-suffix
                  :loading="partnerLoading.MANUFACTURER"
                  :remote-method="(query: string) => searchPartners('MANUFACTURER', query)"
                  placeholder=""
                >
                  <ElOption
                    v-for="item in partnerOptions.MANUFACTURER"
                    :key="item.id"
                    :label="formatPartnerLabel(item)"
                    :value="item.code"
                  />
                </ElSelect>
              </div>
            </div>

            <div class="field-row field-row--pair">
              <label class="field-label">样板类型</label>
              <div class="field-control">
                <ElSelect
                  v-model="form.sampleType"
                  size="small"
                  clearable
                  filterable
                  :loading="sampleTypeLoading"
                  placeholder=""
                >
                  <ElOption
                    v-for="item in sampleTypes"
                    :key="item.code"
                    :label="formatSampleTypeLabel(item)"
                    :value="item.code"
                  />
                </ElSelect>
              </div>
              <label class="field-label field-label--right">交付日期</label>
              <div class="field-control">
                <ElDatePicker
                  v-model="form.deliveryDate"
                  type="date"
                  size="small"
                  value-format="YYYY/MM/DD"
                  format="YYYY/MM/DD"
                />
              </div>
            </div>

            <div class="field-row field-row--pair">
              <label class="field-label">外销员</label>
              <div class="field-control">
                <ElSelect
                  v-model="form.merchandiser"
                  size="small"
                  clearable
                  filterable
                  :loading="personnelLoading"
                  no-data-text="暂无外销员，请在用户管理中分配"
                  placeholder=""
                >
                  <ElOption
                    v-for="item in personnelOptions.merchandisers"
                    :key="item.id"
                    :label="formatPersonnelLabel(item)"
                    :value="personnelOptionValue(item)"
                  />
                </ElSelect>
              </div>
              <label class="field-label field-label--right">版师</label>
              <div class="field-control">
                <ElSelect
                  v-model="form.patternMaker"
                  size="small"
                  clearable
                  filterable
                  :loading="personnelLoading"
                  no-data-text="暂无版师，请在用户管理中分配"
                  placeholder=""
                >
                  <ElOption
                    v-for="item in personnelOptions.patternMakers"
                    :key="item.id"
                    :label="formatPersonnelLabel(item)"
                    :value="personnelOptionValue(item)"
                  />
                </ElSelect>
              </div>
            </div>

            <div class="field-row field-row--pair">
              <label class="field-label">货币</label>
              <div class="field-control">
                <ElSelect
                  v-model="form.currency"
                  size="small"
                  clearable
                  filterable
                  :loading="currencyLoading"
                  placeholder=""
                  @change="onCurrencyChange"
                >
                  <ElOption
                    v-for="item in currencies"
                    :key="item.id"
                    :label="formatCurrencyLabel(item)"
                    :value="item.code"
                  />
                </ElSelect>
              </div>
              <label class="field-label field-label--right">汇率</label>
              <div class="field-control">
                <ElInput v-model="form.exchangeRate" size="small" />
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">制版完成日期</label>
              <div class="field-control">
                <ElDatePicker
                  v-model="form.patternFinishDate"
                  type="date"
                  size="small"
                  value-format="YYYY/MM/DD"
                  format="YYYY/MM/DD"
                />
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">样衣完成日期</label>
              <div class="field-control">
                <ElDatePicker
                  v-model="form.sampleFinishDate"
                  type="date"
                  size="small"
                  value-format="YYYY/MM/DD"
                  format="YYYY/MM/DD"
                />
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">第几轮打样</label>
              <div class="field-control">
                <ElInput v-model="form.roundNo" size="small" />
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">工时 (s)</label>
              <div class="field-control">
                <ElInput v-model="form.workSeconds" size="small" />
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">GST</label>
              <div class="field-control">
                <ElInput v-model="form.gst" size="small" />
              </div>
            </div>

            <div class="field-row field-row--full">
              <label class="field-label">工价</label>
              <div class="field-control">
                <ElInput v-model="form.laborPrice" size="small" />
              </div>
            </div>
          </div>

          <div class="audit-divider" />

          <div class="form-sheet form-sheet--audit">
            <div class="field-row field-row--pair">
              <label class="field-label">创建人</label>
              <div class="field-control">
                <ElInput v-model="form.createdBy" size="small" readonly class="readonly-field" />
              </div>
              <label class="field-label field-label--right">创建日期</label>
              <div class="field-control">
                <ElInput v-model="form.createdAt" size="small" readonly class="readonly-field" />
              </div>
            </div>

            <div class="field-row field-row--pair">
              <label class="field-label">最后修改人</label>
              <div class="field-control">
                <ElInput v-model="form.updatedBy" size="small" readonly class="readonly-field" />
              </div>
              <label class="field-label field-label--right">最后修改日期</label>
              <div class="field-control">
                <ElInput v-model="form.updatedAt" size="small" readonly class="readonly-field" />
              </div>
            </div>

            <div class="field-row field-row--pair">
              <label class="field-label">订单状态</label>
              <div class="field-control">
                <ElInput v-model="form.orderStatus" size="small" readonly class="readonly-field" />
              </div>
              <label class="field-label field-label--right">状态日期</label>
              <div class="field-control">
                <ElInput v-model="form.statusDate" size="small" readonly class="readonly-field" />
              </div>
            </div>

            <div class="field-row field-row--full field-row--textarea">
              <label class="field-label">状态备注</label>
              <div class="field-control">
                <ElInput
                  v-model="form.statusRemark"
                  type="textarea"
                  :rows="3"
                  resize="none"
                  readonly
                  class="readonly-field"
                />
              </div>
            </div>
          </div>
        </div>

        <SampleOrderStylePanel
          v-else-if="tab.activeNodeKey === 'style-new'"
          :style-data="tab.style"
          :technician-options="personnelOptions.technicians"
          :personnel-loading="personnelLoading"
        />

        <SampleOrderBomPanel
          v-else-if="tab.activeNodeKey === 'bom'"
          :order-no="tab.form.sampleOrderNo"
          :style-no="tab.style.styleNo"
          :items="tab.bomItems"
          :style-colors="tab.style.colors"
          :style-sizes="tab.style.sizes"
          :buyer-options="personnelOptions.buyers"
          :personnel-loading="personnelLoading"
        />

        <SampleOrderImagePanel
          v-else-if="tab.activeNodeKey === 'images'"
          :order-no="tab.form.sampleOrderNo"
          :style-no="tab.style.styleNo"
          :items="tab.images"
        />

        <SampleOrderInstructionPanel
          v-else-if="activeNode.kind === 'instruction'"
          :instruction-key="activeNode.key"
          :order-no="tab.form.sampleOrderNo"
          :style-no="tab.style.styleNo"
          :instructions="tab.instructions"
          @select-instruction="onSelectInstruction"
        />

        <div v-else class="subnode-placeholder">
          <ElEmpty :description="`「${activeNode.label}」明细界面待后续设计`" :image-size="72">
            <ElButton size="small" type="primary" plain @click="tab.activeNodeKey = 'root'">
              返回主表 (&lt;UNTITLED&gt;)
            </ElButton>
          </ElEmpty>
        </div>
      </section>
    </div>

    <SampleOrderChangeLogDialog
      v-model="changeLogVisible"
      :order-id="tab.orderId"
      :order-label="changeLogOrderLabel"
    />

    <SampleOrderConflictDialog
      v-model="conflictVisible"
      :order-label="changeLogOrderLabel"
      :conflict-payload="conflictPayload"
      :submitting="resolvingConflict"
      @resolve="onResolveConflict"
      @use-latest="onUseLatestFromConflict"
    />

    <SampleOrderPrintDialog
      v-model="printDialogVisible"
      :source="printSource"
    />
  </div>
</template>

<style scoped>
.sample-editor {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  background: #fff;
}

.editor-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  padding: 6px 12px;
  border-bottom: 1px solid #e2e8f1;
  background: #f8fafd;
}

.toolbar-group {
  display: inline-flex;
  align-items: center;
  gap: 2px;
}

.toolbar-divider {
  width: 1px;
  height: 18px;
  margin: 0 6px;
  background: #d6dfec;
}

.btn-caret {
  width: 12px;
  height: 12px;
  margin-left: 3px;
}

.shortcut-hint {
  margin-left: 5px;
  padding: 0 4px;
  border: 1px solid currentColor;
  border-radius: 3px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 10px;
  line-height: 15px;
  opacity: 0.65;
}

.editor-body {
  display: grid;
  flex: 1;
  grid-template-columns: 228px minmax(0, 1fr);
  min-height: 0;
}

.tree-pane {
  display: flex;
  flex-direction: column;
  min-height: 0;
  border-right: 1px solid #e2e8f1;
  background: #fcfdff;
}

.tree-pane-header {
  flex: none;
  padding: 7px 12px;
  border-bottom: 1px solid #e6ecf5;
  background: #f1f5fb;
  color: #263951;
  font-size: 13px;
  font-weight: 600;
}

.tree-pane-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 6px 4px;
}

.tree-pane-scroll :deep(.el-tree) {
  background: transparent;
  font-size: 13px;
  color: #263951;
}

.tree-pane-scroll :deep(.el-tree-node__content) {
  height: 26px;
  border-radius: 4px;
}

.tree-pane-scroll :deep(.el-tree--highlight-current .el-tree-node.is-current > .el-tree-node__content) {
  background: #e6effe;
  color: #1c4cc2;
  font-weight: 600;
}

.tree-node-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.tree-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.instruction-filled-dot {
  flex: none;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #2563eb;
}

.tree-icon {
  flex: none;
  width: 14px;
  height: 14px;
}

.icon-root { color: #245bda; }
.icon-bom { color: #2b7a78; }
.icon-image { color: #6b46c1; }
.icon-group { color: #2f855a; }
.icon-doc { color: #64748b; }

.shirt-badge {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 15px;
  height: 15px;
  border-radius: 3px;
  background: #dc2626;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
}

.detail-pane {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  background: #f6f8fc;
}

.detail-header {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 7px 16px;
  border-bottom: 1px solid #e2e8f1;
  background: #edf2fa;
  font-size: 13px;
}

.detail-title {
  color: #18263c;
  font-weight: 650;
}

.detail-meta {
  overflow: hidden;
  color: #245bda;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.form-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 12px 18px 18px;
}

.form-sheet {
  display: flex;
  flex-direction: column;
  gap: 7px;
  max-width: 980px;
}

.field-row {
  display: grid;
  align-items: center;
  gap: 8px;
}

.field-row--pair {
  grid-template-columns: 112px minmax(0, 1fr) 112px minmax(0, 1fr);
}

.field-row--full {
  grid-template-columns: 112px minmax(0, 1fr);
}

.field-row--textarea {
  align-items: start;
}

.field-row--textarea .field-label {
  padding-top: 4px;
}

.field-label {
  color: #1f2f46;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
}

.field-label--right {
  padding-left: 16px;
  text-align: right;
}

.field-control {
  display: flex;
  align-items: center;
  min-width: 0;
}

.field-control :deep(.el-input),
.field-control :deep(.el-select),
.field-control :deep(.el-cascader),
.field-control :deep(.el-date-editor) {
  width: 100%;
}

.field-control--with-indicator {
  position: relative;
}

.required-pointer {
  flex: none;
  width: 15px;
  height: 15px;
  margin-right: 4px;
  color: #ca8a04;
}

.required-highlight :deep(.el-select__wrapper),
.required-highlight :deep(.el-input__wrapper) {
  background-color: #fff799;
  box-shadow: 0 0 0 1px #d9b826 inset;
}

.required-highlight :deep(.el-select__wrapper.is-focused),
.required-highlight :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px #245bda inset;
}

.field-control--customer {
  gap: 6px;
}

.customer-lookup-btn {
  flex: none;
  padding-inline: 8px;
}

.audit-divider {
  max-width: 980px;
  height: 1px;
  margin: 12px 0;
  background: #dce3ee;
}

.readonly-field :deep(.el-input__wrapper),
.readonly-field :deep(.el-textarea__inner) {
  background-color: #eef2f7;
  color: #394960;
  box-shadow: 0 0 0 1px #d6dfec inset;
}

.sample-order-no-input :deep(.el-input__wrapper) {
  background-color: #eef2f7;
  box-shadow: 0 0 0 1px #d6dfec inset;
  cursor: not-allowed;
  user-select: none;
}

.sample-order-no-input :deep(.el-input__inner) {
  color: #1e293b;
  -webkit-text-fill-color: #1e293b;
  font-weight: 600;
  cursor: not-allowed;
  user-select: none;
  pointer-events: none;
}

.subnode-placeholder {
  display: grid;
  flex: 1;
  place-items: center;
  padding: 24px;
}

@media (max-width: 960px) {
  .editor-body {
    grid-template-columns: 1fr;
  }

  .tree-pane {
    max-height: 220px;
    border-right: 0;
    border-bottom: 1px solid #e2e8f1;
  }

  .field-row--pair {
    grid-template-columns: 104px minmax(0, 1fr);
  }

  .field-label--right {
    padding-left: 0;
    text-align: left;
  }
}
</style>
