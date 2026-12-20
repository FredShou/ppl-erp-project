<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElCheckbox } from 'element-plus'
import type { ActionCode } from '../../api/actionCodes'
import StatusSwitch from '../../components/StatusSwitch.vue'

const props = defineProps<{
  rows: ActionCode[]
  selection: ReadonlySet<number>
  writable: boolean
  compact: boolean
  measure?: boolean
}>()

const emit = defineEmits<{
  select: [id: number, selected: boolean]
  selectPage: [selected: boolean]
  edit: [row: ActionCode]
  status: [row: ActionCode]
  remove: [row: ActionCode]
}>()

const pageSelection = computed(() => props.rows.filter(row => props.selection.has(row.id)).length)

function rowSpans(same: (a: ActionCode, b: ActionCode) => boolean) {
  const spans = props.rows.map(() => 1)
  if (props.measure || props.compact) return spans

  for (let start = 0; start < props.rows.length;) {
    let end = start + 1
    while (end < props.rows.length && same(props.rows[start], props.rows[end])) {
      spans[end] = 0
      end++
    }
    spans[start] = end - start
    start = end
  }
  return spans
}

const categories = computed(() => rowSpans((a, b) => a.category === b.category))
const groups = computed(() => rowSpans((a, b) => a.category === b.category && a.actionGroup === b.actionGroup))

function categoryLabel(category: string) {
  const label = category.replace(/\s+/g, '')
  return props.compact ? label : Array.from(label).join('\n')
}

function formatDecimal(value: string | null, fractionDigits: number) {
  if (value == null || value === '') return ''
  return Number(value).toLocaleString('en-US', {
    minimumFractionDigits: fractionDigits,
    maximumFractionDigits: 2,
    useGrouping: false,
  })
}
</script>

<template>
  <table class="action-sheet" :class="{ compact }" aria-label="GST系统动作代码总表">
    <colgroup>
      <col v-if="writable" style="width: 3.5%">
      <col style="width: 5%">
      <col style="width: 10%">
      <col style="width: 4%">
      <col style="width: 15%">
      <col style="width: 7%">
      <col style="width: 7%">
      <col style="width: 5.5%">
      <col style="width: 5.5%">
      <col style="width: 10%">
      <col>
      <col style="width: 6%">
      <col :style="{ width: writable ? '9%' : '6%' }">
    </colgroup>
    <thead>
      <tr>
        <th v-if="writable" scope="col">
          <ElCheckbox
            aria-label="选择本页"
            :model-value="rows.length > 0 && pageSelection === rows.length"
            :indeterminate="pageSelection > 0 && pageSelection < rows.length"
            :disabled="!rows.length"
            @change="emit('selectPage', $event === true)"
          />
        </th>
        <th scope="col">分类</th>
        <th scope="col">分组</th>
        <th scope="col">序号</th>
        <th scope="col">动作描述</th>
        <th scope="col">中文缩写</th>
        <th scope="col">动作代码</th>
        <th scope="col">TMU</th>
        <th scope="col">min</th>
        <th scope="col">动素</th>
        <th scope="col">应用范围举例说明</th>
        <th scope="col">状态</th>
        <th scope="col">操作</th>
      </tr>
    </thead>
    <tbody>
      <tr v-for="(row, index) in rows" :key="row.id" :class="'group-' + row.actionGroup.split('.')[0]" @dblclick="emit('edit', row)">
        <td v-if="writable" class="select-cell" @dblclick.stop>
          <div class="sheet-content">
            <ElCheckbox :aria-label="`选择 ${row.code}`" :model-value="selection.has(row.id)" @change="emit('select', row.id, $event === true)" />
          </div>
        </td>
        <td v-if="categories[index]" class="category-cell" :rowspan="categories[index]" data-label="分类">
          <div class="sheet-content">{{ categoryLabel(row.category) }}</div>
        </td>
        <td v-if="groups[index]" class="group-cell" :rowspan="groups[index]" data-label="分组"><div class="sheet-content">{{ row.actionGroup }}</div></td>
        <td class="sheet-data" data-label="序号"><div class="sheet-content">{{ row.sourceSequence }}</div></td>
        <td class="sheet-data text-cell" data-label="动作描述"><div class="sheet-content">{{ row.description }}</div></td>
        <td class="sheet-data" data-label="中文缩写"><div class="sheet-content">{{ row.shortName }}</div></td>
        <td class="sheet-data" data-label="动作代码"><div class="sheet-content">{{ row.code }}</div></td>
        <td class="sheet-data time-cell" data-label="TMU"><div class="sheet-content">{{ formatDecimal(row.tmu, 0) }}</div></td>
        <td class="sheet-data time-cell" data-label="min"><div class="sheet-content">{{ formatDecimal(row.minutes, 2) }}</div></td>
        <td class="sheet-data" data-label="动素"><div class="sheet-content">{{ row.motionElements }}</div></td>
        <td class="text-cell" data-label="应用范围举例说明"><div class="sheet-content">{{ row.applicationScope }}</div></td>
        <td data-label="状态">
          <div class="sheet-content">
            <StatusSwitch :model-value="!row.disabled" :disabled="!writable" @change="emit('status', row)" />
          </div>
        </td>
        <td class="actions-cell" data-label="操作">
          <div class="sheet-content row-actions">
            <ElButton link type="primary" @click="emit('edit', row)">详情</ElButton>
            <ElButton v-if="writable" link type="danger" @click.stop="emit('remove', row)" @dblclick.stop>删除</ElButton>
          </div>
        </td>
      </tr>
    </tbody>
  </table>
</template>

<style scoped>
.action-sheet {
  width: 100%;
  table-layout: fixed;
  border-collapse: collapse;
  font: 14px/1.45 SimSun, "Songti SC", serif;
  color: #222;
  overflow-wrap: anywhere;
}
th, td { border: 1px solid #8b8884; padding: 0; text-align: center; }
th { padding: 5px 3px; background: #f8cdac; }
tbody tr { height: 36px; cursor: pointer; }
.sheet-content { padding: 5px 4px; white-space: pre-line; }
.text-cell { text-align: left; }
.category-cell { background: #fadbdf; font-size: 18px; font-weight: 700; }
.group-cell { font-weight: 700; }
.group-cell, .sheet-data { background-color: var(--group-fill, white); }
.time-cell { color: #c70000; font-variant-numeric: tabular-nums; }
.group-1 { --group-fill: #dae3f5; }
.group-2 { --group-fill: #fce6d5; }
.group-3, .group-7 { --group-fill: #c8e5b3; }
.group-4, .group-8 { --group-fill: #a9e9e4; }
.group-5 { --group-fill: #fadbdf; }
.group-6 { --group-fill: #d6dce5; }
.row-actions { display: flex; flex-wrap: wrap; justify-content: center; gap: 3px 6px; }
.row-actions :deep(.el-button) { margin: 0; }
.action-sheet :deep(.el-checkbox) { height: 20px; }
.action-sheet :deep(.el-tag) { max-width: 100%; height: auto; min-height: 20px; white-space: normal; }
.action-sheet :deep(.el-tag__content) { min-width: 0; overflow-wrap: anywhere; }

.compact, .compact tbody { display: block; }
.compact colgroup, .compact thead { display: none; }
.compact tr {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  height: auto;
  border: 1px solid #8b8884;
}
.compact td { display: block; border: 0; text-align: left; }
.compact .sheet-content { padding: 4px 8px; }
.compact td[data-label]::before {
  display: block;
  padding: 4px 8px 0;
  content: attr(data-label);
  font-weight: 700;
}
.compact .text-cell, .compact .actions-cell, .compact .select-cell { grid-column: 1 / -1; }
.compact .category-cell { font-size: inherit; }
.compact .row-actions { justify-content: flex-start; }
</style>
