<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { getSkill, listSkills, reviewSkill, type SkillDetail, type SkillSummary } from '../../api/skills'
import ResizableHead from '../../components/ResizableHead.vue'
import RefreshButton from '../../components/RefreshButton.vue'
import SkeletonRows from '../../components/SkeletonRows.vue'
import type { HeadColumn } from '../../components/tableColumns'

const skillColumns: HeadColumn[] = [
  { key: 'skill', label: 'SKILL', min: 180 },
  { key: 'description', label: '描述', min: 180 },
  { key: 'category', label: '分类', min: 96 },
  { key: 'version', label: '提交版本', min: 96 },
  { key: 'updatedAt', label: '更新时间', min: 140 },
  { key: 'status', label: '状态', min: 90 },
  { key: 'actions', label: '', min: 90 },
]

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
const publicCount = computed(() => skills.value.filter(item => item.visibility === 'PUBLIC').length)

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
      <div class="head-actions"><RefreshButton :loading="loading" @refresh="load" /></div>
    </div>
    <div class="tabs">
      <button type="button" class="tab" :class="{ active: tab === 'pending' }" @click="tab = 'pending'">待审核 <span class="tab-count">{{ pendingCount }}</span></button>
      <button type="button" class="tab" :class="{ active: tab === 'public' }" @click="tab = 'public'">全部公开 <span class="tab-count">{{ publicCount }}</span></button>
    </div>
    <div class="toolbar toolbar--standalone">
      <label class="search"><input v-model="query" placeholder="搜索 SKILL 名称或描述" /></label>
      <span class="grow" />
      <span class="muted">公开 SKILL 需要管理员审核后才能使用</span>
    </div>
    <div v-if="error" class="alert error">{{ error }}</div>
    <div v-if="notice" class="alert notice">{{ notice }}</div>
    <div class="panel panel--standalone">
      <table>
        <ResizableHead storage-key="admin.skills.columns" :columns="skillColumns" />
        <tbody>
          <SkeletonRows v-if="loading" :rows="5" :cols="7" />
          <tr v-for="skill in filtered" v-else :key="skill.id" class="row" tabindex="0" @click="open(skill)" @keydown.enter.prevent="open(skill)">
            <td><div class="name"><span class="mark">◇</span><div>{{ skill.displayName }}<div class="sub">{{ skill.name }}</div></div></div></td>
            <td><span class="desc">{{ skill.description }}</span></td>
            <td>{{ skill.category || '—' }}</td>
            <td>v{{ skill.pendingVersion ?? skill.currentVersion ?? 1 }}</td>
            <td>{{ formatDate(skill.updatedAt) }}</td>
            <td><span class="chip" :class="skill.pendingVersion !== null ? 'amber' : 'green'">{{ skill.pendingVersion !== null ? '待审核' : '已发布' }}</span></td>
            <td><button class="btn sm" type="button" @click.stop="open(skill)">查看</button></td>
          </tr>
        </tbody>
      </table>
      <div v-if="!loading && filtered.length === 0" class="empty">{{ tab === 'pending' ? '没有待审核的 SKILL。' : '没有公开 SKILL。' }}</div>
    </div>

    <div v-if="detail" class="backdrop" @click.self="detail = undefined">
      <aside class="drawer">
        <div class="drawer-head"><div class="drawer-top"><div><h2>{{ detail.summary.displayName }}</h2><div class="sub">{{ detail.summary.name }} · v{{ detail.editingVersion ?? 1 }}</div></div><button class="close" type="button" @click="detail = undefined">×</button></div></div>
        <div class="drawer-body">
          <div class="chips"><span class="chip amber">待审核</span><span class="chip">{{ detail.summary.category || '未分类' }}</span><span class="chip">公开</span></div>
          <p class="desc-full">{{ detail.summary.description }}</p>
          <h3>指令内容</h3>
          <pre class="code">{{ detail.body }}</pre>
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
.skill-page { color: var(--adm-text); }
.muted { color: var(--adm-text-muted); font-size: var(--adm-font-sub); }
.desc { display: block; max-width: 300px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.alert { margin-bottom: var(--adm-space-10); border-radius: var(--adm-radius-md); padding: 9px 11px; font-size: var(--adm-font-sub); }
.alert.error { color: var(--adm-danger); background: var(--adm-danger-soft); border: 1px solid var(--adm-danger-line); }
.alert.notice { color: var(--adm-info); background: var(--adm-info-soft); border: 1px solid var(--adm-primary-focus); }
.chips { display: flex; gap: var(--adm-space-6); }
.desc-full { color: var(--adm-text-secondary); font-size: var(--adm-font-sub); line-height: 1.7; margin: var(--adm-space-12) 0; }
.drawer-body h3 { margin: var(--adm-space-20) 0 var(--adm-space-8); color: var(--adm-text-label); font-size: var(--adm-font-sub); font-weight: var(--adm-weight-strong); }
.code { max-height: 300px; overflow: auto; margin: 0; padding: var(--adm-space-12); border-radius: var(--adm-radius-md); background: var(--adm-text); color: var(--adm-primary-soft); font: 12px/1.6 var(--adm-font-mono); white-space: pre-wrap; }
.resource, .version { display: flex; align-items: center; gap: var(--adm-space-10); padding: var(--adm-space-8) 0; border-bottom: 1px solid var(--adm-divider); font-size: var(--adm-font-sub); color: var(--adm-text-label); }
.resource span { margin-left: auto; color: var(--adm-text-muted); font-size: var(--adm-font-sub); }
.version b { min-width: 30px; color: var(--adm-text); }
.version time { color: var(--adm-text-muted); font-size: var(--adm-font-sub); }
.review-box { margin-top: var(--adm-space-20); padding: var(--adm-space-14); border: 1px solid var(--adm-warning-line); border-radius: var(--adm-radius-lg); background: var(--adm-warning-soft); }
.review-box h3 { margin-top: 0; }
.review-box textarea { width: 100%; min-height: 70px; box-sizing: border-box; border: 1px solid var(--adm-border); border-radius: var(--adm-radius-sm); padding: 8px 10px; outline: none; resize: vertical; font: inherit; font-size: var(--adm-font-sub); background: var(--adm-surface); color: var(--adm-text); }
.review-box textarea:focus { border-color: var(--adm-primary-focus); box-shadow: 0 0 0 3px var(--adm-primary-soft); }
.review-box textarea:focus-visible { outline: 2px solid var(--adm-primary); outline-offset: 2px; }
.review-actions { display: flex; justify-content: flex-end; gap: var(--adm-space-8); margin-top: var(--adm-space-10); }
</style>
