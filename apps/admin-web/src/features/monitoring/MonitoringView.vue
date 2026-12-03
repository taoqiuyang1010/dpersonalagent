<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useQuery } from '@tanstack/vue-query'
import { fetchUsage } from '../../api/usage'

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
      <div class="head-actions"><button class="btn" type="button" :disabled="loading" @click="query.refetch()">↻ 刷新</button></div>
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
        <thead><tr><th>用户</th><th>模型</th><th>输入 token</th><th>输出 token</th><th>总 token</th><th>请求数</th><th>最近更新</th></tr></thead>
        <tbody>
          <tr v-for="row in rows" :key="`${row.userId}-${row.modelId}`">
            <td><div class="name">{{ row.displayName }}<div class="sub">{{ row.login }}</div></div></td>
            <td>{{ row.modelDisplayName }}</td>
            <td>{{ row.promptTokens.toLocaleString() }}</td>
            <td>{{ row.completionTokens.toLocaleString() }}</td>
            <td><b>{{ row.totalTokens.toLocaleString() }}</b></td>
            <td>{{ row.requestCount.toLocaleString() }}</td>
            <td><span class="sub">{{ formatDate(row.updatedAt) }}</span></td>
          </tr>
        </tbody>
      </table>
      <div v-if="failed" class="empty">用量加载失败。<button class="btn sm" type="button" @click="query.refetch()">重试</button></div>
      <div v-else-if="!loading && rows.length === 0" class="empty">当前时间范围内没有用量记录。</div>
      <div v-else-if="loading" class="empty">正在加载用量…</div>
    </div>
  </div>
</template>

<style scoped>
.monitor-page { color:#1f2937; }
.page-head { display:flex; align-items:flex-start; gap:20px; margin-bottom:20px; }
.page-head h1 { margin:0 0 6px; font-size:26px; font-weight:650; letter-spacing:-.2px; }
.page-head p { margin:0; color:#667085; font-size:14px; }
.head-actions { margin-left:auto; }
.btn { border:1px solid #e6ebf2; background:#fff; color:#1f2937; border-radius:7px; padding:8px 13px; cursor:pointer; }
.btn.primary { background:#1677ff; border-color:#1677ff; color:#fff; }
.btn.sm { padding:5px 9px; font-size:12px; border-radius:6px; }
.btn:disabled { opacity:.55; }
.stats { display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); gap:12px; margin-bottom:16px; }
.stat { background:#fff; border:1px solid #e6ebf2; border-radius:9px; padding:14px 16px; }
.stat-label { color:#667085; font-size:12px; }
.stat-value { margin-top:5px; font-size:24px; font-weight:650; }
.toolbar { display:flex; gap:10px; align-items:center; background:#fff; border:1px solid #e6ebf2; border-radius:10px 10px 0 0; padding:14px 16px; }
.search { flex:1; max-width:320px; position:relative; }
.search::before { content:"⌕"; position:absolute; left:10px; top:6px; color:#98a2b3; font-size:18px; }
.search input { width:100%; border:1px solid #e6ebf2; border-radius:7px; padding:8px 11px 8px 31px; outline:none; }
.search input:focus { border-color:#9cc4ff; box-shadow:0 0 0 3px #eef6ff; }
.range-label { color:#475467; font-size:13px; }
.range-button { border:1px solid #e6ebf2; border-radius:7px; background:#fff; padding:8px 12px; color:#1f2937; cursor:pointer; }
.range-button:hover { border-color:#9cc4ff; }
.count { color:#667085; font-size:13px; }
.grow { flex:1; }
.panel { background:#fff; border:1px solid #e6ebf2; border-top:0; border-radius:0 0 10px 10px; overflow:hidden; }
table { width:100%; border-collapse:collapse; }
th { text-align:left; font-size:12px; font-weight:600; color:#667085; background:#fafbfd; padding:10px 16px; border-bottom:1px solid #e6ebf2; white-space:nowrap; }
td { padding:13px 16px; border-bottom:1px solid #f1f4f8; vertical-align:middle; }
tbody tr:last-child td { border-bottom:0; }
.name { font-weight:600; }
.sub { color:#667085; font-size:12px; margin-top:2px; font-weight:400; }
.empty { padding:46px; text-align:center; color:#667085; }
.range-backdrop { position:fixed; inset:0; background:rgba(16,24,40,.28); z-index:40; display:flex; align-items:flex-start; justify-content:center; padding-top:110px; }
.range-panel { display:flex; width:min(720px,calc(100vw - 40px)); background:#fff; border:1px solid #e6ebf2; border-radius:10px; box-shadow:0 18px 50px rgba(16,24,40,.18); overflow:hidden; }
.range-presets { width:150px; border-right:1px solid #e6ebf2; padding:8px; display:flex; flex-direction:column; gap:2px; background:#fbfcfd; }
.range-presets button { border:0; background:transparent; text-align:left; padding:9px 12px; border-radius:6px; color:#475467; cursor:pointer; }
.range-presets button:hover { background:#eef6ff; color:#175cd3; }
.range-main { flex:1; padding:18px; }
.range-title { font-size:15px; font-weight:600; margin-bottom:16px; }
.range-inputs { display:flex; align-items:flex-end; gap:12px; }
.range-inputs label { flex:1; }
.range-inputs span { display:block; font-size:12px; color:#475467; margin-bottom:5px; }
.range-inputs input { width:100%; border:1px solid #e6ebf2; border-radius:7px; padding:9px 10px; outline:none; }
.range-inputs input:focus { border-color:#9cc4ff; box-shadow:0 0 0 3px #eef6ff; }
.arrow { color:#98a2b3; padding-bottom:9px; }
.range-actions { display:flex; justify-content:flex-end; gap:8px; margin-top:20px; }
@media (max-width:760px) { .stats { grid-template-columns:repeat(2,minmax(0,1fr)); } .page-head { flex-wrap:wrap; } .head-actions { width:100%; margin-left:0; } .toolbar { flex-wrap:wrap; } .range-panel { flex-direction:column; } .range-presets { width:auto; flex-direction:row; flex-wrap:wrap; border-right:0; border-bottom:1px solid #e6ebf2; } }
</style>
