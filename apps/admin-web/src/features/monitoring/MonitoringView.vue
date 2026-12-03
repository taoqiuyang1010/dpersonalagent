<script setup lang="ts">
import { computed, ref } from 'vue'
import { useQuery } from '@tanstack/vue-query'
import { fetchUsage } from '../../api/usage'

const search = ref('')
const searchDraft = ref('')
const query = useQuery({
  queryKey: computed(() => ['usage', search.value] as const),
  queryFn: () => fetchUsage({ query: search.value }),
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
      <span class="count">{{ rows.length }} 条记录</span>
      <span class="grow" />
      <button class="btn sm primary" type="button" @click="applySearch">搜索</button>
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
      <div v-else-if="!loading && rows.length === 0" class="empty">还没有用量记录。通过网关发起一次模型调用后会出现。</div>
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
.toolbar { display:flex; gap:12px; align-items:center; background:#fff; border:1px solid #e6ebf2; border-radius:10px 10px 0 0; padding:14px 16px; }
.search { flex:1; max-width:340px; position:relative; }
.search::before { content:"⌕"; position:absolute; left:10px; top:6px; color:#98a2b3; font-size:18px; }
.search input { width:100%; border:1px solid #e6ebf2; border-radius:7px; padding:8px 11px 8px 31px; outline:none; }
.search input:focus { border-color:#9cc4ff; box-shadow:0 0 0 3px #eef6ff; }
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
@media (max-width:760px) { .stats { grid-template-columns:repeat(2,minmax(0,1fr)); } .page-head { flex-wrap:wrap; } .head-actions { width:100%; margin-left:0; } }
</style>
