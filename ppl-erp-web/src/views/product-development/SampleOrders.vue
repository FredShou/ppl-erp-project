<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

defineOptions({ name: 'SampleOrders' })
import {
  ElButton,
  ElImage,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElPagination,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { Close, Delete, DocumentAdd, FolderOpened, Picture, Printer, Refresh, Search, Suitcase, Tickets } from '@element-plus/icons-vue'
import { sampleOrdersApi } from '../../api/sampleOrders'
import type { SampleOrderSummary } from '../../api/sampleOrders'
import { identity } from '../../auth'
import { setRouteUnsaved } from '../../unsavedChanges'
import SampleOrderChangeLogDialog from './SampleOrderChangeLogDialog.vue'
import SampleOrderEditor from './SampleOrderEditor.vue'
import SampleOrderPrintDialog from './SampleOrderPrintDialog.vue'
import type { SampleOrderPrintSource } from './sampleOrderPrint'
import {
  createBaseSnapshot,
  createDefaultSampleOrderForm,
  createDefaultSampleStyleForm,
  normalizeDetailSnapshot,
  serializeSampleOrderSnapshot,
} from './sampleOrderModel'
import type { SampleOrderTab } from './sampleOrderModel'

const SAMPLE_ORDERS_ROUTE = '/product-development/sample-orders'

let nextTabSeq = 0

function currentOperator(): string {
  return identity.value?.displayName || identity.value?.username || 'FRED'
}

const openTabs = ref<SampleOrderTab[]>([])
const activeTabId = ref<string>('list')

const records = ref<SampleOrderSummary[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const loadingList = ref(false)
const openingOrderId = ref<number | null>(null)
const printingOrderId = ref<number | null>(null)
const printDialogVisible = ref(false)
const printSource = ref<SampleOrderPrintSource | null>(null)
const changeLogVisible = ref(false)
const changeLogOrderId = ref<number | null>(null)
const changeLogOrderLabel = ref('')
let listController: AbortController | undefined

function openChangeLogs(row: SampleOrderSummary) {
  changeLogOrderId.value = row.id
  changeLogOrderLabel.value = row.sampleOrderNo || `暂存 #${row.id}`
  changeLogVisible.value = true
}

async function openPrintOrder(row: SampleOrderSummary) {
  const openTab = openTabs.value.find((item) => item.orderId === row.id)
  if (openTab) {
    printSource.value = {
      form: openTab.form,
      style: openTab.style,
      bomItems: openTab.bomItems,
      images: openTab.images,
      instructions: openTab.instructions,
    }
    printDialogVisible.value = true
    return
  }
  if (printingOrderId.value === row.id) return
  printingOrderId.value = row.id
  try {
    const detail = await sampleOrdersApi.detail(row.id)
    const snapshot = normalizeDetailSnapshot(detail, currentOperator())
    printSource.value = {
      form: snapshot.form,
      style: snapshot.style,
      bomItems: snapshot.bomItems,
      images: snapshot.images,
      instructions: snapshot.instructions,
    }
    printDialogVisible.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载样板单打印数据失败')
  } finally {
    if (printingOrderId.value === row.id) {
      printingOrderId.value = null
    }
  }
}

async function fetchSampleOrders(targetPage = page.value) {
  listController?.abort()
  const controller = new AbortController()
  listController = controller
  loadingList.value = true
  try {
    const result = await sampleOrdersApi.list(keyword.value, targetPage, pageSize.value, controller.signal)
    if (controller.signal.aborted) return
    records.value = result.records
    total.value = result.total
    page.value = targetPage
  } catch (error) {
    if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : '加载样板单列表失败')
  } finally {
    if (listController === controller) {
      loadingList.value = false
    }
  }
}

function createNewTab(): SampleOrderTab {
  const seq = nextTabSeq++
  const id = `new-${seq}`
  const form = createDefaultSampleOrderForm(currentOperator())
  const style = createDefaultSampleStyleForm()
  const bomItems: SampleOrderTab['bomItems'] = []
  const images: SampleOrderTab['images'] = []
  const instructions: SampleOrderTab['instructions'] = {}
  return {
    id,
    title: '样板单 (新建)',
    activeNodeKey: 'root',
    form,
    style,
    bomItems,
    images,
    instructions,
    baseSnapshot: null,
    savedSnapshot: serializeSampleOrderSnapshot({ form, style, bomItems, images, instructions }),
  }
}

function openNewSampleOrder() {
  const tab = createNewTab()
  openTabs.value.push(tab)
  activeTabId.value = tab.id
}

async function openExistingSampleOrder(row: SampleOrderSummary) {
  const existing = openTabs.value.find((item) => item.orderId === row.id)
  if (existing) {
    activeTabId.value = existing.id
    return
  }
  if (openingOrderId.value === row.id) return
  openingOrderId.value = row.id
  try {
    const detail = await sampleOrdersApi.detail(row.id)
    const snapshot = normalizeDetailSnapshot(detail, currentOperator())
    const tab: SampleOrderTab = {
      id: `order-${detail.id}`,
      orderId: detail.id,
      version: detail.version ?? 1,
      title: detail.form.sampleOrderNo
        ? `样板单 (${detail.form.sampleOrderNo})`
        : `样板单 (暂存 #${detail.id})`,
      activeNodeKey: 'root',
      form: snapshot.form,
      style: snapshot.style,
      bomItems: snapshot.bomItems,
      images: snapshot.images,
      instructions: snapshot.instructions,
      baseSnapshot: createBaseSnapshot(snapshot),
      savedSnapshot: serializeSampleOrderSnapshot(snapshot),
    }
    openTabs.value.push(tab)
    activeTabId.value = tab.id
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '打开样板单详情失败')
  } finally {
    if (openingOrderId.value === row.id) {
      openingOrderId.value = null
    }
  }
}

async function deleteSampleOrder(row: SampleOrderSummary) {
  const orderLabel = row.sampleOrderNo || `暂存 #${row.id}`
  try {
    await ElMessageBox.confirm(
      `确定删除样板单「${orderLabel}」吗？删除后无法恢复。`,
      '确认删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await sampleOrdersApi.remove(row.id)
    ElMessage.success('样板单已删除')
    const openTab = openTabs.value.find((item) => item.orderId === row.id)
    if (openTab) {
      removeTab(openTab.id)
    }
    const nextPage = records.value.length === 1 && page.value > 1 ? page.value - 1 : page.value
    void fetchSampleOrders(nextPage)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '删除样板单失败')
  }
}

function isTabDirty(tab: SampleOrderTab): boolean {
  return serializeSampleOrderSnapshot(tab) !== tab.savedSnapshot
}

const dirtyTabIds = computed(() => {
  const ids = new Set<string>()
  for (const tab of openTabs.value) {
    if (isTabDirty(tab)) {
      ids.add(tab.id)
    }
  }
  return ids
})

const hasDirtyTabs = computed(() => dirtyTabIds.value.size > 0)

watch(
  hasDirtyTabs,
  (dirty) => {
    setRouteUnsaved(SAMPLE_ORDERS_ROUTE, dirty)
  },
  { immediate: true },
)

function removeTab(tabId: string) {
  const index = openTabs.value.findIndex((item) => item.id === tabId)
  if (index === -1) return
  openTabs.value.splice(index, 1)
  if (activeTabId.value === tabId) {
    const fallback = openTabs.value[index] ?? openTabs.value[index - 1]
    activeTabId.value = fallback ? fallback.id : 'list'
  }
}

async function closeTab(tabId: string) {
  const tab = openTabs.value.find((item) => item.id === tabId)
  if (!tab) return
  if (dirtyTabIds.value.has(tab.id)) {
    try {
      await ElMessageBox.confirm(
        `「${tab.title}」有未保存的编辑内容，确定放弃修改并关闭吗？`,
        '未保存提示',
        { type: 'warning', confirmButtonText: '放弃并关闭', cancelButtonText: '继续编辑' },
      )
    } catch {
      return
    }
  }
  removeTab(tabId)
}

function handleOrderSaved() {
  void fetchSampleOrders(1)
}

function handleOrderDeleted(tabId: string) {
  removeTab(tabId)
  void fetchSampleOrders(1)
}

function onSearch() {
  void fetchSampleOrders(1)
}

function onPageChange(nextPage: number) {
  void fetchSampleOrders(nextPage)
}

function onSizeChange(nextSize: number) {
  pageSize.value = nextSize
  void fetchSampleOrders(1)
}

onMounted(() => {
  void fetchSampleOrders(1)
})

onBeforeUnmount(() => {
  listController?.abort()
  setRouteUnsaved(SAMPLE_ORDERS_ROUTE, false)
})
</script>

<template>
  <section class="sample-orders-page" aria-label="样板单模块">
    <div class="workbench-panel">
      <div class="workbench-tabs" role="tablist" aria-label="样板单页签">
        <button
          type="button"
          role="tab"
          class="workbench-tab"
          :class="{ 'is-active': activeTabId === 'list' }"
          :aria-selected="activeTabId === 'list'"
          @click="activeTabId = 'list'"
        >
          <Suitcase class="tab-icon" aria-hidden="true" />
          <span>样板单</span>
        </button>

        <div
          v-for="tab in openTabs"
          :key="tab.id"
          role="tab"
          tabindex="0"
          class="workbench-tab"
          :class="{ 'is-active': activeTabId === tab.id }"
          :aria-selected="activeTabId === tab.id"
          @click="activeTabId = tab.id"
          @keydown.enter.prevent="activeTabId = tab.id"
        >
          <Suitcase class="tab-icon" aria-hidden="true" />
          <span>{{ tab.title }}</span>
          <span
            v-if="dirtyTabIds.has(tab.id)"
            class="tab-dirty-dot"
            title="有未保存的编辑内容"
            aria-label="有未保存的编辑内容"
          />
          <button
            type="button"
            class="tab-close"
            :aria-label="`关闭 ${tab.title}`"
            @click.stop="closeTab(tab.id)"
          >
            <Close aria-hidden="true" />
          </button>
        </div>
      </div>

      <div v-if="activeTabId === 'list'" class="list-workbench">
        <div class="list-toolbar" role="toolbar" aria-label="样板单列表操作栏">
          <div class="list-toolbar-left">
            <ElButton size="small" type="primary" :icon="DocumentAdd" @click="openNewSampleOrder">
              新增
            </ElButton>
            <ElButton size="small" :icon="Refresh" :loading="loadingList" @click="fetchSampleOrders()">
              刷新
            </ElButton>
          </div>
          <div class="list-toolbar-right">
            <ElInput
              v-model="keyword"
              size="small"
              clearable
              placeholder="搜索样板单号 / 款号 / 式样 / 客户 / 季节"
              class="list-search-input"
              @keyup.enter="onSearch"
              @clear="onSearch"
            />
            <ElButton size="small" :icon="Search" @click="onSearch">查询</ElButton>
          </div>
        </div>

        <div class="list-table-wrap">
          <ElTable
            v-loading="loadingList"
            :data="records"
            border
            stripe
            size="small"
            height="100%"
            empty-text="暂无样板单数据，点击上方「新增」创建"
            @row-dblclick="openExistingSampleOrder"
          >
            <ElTableColumn prop="sampleOrderNo" label="样板单编号" min-width="130" fixed="left">
              <template #default="{ row }">
                <button
                  type="button"
                  class="order-no-link"
                  :class="{ 'is-draft': !row.sampleOrderNo }"
                  @click="openExistingSampleOrder(row as SampleOrderSummary)"
                >
                  {{ row.sampleOrderNo || '暂存（未编号）' }}
                </button>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="imageUrl" label="图片" width="84" align="center">
              <template #default="{ row }">
                <div v-if="row.imageUrl" class="order-thumb-wrap" @click.stop @dblclick.stop>
                  <ElImage
                    :src="row.imageUrl"
                    :preview-src-list="[row.imageUrl]"
                    preview-teleported
                    fit="contain"
                    lazy
                    class="order-thumb-img"
                  >
                    <template #error>
                      <div class="order-thumb-error">
                        <Picture class="order-thumb-error-icon" aria-hidden="true" />
                      </div>
                    </template>
                  </ElImage>
                </div>
                <span v-else class="order-thumb-empty">-</span>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="orderStatus" label="状态" width="90" align="center">
              <template #default="{ row }">
                <ElTag
                  size="small"
                  :type="row.orderStatus === '暂存' ? 'warning' : 'success'"
                  effect="light"
                >
                  {{ row.orderStatus || '已保存' }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="groupName" label="组别" width="90" show-overflow-tooltip />
            <ElTableColumn prop="season" label="季节" width="95" />
            <ElTableColumn prop="orderDate" label="订单日期" width="110" />
            <ElTableColumn prop="styleNo" label="款号" min-width="115" show-overflow-tooltip />
            <ElTableColumn prop="styleName" label="式样" min-width="130" show-overflow-tooltip />
            <ElTableColumn prop="customer" label="客户" min-width="115" show-overflow-tooltip />
            <ElTableColumn prop="factory" label="厂商" min-width="115" show-overflow-tooltip />
            <ElTableColumn prop="sampleType" label="样板类型" width="100" show-overflow-tooltip />
            <ElTableColumn prop="deliveryDate" label="交付日期" width="110" />
            <ElTableColumn prop="merchandiser" label="外销员" width="95" show-overflow-tooltip />
            <ElTableColumn prop="updatedBy" label="最后修改人" width="100" show-overflow-tooltip />
            <ElTableColumn prop="updatedAt" label="最后修改时间" width="160" />
            <ElTableColumn label="操作" width="235" fixed="right" align="center">
              <template #default="{ row }">
                <ElButton
                  link
                  type="primary"
                  size="small"
                  :icon="FolderOpened"
                  :loading="openingOrderId === row.id"
                  @click="openExistingSampleOrder(row as SampleOrderSummary)"
                >
                  打开
                </ElButton>
                <ElButton
                  link
                  type="primary"
                  size="small"
                  :icon="Printer"
                  :loading="printingOrderId === row.id"
                  @click="openPrintOrder(row as SampleOrderSummary)"
                >
                  打印
                </ElButton>
                <ElButton
                  link
                  type="info"
                  size="small"
                  :icon="Tickets"
                  @click="openChangeLogs(row as SampleOrderSummary)"
                >
                  日志
                </ElButton>
                <ElButton
                  link
                  type="danger"
                  size="small"
                  :icon="Delete"
                  @click="deleteSampleOrder(row as SampleOrderSummary)"
                >
                  删除
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
        </div>

        <div class="list-footer">
          <ElPagination
            v-model:current-page="page"
            v-model:page-size="pageSize"
            :total="total"
            :page-sizes="[20, 50, 100]"
            size="small"
            layout="total, sizes, prev, pager, next"
            @current-change="onPageChange"
            @size-change="onSizeChange"
          />
        </div>
      </div>

      <template v-for="tab in openTabs" :key="tab.id">
        <SampleOrderEditor
          v-show="activeTabId === tab.id"
          :tab="tab"
          :active="activeTabId === tab.id"
          @cancel="closeTab"
          @saved="handleOrderSaved"
          @deleted="handleOrderDeleted"
        />
      </template>
    </div>

    <SampleOrderChangeLogDialog
      v-model="changeLogVisible"
      :order-id="changeLogOrderId"
      :order-label="changeLogOrderLabel"
    />

    <SampleOrderPrintDialog
      v-model="printDialogVisible"
      :source="printSource"
    />
  </section>
</template>

<style scoped>
.sample-orders-page {
  display: flex;
  flex-direction: column;
  height: max(calc(100dvh - var(--erp-header-height) - 2 * var(--erp-main-padding-block)), 520px);
}

.workbench-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
  border: 1px solid #d9e2ef;
  border-radius: 10px;
  background: #fff;
}

.workbench-tabs {
  display: flex;
  flex: none;
  align-items: flex-end;
  gap: 2px;
  overflow-x: auto;
  padding: 6px 10px 0;
  border-bottom: 1px solid #d9e2ef;
  background: #eef3fa;
}

.workbench-tab {
  display: inline-flex;
  flex: none;
  align-items: center;
  gap: 7px;
  height: 34px;
  padding: 0 12px;
  border: 1px solid transparent;
  border-bottom: 0;
  border-radius: 6px 6px 0 0;
  background: transparent;
  color: #4b5d75;
  font: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  user-select: none;
}

.workbench-tab:hover {
  background: rgba(255, 255, 255, 0.55);
  color: #18263c;
}

.workbench-tab.is-active {
  position: relative;
  border-color: #d9e2ef;
  background: #fff;
  color: #18263c;
  font-weight: 600;
}

.workbench-tab.is-active::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: -1px;
  left: 0;
  height: 2px;
  background: #fff;
}

.tab-icon {
  width: 14px;
  height: 14px;
  color: #245bda;
}

.tab-dirty-dot {
  flex: none;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #ef4444;
}

.tab-close {
  display: inline-grid;
  place-items: center;
  width: 16px;
  height: 16px;
  padding: 0;
  border: 0;
  border-radius: 3px;
  background: transparent;
  color: #7c8da5;
  cursor: pointer;
}

.tab-close:hover {
  background: #fee2e2;
  color: #dc2626;
}

.tab-close svg {
  width: 11px;
  height: 11px;
}

.list-workbench {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
}

.list-toolbar {
  display: flex;
  flex: none;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 14px;
  border-bottom: 1px solid #e2e8f1;
  background: #f8fafd;
}

.list-toolbar-left,
.list-toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.list-search-input {
  width: 280px;
}

.list-table-wrap {
  flex: 1;
  min-height: 0;
  padding: 10px 14px 0;
}

.list-table-wrap :deep(.el-table__row) {
  cursor: pointer;
}

.order-no-link {
  padding: 0;
  border: 0;
  background: transparent;
  color: #245bda;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.order-no-link:hover {
  text-decoration: underline;
}

.order-no-link.is-draft {
  color: #b45309;
  font-weight: 500;
}

.order-thumb-wrap {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  padding: 2px;
  border: 1px solid #d9e2ef;
  border-radius: 4px;
  background: #fff;
  vertical-align: middle;
}

.order-thumb-img {
  width: 100%;
  height: 100%;
  display: block;
}

.order-thumb-error {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  background: #f5f7fa;
  color: #9aa8bc;
}

.order-thumb-error-icon {
  width: 16px;
  height: 16px;
}

.order-thumb-empty {
  color: #9aa8bc;
}

.list-footer {
  display: flex;
  flex: none;
  justify-content: flex-end;
  padding: 10px 14px;
  border-top: 1px solid #eef2f7;
  background: #fff;
}
</style>
