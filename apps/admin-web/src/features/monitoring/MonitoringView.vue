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

const headers = [
  { title: '用户', key: 'user' },
  { title: '模型', key: 'modelDisplayName' },
  { title: '输入 token', key: 'promptTokens' },
  { title: '输出 token', key: 'completionTokens' },
  { title: '总 token', key: 'totalTokens' },
  { title: '请求数', key: 'requestCount' },
  { title: '最近更新', key: 'updatedAt' },
]

function applySearch() {
  search.value = searchDraft.value.trim()
}

function formatDate(value: string): string {
  return new Date(value).toLocaleString()
}
</script>

<template>
  <div>
    <div class="d-flex align-center mb-4">
      <div>
        <div class="text-h5 mb-1">监控</div>
        <div class="text-body-2 text-medium-emphasis">模型用量、请求量与用户分布。</div>
      </div>
      <v-spacer />
      <v-btn variant="text" prepend-icon="mdi-refresh" :loading="loading" @click="query.refetch()">
        刷新
      </v-btn>
    </div>

    <v-row class="mb-2">
      <v-col cols="6" md="3">
        <v-card variant="outlined" class="pa-4">
          <div class="text-caption text-medium-emphasis">总 token</div>
          <div class="text-h5 mt-1">{{ totalTokens.toLocaleString() }}</div>
        </v-card>
      </v-col>
      <v-col cols="6" md="3">
        <v-card variant="outlined" class="pa-4">
          <div class="text-caption text-medium-emphasis">请求数</div>
          <div class="text-h5 mt-1">{{ totalRequests.toLocaleString() }}</div>
        </v-card>
      </v-col>
      <v-col cols="6" md="3">
        <v-card variant="outlined" class="pa-4">
          <div class="text-caption text-medium-emphasis">用户数</div>
          <div class="text-h5 mt-1">{{ userCount }}</div>
        </v-card>
      </v-col>
      <v-col cols="6" md="3">
        <v-card variant="outlined" class="pa-4">
          <div class="text-caption text-medium-emphasis">模型数</div>
          <div class="text-h5 mt-1">{{ modelCount }}</div>
        </v-card>
      </v-col>
    </v-row>

    <v-card variant="outlined" class="pa-4">
      <div class="d-flex ga-3 mb-4">
        <v-text-field
          v-model="searchDraft"
          label="搜索用户账号或显示名"
          prepend-inner-icon="mdi-magnify"
          density="comfortable"
          hide-details
          clearable
          @keyup.enter="applySearch"
          @click:clear="applySearch"
        />
        <v-btn color="primary" @click="applySearch">搜索</v-btn>
      </div>

      <v-alert v-if="failed" type="error" variant="tonal" class="mb-4">
        用量加载失败。
        <template #append>
          <v-btn variant="text" size="small" @click="query.refetch()">重试</v-btn>
        </template>
      </v-alert>

      <v-data-table
        :headers="headers"
        :items="rows"
        :loading="loading"
        item-value="userId"
        density="compact"
      >
        <template #[`item.user`]="{ item }">
          <div>{{ item.displayName }}</div>
          <div class="text-caption text-medium-emphasis">{{ item.login }}</div>
        </template>
        <template #[`item.promptTokens`]="{ item }">
          {{ item.promptTokens.toLocaleString() }}
        </template>
        <template #[`item.completionTokens`]="{ item }">
          {{ item.completionTokens.toLocaleString() }}
        </template>
        <template #[`item.totalTokens`]="{ item }">
          {{ item.totalTokens.toLocaleString() }}
        </template>
        <template #[`item.requestCount`]="{ item }">
          {{ item.requestCount.toLocaleString() }}
        </template>
        <template #[`item.updatedAt`]="{ item }">
          {{ formatDate(item.updatedAt) }}
        </template>
        <template #no-data>
          <div class="py-8 text-body-2 text-medium-emphasis">
            还没有用量记录。通过网关发起一次模型调用后会出现。
          </div>
        </template>
      </v-data-table>
    </v-card>
  </div>
</template>
