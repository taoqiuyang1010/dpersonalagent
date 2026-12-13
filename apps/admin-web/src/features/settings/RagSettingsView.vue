<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { fetchRagSettings, updateRagSettings } from '../../api/rag'
import RefreshButton from '../../components/RefreshButton.vue'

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
      <div class="head-actions"><RefreshButton :loading="settingsQuery.isFetching.value" @refresh="settingsQuery.refetch()" /></div>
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
.rag-page { color: var(--adm-text); }
.card { background: var(--adm-surface); border: 1px solid var(--adm-border); border-radius: var(--adm-radius-xl); padding: var(--adm-space-24); max-width: 720px; }
.card-title { font-size: var(--adm-font-body); font-weight: var(--adm-weight-strong); margin-bottom: var(--adm-space-6); }
.card-desc { color: var(--adm-text-secondary); font-size: var(--adm-font-cell); margin-bottom: var(--adm-space-20); }
.field { display: block; max-width: 280px; }
.field span { display: block; color: var(--adm-text-label); font-size: var(--adm-font-sub); margin-bottom: var(--adm-space-6); }
.field input { width: 100%; box-sizing: border-box; border: 1px solid var(--adm-border); border-radius: var(--adm-radius-sm); padding: 9px 11px; outline: none; font: inherit; font-size: var(--adm-font-body); color: var(--adm-text); background: var(--adm-surface); }
.field input:focus { border-color: var(--adm-primary-focus); box-shadow: 0 0 0 3px var(--adm-primary-soft); }
.hint { color: var(--adm-text-muted); font-size: var(--adm-font-sub); margin: var(--adm-space-6) 0 var(--adm-space-18); }
.alert { border-radius: var(--adm-radius-md); padding: 10px 12px; font-size: var(--adm-font-cell); margin-bottom: var(--adm-space-16); }
.alert.error { background: var(--adm-danger-soft); border: 1px solid var(--adm-danger-line); color: var(--adm-danger); }
.alert.success { background: var(--adm-success-soft); border: 1px solid var(--adm-success-line); color: var(--adm-success); }
</style>
