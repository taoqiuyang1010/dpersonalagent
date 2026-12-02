<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { fetchRagSettings, updateRagSettings } from '../../api/rag'

const queryClient = useQueryClient()
const error = ref('')
const saved = ref(false)
const form = reactive({ threshold: 0.65 })

const settingsQuery = useQuery({
  queryKey: ['rag-settings'],
  queryFn: fetchRagSettings,
})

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
  <div class="rag-settings">
    <div class="page-head">
      <div>
        <h1>知识库 RAG 设置</h1>
        <p>控制智能对话检索企业知识库时的全局行为。</p>
      </div>
    </div>

    <v-card class="panel" elevation="0">
      <v-card-title>检索命中阈值</v-card-title>
      <v-card-subtitle>最高相关性分数达到该值才视为命中知识库；低于阈值时由大模型按通用参考回答。</v-card-subtitle>
      <v-card-text>
        <v-alert v-if="error !== ''" type="error" variant="tonal" class="mb-4">{{ error }}</v-alert>
        <v-alert v-if="saved" type="success" variant="tonal" class="mb-4">已保存，新对话立即生效。</v-alert>
        <v-text-field
          v-model.number="form.threshold"
          type="number"
          label="命中阈值"
          hint="范围 0.00–1.00，默认 0.65"
          persistent-hint
          step="0.01"
          min="0"
          max="1"
          style="max-width: 280px"
        />
        <v-btn color="primary" class="mt-4" :loading="save.isPending.value" @click="save.mutate()">保存设置</v-btn>
      </v-card-text>
    </v-card>
  </div>
</template>

<style scoped>
.rag-settings { color: #1f2937; }
.page-head { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 22px; }
.page-head h1 { margin: 0 0 6px; font-size: 26px; font-weight: 650; }
.page-head p { margin: 0; color: #667085; font-size: 14px; }
.panel { border: 1px solid #e8edf3; border-radius: 10px; max-width: 760px; }
</style>
