<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElButton, ElForm, ElFormItem, ElInputNumber, ElOption, ElPagination, ElSelect } from 'element-plus'
import { Download } from '@element-plus/icons-vue'
import shangXiaBaiSeamTimes from './shangXiaBaiSeamTimes.json'
import paoMianSeamTimes from './paoMianSeamTimes.json'

type StitchCode = 'N' | 'L' | 'M' | 'H'
type ParkingCode = 'A' | 'B' | 'C'

const MACHINE_SPEED = 3000
const STITCHES_PER_CM = 4.5
const TMU_SECONDS = 0.04

const stitchOptions: { code: StitchCode; label: string; factor: number; description: string }[] = [
  { code: 'N', label: '无', factor: 1, description: '单层的线' },
  { code: 'L', label: '低', factor: 1.1, description: '双层或多层暗的直线' },
  { code: 'M', label: '中等', factor: 1.2, description: '暗的弯线或直的明线' },
  { code: 'H', label: '高', factor: 1.4, description: '弯的明线' },
]

const parkingOptions: { code: ParkingCode; label: string; addTmu: number; description: string }[] = [
  { code: 'A', label: '大约停', addTmu: 0, description: '缉缝中间停车' },
  { code: 'B', label: '准确停', addTmu: 9, description: '回针处停车' },
  { code: 'C', label: '精确停', addTmu: 20, description: '转角处停车' },
]

const ruleGroups = stitchOptions.map(stitch => ({
  stitch,
  rules: parkingOptions.map(parking => ({
    code: `F${stitch.code}${parking.code}`,
    stitch,
    parking,
  })),
}))
const rules = ruleGroups.flatMap(group => group.rules)
const selectedCode = ref('FNB')
const checkedCode = ref('')
const timeSources = [
  { name: '上下摆', records: shangXiaBaiSeamTimes },
  { name: '跑棉', records: paoMianSeamTimes },
]
const timeSource = ref('全部')
const timePage = ref(1)
const timePageSize = 18
const visibleTimes = computed(() => timeSources
  .filter(source => timeSource.value === '全部' || source.name === timeSource.value)
  .flatMap(source => source.records.map(record => ({ ...record, source: source.name })))
  .filter(({ code }) => !checkedCode.value || checkedCode.value === `F${code.slice(-2)}`),
)
const pageTimes = computed(() => {
  const start = (timePage.value - 1) * timePageSize
  return visibleTimes.value.slice(start, start + timePageSize)
})
watch([checkedCode, timeSource], () => { timePage.value = 1 })

function selectRule(code: string) {
  selectedCode.value = code
  checkedCode.value = code
}

const calculator = reactive({
  stitchesPerCm: STITCHES_PER_CM,
  rpm: MACHINE_SPEED,
  seamLength: 3,
  tmuSeconds: TMU_SECONDS,
})

const selectedRule = computed(() => rules.find(rule => rule.code === selectedCode.value) ?? rules[0])
const mst = computed(() => calculator.stitchesPerCm / (calculator.rpm * 0.0006))
const hsf = computed(() => ((4.5 - mst.value) ** 2 / 100) + 1)
const selectedStitch = computed(() => selectedRule.value.stitch)
const selectedParking = computed(() => selectedRule.value.parking)
const calculatedTmu = computed(() =>
  mst.value * hsf.value * selectedStitch.value.factor * calculator.seamLength + 17 + selectedParking.value.addTmu,
)
const calculatedSeconds = computed(() => calculatedTmu.value * calculator.tmuSeconds)

function formatNumber(value: number, digits = 2) {
  return Number.isFinite(value) ? value.toFixed(digits) : '--'
}

function exportRules() {
  const header = ['缉缝代码', 'GT代码', 'GT难易程度', '线迹说明', 'P代码', '停车方式']
  const lines = rules.map(({ code, stitch, parking }) => [
    code, stitch.code, stitch.label, stitch.description, parking.code, parking.label,
  ])
  const csv = [header, ...lines].map((line) => line.map((value) => `"${String(value).replaceAll('"', '""')}"`).join(',')).join('\n')
  const link = document.createElement('a')
  link.href = URL.createObjectURL(new Blob([`\uFEFF${csv}`], { type: 'text/csv;charset=utf-8' }))
  link.download = '缉缝长度配置.csv'
  link.click()
  window.setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}
</script>

<template>
  <section class="config-page seam-page" aria-labelledby="page-title">
    <div class="page-heading">
      <div>
        <h1 id="page-title">缉缝长度配置</h1>
      </div>
      <div class="heading-actions">
        <ElButton :icon="Download" @click="exportRules">导出 CSV</ElButton>
      </div>
    </div>

    <div class="workspace-grid">
      <div class="config-panel rule-panel">
        <div class="panel-heading"><div><h2>缉缝长度规则</h2><span>{{ rules.length }} 种组合</span></div></div>
        <table class="rule-matrix">
          <thead>
            <tr>
              <th scope="col">GT 难易程度</th>
              <th v-for="parking in parkingOptions" :key="parking.code" scope="col">
                {{ parking.code }} <span>{{ parking.label }}</span>
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="{ stitch, rules: groupRules } in ruleGroups" :key="stitch.code">
              <th scope="row" :title="stitch.description">{{ stitch.code }} <span>{{ stitch.label }}</span></th>
              <td v-for="rule in groupRules" :key="rule.code">
                <button type="button" :aria-pressed="checkedCode === rule.code" @click="selectRule(rule.code)">
                  {{ rule.code }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>

        <section class="time-section" aria-labelledby="seam-time-title">
          <div class="panel-heading">
            <div><h2 id="seam-time-title">缉缝时间代码</h2><span>{{ visibleTimes.length }} 条</span></div>
            <div class="time-filters">
              <ElSelect v-model="timeSource" size="small" aria-label="缉缝时间来源">
                <ElOption label="全部来源" value="全部" />
                <ElOption v-for="source in timeSources" :key="source.name" :label="source.name" :value="source.name" />
              </ElSelect>
              <ElButton v-if="checkedCode" link type="primary" @click="checkedCode = ''">清除规则</ElButton>
            </div>
          </div>
          <dl v-if="visibleTimes.length" class="seam-time-grid">
            <div v-for="{ code, seconds, source } in pageTimes" :key="`${source}-${code}-${seconds}`">
              <dt>{{ code }} <small v-if="timeSource === '全部'">{{ source }}</small></dt><dd>{{ formatNumber(seconds) }} 秒</dd>
            </div>
          </dl>
          <p v-else class="no-times">所选来源暂无匹配的缉缝时间代码</p>
          <ElPagination v-model:current-page="timePage" class="time-pages" :page-size="timePageSize"
            :total="visibleTimes.length" :pager-count="5" layout="prev,pager,next" size="small" hide-on-single-page />
        </section>
      </div>

      <div class="config-panel calculator-panel">
        <div class="panel-heading"><div><h2>缉缝时间计算器</h2><span>选择规则后自动换算</span></div><span class="live-badge">实时计算</span></div>
        <div class="calculator-body">
          <ElForm label-position="top" class="calculator-form">
            <ElFormItem label="缉缝规则">
              <ElSelect :model-value="selectedCode" filterable @change="selectRule">
                <ElOption v-for="rule in rules" :key="rule.code" :label="`${rule.code} · ${rule.stitch.label} · ${rule.parking.label}`" :value="rule.code" />
              </ElSelect>
            </ElFormItem>
            <div class="input-grid">
              <ElFormItem label="针数 / cm"><ElInputNumber v-model="calculator.stitchesPerCm" :min="0.01" :max="99" :precision="2" controls-position="right" /></ElFormItem>
              <ElFormItem label="机器转速 RPM"><ElInputNumber v-model="calculator.rpm" :min="1" :max="99999" :precision="0" controls-position="right" /></ElFormItem>
              <ElFormItem label="缉缝长度 cm"><ElInputNumber v-model="calculator.seamLength" :min="0.1" :max="9999" :precision="1" controls-position="right" /></ElFormItem>
              <ElFormItem label="1 TMU（秒）"><ElInputNumber v-model="calculator.tmuSeconds" :min="0.001" :max="1" :precision="3" controls-position="right" /></ElFormItem>
            </div>
          </ElForm>
          <div class="selected-rule"><div><span>{{ selectedRule.code }}</span><strong>{{ selectedStitch.description }} · {{ selectedParking.label }}</strong></div></div>
          <div class="result-card">
            <div class="result-main"><span>预计缉缝时间</span><strong>{{ formatNumber(calculatedSeconds, 2) }}<small>秒</small></strong><em>{{ formatNumber(calculatedTmu, 2) }} TMU</em></div>
            <div class="result-steps">
              <div><span>MST 每 cm 针数</span><b>{{ formatNumber(mst, 2) }}</b></div>
              <div><span>HSF 超高速度因素</span><b>{{ formatNumber(hsf, 2) }}</b></div>
              <div><span>GT {{ selectedStitch.code }} · {{ selectedStitch.label }}</span><b>× {{ selectedStitch.factor.toFixed(1) }}</b></div>
              <div><span>P {{ selectedParking.code }} · {{ selectedParking.label }}</span><b>+ {{ selectedParking.addTmu }} TMU</b></div>
            </div>
          </div>
          <p class="formula-note">({{ formatNumber(mst, 2) }} × {{ formatNumber(hsf, 2) }} × {{ selectedStitch.factor.toFixed(1) }} × {{ formatNumber(calculator.seamLength, 1) }}) + 17 + {{ selectedParking.addTmu }} = {{ formatNumber(calculatedTmu, 2) }} TMU</p>
        </div>
      </div>
    </div>

    <div class="conversion-panel">
      <div class="panel-heading"><div><h2>换算关系</h2><span>来源于“领圈.xlsx · 缉缝长度”页</span></div></div>
      <div class="conversion-grid">
        <div class="conversion-step"><span class="step-number">01</span><div><strong>MST 每 cm 针数 ÷ (RPM × 0.0006)</strong><p>以 4.5 针/cm、3000 RPM 为例，MST = 2.50。</p></div></div>
        <div class="conversion-step"><span class="step-number">02</span><div><strong>HSF = ((4.5 − MST)² ÷ 100) + 1</strong><p>用于反映超高速度对基础时间的影响。</p></div></div>
        <div class="conversion-step"><span class="step-number">03</span><div><strong>TMU = MST × HSF × GT × 长度 + 17 + P</strong><p>GT 根据难易程度取 1.0、1.1、1.2 或 1.4。</p></div></div>
        <div class="conversion-step"><span class="step-number">04</span><div><strong>秒数 = TMU × 0.04</strong><p>P 停车方式增加 0、9 或 20 TMU。</p></div></div>
      </div>
      <div class="mapping-row">
        <div><span class="mapping-label">GT 线迹系数</span><span v-for="option in stitchOptions" :key="option.code" class="mapping-item"><b>{{ option.code }}</b>{{ option.label }} · {{ option.factor.toFixed(1) }}</span></div>
        <div><span class="mapping-label">P 停车准确度</span><span v-for="option in parkingOptions" :key="option.code" class="mapping-item"><b>{{ option.code }}</b>{{ option.label }} · +{{ option.addTmu }} TMU</span></div>
      </div>
    </div>

  </section>
</template>

<style scoped src="./baseConfig.css"></style>

<style scoped>
.seam-page { min-height: calc(100dvh - var(--erp-header-height) - 2 * var(--erp-main-padding-block)); height: auto; }
.page-heading { align-items: flex-start; }
.heading-actions { display: flex; gap: 8px; }
.workspace-grid { display: grid; grid-template-columns: minmax(0, 1.45fr) minmax(340px, .9fr); gap: 10px; align-items: stretch; }
.config-panel, .conversion-panel { padding: 10px 14px; border: 1px solid #e2e8f1; border-radius: 10px; background: #fff; }
.panel-heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; margin-bottom: 8px; }
.panel-heading h2 { margin: 0 0 4px; color: #1e2f49; font-size: 16px; font-weight: 700; }
.panel-heading span { color: #7b899d; font-size: 12px; }
.live-badge { padding: 4px 8px; border-radius: 999px; color: #216b4c !important; background: #edf8f0; font-size: 11px !important; }
.calculator-body { display: flex; flex-direction: column; gap: 6px; }
.calculator-form :deep(.el-form-item) { margin-bottom: 6px; }
.calculator-form :deep(.el-select), .calculator-form :deep(.el-input-number) { width: 100%; }
.input-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 4px 10px; }
.selected-rule { display: flex; align-items: center; justify-content: space-between; padding: 5px 8px; border: 1px solid #dce6fc; border-radius: 7px; background: #f7f9ff; }
.selected-rule span { display: inline-block; margin-right: 8px; color: #245bda; font-size: 12px; font-weight: 700; }
.selected-rule strong { color: #2b3e5d; font-size: 13px; }
.result-card { padding: 8px 12px; border-radius: 9px; color: #fff; background: linear-gradient(135deg, #245bda, #3c72e4); }
.result-main { display: grid; grid-template-columns: 1fr auto; align-items: end; gap: 6px 12px; padding-bottom: 6px; border-bottom: 1px solid rgba(255,255,255,.22); }
.result-main span { grid-column: 1; color: rgba(255,255,255,.78); font-size: 12px; }
.result-main strong { grid-column: 1; font-size: 32px; line-height: 1; font-variant-numeric: tabular-nums; }
.result-main small { margin-left: 3px; font-size: 13px; font-weight: 500; }
.result-main em { grid-column: 2; grid-row: 2; color: rgba(255,255,255,.75); font-size: 12px; font-style: normal; }
.result-steps { display: grid; grid-template-columns: 1fr 1fr; gap: 4px 12px; padding-top: 6px; }
.result-steps div { display: flex; justify-content: space-between; gap: 8px; font-size: 11px; }
.result-steps span { color: rgba(255,255,255,.7); }
.result-steps b { font-variant-numeric: tabular-nums; }
.formula-note { margin: 0; color: #7b899d; font-size: 11px; line-height: 1.6; }
.conversion-panel { margin-top: 8px; }
.conversion-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; }
.conversion-step { display: flex; gap: 10px; padding: 6px 8px; border: 1px solid #e6ebf3; border-radius: 8px; background: #fbfcfe; }
.step-number { color: #6b8fdf; font-size: 12px; font-weight: 750; }
.conversion-step strong { display: block; color: #273b59; font-size: 12px; line-height: 1.5; }
.conversion-step p { margin: 6px 0 0; color: #7b899d; font-size: 11px; line-height: 1.5; }
.mapping-row { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin-top: 8px; padding-top: 6px; border-top: 1px solid #edf0f5; }
.mapping-row > div { display: flex; flex-wrap: wrap; align-items: center; gap: 7px; }
.mapping-label { width: 100%; color: #5b6b81; font-size: 11px; font-weight: 650; }
.mapping-item { padding: 4px 7px; border-radius: 5px; color: #5b6b81; background: #f3f6fb; font-size: 11px; }
.mapping-item b { margin-right: 4px; color: #245bda; }

@media (max-width: 790px) {
  .workspace-grid { grid-template-columns: 1fr; }
  .conversion-grid { grid-template-columns: repeat(2, 1fr); }
}
@media (max-width: 720px) {
  .page-heading { flex-direction: column; gap: 12px; }
  .heading-actions { width: 100%; }
  .heading-actions .el-button { flex: 1; }
  .conversion-grid, .mapping-row { grid-template-columns: 1fr; }
}
@media (max-width: 520px) {
  .config-panel, .conversion-panel { padding-inline: 12px; }
  .input-grid { grid-template-columns: 1fr; }
  .result-steps { grid-template-columns: 1fr; }
}
.time-filters { display: flex; align-items: center; gap: 6px; }
.time-filters .el-select { width: 100px; }
.time-pages { justify-content: flex-end; margin-top: 4px; }
.seam-time-grid small { display: inline-block; color: #667085; font-size: 10px; font-weight: 400; }
.time-section { margin-top: 8px; }
.no-times { margin: 0; color: #697991; font-size: 13px; }
.rule-matrix { width: 100%; table-layout: fixed; border-collapse: collapse; text-align: center; font-size: 13px; }
.rule-matrix th { padding: 4px 3px; color: #394960; }
.rule-matrix thead th { background: #f3f6fb; }
.rule-matrix tbody th, .rule-matrix td { border-bottom: 1px solid #e8edf4; }
.rule-matrix th span { display: inline-block; }
.rule-matrix td { padding: 3px; }
.rule-matrix button { width: 100%; padding: 3px 0; border: 1px solid transparent; border-radius: 5px; background: transparent; color: #234779; font: inherit; font-weight: 650; cursor: pointer; }
.rule-matrix button:hover, .rule-matrix button[aria-pressed="true"] { border-color: #b9cdf4; background: #edf3ff; color: #194da9; }
.seam-time-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(110px, 1fr)); gap: 4px; margin: 0; font-size: 13px; }
.seam-time-grid > div { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 2px 6px; border: 1px solid #e8edf4; border-radius: 5px; }
.seam-time-grid dt { color: #234779; font-weight: 650; }
.seam-time-grid dd { margin: 0; color: #52637b; font-variant-numeric: tabular-nums; white-space: nowrap; }
</style>
