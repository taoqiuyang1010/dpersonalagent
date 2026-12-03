<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { fetchRagSettings, updateRagSettings } from '../../api/rag'

const queryClient = useQueryClient()
const error = ref('')
const saved = ref(false)
const form = reactive({ threshold: 0.65 })
const settingsQuery = useQuery({ queryKey: ['rag-settings'], queryFn: fetchRagSettings })
watch(settingsQuery.data, (data) => {
  if (data !== undefined) form.threshold = data.threshold
}, { immediate: true })
const save = useMutation({
  mutationFn: () => updateRagSettings(Number(form.threshold)),
  onSuccess: (data) => {
    form.threshold = data.threshold
    saved.value = true
    error.value = ''
    void queryClient.invalidateQueries({ queryKey: ['rag-settings'] })
  },
  onError: (reason) => {
    saved.value = false
    error.value = reason instanceof Error ? reason.message : '保存失败'
  },
})
</script>

<template>
  <div class="rag-page">
    <div class="page-head">
      <div><h1>知识库设置</h1><p>控制智能对话检索企业知识库时的全局行为。</p></div>
      <div class="head-actions"><button class="btn" type="button" :disabled="settingsQuery.isFetching.value" @click="settingsQuery.refetch()">↻ 刷新</button></div>
    </div>
    <div class="card">
      <div class="card-title">检索命中阈值</div>
      <div class="card-desc">最高相关性分数达到该值才视为命中知识库；低于阈值时由大模型按通用参考回答。</div>
      <div v-if="error !== ''" class="alert error">{{ error }}</div>
      <div v-if="saved" class="alert success">已保存，新对话立即生效。</div>
      <label class="field"><span>命中阈值</span><input v-model.number="form.threshold" type="number" min="0" max="1" step="0.01" /></label>
      <div class="hint">范围 0.00–1.00，默认 0.65</div>
      <button class="btn primary" type="button" :disabled="save.isPending.value" @click="save.mutate()">{{ save.isPending.value ? '保存中…' : '保存设置' }}</button>
    </div>
  </div>
</template>

<style scoped>
.rag-page { color:#1f2937; }
.page-head { display:flex; align-items:flex-start; gap:20px; margin-bottom:22px; }
.head-actions { margin-left:auto; }
.btn { border:1px solid #e6ebf2; background:#fff; border-radius:7px; padding:8px 14px; cursor:pointer; }
.page-head h1 { margin:0 0 6px; font-size:26px; font-weight:650; letter-spacing:-.2px; }
.page-head p { margin:0; color:#667085; font-size:14px; }
.card { background:#fff; border:1px solid #e6ebf2; border-radius:10px; padding:22px; max-width:720px; }
.card-title { font-size:17px; font-weight:600; margin-bottom:6px; }
.card-desc { color:#667085; font-size:13px; margin-bottom:20px; }
.field { display:block; max-width:280px; }
.field span { display:block; color:#475467; font-size:12px; margin-bottom:6px; }
.field input { width:100%; border:1px solid #e6ebf2; border-radius:7px; padding:9px 11px; outline:none; }
.field input:focus { border-color:#9cc4ff; box-shadow:0 0 0 3px #eef6ff; }
.hint { color:#98a2b3; font-size:12px; margin:6px 0 18px; }
.btn { border:1px solid #e6ebf2; background:#fff; border-radius:7px; padding:8px 14px; cursor:pointer; }
.btn.primary { background:#1677ff; border-color:#1677ff; color:#fff; }
.btn:disabled { opacity:.6; cursor:default; }
.alert { border-radius:8px; padding:10px 12px; font-size:13px; margin-bottom:16px; }
.alert.error { background:#fef3f2; border:1px solid #fecdca; color:#b42318; }
.alert.success { background:#ecfdf3; border:1px solid #abefc6; color:#067647; }
</style>
