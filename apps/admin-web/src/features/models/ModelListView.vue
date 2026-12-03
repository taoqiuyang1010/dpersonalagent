<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  createModel,
  createProvider,
  deleteModel,
  fetchModels,
  fetchProviders,
  testProvider,
  updateModel,
  updateModelStatus,
  updateProvider,
  updateProviderStatus,
  type CreateModelInput,
  type CreateProviderInput,
  type ModelSummary,
  type ProviderSummary,
  type UpdateProviderInput,
} from '../../api/models'
import {
  createAccessRule,
  deleteAccessRule,
  fetchAccessRules,
  type AccessRule,
} from '../../api/accessRules'
import {
  fetchKnowledgeReindex,
  fetchRagSettings,
  startKnowledgeReindex,
  updateEmbeddingSettings,
  type ReindexProgress,
} from '../../api/rag'
import { fetchRoles, fetchUsers, type RoleSummary, type UserSummary } from '../../api/users'

const queryClient = useQueryClient()

const providersQuery = useQuery({
  queryKey: ['providers'],
  queryFn: fetchProviders,
})

const providers = computed(() => providersQuery.data.value ?? [])
const selectedProviderId = ref<string | null>(null)
const catalogOpen = ref(false)
const selectedProvider = computed(
  () => providers.value.find((item) => item.id === selectedProviderId.value) ?? null,
)

watch(providers, (list) => {
  if (!selectedProviderId.value && list.length > 0) {
    selectedProviderId.value = list[0].id
  }
}, { immediate: true })

const modelsQuery = useQuery({
  queryKey: computed(() => ['models', selectedProviderId.value]),
  queryFn: () => selectedProviderId.value
    ? fetchModels(selectedProviderId.value)
    : Promise.resolve([]),
  enabled: computed(() => selectedProviderId.value !== null),
})

const models = computed(() => modelsQuery.data.value ?? [])

const usersQuery = useQuery({
  queryKey: ['users', 'options'],
  queryFn: () => fetchUsers({ page: 0, size: 100 }),
})

const rolesQuery = useQuery({
  queryKey: ['roles', 'options'],
  queryFn: fetchRoles,
})

const users = computed(() => usersQuery.data.value?.items ?? [])
const roles = computed(() => rolesQuery.data.value ?? [])

const rulesOpen = ref(false)
const rulesModel = ref<ModelSummary | null>(null)
const rulesError = ref('')
const ruleForm = reactive<{
  subjectType: 'USER' | 'ROLE'
  subjectId: string
  tokenQuota: number | null
}>({
  subjectType: 'USER',
  subjectId: '',
  tokenQuota: null,
})

const rulesQuery = useQuery({
  queryKey: computed(() => ['access-rules', rulesModel.value?.id]),
  queryFn: () => rulesModel.value
    ? fetchAccessRules(rulesModel.value.id)
    : Promise.resolve([]),
  enabled: computed(() => rulesModel.value !== null),
})

const accessRules = computed(() => rulesQuery.data.value ?? [])
const subjectOptions = computed(() => ruleForm.subjectType === 'USER'
  ? users.value.map((user: UserSummary) => ({
      title: `${user.displayName} (${user.login})`,
      value: user.id,
    }))
  : roles.value.map((role: RoleSummary) => ({
      title: `${role.name} (${role.code})`,
      value: role.code,
    })))

const providerHeaders = [
  { title: '名称', key: 'name' },
  { title: '类型', key: 'kind' },
  { title: '状态', key: 'enabled' },
  { title: '密钥', key: 'hasApiKey' },
  { title: '操作', key: 'actions', sortable: false },
]

const modelHeaders = [
  { title: '显示名', key: 'displayName' },
  { title: '上游名', key: 'upstreamName' },
  { title: '上下文', key: 'contextWindow' },
  { title: '最大输出', key: 'maxOutputTokens' },
  { title: '状态', key: 'enabled' },
  { title: '操作', key: 'actions', sortable: false },
]

const ruleHeaders = [
  { title: '主体类型', key: 'subjectType' },
  { title: '主体', key: 'subject' },
  { title: 'Token 配额', key: 'tokenQuota' },
  { title: '操作', key: 'actions', sortable: false },
]

const providerOpen = ref(false)
const providerForm = reactive<CreateProviderInput>({
  name: '',
  kind: 'DEEPSEEK',
  baseUrl: 'https://api.deepseek.com',
  apiKey: '',
  enabled: true,
})
const providerError = ref('')
const kindOptions = ['DEEPSEEK', 'OPENAI', 'AZURE_OPENAI', 'ANTHROPIC', 'GLM', 'QWEN', 'OPENAI_COMPATIBLE']

const editOpen = ref(false)
const editingId = ref<string | null>(null)
const editingName = ref('')
const editForm = reactive<UpdateProviderInput>({
  name: '',
  kind: 'DEEPSEEK',
  baseUrl: '',
  apiKey: '',
  enabled: true,
})
const editError = ref('')

const modelOpen = ref(false)
const modelTab = ref<'chat' | 'embedding' | 'rerank'>('chat')
const modelForm = reactive<CreateModelInput>({
  upstreamName: '',
  displayName: '',
  contextWindow: 131072,
  maxOutputTokens: 8192,
  capabilities: ['text'],
})
const modelError = ref('')

const editModelOpen = ref(false)
const editingModelId = ref<string | null>(null)
const editModelForm = reactive<CreateModelInput>({
  upstreamName: '',
  displayName: '',
  contextWindow: 131072,
  maxOutputTokens: 8192,
  capabilities: ['text'],
})
const editModelError = ref('')

const embeddingForm = reactive({
  model: 'text-embedding-v4',
  dimensions: 1024,
  enabled: true,
})
const embeddingError = ref('')
const embeddingSaved = ref(false)
const ragQuery = useQuery({
  queryKey: ['rag-settings'],
  queryFn: fetchRagSettings,
})
watch(ragQuery.data, (data) => {
  if (data === undefined) return
  embeddingForm.model = data.embeddingModel
  embeddingForm.dimensions = data.embeddingDimensions
  embeddingForm.enabled = data.embeddingEnabled
}, { immediate: true })
const embeddingSave = useMutation({
  mutationFn: () => updateEmbeddingSettings(
    embeddingForm.model.trim(), Number(embeddingForm.dimensions), embeddingForm.enabled),
  onSuccess: async () => {
    embeddingSaved.value = true
    embeddingError.value = ''
    await queryClient.invalidateQueries({ queryKey: ['rag-settings'] })
  },
  onError: (reason) => {
    embeddingSaved.value = false
    embeddingError.value = problemDetail(reason, '保存 Embedding 配置失败')
  },
})
const reindexQuery = useQuery({
  queryKey: ['knowledge-reindex'],
  queryFn: fetchKnowledgeReindex,
  refetchInterval: 2000,
})
const reindexState = computed<ReindexProgress | undefined>(() => reindexQuery.data.value)
const reindexMutation = useMutation({
  mutationFn: startKnowledgeReindex,
  onSuccess: async () => { await reindexQuery.refetch() },
  onError: (reason) => notifyError(reason, '启动向量重建失败'),
})
function saveEmbedding() { embeddingSaved.value = false; embeddingSave.mutate() }
const capabilityOptions = ['text', 'tools', 'reasoning', 'vision']

const snackbar = ref(false)
const snackbarText = ref('')
const snackbarColor = ref<'success' | 'error'>('success')

const createProviderMutation = useMutation({
  mutationFn: (input: CreateProviderInput) => createProvider(input),
  onSuccess: async (created) => {
    providerOpen.value = false
    providerForm.name = ''
    providerForm.apiKey = ''
    providerError.value = ''
    selectedProviderId.value = created.id
    snackbarText.value = `已创建供应商 ${created.name}`
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['providers'] })
  },
  onError: (error) => {
    providerError.value = problemDetail(error, '创建供应商失败')
  },
})

const providerStatusMutation = useMutation({
  mutationFn: ({ id, enabled }: { id: string; enabled: boolean }) =>
    updateProviderStatus(id, enabled),
  onSuccess: async (updated) => {
    snackbarText.value = `已${updated.enabled ? '启用' : '停用'}供应商 ${updated.name}`
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['providers'] })
  },
  onError: (error) => notifyError(error, '更新供应商状态失败'),
})

const editProviderMutation = useMutation({
  mutationFn: (input: UpdateProviderInput) => {
    if (!editingId.value) throw new Error('No provider selected')
    return updateProvider(editingId.value, input)
  },
  onSuccess: async (updated) => {
    editOpen.value = false
    editError.value = ''
    snackbarText.value = `已保存供应商 ${updated.name}`
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['providers'] })
  },
  onError: (error) => {
    editError.value = problemDetail(error, '保存供应商失败')
  },
})

const testProviderMutation = useMutation({
  mutationFn: (id: string) => testProvider(id),
  onSuccess: (result) => {
    snackbarText.value = result.ok
      ? `${result.message}，耗时 ${result.latencyMs} ms`
      : `${result.message}（${result.latencyMs} ms）`
    snackbarColor.value = result.ok ? 'success' : 'error'
    snackbar.value = true
  },
  onError: (error) => notifyError(error, '连接测试失败'),
})

const createModelMutation = useMutation({
  mutationFn: (input: CreateModelInput) => {
    if (!selectedProviderId.value) throw new Error('No provider selected')
    return createModel(selectedProviderId.value, input)
  },
  onSuccess: async (created) => {
    modelOpen.value = false
    modelForm.upstreamName = ''
    modelForm.displayName = ''
    modelError.value = ''
    snackbarText.value = `已创建模型 ${created.displayName}`
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['models', selectedProviderId.value] })
  },
  onError: (error) => {
    modelError.value = problemDetail(error, '创建模型失败')
  },
})

const modelStatusMutation = useMutation({
  mutationFn: ({ id, enabled }: { id: string; enabled: boolean }) =>
    updateModelStatus(id, enabled),
  onSuccess: async (updated) => {
    snackbarText.value = `已${updated.enabled ? '启用' : '停用'}模型 ${updated.displayName}`
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['models', selectedProviderId.value] })
  },
  onError: (error) => notifyError(error, '更新模型状态失败'),
})

const editModelMutation = useMutation({
  mutationFn: (input: CreateModelInput) => {
    if (!editingModelId.value) throw new Error('No model selected')
    return updateModel(editingModelId.value, input)
  },
  onSuccess: async (updated) => {
    editModelOpen.value = false
    editModelError.value = ''
    snackbarText.value = `已保存模型 ${updated.displayName}`
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['models', selectedProviderId.value] })
  },
  onError: (error) => {
    editModelError.value = problemDetail(error, '保存模型失败')
  },
})

const deleteModelMutation = useMutation({
  mutationFn: (id: string) => deleteModel(id),
  onSuccess: async () => {
    snackbarText.value = '模型已删除'
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['models', selectedProviderId.value] })
  },
  onError: (error) => notifyError(error, '删除模型失败'),
})

const createRuleMutation = useMutation({
  mutationFn: () => {
    if (!rulesModel.value) throw new Error('No model selected')
    return createAccessRule({
      modelId: rulesModel.value.id,
      subjectType: ruleForm.subjectType,
      subjectId: ruleForm.subjectId,
      tokenQuota: ruleForm.tokenQuota,
    })
  },
  onSuccess: async () => {
    ruleForm.subjectId = ''
    ruleForm.tokenQuota = null
    rulesError.value = ''
    snackbarText.value = '访问规则已添加'
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['access-rules', rulesModel.value?.id] })
  },
  onError: (error) => {
    rulesError.value = problemDetail(error, '添加访问规则失败')
  },
})

const deleteRuleMutation = useMutation({
  mutationFn: (id: string) => deleteAccessRule(id),
  onSuccess: async () => {
    snackbarText.value = '访问规则已删除'
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['access-rules', rulesModel.value?.id] })
  },
  onError: (error) => notifyError(error, '删除访问规则失败'),
})

const providerReady = computed(() =>
  providerForm.name.trim().length > 0
  && providerForm.baseUrl.trim().length > 0
  && providerForm.apiKey.trim().length > 0,
)

const modelReady = computed(() =>
  modelForm.upstreamName.trim().length > 0
  && modelForm.displayName.trim().length > 0
  && modelForm.contextWindow > 0
  && modelForm.maxOutputTokens > 0,
)

const editModelReady = computed(() =>
  editModelForm.upstreamName.trim().length > 0
  && editModelForm.displayName.trim().length > 0
  && editModelForm.contextWindow > 0
  && editModelForm.maxOutputTokens > 0,
)

const editReady = computed(() =>
  editForm.name.trim().length > 0 && editForm.baseUrl.trim().length > 0,
)

const rulesLoading = computed(() => rulesQuery.isPending.value)

function openEdit(provider: ProviderSummary) {
  editingId.value = provider.id
  editingName.value = provider.name
  editForm.name = provider.name
  editForm.kind = provider.kind
  editForm.baseUrl = provider.baseUrl
  editForm.apiKey = ''
  editForm.enabled = provider.enabled
  editError.value = ''
  editOpen.value = true
}

function openRules(model: ModelSummary) {
  rulesModel.value = model
  ruleForm.subjectType = 'USER'
  ruleForm.subjectId = ''
  ruleForm.tokenQuota = null
  rulesError.value = ''
  rulesOpen.value = true
}

function openEditModel(model: ModelSummary) {
  editingModelId.value = model.id
  editModelForm.upstreamName = model.upstreamName
  editModelForm.displayName = model.displayName
  editModelForm.contextWindow = model.contextWindow
  editModelForm.maxOutputTokens = model.maxOutputTokens
  editModelForm.capabilities = [...model.capabilities]
  editModelError.value = ''
  editModelOpen.value = true
}

function removeModel(model: ModelSummary) {
  if (!window.confirm(`确定删除模型“${model.displayName}”吗？`)) return
  deleteModelMutation.mutate(model.id)
}

function onRuleTypeChange() {
  ruleForm.subjectId = ''
}

function submitRule() {
  if (!ruleForm.subjectId) return
  rulesError.value = ''
  createRuleMutation.mutate()
}

function removeRule(rule: AccessRule) {
  deleteRuleMutation.mutate(rule.id)
}

function subjectLabel(rule: AccessRule): string {
  if (rule.subjectType === 'USER') {
    const user = users.value.find((item) => item.id === rule.subjectId)
    return user ? `${user.displayName} (${user.login})` : rule.subjectId
  }
  const role = roles.value.find((item) => item.code === rule.subjectId)
  return role ? `${role.name} (${role.code})` : rule.subjectId
}

function submitEdit() {
  if (!editingId.value) return
  editError.value = ''
  editProviderMutation.mutate({
    ...editForm,
    name: editForm.name.trim(),
    baseUrl: editForm.baseUrl.trim(),
    apiKey: editForm.apiKey?.trim() || undefined,
  })
}

function selectProvider(provider: ProviderSummary) {
  selectedProviderId.value = provider.id
  modelTab.value = 'chat'
  catalogOpen.value = true
}

function submitProvider() {
  providerError.value = ''
  createProviderMutation.mutate({
    ...providerForm,
    name: providerForm.name.trim(),
    baseUrl: providerForm.baseUrl.trim(),
    apiKey: providerForm.apiKey.trim(),
  })
}

function submitModel() {
  modelError.value = ''
  createModelMutation.mutate({
    ...modelForm,
    upstreamName: modelForm.upstreamName.trim(),
    displayName: modelForm.displayName.trim(),
  })
}

function submitEditModel() {
  editModelError.value = ''
  editModelMutation.mutate({
    ...editModelForm,
    upstreamName: editModelForm.upstreamName.trim(),
    displayName: editModelForm.displayName.trim(),
  })
}

function toggleProvider(provider: ProviderSummary) {
  providerStatusMutation.mutate({ id: provider.id, enabled: !provider.enabled })
}

function toggleModel(model: ModelSummary) {
  modelStatusMutation.mutate({ id: model.id, enabled: !model.enabled })
}

function notifyError(error: unknown, fallback: string) {
  snackbarText.value = problemDetail(error, fallback)
  snackbarColor.value = 'error'
  snackbar.value = true
}

function problemDetail(error: unknown, fallback: string): string {
  return (error as { response?: { data?: { detail?: string } } }).response?.data?.detail ?? fallback
}
</script>

<template>
  <div>
    <div class="d-flex align-center mb-4">
      <div>
        <div class="text-h5 mb-1">模型管理</div>
        <div class="text-body-2 text-medium-emphasis">配置供应商、模型目录与客户端可见范围。</div>
      </div>
      <v-spacer />
      <v-btn
        variant="text"
        prepend-icon="mdi-refresh"
        :loading="providersQuery.isPending.value"
        @click="providersQuery.refetch()"
      >
        刷新
      </v-btn>
      <v-btn color="primary" prepend-icon="mdi-plus" @click="providerOpen = true">
        新建供应商
      </v-btn>
    </div>

    <v-alert v-if="providersQuery.isError.value" type="error" variant="tonal" class="mb-4">
      供应商加载失败。
    </v-alert>

    <v-row>
      <v-col cols="12">
        <v-card variant="outlined" class="pa-3">
          <div class="text-subtitle-1 mb-2">供应商</div>
          <v-data-table
            :headers="providerHeaders"
            :items="providers"
            :loading="providersQuery.isPending.value"
            item-value="id"
            density="compact"
            @click:row="(_event: unknown, row: { item: ProviderSummary }) => selectProvider(row.item)"
          >
            <template #[`item.kind`]="{ item }">
              <v-chip size="small" variant="tonal">{{ item.kind }}</v-chip>
            </template>
            <template #[`item.enabled`]="{ item }">
              <v-chip :color="item.enabled ? 'success' : 'error'" size="small" variant="tonal">
                {{ item.enabled ? '启用' : '停用' }}
              </v-chip>
            </template>
            <template #[`item.hasApiKey`]="{ item }">
              {{ item.hasApiKey ? '已配置' : '缺失' }}
            </template>
            <template #[`item.actions`]="{ item }">
              <v-btn size="small" variant="text" @click.stop="selectProvider(item)">模型</v-btn>
              <v-btn size="small" variant="text" @click.stop="openEdit(item)">编辑</v-btn>
              <v-btn
                size="small"
                variant="text"
                :loading="testProviderMutation.isPending.value"
                @click.stop="testProviderMutation.mutate(item.id)"
              >
                测试
              </v-btn>
              <v-btn
                size="small"
                variant="text"
                :color="item.enabled ? 'error' : 'success'"
                @click.stop="toggleProvider(item)"
              >
                {{ item.enabled ? '停用' : '启用' }}
              </v-btn>
            </template>
            <template #no-data>
              <div class="py-6 text-body-2 text-medium-emphasis">还没有供应商。</div>
            </template>
          </v-data-table>
        </v-card>
      </v-col>

      <v-col cols="12" :class="['catalog-panel', { 'catalog-panel--open': catalogOpen }]">
        <v-card variant="outlined" class="pa-3">
          <div class="d-flex align-center mb-2">
            <div class="text-subtitle-1">
              模型目录
              <span v-if="selectedProvider" class="text-medium-emphasis">
                · {{ selectedProvider.name }}
              </span>
            </div>
            <v-spacer />
            <v-btn
              size="small"
              color="primary"
              variant="tonal"
              prepend-icon="mdi-plus"
              :disabled="!selectedProvider"
              @click="modelOpen = true"
            >
              新建模型
            </v-btn>
            <v-btn icon="mdi-close" size="small" variant="text" aria-label="关闭模型目录" @click="catalogOpen = false" />
          </div>

          <v-tabs v-model="modelTab" density="compact" class="mb-3">
            <v-tab value="chat">对话模型</v-tab>
            <v-tab value="embedding">Embedding 模型</v-tab>
            <v-tab value="rerank">重排模型</v-tab>
          </v-tabs>

          <template v-if="modelTab === 'chat'">
          <v-alert v-if="!selectedProvider" type="info" variant="tonal">
            先选择一个供应商。
          </v-alert>
          <v-data-table
            v-else
            :headers="modelHeaders"
            :items="models"
            :loading="modelsQuery.isPending.value"
            item-value="id"
            density="compact"
          >
            <template #[`item.contextWindow`]="{ item }">
              {{ item.contextWindow.toLocaleString() }}
            </template>
            <template #[`item.maxOutputTokens`]="{ item }">
              {{ item.maxOutputTokens.toLocaleString() }}
            </template>
            <template #[`item.enabled`]="{ item }">
              <v-chip :color="item.enabled ? 'success' : 'error'" size="small" variant="tonal">
                {{ item.enabled ? '启用' : '停用' }}
              </v-chip>
            </template>
            <template #[`item.actions`]="{ item }">
              <v-btn size="small" variant="text" @click="toggleModel(item)">
                {{ item.enabled ? '停用' : '启用' }}
              </v-btn>
              <v-btn size="small" variant="text" @click="openEditModel(item)">编辑</v-btn>
              <v-btn size="small" variant="text" color="error" @click="removeModel(item)">删除</v-btn>
              <v-btn size="small" variant="text" @click="openRules(item)">规则</v-btn>
            </template>
            <template #no-data>
              <div class="py-6 text-body-2 text-medium-emphasis">该供应商还没有模型。</div>
            </template>
          </v-data-table>
          </template>

          <v-card v-if="modelTab === 'embedding'" variant="tonal" class="pa-4">
            <div class="text-subtitle-1 mb-1">Embedding 模型</div>
            <div class="text-body-2 text-medium-emphasis mb-4">
              用于文档分块和用户问题的向量化。修改模型或维度后，必须重建历史向量索引。
            </div>
            <v-alert v-if="embeddingError" type="error" variant="tonal" density="compact" class="mb-4">
              {{ embeddingError }}
            </v-alert>
            <v-alert v-if="embeddingSaved" type="success" variant="tonal" density="compact" class="mb-4">
              已保存 Embedding 配置。
            </v-alert>
            <v-text-field v-model="embeddingForm.model" label="上游模型名" hint="例如 text-embedding-v4" persistent-hint class="mb-3" />
            <v-text-field v-model.number="embeddingForm.dimensions" label="向量维度" type="number" hint="必须与模型实际输出维度一致" persistent-hint class="mb-3" />
            <v-switch v-model="embeddingForm.enabled" label="启用 Embedding" color="primary" inset />
            <div class="d-flex ga-2 mt-2">
              <v-btn color="primary" :loading="embeddingSave.isPending.value" @click="saveEmbedding">保存配置</v-btn>
              <v-btn
                variant="tonal"
                prepend-icon="mdi-database-refresh"
                :loading="reindexMutation.isPending.value || reindexState?.running"
                @click="reindexMutation.mutate()"
              >
                {{ reindexState?.running ? `重建中 ${reindexState.processed}/${reindexState.total}` : '重建向量索引' }}
              </v-btn>
            </div>
            <div v-if="reindexState" class="text-caption text-medium-emphasis mt-3">
              已向量化 {{ reindexState.embedded }} / {{ reindexState.total }} 个分块
              <span v-if="reindexState.error">· {{ reindexState.error }}</span>
            </div>
          </v-card>
          <v-card v-if="modelTab === 'rerank'" variant="tonal" class="pa-4">
            <div class="empty text-medium-emphasis">尚未启用重排模型。</div>
          </v-card>
        </v-card>
      </v-col>
    </v-row>

    <div v-if="catalogOpen" class="catalog-backdrop" @click="catalogOpen = false" />

    <v-dialog v-model="providerOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>新建供应商</v-card-title>
        <v-card-text>
          <v-alert v-if="providerError" type="error" variant="tonal" density="compact" class="mb-4">
            {{ providerError }}
          </v-alert>
          <v-text-field v-model="providerForm.name" label="名称" />
          <v-select v-model="providerForm.kind" :items="kindOptions" label="类型" />
          <v-text-field v-model="providerForm.baseUrl" label="Base URL" />
          <v-text-field v-model="providerForm.apiKey" label="API Key" type="password" />
          <v-switch v-model="providerForm.enabled" label="启用" color="primary" />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="providerOpen = false">取消</v-btn>
          <v-btn
            color="primary"
            :disabled="!providerReady"
            :loading="createProviderMutation.isPending.value"
            @click="submitProvider"
          >
            创建
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="editOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>编辑供应商 · {{ editingName }}</v-card-title>
        <v-card-text>
          <v-alert v-if="editError" type="error" variant="tonal" density="compact" class="mb-4">
            {{ editError }}
          </v-alert>
          <v-text-field v-model="editForm.name" label="名称" />
          <v-select v-model="editForm.kind" :items="kindOptions" label="类型" />
          <v-text-field v-model="editForm.baseUrl" label="Base URL" />
          <v-text-field
            v-model="editForm.apiKey"
            label="新 API Key（留空则保留当前密钥）"
            type="password"
          />
          <v-switch v-model="editForm.enabled" label="启用" color="primary" />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="editOpen = false">取消</v-btn>
          <v-btn
            color="primary"
            :disabled="!editReady"
            :loading="editProviderMutation.isPending.value"
            @click="submitEdit"
          >
            保存
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="modelOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>新建模型</v-card-title>
        <v-card-text>
          <v-alert v-if="modelError" type="error" variant="tonal" density="compact" class="mb-4">
            {{ modelError }}
          </v-alert>
          <v-text-field v-model="modelForm.upstreamName" label="上游模型名" />
          <v-text-field v-model="modelForm.displayName" label="显示名" />
          <v-text-field v-model.number="modelForm.contextWindow" label="上下文窗口" type="number" />
          <v-text-field v-model.number="modelForm.maxOutputTokens" label="最大输出 token" type="number" />
          <v-select
            v-model="modelForm.capabilities"
            :items="capabilityOptions"
            label="能力"
            multiple
            chips
          />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="modelOpen = false">取消</v-btn>
          <v-btn
            color="primary"
            :disabled="!modelReady"
            :loading="createModelMutation.isPending.value"
            @click="submitModel"
          >
            创建
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="editModelOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>编辑模型</v-card-title>
        <v-card-text>
          <v-alert v-if="editModelError" type="error" variant="tonal" density="compact" class="mb-4">
            {{ editModelError }}
          </v-alert>
          <v-text-field v-model="editModelForm.upstreamName" label="上游模型名" />
          <v-text-field v-model="editModelForm.displayName" label="显示名" />
          <v-text-field v-model.number="editModelForm.contextWindow" label="上下文窗口" type="number" />
          <v-text-field v-model.number="editModelForm.maxOutputTokens" label="最大输出 token" type="number" />
          <v-select
            v-model="editModelForm.capabilities"
            :items="capabilityOptions"
            label="能力"
            multiple
            chips
          />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="editModelOpen = false">取消</v-btn>
          <v-btn
            color="primary"
            :disabled="!editModelReady"
            :loading="editModelMutation.isPending.value"
            @click="submitEditModel"
          >
            保存
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="rulesOpen" max-width="720">
      <v-card class="pa-2">
        <v-card-title>访问规则 · {{ rulesModel?.displayName }}</v-card-title>
        <v-card-text>
          <v-alert v-if="rulesError" type="error" variant="tonal" density="compact" class="mb-4">
            {{ rulesError }}
          </v-alert>
          <div class="d-flex ga-3 align-center mb-4">
            <v-select
              v-model="ruleForm.subjectType"
              :items="[{ title: '用户', value: 'USER' }, { title: '角色', value: 'ROLE' }]"
              label="主体类型"
              density="compact"
              hide-details
              style="max-width: 150px"
              @update:model-value="onRuleTypeChange"
            />
            <v-select
              v-model="ruleForm.subjectId"
              :items="subjectOptions"
              item-title="title"
              item-value="value"
              label="主体"
              density="compact"
              hide-details
            />
            <v-text-field
              v-model.number="ruleForm.tokenQuota"
              label="Token 配额（可选）"
              type="number"
              density="compact"
              hide-details
              style="max-width: 180px"
            />
            <v-btn
              color="primary"
              :disabled="!ruleForm.subjectId"
              :loading="createRuleMutation.isPending.value"
              @click="submitRule"
            >
              添加
            </v-btn>
          </div>

          <v-data-table
            :headers="ruleHeaders"
            :items="accessRules"
            :loading="rulesLoading"
            item-value="id"
            density="compact"
          >
            <template #[`item.subjectType`]="{ item }">
              {{ item.subjectType === 'USER' ? '用户' : '角色' }}
            </template>
            <template #[`item.subject`]="{ item }">
              {{ subjectLabel(item) }}
            </template>
            <template #[`item.tokenQuota`]="{ item }">
              {{ item.tokenQuota ?? '不限' }}
            </template>
            <template #[`item.actions`]="{ item }">
              <v-btn
                size="small"
                variant="text"
                color="error"
                :loading="deleteRuleMutation.isPending.value"
                @click="removeRule(item)"
              >
                删除
              </v-btn>
            </template>
            <template #no-data>
              <div class="py-6 text-body-2 text-medium-emphasis">
                暂无规则。没有规则时，该组织所有启用模型都可见。
              </div>
            </template>
          </v-data-table>
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="rulesOpen = false">关闭</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-snackbar v-model="snackbar" :color="snackbarColor" timeout="3000">
      {{ snackbarText }}
    </v-snackbar>
  </div>
</template>

<style scoped>
.catalog-panel { display: none; }
.catalog-panel--open {
  display: block;
  position: fixed;
  top: 0;
  right: 0;
  bottom: 0;
  width: min(980px, calc(100vw - 64px));
  max-width: none;
  padding: 0;
  overflow-y: auto;
  background: #fff;
  box-shadow: -18px 0 50px rgba(16, 24, 40, .18);
  z-index: 1201;
}
.catalog-panel--open :deep(.v-card) { border: 0; border-radius: 0; min-height: 100%; padding: 22px 24px !important; }
.catalog-backdrop { position: fixed; inset: 0; background: rgba(16, 24, 40, .38); z-index: 1200; }
@media (max-width: 760px) { .catalog-panel--open { width: 100vw; } }
</style>
