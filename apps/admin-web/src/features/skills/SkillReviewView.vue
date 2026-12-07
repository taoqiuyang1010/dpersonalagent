<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { getSkill, listSkills, reviewSkill, type SkillDetail, type SkillSummary } from '../../api/skills'

const skills = ref<SkillSummary[]>([])
const loading = ref(false)
const error = ref('')
const notice = ref('')
const query = ref('')
const tab = ref<'pending' | 'public'>('pending')
const detail = ref<SkillDetail>()
const comment = ref('')
const reviewing = ref(false)

const filtered = computed(() => skills.value.filter((skill) => {
  if (skill.visibility !== 'PUBLIC') return false
  if (tab.value === 'pending' && skill.pendingVersion === null) return false
  return `${skill.displayName} ${skill.name} ${skill.description}`.toLowerCase().includes(query.value.trim().toLowerCase())
}))
const pendingCount = computed(() => skills.value.filter(skill => skill.visibility === 'PUBLIC' && skill.pendingVersion !== null).length)

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    skills.value = await listSkills()
  } catch (cause) {
    error.value = (cause as { response?: { data?: { detail?: string } } }).response?.data?.detail ?? 'SKILL 加载失败'
  } finally {
    loading.value = false
  }
}
async function open(skill: SkillSummary): Promise<void> {
  comment.value = ''
  try {
    detail.value = await getSkill(skill.id)
  } catch (cause) {
    error.value = (cause as { response?: { data?: { detail?: string } } }).response?.data?.detail ?? '详情加载失败'
  }
}
async function decide(decision: 'APPROVE' | 'REJECT'): Promise<void> {
  if (detail.value === undefined) return
  if (decision === 'REJECT' && comment.value.trim() === '') {
    error.value = '驳回时请填写审核意见'
    return
  }
  reviewing.value = true
  error.value = ''
  try {
    await reviewSkill(detail.value.summary.id, decision, comment.value.trim())
    notice.value = decision === 'APPROVE' ? '已通过审核' : '已驳回'
    detail.value = undefined
    await load()
  } catch (cause) {
    error.value = (cause as { response?: { data?: { detail?: string } } }).response?.data?.detail ?? '审核失败'
  } finally {
    reviewing.value = false
  }
}
function formatDate(value: string): string {
  return new Date(value).toLocaleString()
}
onMounted(load)
</script>

<template>
  <div class="skill-page">
    <div class="page-head">
      <div><h1>SKILL 审核</h1><p>审核员工提交的公开 SKILL，通过后才会进入组织 SKILL 目录。</p></div>
      <button class="btn" type="button" @click="load">↻ 刷新</button>
    </div>
    <div class="tabs">
      <button type="button" class="tab" :class="{ active: tab === 'pending' }" @click="tab = 'pending'">待审核 <span class="count">{{ pendingCount }}</span></button>
      <button type="button" class="tab" :class="{ active: tab === 'public' }" @click="tab = 'public'">全部公开 <span class="count">{{ skills.filter(item => item.visibility === 'PUBLIC').length }}</span></button>
    </div>
    <div class="toolbar">
      <label class="search"><input v-model="query" placeholder="搜索 SKILL 名称或描述" /></label>
      <span class="grow" />
      <span class="muted">公开 SKILL 需要管理员审核后才能使用</span>
    </div>
    <div v-if="error" class="alert error">{{ error }}</div>
    <div v-if="notice" class="alert notice">{{ notice }}</div>
    <div class="panel">
      <table>
        <thead><tr><th>SKILL</th><th>描述</th><th>分类</th><th>提交版本</th><th>更新时间</th><th>状态</th><th></th></tr></thead>
        <tbody>
          <tr v-for="skill in filtered" :key="skill.id" @click="open(skill)">
            <td><div class="name"><span class="mark">◇</span><div><b>{{ skill.displayName }}</b><small>{{ skill.name }}</small></div></div></td>
            <td><span class="desc">{{ skill.description }}</span></td>
            <td>{{ skill.category || '—' }}</td>
            <td>v{{ skill.pendingVersion ?? skill.currentVersion ?? 1 }}</td>
            <td>{{ formatDate(skill.updatedAt) }}</td>
            <td><span class="chip" :class="skill.pendingVersion !== null ? 'amber' : 'green'">{{ skill.pendingVersion !== null ? '待审核' : '已发布' }}</span></td>
            <td><button class="btn sm" type="button" @click.stop="open(skill)">查看</button></td>
          </tr>
        </tbody>
      </table>
      <div v-if="loading" class="empty">正在加载 SKILL…</div>
      <div v-else-if="filtered.length === 0" class="empty">{{ tab === 'pending' ? '没有待审核的 SKILL。' : '没有公开 SKILL。' }}</div>
    </div>

    <div v-if="detail" class="drawer-mask" @click.self="detail = undefined">
      <aside class="drawer">
        <div class="drawer-head"><div><h2>{{ detail.summary.displayName }}</h2><p>{{ detail.summary.name }} · v{{ detail.editingVersion ?? 1 }}</p></div><button class="close" type="button" @click="detail = undefined">×</button></div>
        <div class="drawer-body">
          <div class="chips"><span class="chip amber">待审核</span><span class="chip">{{ detail.summary.category || '未分类' }}</span><span class="chip">公开</span></div>
          <p class="desc-full">{{ detail.summary.description }}</p>
          <h3>指令内容</h3><pre class="code">{{ detail.body }}</pre>
          <h3>资源文件</h3>
          <div v-if="detail.resources.length === 0" class="muted">无资源文件</div>
          <div v-for="resource in detail.resources" :key="resource.id" class="resource">▤ {{ resource.fileName }} <span>{{ (resource.sizeBytes / 1024).toFixed(0) }} KB</span></div>
          <h3>版本记录</h3>
          <div v-for="version in detail.versions" :key="version.version" class="version"><b>v{{ version.version }}</b><span class="chip">{{ version.status }}</span><span class="grow">{{ version.changeNote || '—' }}</span><time>{{ formatDate(version.createdAt) }}</time></div>
          <div v-if="detail.summary.pendingVersion !== null" class="review-box">
            <h3>审核意见</h3>
            <textarea v-model="comment" placeholder="通过时可留空；驳回时必须说明原因" />
            <div class="review-actions"><button class="btn danger" type="button" :disabled="reviewing" @click="decide('REJECT')">驳回</button><button class="btn primary" type="button" :disabled="reviewing" @click="decide('APPROVE')">通过</button></div>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.skill-page { padding: 22px 26px 40px; max-width: 1480px; }
.page-head { display: flex; align-items: flex-start; gap: 16px; margin-bottom: 16px; }
.page-head h1 { margin: 0 0 5px; font-size: 26px; font-weight: 600; }
.page-head p { margin: 0; color: #667085; font-size: 13px; }
.page-head .btn { margin-left: auto; }
.btn { border: 1px solid #e6ebf2; background: #fff; color: #1f2937; border-radius: 7px; padding: 8px 13px; cursor: pointer; font: inherit; font-weight: 400; }
.btn.primary { border-color: #1677ff; background: #1677ff; color: #fff; }
.btn.danger { color: #b42318; }
.btn.sm { padding: 5px 9px; font-size: 11px; }
.tabs { display: flex; gap: 4px; margin-bottom: 12px; }
.tab { border: 0; border-radius: 7px; padding: 7px 11px; background: transparent; color: #667085; cursor: pointer; font: inherit; font-size: 13px; }
.tab.active { background: #fff; color: #1f2937; box-shadow: 0 1px 3px rgba(16,24,40,.08); }
.count { margin-left: 5px; border-radius: 999px; background: #eef2f6; padding: 1px 6px; color: #667085; font-size: 10px; }
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.search { flex: 1; max-width: 320px; }
.search input { width: 100%; height: 36px; box-sizing: border-box; border: 1px solid #e6ebf2; border-radius: 7px; padding: 0 11px; outline: none; background: #fff; font: inherit; font-size: 13px; }
.search input:focus { border-color: #9cc4ff; box-shadow: 0 0 0 3px #eef6ff; }
.grow { flex: 1; }
.muted { color: #98a2b3; font-size: 12px; }
.panel { background: #fff; border: 1px solid #e6ebf2; border-radius: 10px; overflow: hidden; }
table { width: 100%; border-collapse: collapse; }
th { text-align: left; background: #fafbfd; color: #667085; padding: 10px 14px; border-bottom: 1px solid #e6ebf2; font-size: 11px; font-weight: 600; white-space: nowrap; }
td { padding: 12px 14px; border-bottom: 1px solid #f1f4f8; font-size: 12px; color: #475467; }
tbody tr { cursor: pointer; }
tbody tr:hover { background: #f8fbff; }
tbody tr:last-child td { border-bottom: 0; }
.name { display: flex; align-items: center; gap: 9px; }
.name b { display: block; color: #1f2937; font-size: 13px; }
.name small { display: block; color: #98a2b3; font-size: 10px; margin-top: 2px; }
.mark { width: 30px; height: 30px; border-radius: 8px; display: grid; place-items: center; background: #eef6ff; color: #1677ff; }
.desc { display: block; max-width: 300px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.chip { display: inline-flex; border-radius: 999px; padding: 2px 7px; background: #f2f4f7; color: #475467; font-size: 10px; }
.chip.amber { background: #fffaeb; color: #b54708; }
.chip.green { background: #ecfdf3; color: #067647; }
.alert { margin-bottom: 10px; border-radius: 7px; padding: 9px 11px; font-size: 12px; }
.alert.error { color: #b42318; background: #fef3f2; border: 1px solid #fecdca; }
.alert.notice { color: #175cd3; background: #eef6ff; border: 1px solid #bae0ff; }
.empty { padding: 42px; text-align: center; color: #98a2b3; font-size: 12px; }
.drawer-mask { position: fixed; inset: 0; z-index: 30; background: rgba(16,24,40,.36); }
.drawer { position: absolute; top: 0; right: 0; bottom: 0; width: min(760px, calc(100vw - 60px)); background: #fff; box-shadow: -18px 0 50px rgba(16,24,40,.18); display: flex; flex-direction: column; }
.drawer-head { padding: 20px 24px 0; display: flex; align-items: flex-start; }
.drawer-head h2 { margin: 0 0 4px; font-size: 19px; font-weight: 600; }
.drawer-head p { margin: 0; color: #98a2b3; font-size: 11px; }
.close { margin-left: auto; border: 0; background: transparent; color: #98a2b3; font-size: 22px; cursor: pointer; }
.drawer-body { flex: 1; overflow: auto; padding: 18px 24px 30px; }
.chips { display: flex; gap: 6px; }
.desc-full { color: #667085; font-size: 12px; line-height: 1.7; margin: 12px 0; }
.drawer-body h3 { margin: 20px 0 8px; color: #475467; font-size: 12px; font-weight: 600; }
.code { max-height: 300px; overflow: auto; margin: 0; padding: 13px; border-radius: 8px; background: #0f172a; color: #dbeafe; font: 11px/1.6 ui-monospace, Consolas, monospace; white-space: pre-wrap; }
.resource, .version { display: flex; align-items: center; gap: 10px; padding: 8px 0; border-bottom: 1px solid #f1f4f8; font-size: 12px; color: #475467; }
.resource span { margin-left: auto; color: #98a2b3; font-size: 10px; }
.version b { min-width: 30px; color: #1f2937; }
.version time { color: #98a2b3; font-size: 10px; }
.review-box { margin-top: 20px; padding: 14px; border: 1px solid #fedf89; border-radius: 9px; background: #fffcf5; }
.review-box h3 { margin-top: 0; }
.review-box textarea { width: 100%; min-height: 70px; box-sizing: border-box; border: 1px solid #e6ebf2; border-radius: 7px; padding: 8px 10px; outline: none; resize: vertical; font: inherit; font-size: 12px; }
.review-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 10px; }
</style>
