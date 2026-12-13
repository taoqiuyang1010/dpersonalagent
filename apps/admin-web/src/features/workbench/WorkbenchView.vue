<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useQuery } from '@tanstack/vue-query'
import { fetchWorkbench, type WorkbenchTrendPoint } from '../../api/workbench'
import RefreshButton from '../../components/RefreshButton.vue'

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}
function addDays(date: Date, days: number): Date { const next = new Date(date); next.setDate(next.getDate() + days); return next }
function weekLabel(value: string): string {
  const date = new Date(`${value}T00:00:00`)
  const end = addDays(date, 6)
  return `${String(date.getMonth() + 1).padStart(2, '0')}/${String(date.getDate()).padStart(2, '0')}–${String(end.getMonth() + 1).padStart(2, '0')}/${String(end.getDate()).padStart(2, '0')}`
}
const today = new Date()
const from = ref(isoDate(addDays(today, -6)))
const to = ref(isoDate(today))
const rangeLabel = ref('最近 7 天')
const rangeOpen = ref(false)
const draft = reactive({ from: from.value, to: to.value })
const query = useQuery({
  queryKey: computed(() => ['workbench', from.value, to.value] as const),
  queryFn: () => fetchWorkbench(from.value, to.value),
})
const data = computed(() => query.data.value)
const maxTrend = computed(() => Math.max(1, ...(data.value?.trend ?? []).map(point => point.questions)))
function barHeight(point: WorkbenchTrendPoint, key: 'questions' | 'feedback' | 'misses'): string {
  return `${Math.max(1, point[key] / maxTrend.value * 100)}%`
}
function delta(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—'
  const sign = value >= 0 ? '+' : ''
  return `${sign}${value.toFixed(1)}%`
}
function deltaClass(value: number | null | undefined): string {
  return value !== null && value !== undefined && value < 0 ? 'negative' : 'positive'
}
function openRange() { draft.from = from.value; draft.to = to.value; rangeOpen.value = true }
function applyRange() {
  if (!draft.from || !draft.to) return
  from.value = draft.from
  to.value = draft.to
  rangeLabel.value = `${draft.from} → ${draft.to}`
  rangeOpen.value = false
}
function preset(label: string, days: number) {
  from.value = isoDate(addDays(new Date(), -days + 1))
  to.value = isoDate(new Date())
  rangeLabel.value = label
  rangeOpen.value = false
}
</script>

<template>
  <div class="workbench-page">
    <div class="page-head">
      <div><h1>工作台</h1><p>知识库、问答与成员使用的整体概览。</p></div>
      <div class="head-actions">
        <button class="date-button" type="button" @click="openRange">▣ {{ rangeLabel }} ▾</button>
        <RefreshButton :loading="query.isFetching.value" @refresh="query.refetch()" />
      </div>
    </div>

    <div class="kpis">
      <div class="kpi"><div class="kpi-label">知识库文档</div><div class="kpi-icon">▤</div><div class="kpi-value">{{ data?.summary.documents ?? '—' }}</div><div class="kpi-meta"><span :class="deltaClass(data?.summary.documentsDelta)">{{ delta(data?.summary.documentsDelta) }}</span> 较上期</div></div>
      <div class="kpi"><div class="kpi-label">问答数量</div><div class="kpi-icon">◌</div><div class="kpi-value">{{ (data?.summary.questions ?? 0).toLocaleString() }}</div><div class="kpi-meta"><span :class="deltaClass(data?.summary.questionsDelta)">{{ delta(data?.summary.questionsDelta) }}</span> 较上期</div></div>
      <div class="kpi"><div class="kpi-label">本期评价</div><div class="kpi-icon">♧</div><div class="kpi-value">{{ data?.summary.feedbackCount ?? 0 }}</div><div class="kpi-meta">共 {{ data?.summary.feedbackCount ?? 0 }} 条评价</div></div>
      <div class="kpi"><div class="kpi-label">回答有用率</div><div class="kpi-icon">◔</div><div class="kpi-value">{{ data?.summary.usefulRate === null || data?.summary.usefulRate === undefined ? '—' : `${data.summary.usefulRate.toFixed(1)}%` }}</div><div class="kpi-meta">{{ data?.summary.feedbackCount ? `基于 ${data.summary.feedbackCount} 条评价` : '暂无评价' }}</div></div>
    </div>

    <div class="card chart-card">
      <div class="card-head">
        <div><div class="card-title">问答趋势</div><div class="card-sub">近 8 周问答量、评价量与未命中知识库次数</div></div>
        <div class="legend"><span>问答数量</span><span class="feedback">评价数量</span><span class="miss">未命中知识库</span></div>
      </div>
      <div class="chart">
        <div class="axis"><span>180</span><span>135</span><span>90</span><span>45</span><span>0</span></div>
        <div class="gridline" style="top:8px"></div><div class="gridline" style="top:58px"></div><div class="gridline" style="top:108px"></div><div class="gridline" style="top:158px"></div><div class="gridline" style="top:208px"></div>
        <div class="bars">
          <div v-for="point in data?.trend ?? []" :key="point.weekStart" class="group">
            <div class="bar" :style="{ height: barHeight(point, 'questions') }" />
            <div class="bar feedback" :style="{ height: barHeight(point, 'feedback') }" />
            <div class="bar miss" :style="{ height: barHeight(point, 'misses') }" />
            <span class="group-label">{{ weekLabel(point.weekStart) }}</span>
          </div>
        </div>
      </div>
      <div v-if="query.isError.value" class="empty">工作台数据加载失败。<button class="btn sm" type="button" @click="query.refetch()">重试</button></div>
    </div>

    <div class="grid-2">
      <div class="card">
        <div class="card-head"><div><div class="card-title">部门使用情况</div><div class="card-sub">当前周期内问答量最高的部门</div></div></div>
        <div v-if="(data?.departments ?? []).length === 0" class="empty">当前周期暂无部门问答记录。</div>
        <div v-else class="list">
          <div v-for="(department, index) in data?.departments ?? []" :key="department.name" class="list-row">
            <span class="rank">{{ index + 1 }}</span>
            <div class="list-main">{{ department.name }}<div class="list-sub">部门</div></div>
            <span class="list-value"><b>{{ department.questions.toLocaleString() }}</b> 问答 · {{ department.users }} 人</span>
          </div>
        </div>
        <div class="footnote">仅显示 Top 5；按问答事件中的部门快照统计。</div>
      </div>
      <div class="card">
        <div class="card-head"><div><div class="card-title">高频问题</div><div class="card-sub">当前周期内重复次数最高的用户问题</div></div></div>
        <div v-if="(data?.questions ?? []).length === 0" class="empty">当前周期暂无问答记录。</div>
        <div v-else class="questions">
          <div v-for="question in data?.questions ?? []" :key="question.text" class="question"><span>◌</span><span class="q">{{ question.text }}</span><span class="count">{{ question.count }} 次</span></div>
        </div>
        <div class="footnote">问题文本会做去重归一化；仅管理员可见。</div>
      </div>
    </div>

    <div v-if="rangeOpen" class="range-backdrop" @click.self="rangeOpen = false">
      <div class="range-panel">
        <div class="range-presets">
          <button type="button" @click="preset('最近 7 天', 7)">最近 7 天</button>
          <button type="button" @click="preset('最近 30 天', 30)">最近 30 天</button>
          <button type="button" @click="preset('最近 90 天', 90)">最近 90 天</button>
        </div>
        <div class="range-main">
          <div class="range-title">选择统计周期</div>
          <div class="range-inputs"><label>开始日期<input v-model="draft.from" type="date" /></label><label>结束日期<input v-model="draft.to" type="date" /></label></div>
          <div class="range-actions"><button class="btn" type="button" @click="rangeOpen = false">取消</button><button class="btn primary" type="button" @click="applyRange">应用</button></div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.workbench-page { color: var(--adm-text); }
.page-head { display: flex; align-items: flex-start; gap: var(--adm-space-20); margin-bottom: var(--adm-space-18); }
.page-head h1 { margin: 0 0 5px; font-size: var(--adm-font-page-title); font-weight: var(--adm-weight-title); letter-spacing: var(--adm-title-tracking); }
.page-head p { margin: 0; color: var(--adm-text-secondary); font-size: var(--adm-font-cell); }
.head-actions { margin-left: auto; display: flex; gap: var(--adm-space-8); align-items: center; }
.btn { border: 1px solid var(--adm-border); background: var(--adm-surface); color: var(--adm-text); border-radius: var(--adm-radius-sm); padding: 7px 11px; cursor: pointer; font: inherit; font-size: var(--adm-font-sub); }
.btn.primary { border-color: var(--adm-primary); background: var(--adm-primary); color: var(--adm-on-primary); }
.btn.sm { padding: 5px 9px; }
.btn:focus-visible, .date-button:focus-visible { outline: 2px solid var(--adm-primary); outline-offset: 2px; }
.date-button { border: 1px solid var(--adm-border); background: var(--adm-surface); border-radius: var(--adm-radius-sm); padding: 7px 11px; color: var(--adm-text-label); cursor: pointer; font: inherit; font-size: var(--adm-font-sub); }
.kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: var(--adm-space-12); margin-bottom: var(--adm-space-14); }
.kpi { background: var(--adm-surface); border: 1px solid var(--adm-border); border-radius: var(--adm-radius-lg); padding: 15px 16px; min-height: 108px; position: relative; }
.kpi-label { color: var(--adm-text-label); font-size: var(--adm-font-sub); }
.kpi-icon { position: absolute; right: 13px; top: 13px; width: 24px; height: 24px; border-radius: var(--adm-radius-xs); background: var(--adm-surface-subtle); color: var(--adm-text-secondary); display: grid; place-items: center; font-size: var(--adm-font-cell); }
.kpi-value { margin-top: 9px; font-size: var(--adm-font-kpi); font-weight: var(--adm-weight-title); letter-spacing: -.4px; line-height: 1.1; font-variant-numeric: tabular-nums; }
.kpi-meta { margin-top: 7px; font-size: var(--adm-font-sub); color: var(--adm-text-muted); }
.positive { color: var(--adm-series-positive); }
.negative { color: var(--adm-danger-action); }
.card { background: var(--adm-surface); border: 1px solid var(--adm-border); border-radius: var(--adm-radius-lg); padding: var(--adm-space-16) var(--adm-space-18); }
.chart-card { margin-bottom: var(--adm-space-12); }
.card-head { display: flex; align-items: flex-start; gap: var(--adm-space-10); margin-bottom: var(--adm-space-12); }
.card-title { font-size: var(--adm-font-body); font-weight: var(--adm-weight-strong); }
.card-sub { color: var(--adm-text-muted); font-size: var(--adm-font-sub); margin-top: 2px; }
.chart { height: 250px; position: relative; padding: 8px 4px 26px 32px; }
.axis { position: absolute; left: 0; top: 8px; bottom: 26px; display: flex; flex-direction: column; justify-content: space-between; color: var(--adm-text-muted); font-size: 10px; }
.gridline { position: absolute; left: 32px; right: 4px; border-top: 1px dashed var(--adm-grid); }
.bars { display: flex; align-items: flex-end; justify-content: space-around; height: 100%; gap: var(--adm-space-8); border-bottom: 1px solid var(--adm-grid); }
.group { flex: 1; max-width: 90px; height: 100%; display: flex; align-items: flex-end; justify-content: center; gap: 3px; position: relative; }
.bar { width: 10px; border-radius: 2px 2px 0 0; background: var(--adm-primary); }
.bar.feedback { background: var(--adm-series-feedback); }
.bar.miss { background: var(--adm-series-miss); }
.group-label { position: absolute; bottom: -22px; color: var(--adm-text-muted); font-size: 9px; white-space: nowrap; transform: rotate(-28deg); transform-origin: top center; }
.legend { display: flex; gap: var(--adm-space-14); align-self: center; margin-left: auto; color: var(--adm-text-secondary); font-size: 12px; }
.legend span::before { content: ""; display: inline-block; width: 7px; height: 7px; border-radius: 2px; background: var(--adm-primary); margin-right: var(--adm-space-4); }
.legend .feedback::before { background: var(--adm-series-feedback); }
.legend .miss::before { background: var(--adm-series-miss); }
.grid-2 { display: grid; grid-template-columns: 1.65fr 1fr; gap: var(--adm-space-12); }
.list { display: flex; flex-direction: column; gap: 2px; }
.list-row { display: flex; align-items: center; gap: var(--adm-space-10); padding: 9px 0; border-bottom: 1px solid var(--adm-divider-soft); }
.list-row:last-child { border-bottom: 0; }
.rank { width: 20px; height: 20px; border-radius: 50%; background: var(--adm-primary-soft); color: var(--adm-primary-strong); display: grid; place-items: center; font-size: var(--adm-font-sub); font-weight: var(--adm-weight-strong); flex: 0 0 20px; }
.list-main { min-width: 0; flex: 1; font-size: var(--adm-font-sub); }
.list-sub { color: var(--adm-text-muted); font-size: var(--adm-font-sub); margin-top: 2px; }
.list-value { color: var(--adm-text-label); font-size: var(--adm-font-sub); white-space: nowrap; font-variant-numeric: tabular-nums; }
.list-value b { font-weight: var(--adm-weight-strong); color: var(--adm-text); }
.questions { display: flex; flex-direction: column; }
.question { display: flex; align-items: center; gap: var(--adm-space-8); padding: 9px 0; border-bottom: 1px solid var(--adm-divider-soft); font-size: var(--adm-font-sub); }
.question:last-child { border-bottom: 0; }
.question .q { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.question .count { color: var(--adm-text-muted); font-size: var(--adm-font-sub); white-space: nowrap; }
.empty { padding: var(--adm-space-24); text-align: center; color: var(--adm-text-muted); font-size: var(--adm-font-sub); }
.footnote { color: var(--adm-text-muted); font-size: var(--adm-font-sub); margin-top: var(--adm-space-10); }
.range-backdrop { position: fixed; inset: 0; background: var(--adm-backdrop-soft); z-index: 40; display: flex; align-items: flex-start; justify-content: center; padding-top: 110px; }
.range-panel { display: flex; width: min(620px, calc(100vw - 40px)); background: var(--adm-surface); border: 1px solid var(--adm-border); border-radius: var(--adm-radius-xl); box-shadow: var(--adm-shadow-popover); overflow: hidden; }
.range-presets { width: 150px; background: var(--adm-surface-subtle); border-right: 1px solid var(--adm-border); padding: var(--adm-space-8); }
.range-presets button { display: block; width: 100%; text-align: left; border: 0; background: transparent; padding: 9px 11px; border-radius: var(--adm-radius-xs); color: var(--adm-text-label); cursor: pointer; font: inherit; font-size: var(--adm-font-sub); }
.range-presets button:hover { background: var(--adm-primary-soft); color: var(--adm-primary-strong); }
.range-presets button:focus-visible { outline: 2px solid var(--adm-primary); outline-offset: -2px; }
.range-main { flex: 1; padding: var(--adm-space-18); }
.range-title { font-size: var(--adm-font-body); font-weight: var(--adm-weight-strong); margin-bottom: var(--adm-space-14); }
.range-inputs { display: flex; gap: var(--adm-space-10); }
.range-inputs label { flex: 1; font-size: var(--adm-font-sub); color: var(--adm-text-secondary); }
.range-inputs input { display: block; width: 100%; margin-top: 5px; border: 1px solid var(--adm-border); border-radius: var(--adm-radius-sm); padding: 8px 9px; font: inherit; font-size: var(--adm-font-sub); color: var(--adm-text); background: var(--adm-surface); }
.range-inputs input:focus { border-color: var(--adm-primary-focus); box-shadow: 0 0 0 3px var(--adm-primary-soft); outline: none; }
.range-actions { display: flex; justify-content: flex-end; gap: var(--adm-space-8); margin-top: var(--adm-space-16); }
@media (max-width: 1050px) {
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .grid-2 { grid-template-columns: 1fr; }
}
@media (max-width: 760px) {
  .page-head { flex-wrap: wrap; }
  .head-actions { width: 100%; margin-left: 0; }
  .range-panel { flex-direction: column; }
  .range-presets { width: auto; border-right: 0; border-bottom: 1px solid var(--adm-border); }
}
</style>
