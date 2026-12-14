import { onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import type { BaseConfigFilter, BaseConfigRecord, createBaseConfigApi } from '../../api/baseConfig'

export function useBaseConfig<Fields, Row extends BaseConfigRecord, Filter extends BaseConfigFilter>({
  api, title, filename, getFilters, getFields, resetFields, rowLabel, paginateByLayout = false,
}: {
  api: ReturnType<typeof createBaseConfigApi<Fields, Row, Filter>>
  title: string
  filename: string
  getFilters: () => Filter
  getFields: () => Fields
  resetFields: (row?: Row) => void
  rowLabel: (row: Row) => string
  paginateByLayout?: boolean
}) {
  let appliedFilters: Filter = getFilters()
  const tableArea = ref<HTMLDivElement>()
  const rows = shallowRef<Row[]>([])
  const page = ref(1)
  const size = ref(1)
  const total = ref(0)
  const loading = ref(false)
  const loadError = ref('')
  const exporting = ref(false)
  const actionInProgress = ref(false)
  let listRequest: AbortController | undefined

  const editorOpen = ref(false)
  const editingId = ref<number>()
  const editor = ref<FormInstance>()
  const saving = ref(false)
  const formError = ref('')
  let unmounted = false
  let tableResizeObserver: ResizeObserver | undefined

  onMounted(() => {
    const area = tableArea.value
    if (area && !paginateByLayout) {
      size.value = fittingPageSize(area)
      tableResizeObserver = new ResizeObserver(() => {
        const nextSize = fittingPageSize(area)
        if (nextSize === size.value) return

        const firstRecord = (page.value - 1) * size.value
        page.value = Math.floor(firstRecord / nextSize) + 1
        size.value = nextSize
        rows.value = []
        void loadRows()
      })
      tableResizeObserver.observe(area)
    }
    void loadRows()
  })

  onBeforeUnmount(() => {
    unmounted = true
    tableResizeObserver?.disconnect()
    listRequest?.abort()
  })

  function fittingPageSize(area: HTMLDivElement) {
    const style = getComputedStyle(area)
    const rowHeight = Number.parseFloat(style.getPropertyValue('--config-table-row-height'))
    const scrollbarSpace = Number.parseFloat(style.getPropertyValue('--config-table-scrollbar-space'))
    const availableHeight = area.getBoundingClientRect().height - rowHeight - scrollbarSpace
    return Math.min(100, Math.max(1, Math.floor(availableHeight / rowHeight)))
  }

  async function loadRows() {
    if (unmounted) return
    listRequest?.abort()
    const request = new AbortController()
    listRequest = request
    loading.value = true
    loadError.value = ''

    try {
      if (paginateByLayout) {
        const batchSize = 100
        const first = await api.list(appliedFilters, 1, batchSize, request.signal)
        const records = [...first.records]
        for (let index = 2, count = Math.ceil(first.total / batchSize); index <= count; index++) {
          const batch = await api.list(appliedFilters, index, batchSize, request.signal)
          records.push(...batch.records)
        }
        if (!request.signal.aborted) {
          rows.value = records
          total.value = records.length
        }
        return
      }
      const result = await api.list(appliedFilters, page.value, size.value, request.signal)
      if (request.signal.aborted) return

      const lastPage = Math.max(1, Math.ceil(result.total / size.value))
      if (page.value > lastPage) {
        page.value = lastPage
        await loadRows()
        return
      }
      rows.value = result.records
      total.value = result.total
    } catch (error) {
      if (!request.signal.aborted) {
        rows.value = []
        page.value = 1
        total.value = 0
        loadError.value = errorMessage(error, '列表加载失败')
      }
    } finally {
      if (!request.signal.aborted) loading.value = false
    }
  }

  function applyFilters() {
    appliedFilters = getFilters()
    page.value = 1
    void loadRows()
  }

  function changePage(current: number) {
    if (current === page.value) return
    page.value = current
    if (!paginateByLayout) void loadRows()
  }

  function openEditor(row?: Row) {
    editingId.value = row?.id
    resetFields(row)
    formError.value = ''
    editorOpen.value = true
  }

  async function save() {
    if (!editor.value || saving.value) return
    saving.value = true
    formError.value = ''
    try {
      if (!await editor.value.validate().catch(() => false)) return
      await api.save(getFields(), editingId.value)
      editorOpen.value = false
      ElMessage.success('已保存')
      await loadRows()
    } catch (error) {
      formError.value = errorMessage(error, '保存失败')
    } finally {
      saving.value = false
    }
  }

  async function changeRow(row: Row, remove = false) {
    if (actionInProgress.value) return
    actionInProgress.value = true
    const action = remove ? '删除' : row.disabled ? '启用' : '停用'
    try {
      const confirmed = await ElMessageBox.confirm(
        `确定${action}「${rowLabel(row)}」？`,
        `${action}${title}`,
        { type: 'warning', confirmButtonText: action, cancelButtonText: '取消' },
      ).then(() => true, () => false)
      if (!confirmed) return

      if (remove) {
        await api.remove(row.id)
      } else {
        await api.setDisabled(row.id, !row.disabled)
      }
      ElMessage.success(`已${action}`)
      await loadRows()
    } catch (error) {
      ElMessage.error(errorMessage(error, `${action}失败`))
    } finally {
      actionInProgress.value = false
    }
  }

  async function exportRows() {
    exporting.value = true
    try {
      const data = await api.export(appliedFilters)
      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = filename
      link.click()
      window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    } catch (error) {
      ElMessage.error(errorMessage(error, '导出失败'))
    } finally {
      exporting.value = false
    }
  }

  function errorMessage(error: unknown, fallback: string) {
    if (error instanceof TypeError) return '无法连接服务，请检查后端是否已启动'
    return error instanceof Error ? error.message : fallback
  }

  return {
    tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
    editorOpen, editingId, editor, saving, formError,
    applyFilters, changePage, openEditor, save, changeRow, exportRows, loadRows,
  }
}
