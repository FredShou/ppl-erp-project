<script setup lang="ts">
import { ref } from 'vue'
import { ElInput, ElMessage, ElOption, ElSelect } from 'element-plus'
import type { SampleOrderPersonnelOption } from '../../api/sampleOrders'
import StyleColorDialog from './StyleColorDialog.vue'
import StyleSizeDialog from './StyleSizeDialog.vue'
import {
  formatColorDisplay,
  formatPersonnelLabel,
  garmentTypeOptions,
  orderGroupOptions,
  personnelOptionValue,
  quantityUnitOptions,
} from './sampleOrderModel'
import type { SampleStyleFormData, StyleColorItem, StyleSizeItem } from './sampleOrderModel'

const props = defineProps<{
  styleData: SampleStyleFormData
  technicianOptions: SampleOrderPersonnelOption[]
  personnelLoading?: boolean
}>()

const colorDialogOpen = ref(false)
const sizeDialogOpen = ref(false)
const matrixHidden = ref(false)
const activeCell = ref<string>('empty-0-0')

function onStyleNoLookup() {
  ElMessage.info('「款号选择」弹窗将在后续接入基础资料')
}

function onApplyColors(colors: StyleColorItem[]) {
  props.styleData.colors = colors
  if (colors.length && props.styleData.sizes.length) {
    activeCell.value = `${colors[0].id}::${props.styleData.sizes[0].id}`
  }
}

function onApplySizes(sizes: StyleSizeItem[]) {
  props.styleData.sizes = sizes
  if (props.styleData.colors.length && sizes.length) {
    activeCell.value = `${props.styleData.colors[0].id}::${sizes[0].id}`
  }
}

function getQty(colorId: string, sizeId: string): string {
  return props.styleData.quantities[colorId]?.[sizeId] ?? ''
}

function setQty(colorId: string, sizeId: string, value: string) {
  if (!props.styleData.quantities[colorId]) {
    props.styleData.quantities[colorId] = {}
  }
  props.styleData.quantities[colorId][sizeId] = value
}

function cellKey(colorId: string, sizeId: string): string {
  return `${colorId}::${sizeId}`
}
</script>

<template>
  <div class="style-panel">
    <div class="style-form-scroll">
      <div class="style-form-sheet">
        <div class="field-row field-row--pair">
          <label class="field-label">款式编号</label>
          <div class="field-control field-control--lookup">
            <ElInput v-model="styleData.styleNo" size="small" />
            <button
              type="button"
              class="lookup-btn"
              title="选择款号"
              @click="onStyleNoLookup"
            >
              ...
            </button>
          </div>
          <label class="field-label field-label--right">订单群组</label>
          <div class="field-control">
            <ElSelect v-model="styleData.orderGroup" size="small" clearable placeholder="">
              <ElOption v-for="item in orderGroupOptions" :key="item" :label="item" :value="item" />
            </ElSelect>
          </div>
        </div>

        <div class="field-row field-row--pair">
          <label class="field-label">客户款号</label>
          <div class="field-control">
            <ElInput v-model="styleData.customerStyleNo" size="small" />
          </div>
          <label class="field-label field-label--right">成衣类型</label>
          <div class="field-control">
            <ElSelect v-model="styleData.garmentType" size="small" clearable filterable placeholder="">
              <ElOption v-for="item in garmentTypeOptions" :key="item" :label="item" :value="item" />
            </ElSelect>
          </div>
        </div>

        <div class="field-row field-row--full">
          <label class="field-label">描述</label>
          <div class="field-control">
            <ElInput v-model="styleData.description" size="small" />
          </div>
        </div>

        <div class="field-row field-row--full field-row--textarea">
          <label class="field-label">详细描述</label>
          <div class="field-control">
            <ElInput
              v-model="styleData.detailDescription"
              type="textarea"
              :rows="3"
              resize="none"
            />
          </div>
        </div>

        <div class="field-row field-row--full">
          <label class="field-label">缝制GST</label>
          <div class="field-control">
            <ElInput v-model="styleData.sewingGst" size="small" />
          </div>
        </div>

        <div class="field-row field-row--full">
          <label class="field-label">后道GST</label>
          <div class="field-control">
            <ElInput v-model="styleData.finishingGst" size="small" />
          </div>
        </div>

        <div class="field-row field-row--full">
          <label class="field-label">工时特殊说明</label>
          <div class="field-control">
            <ElInput v-model="styleData.workTimeRemark" size="small" />
          </div>
        </div>

        <div class="field-row field-row--full">
          <label class="field-label">工艺员</label>
          <div class="field-control">
            <ElSelect
              v-model="styleData.technician"
              size="small"
              clearable
              filterable
              :loading="personnelLoading"
              no-data-text="暂无工艺员，请在用户管理中分配"
              placeholder=""
            >
              <ElOption
                v-for="item in technicianOptions"
                :key="item.id"
                :label="formatPersonnelLabel(item)"
                :value="personnelOptionValue(item)"
              />
            </ElSelect>
          </div>
        </div>

        <div class="field-row field-row--half">
          <label class="field-label">数量单位</label>
          <div class="field-control">
            <ElSelect v-model="styleData.quantityUnit" size="small" clearable placeholder="">
              <ElOption v-for="item in quantityUnitOptions" :key="item" :label="item" :value="item" />
            </ElSelect>
          </div>
        </div>
      </div>
    </div>

    <section class="matrix-section" aria-label="颜色与尺码数量表">
      <div class="matrix-toolbar">
        <button type="button" class="matrix-tool-btn" @click="colorDialogOpen = true">
          <span class="color-bars-icon" aria-hidden="true">
            <i class="bar-r" />
            <i class="bar-g" />
            <i class="bar-b" />
          </span>
          <span>颜 色</span>
        </button>

        <button type="button" class="matrix-tool-btn" @click="sizeDialogOpen = true">
          <span class="size-squares-icon" aria-hidden="true">
            <i class="sq-lg" />
            <i class="sq-sm" />
          </span>
          <span>尺码</span>
        </button>

        <button
          type="button"
          class="matrix-tool-btn matrix-hide-btn"
          @click="matrixHidden = !matrixHidden"
        >
          <span>{{ matrixHidden ? '显示' : '隐藏' }}</span>
        </button>
      </div>

      <div v-show="!matrixHidden" class="matrix-grid-wrap">
        <table class="matrix-table">
          <thead>
            <tr>
              <th class="col-color">颜色</th>
              <template v-if="styleData.sizes.length">
                <th v-for="sz in styleData.sizes" :key="sz.id" class="col-size">
                  {{ sz.size }}
                </th>
              </template>
              <th v-else class="col-size" />
            </tr>
          </thead>
          <tbody>
            <template v-if="styleData.colors.length">
              <tr v-for="color in styleData.colors" :key="color.id">
                <td class="cell-color">
                  <span class="color-label-wrap">
                    <span
                      class="color-swatch"
                      :style="{ backgroundColor: color.swatchColor || '#ef4444' }"
                    />
                    <span class="color-name">{{ formatColorDisplay(color) }}</span>
                  </span>
                </td>
                <template v-if="styleData.sizes.length">
                  <td
                    v-for="sz in styleData.sizes"
                    :key="sz.id"
                    class="cell-qty"
                    :class="{ 'is-active': activeCell === cellKey(color.id, sz.id) }"
                    @click="activeCell = cellKey(color.id, sz.id)"
                  >
                    <input
                      type="text"
                      class="qty-input"
                      :value="getQty(color.id, sz.id)"
                      :aria-label="`${formatColorDisplay(color)} ${sz.size} 数量`"
                      @focus="activeCell = cellKey(color.id, sz.id)"
                      @input="setQty(color.id, sz.id, ($event.target as HTMLInputElement).value)"
                    />
                  </td>
                </template>
                <td
                  v-else
                  class="cell-qty"
                  :class="{ 'is-active': activeCell === `${color.id}::empty` }"
                  @click="activeCell = `${color.id}::empty`"
                />
              </tr>
            </template>
            <tr v-else>
              <td class="cell-color cell-color--empty" />
              <template v-if="styleData.sizes.length">
                <td
                  v-for="(sz, sIdx) in styleData.sizes"
                  :key="sz.id"
                  class="cell-qty"
                  :class="{ 'is-active': activeCell === `empty-0-${sIdx}` }"
                  @click="activeCell = `empty-0-${sIdx}`"
                />
              </template>
              <td
                v-else
                class="cell-qty"
                :class="{ 'is-active': activeCell === 'empty-0-0' }"
                @click="activeCell = 'empty-0-0'"
              />
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <StyleColorDialog
      v-model:open="colorDialogOpen"
      :colors="styleData.colors"
      @apply="onApplyColors"
    />
    <StyleSizeDialog
      v-model:open="sizeDialogOpen"
      :sizes="styleData.sizes"
      @apply="onApplySizes"
    />
  </div>
</template>

<style scoped>
.style-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
}

.style-form-scroll {
  flex: 0 1 auto;
  overflow: auto;
  padding: 10px 18px 12px;
}

.style-form-sheet {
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

.field-row--half {
  grid-template-columns: 112px minmax(0, 180px);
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
.field-control :deep(.el-select) {
  width: 100%;
}

.field-control--lookup {
  gap: 4px;
}

.lookup-btn {
  flex: none;
  width: 26px;
  height: 24px;
  border: 1px solid #c5d1e2;
  border-radius: 4px;
  background: #f1f5fb;
  color: #394960;
  font-weight: 700;
  line-height: 1;
  cursor: pointer;
}

.lookup-btn:hover {
  background: #e3ecf9;
}

.matrix-section {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 170px;
  border-top: 2px solid #d5dfec;
  background: #fff;
}

.matrix-toolbar {
  display: flex;
  flex: none;
  align-items: center;
  gap: 14px;
  padding: 6px 14px;
  border-bottom: 1px solid #dce3ee;
  background: #f5f7fb;
}

.matrix-tool-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 8px;
  border: 1px solid transparent;
  border-radius: 4px;
  background: transparent;
  color: #1f2f46;
  font: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
}

.matrix-tool-btn:hover {
  border-color: #c7d4e6;
  background: #fff;
}

.matrix-hide-btn {
  margin-left: 44px;
  color: #4b5d75;
}

.color-bars-icon {
  display: inline-flex;
  gap: 2px;
  align-items: center;
}

.color-bars-icon i {
  display: block;
  width: 4px;
  height: 14px;
  border: 1px solid #334155;
  border-radius: 1px;
}

.bar-r { background: #ef4444; }
.bar-g { background: #22c55e; }
.bar-b { background: #2563eb; }

.size-squares-icon {
  position: relative;
  display: inline-block;
  width: 16px;
  height: 15px;
}

.size-squares-icon i {
  position: absolute;
  display: block;
  border: 1px solid #334155;
  background: #fde047;
}

.sq-lg {
  top: 0;
  left: 0;
  width: 10px;
  height: 10px;
}

.sq-sm {
  right: 0;
  bottom: 0;
  width: 7px;
  height: 7px;
}

.matrix-grid-wrap {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 0;
  background: #fff;
}

.matrix-table {
  border-collapse: collapse;
  font-size: 13px;
}

.matrix-table th,
.matrix-table td {
  height: 28px;
  border-right: 1px solid #cbd5e1;
  border-bottom: 1px solid #cbd5e1;
}

.matrix-table th {
  padding: 0 10px;
  background: #f1f5f9;
  color: #263951;
  font-weight: 600;
}

.col-color {
  min-width: 220px;
  text-align: left;
}

.col-size {
  min-width: 78px;
  text-align: right;
}

.cell-color {
  padding: 0 8px;
  background: #f8fafc;
  color: #18263c;
  white-space: nowrap;
}

.cell-color--empty {
  background: #f1f5f9;
}

.color-label-wrap {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.color-swatch {
  flex: none;
  width: 12px;
  height: 12px;
  border: 1px solid #64748b;
}

.cell-qty {
  padding: 0;
  background: #fff;
  cursor: cell;
}

.cell-qty.is-active {
  background: #0078d7;
}

.qty-input {
  width: 100%;
  height: 100%;
  padding: 0 8px;
  border: 0;
  outline: none;
  background: transparent;
  color: #18263c;
  font: inherit;
  font-size: 13px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.cell-qty.is-active .qty-input {
  color: #fff;
}

@media (max-width: 960px) {
  .field-row--pair {
    grid-template-columns: 104px minmax(0, 1fr);
  }

  .field-label--right {
    padding-left: 0;
    text-align: left;
  }
}
</style>
