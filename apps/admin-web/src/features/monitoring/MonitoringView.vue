<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useQuery } from '@tanstack/vue-query'
import { fetchUsage } from '../../api/usage'
import ResizableHead from '../../components/ResizableHead.vue'
import RefreshButton from '../../components/RefreshButton.vue'
import SkeletonRows from '../../components/SkeletonRows.vue'
import type { HeadColumn } from '../../components/tableColumns'

function isoDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}
function addDays(date: Date, days: number): Date {
  const next = new Date(date)
  next.setDate(next.getDate() + days)
  return next
}
const today = new Date()
const usageColumns: HeadColumn[] = [
  { key: 'user', label: '用户', min: 160 },
  { key: 'model', label: '模型', min: 140 },
  { key: 'prompt', label: '输入 token', min: 110, class: 'num' },
  { key: 'completion', label: '输出 token', min: 110, class: 'num' },
  { key: 'total', label: '总 token', min: 110, class: 'num' },
  { key: 'requests', label: '请求数', min: 90, class: 'num' },
  { key: 'updatedAt', label: '最近更新', min: 140 },
]
const search = ref('')
const searchDraft = ref('')
const from = ref(isoDate(addDays(today, -6)))
const to = ref(isoDate(today))
const rangeOpen = ref(false)
const draft = reactive({ from: from.value, to: to.value })

const query = useQuery({
  queryKey: computed(() => ['usage', search.value, from.value, to.value] as const),
  queryFn: () => fetchUsage({ query: search.value, from: from.value, to: to.value }),
})
const rows = computed(() => query.data.value ?? [])
const loading = computed(() => query.isPending.value)
const failed = computed(() => query.isError.value)
const totalTokens = computed(() => rows.value.reduce((sum, row) => sum + row.totalTokens, 0))
const totalRequests = computed(() => rows.value.reduce((sum, row) => sum + row.requestCount, 0))
const userCount = computed(() => new Set(rows.value.map((row) => row.userId)).size)
const modelCount = computed(() => new Set(rows.value.map((row) => row.modelId)).size)

function applySearch() { search.value = searchDraft.value.trim() }
function formatDate(value: string): string { return new Date(value).toLocaleString() }
function openRange() {
  draft.from = from.value
  draft.to = to.value
  rangeOpen.value = true
}
function applyRange() {
  if (draft.from === '' || draft.to === '') return
  from.value = draft.from
  to.value = draft.to
  rangeOpen.value = false
}
function preset(kind: string) {
  const now = new Date()
  let start = new Date(now)
  if (kind === 'today') start = now
  if (kind === 'week') start = addDays(now, -((now.getDay() + 6) % 7))
  if (kind === 'month') start = new Date(now.getFullYear(), now.getMonth(), 1)
  if (kind === 'year') start = new Date(now.getFullYear(), 0, 1)
  if (kind === 'week1') start = addDays(now, -6)
  if (kind === 'week2') start = addDays(now, -13)
  if (kind === 'month1') start = addDays(now, -29)
  if (kind === 'month3') start = addDays(now, -89)
  if (kind === 'month6') start = addDays(now, -179)
  draft.from = isoDate(start)
  draft.to = isoDate(now)
}
</script>

<template>
  <div class="monitor-page">
    <div class="page-head">
      <div><h1>监控</h1><p>模型用量、请求量与用户分布。</p></div>
      <div class="head-actions"><RefreshButton :loading="query.isFetching.value" @refresh="query.refetch()" /></div>
    </div>

    <div class="stats">
      <div class="stat"><div class="stat-label">总 token</div><div class="stat-value">{{ totalTokens.toLocaleString() }}</div></div>
      <div class="stat"><div class="stat-label">请求数</div><div class="stat-value">{{ totalRequests.toLocaleString() }}</div></div>
      <div class="stat"><div class="stat-label">用户数</div><div class="stat-value">{{ userCount }}</div></div>
      <div class="stat"><div class="stat-label">模型数</div><div class="stat-value">{{ modelCount }}</div></div>
    </div>

    <div class="toolbar">
      <label class="search"><input v-model="searchDraft" placeholder="搜索用户账号或显示名" @keyup.enter="applySearch" /></label>
      <span class="range-label">创建时间</span>
      <button class="range-button" type="button" @click="openRange">{{ from }} → {{ to }}</button>
      <span class="count">{{ rows.length }} 条记录</span>
      <span class="grow" />
      <button class="btn sm primary" type="button" @click="applySearch">搜索</button>
    </div>

    <div v-if="rangeOpen" class="range-backdrop" @click.self="rangeOpen = false">
      <div class="range-panel">
        <div class="range-presets">
          <button type="button" @click="preset('today')">今天</button>
          <button type="button" @click="preset('week')">本周</button>
          <button type="button" @click="preset('month')">本月</button>
          <button type="button" @click="preset('year')">本年</button>
          <button type="button" @click="preset('week1')">最近一周</button>
          <button type="button" @click="preset('week2')">最近两周</button>
          <button type="button" @click="preset('month1')">最近一个月</button>
          <button type="button" @click="preset('month3')">最近三个月</button>
          <button type="button" @click="preset('month6')">最近六个月</button>
        </div>
        <div class="range-main">
          <div class="range-title">选择创建时间范围</div>
          <div class="range-inputs">
            <label><span>开始日期</span><input v-model="draft.from" type="date" /></label>
            <span class="arrow">→</span>
            <label><span>结束日期</span><input v-model="draft.to" type="date" /></label>
          </div>
          <div class="range-actions">
            <button class="btn sm" type="button" @click="rangeOpen = false">取消</button>
            <button class="btn sm primary" type="button" :disabled="draft.from === '' || draft.to === ''" @click="applyRange">应用</button>
          </div>
        </div>
      </div>
    </div>

    <div class="panel">
      <table>
        <ResizableHead storage-key="admin.monitoring.columns" :columns="usageColumns" />
        <tbody>
          <SkeletonRows v-if="loading" :rows="6" :cols="7" />
          <tr v-for="row in rows" v-else :key="`${row.userId}-${row.modelId}`">
            <td><div class="name plain">{{ row.displayName }}<div class="sub">{{ row.login }}</div></div></td>
            <td>{{ row.modelDisplayName }}</td>
            <td class="num">{{ row.promptTokens.toLocaleString() }}</td>
            <td class="num">{{ row.completionTokens.toLocaleString() }}</td>
            <td class="num"><b>{{ row.totalTokens.toLocaleString() }}</b></td>
            <td class="num">{{ row.requestCount.toLocaleString() }}</td>
            <td><span class="sub">{{ formatDate(row.updatedAt) }}</span></td>
          </tr>
        </tbody>
      </table>
      <div v-if="failed" class="empty">用量加载失败。<button class="btn sm" type="button" @click="query.refetch()">重试</button></div>
      <div v-else-if="!loading && rows.length === 0" class="empty">当前时间范围内没有用量记录。</div>
    </div>
  </div>
</template>

<style scoped>
.monitor-page { color: var(--adm-text); }
.range-label { color: var(--adm-text-label); font-size: var(--adm-font-count); }
.range-button { border: 1px solid var(--adm-border); border-radius: var(--adm-radius-sm); background: var(--adm-surface); padding: 7px 12px; color: var(--adm-text); cursor: pointer; font: inherit; font-size: var(--adm-font-body); }
.range-button:hover { border-color: var(--adm-primary-focus); }
.range-button:focus-visible { outline: 2px solid var(--adm-primary); outline-offset: 2px; }
.range-backdrop { position: fixed; inset: 0; background: var(--adm-backdrop-soft); z-index: 40; display: flex; align-items: flex-start; justify-content: center; padding-top: 110px; }
.range-panel { display: flex; width: min(720px, calc(100vw - 40px)); background: var(--adm-surface); border: 1px solid var(--adm-border); border-radius: var(--adm-radius-xl); box-shadow: var(--adm-shadow-popover); overflow: hidden; }
.range-presets { width: 150px; border-right: 1px solid var(--adm-border); padding: var(--adm-space-8); display: flex; flex-direction: column; gap: 2px; background: var(--adm-surface-subtle); }
.range-presets button { border: 0; background: transparent; text-align: left; padding: 9px 12px; border-radius: var(--adm-radius-xs); color: var(--adm-text-label); cursor: pointer; font: inherit; font-size: var(--adm-font-cell); }
.range-presets button:hover { background: var(--adm-primary-soft); color: var(--adm-primary-strong); }
.range-presets button:focus-visible { outline: 2px solid var(--adm-primary); outline-offset: -2px; }
.range-main { flex: 1; padding: var(--adm-space-18); }
.range-title { font-size: var(--adm-font-body); font-weight: var(--adm-weight-strong); margin-bottom: var(--adm-space-16); }
.range-inputs { display: flex; align-items: flex-end; gap: var(--adm-space-12); }
.range-inputs label { flex: 1; }
.range-inputs span { display: block; font-size: var(--adm-font-sub); color: var(--adm-text-label); margin-bottom: 5px; }
.range-inputs input { width: 100%; box-sizing: border-box; border: 1px solid var(--adm-border); border-radius: var(--adm-radius-sm); padding: 9px 10px; outline: none; font: inherit; font-size: var(--adm-font-body); color: var(--adm-text); background: var(--adm-surface); }
.range-inputs input:focus { border-color: var(--adm-primary-focus); box-shadow: 0 0 0 3px var(--adm-primary-soft); }
.arrow { color: var(--adm-text-muted); padding-bottom: 9px; }
.range-actions { display: flex; justify-content: flex-end; gap: var(--adm-space-8); margin-top: var(--adm-space-20); }
@media (max-width: 760px) {
  .range-panel { flex-direction: column; }
  .range-presets { width: auto; flex-direction: row; flex-wrap: wrap; border-right: 0; border-bottom: 1px solid var(--adm-border); }
}
</style>
