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
import ActionMenu from '../../components/ActionMenu.vue'
import RefreshButton from '../../components/RefreshButton.vue'
import ResizableHead from '../../components/ResizableHead.vue'
import SkeletonRows from '../../components/SkeletonRows.vue'
import type { RowAction } from '../../components/rowActions'
import type { HeadColumn } from '../../components/tableColumns'
import { askConfirm } from '../../composables/useConfirm'

const queryClient = useQueryClient()
const supplierColumns: HeadColumn[] = [
  { key: 'provider', label: '供应商', min: 180 },
  { key: 'kind', label: '类型', min: 96 },
  { key: 'baseUrl', label: 'Base URL', min: 160 },
  { key: 'key', label: '密钥', min: 96 },
  { key: 'models', label: '模型数', min: 80, class: 'num' },
  { key: 'status', label: '状态', min: 80 },
  { key: 'actions', label: '', min: 96 },
]
const modelColumns: HeadColumn[] = [
  { key: 'displayName', label: '显示名', min: 140 },
  { key: 'upstreamName', label: '上游模型名', min: 140 },
  { key: 'context', label: '上下文', min: 96, class: 'num' },
  { key: 'maxOutput', label: '最大输出', min: 96, class: 'num' },
  { key: 'capabilities', label: '能力', min: 96 },
  { key: 'status', label: '状态', min: 80 },
  { key: 'actions', label: '', min: 96 },
]
const embeddingColumns: HeadColumn[] = [
  { key: 'model', label: '模型', min: 160 },
  { key: 'provider', label: 'Provider', min: 96 },
  { key: 'dimensions', label: '向量维度', min: 96 },
  { key: 'status', label: '状态', min: 80 },
  { key: 'chunks', label: '已向量化分块', min: 120 },
  { key: 'actions', label: '操作', min: 96 },
]
const providersQuery = useQuery({ queryKey: ['providers'], queryFn: fetchProviders })
const refreshing = ref(false)
const providers = computed(() => providersQuery.data.value ?? [])
const selectedProviderId = ref<string | null>(null)
const selectedProvider = computed(() => providers.value.find(item => item.id === selectedProviderId.value) ?? null)
const supplierSearch = ref('')
const catalogOpen = ref(false)
const modelTab = ref<'chat' | 'embedding' | 'rerank'>('chat')
const modelCounts = reactive<Record<string, number>>({})

watch(providers, async (list) => {
  if (!selectedProviderId.value && list.length > 0) selectedProviderId.value = list[0].id
  await Promise.all(list.map(async (provider) => {
    try { modelCounts[provider.id] = (await fetchModels(provider.id)).length } catch { modelCounts[provider.id] = 0 }
  }))
}, { immediate: true })

const filteredProviders = computed(() => {
  const query = supplierSearch.value.trim().toLowerCase()
  if (query === '') return providers.value
  return providers.value.filter(provider =>
    `${provider.name} ${provider.kind} ${provider.baseUrl}`.toLowerCase().includes(query))
})

const modelsQuery = useQuery({
  queryKey: computed(() => ['models', selectedProviderId.value]),
  queryFn: () => selectedProviderId.value ? fetchModels(selectedProviderId.value) : Promise.resolve([]),
  enabled: computed(() => selectedProviderId.value !== null),
})
const models = computed(() => modelsQuery.data.value ?? [])

const usersQuery = useQuery({ queryKey: ['users', 'options'], queryFn: () => fetchUsers({ page: 0, size: 100 }) })
const rolesQuery = useQuery({ queryKey: ['roles', 'options'], queryFn: fetchRoles })
const users = computed(() => usersQuery.data.value?.items ?? [])
const roles = computed(() => rolesQuery.data.value ?? [])

const providerOpen = ref(false)
const providerForm = reactive<CreateProviderInput>({ name: '', kind: 'DEEPSEEK', baseUrl: 'https://api.deepseek.com', apiKey: '', enabled: true })
const providerError = ref('')
const kindOptions = ['DEEPSEEK', 'OPENAI', 'AZURE_OPENAI', 'ANTHROPIC', 'GLM', 'QWEN', 'OPENAI_COMPATIBLE']
const editOpen = ref(false)
const editingId = ref<string | null>(null)
const editingName = ref('')
const editForm = reactive<UpdateProviderInput>({ name: '', kind: 'DEEPSEEK', baseUrl: '', apiKey: '', enabled: true })
const editError = ref('')

const modelOpen = ref(false)
const modelForm = reactive<CreateModelInput>({ upstreamName: '', displayName: '', contextWindow: 131072, maxOutputTokens: 8192, capabilities: ['text'] })
const modelError = ref('')
const editModelOpen = ref(false)
const editingModelId = ref<string | null>(null)
const editModelForm = reactive<CreateModelInput>({ upstreamName: '', displayName: '', contextWindow: 131072, maxOutputTokens: 8192, capabilities: ['text'] })
const editModelError = ref('')
const capabilityOptions = ['text', 'tools', 'reasoning', 'vision']

const embeddingForm = reactive({ model: 'text-embedding-v4', dimensions: 1024, enabled: true })
const embeddingError = ref('')
const embeddingSaved = ref(false)
const embeddingOpen = ref(false)
const ragQuery = useQuery({ queryKey: ['rag-settings'], queryFn: fetchRagSettings })
watch(ragQuery.data, (data) => {
  if (data === undefined) return
  embeddingForm.model = data.embeddingModel
  embeddingForm.dimensions = data.embeddingDimensions
  embeddingForm.enabled = data.embeddingEnabled
}, { immediate: true })

const reindexQuery = useQuery({ queryKey: ['knowledge-reindex'], queryFn: fetchKnowledgeReindex, refetchInterval: 2000 })
const reindexState = computed<ReindexProgress | undefined>(() => reindexQuery.data.value)

const rulesOpen = ref(false)
const rulesModel = ref<ModelSummary | null>(null)
const rulesError = ref('')
const ruleForm = reactive<{ subjectType: 'USER' | 'ROLE'; subjectId: string; tokenQuota: number | null }>({ subjectType: 'USER', subjectId: '', tokenQuota: null })
const rulesQuery = useQuery({
  queryKey: computed(() => ['access-rules', rulesModel.value?.id]),
  queryFn: () => rulesModel.value ? fetchAccessRules(rulesModel.value.id) : Promise.resolve([]),
  enabled: computed(() => rulesModel.value !== null),
})
const accessRules = computed(() => rulesQuery.data.value ?? [])
const subjectOptions = computed(() => ruleForm.subjectType === 'USER'
  ? users.value.map((user: UserSummary) => ({ title: `${user.displayName} (${user.login})`, value: user.id }))
  : roles.value.map((role: RoleSummary) => ({ title: `${role.name} (${role.code})`, value: role.code })))

const snackbar = ref(false)
const snackbarText = ref('')
const snackbarColor = ref<'success' | 'error'>('success')
function notify(message: string, error = false) {
  snackbarText.value = message
  snackbarColor.value = error ? 'error' : 'success'
  snackbar.value = true
}
function problemDetail(error: unknown, fallback: string): string {
  return (error as { response?: { data?: { detail?: string } } }).response?.data?.detail ?? fallback
}

const createProviderMutation = useMutation({
  mutationFn: (input: CreateProviderInput) => createProvider(input),
  onSuccess: async (created) => {
    providerOpen.value = false; providerForm.name = ''; providerForm.apiKey = ''; providerError.value = ''
    selectedProviderId.value = created.id
    notify(`已创建供应商 ${created.name}`)
    await queryClient.invalidateQueries({ queryKey: ['providers'] })
  },
  onError: error => { providerError.value = problemDetail(error, '创建供应商失败') },
})
const providerStatusMutation = useMutation({
  mutationFn: ({ id, enabled }: { id: string; enabled: boolean }) => updateProviderStatus(id, enabled),
  onSuccess: async updated => { notify(`已${updated.enabled ? '启用' : '停用'}供应商 ${updated.name}`); await queryClient.invalidateQueries({ queryKey: ['providers'] }) },
  onError: error => notify(problemDetail(error, '更新供应商状态失败'), true),
})
const editProviderMutation = useMutation({
  mutationFn: (input: UpdateProviderInput) => {
    if (!editingId.value) throw new Error('No provider selected')
    return updateProvider(editingId.value, input)
  },
  onSuccess: async updated => { editOpen.value = false; editError.value = ''; notify(`已保存供应商 ${updated.name}`); await queryClient.invalidateQueries({ queryKey: ['providers'] }) },
  onError: error => { editError.value = problemDetail(error, '保存供应商失败') },
})
const testProviderMutation = useMutation({
  mutationFn: (id: string) => testProvider(id),
  onSuccess: result => notify(result.ok ? `${result.message}，耗时 ${result.latencyMs} ms` : `${result.message}（${result.latencyMs} ms）`, !result.ok),
  onError: error => notify(problemDetail(error, '连接测试失败'), true),
})
const createModelMutation = useMutation({
  mutationFn: (input: CreateModelInput) => {
    if (!selectedProviderId.value) throw new Error('No provider selected')
    return createModel(selectedProviderId.value, input)
  },
  onSuccess: async created => {
    modelOpen.value = false; modelForm.upstreamName = ''; modelForm.displayName = ''; modelError.value = ''
    modelCounts[created.providerId] = (modelCounts[created.providerId] ?? 0) + 1
    notify(`已创建模型 ${created.displayName}`)
    await queryClient.invalidateQueries({ queryKey: ['models', selectedProviderId.value] })
  },
  onError: error => { modelError.value = problemDetail(error, '创建模型失败') },
})
const modelStatusMutation = useMutation({
  mutationFn: ({ id, enabled }: { id: string; enabled: boolean }) => updateModelStatus(id, enabled),
  onSuccess: async updated => { notify(`已${updated.enabled ? '启用' : '停用'}模型 ${updated.displayName}`); await queryClient.invalidateQueries({ queryKey: ['models', selectedProviderId.value] }) },
  onError: error => notify(problemDetail(error, '更新模型状态失败'), true),
})
const editModelMutation = useMutation({
  mutationFn: (input: CreateModelInput) => {
    if (!editingModelId.value) throw new Error('No model selected')
    return updateModel(editingModelId.value, input)
  },
  onSuccess: async updated => { editModelOpen.value = false; editModelError.value = ''; notify(`已保存模型 ${updated.displayName}`); await queryClient.invalidateQueries({ queryKey: ['models', selectedProviderId.value] }) },
  onError: error => { editModelError.value = problemDetail(error, '保存模型失败') },
})
const deleteModelMutation = useMutation({
  mutationFn: (id: string) => deleteModel(id),
  onSuccess: async () => {
    if (selectedProviderId.value) modelCounts[selectedProviderId.value] = Math.max(0, (modelCounts[selectedProviderId.value] ?? 1) - 1)
    notify('模型已删除')
    await queryClient.invalidateQueries({ queryKey: ['models', selectedProviderId.value] })
  },
  onError: error => notify(problemDetail(error, '删除模型失败'), true),
})
const embeddingSave = useMutation({
  mutationFn: () => updateEmbeddingSettings(embeddingForm.model.trim(), Number(embeddingForm.dimensions), embeddingForm.enabled),
  onSuccess: async () => {
    embeddingSaved.value = true; embeddingError.value = ''; embeddingOpen.value = false
    notify('Embedding 配置已保存')
    await queryClient.invalidateQueries({ queryKey: ['rag-settings'] })
  },
  onError: error => { embeddingSaved.value = false; embeddingError.value = problemDetail(error, '保存 Embedding 配置失败') },
})
const reindexMutation = useMutation({
  mutationFn: startKnowledgeReindex,
  onSuccess: async () => { await reindexQuery.refetch() },
  onError: error => notify(problemDetail(error, '启动向量重建失败'), true),
})
const createRuleMutation = useMutation({
  mutationFn: () => {
    if (!rulesModel.value) throw new Error('No model selected')
    return createAccessRule({ modelId: rulesModel.value.id, subjectType: ruleForm.subjectType, subjectId: ruleForm.subjectId, tokenQuota: ruleForm.tokenQuota })
  },
  onSuccess: async () => { ruleForm.subjectId = ''; ruleForm.tokenQuota = null; rulesError.value = ''; notify('访问规则已添加'); await queryClient.invalidateQueries({ queryKey: ['access-rules', rulesModel.value?.id] }) },
  onError: error => { rulesError.value = problemDetail(error, '添加访问规则失败') },
})
const deleteRuleMutation = useMutation({
  mutationFn: (id: string) => deleteAccessRule(id),
  onSuccess: async () => { notify('访问规则已删除'); await queryClient.invalidateQueries({ queryKey: ['access-rules', rulesModel.value?.id] }) },
  onError: error => notify(problemDetail(error, '删除访问规则失败'), true),
})

const providerReady = computed(() => providerForm.name.trim() !== '' && providerForm.baseUrl.trim() !== '' && providerForm.apiKey.trim() !== '')
const editReady = computed(() => editForm.name.trim() !== '' && editForm.baseUrl.trim() !== '')
const modelReady = computed(() => modelForm.upstreamName.trim() !== '' && modelForm.displayName.trim() !== '' && modelForm.contextWindow > 0 && modelForm.maxOutputTokens > 0)
const editModelReady = computed(() => editModelForm.upstreamName.trim() !== '' && editModelForm.displayName.trim() !== '' && editModelForm.contextWindow > 0 && editModelForm.maxOutputTokens > 0)

function openCatalog(provider: ProviderSummary) {
  selectedProviderId.value = provider.id
  modelTab.value = 'chat'
  catalogOpen.value = true
}
async function refreshProviders() {
  refreshing.value = true
  try {
    await providersQuery.refetch()
    const list = providers.value
    await Promise.all(list.map(async (provider) => {
      try { modelCounts[provider.id] = (await fetchModels(provider.id)).length } catch { modelCounts[provider.id] = 0 }
    }))
  } finally {
    refreshing.value = false
  }
}
function openEdit(provider: ProviderSummary) {
  editingId.value = provider.id; editingName.value = provider.name
  editForm.name = provider.name; editForm.kind = provider.kind; editForm.baseUrl = provider.baseUrl
  editForm.apiKey = ''; editForm.enabled = provider.enabled; editError.value = ''; editOpen.value = true
}
function submitProvider() {
  providerError.value = ''
  createProviderMutation.mutate({ ...providerForm, name: providerForm.name.trim(), baseUrl: providerForm.baseUrl.trim(), apiKey: providerForm.apiKey.trim() })
}
function submitEditProvider() {
  editError.value = ''
  editProviderMutation.mutate({ ...editForm, name: editForm.name.trim(), baseUrl: editForm.baseUrl.trim() })
}
function toggleProvider(provider: ProviderSummary) { providerStatusMutation.mutate({ id: provider.id, enabled: !provider.enabled }) }
function submitModel() {
  modelError.value = ''
  createModelMutation.mutate({ ...modelForm, upstreamName: modelForm.upstreamName.trim(), displayName: modelForm.displayName.trim() })
}
function openEditModel(model: ModelSummary) {
  editingModelId.value = model.id; editModelForm.upstreamName = model.upstreamName
  editModelForm.displayName = model.displayName; editModelForm.contextWindow = model.contextWindow
  editModelForm.maxOutputTokens = model.maxOutputTokens; editModelForm.capabilities = [...model.capabilities]
  editModelError.value = ''; editModelOpen.value = true
}
function submitEditModel() {
  editModelError.value = ''
  editModelMutation.mutate({ ...editModelForm, upstreamName: editModelForm.upstreamName.trim(), displayName: editModelForm.displayName.trim() })
}
function toggleModel(model: ModelSummary) { modelStatusMutation.mutate({ id: model.id, enabled: !model.enabled }) }
async function removeModel(model: ModelSummary) {
  const confirmed = await askConfirm({ title: '删除模型', message: `确定删除模型“${model.displayName}”吗？`, confirmLabel: '删除' })
  if (!confirmed) return
  deleteModelMutation.mutate(model.id)
}
function providerActions(provider: ProviderSummary): RowAction[] {
  return [
    { key: 'catalog', label: '查看模型' },
    { key: 'edit', label: '编辑' },
    { key: 'test', label: '测试', disabled: testProviderMutation.isPending.value },
    { key: 'toggle', label: provider.enabled ? '停用' : '启用', tone: provider.enabled ? 'danger' : 'ok' },
  ]
}
function onProviderAction(provider: ProviderSummary, key: string) {
  if (key === 'catalog') openCatalog(provider)
  else if (key === 'edit') openEdit(provider)
  else if (key === 'test') testProviderMutation.mutate(provider.id)
  else if (key === 'toggle') toggleProvider(provider)
}
function modelActions(): RowAction[] {
  return [
    { key: 'edit', label: '编辑' },
    { key: 'rules', label: '规则' },
    { key: 'delete', label: '删除', tone: 'danger' },
  ]
}
function onModelAction(model: ModelSummary, key: string) {
  if (key === 'edit') openEditModel(model)
  else if (key === 'rules') openRules(model)
  else if (key === 'delete') void removeModel(model)
}
function openRules(model: ModelSummary) {
  rulesModel.value = model; ruleForm.subjectType = 'USER'; ruleForm.subjectId = ''; ruleForm.tokenQuota = null
  rulesError.value = ''; rulesOpen.value = true
}
function onRuleTypeChange() { ruleForm.subjectId = '' }
function submitRule() { rulesError.value = ''; createRuleMutation.mutate() }
function removeRule(rule: AccessRule) { deleteRuleMutation.mutate(rule.id) }
function subjectLabel(rule: AccessRule): string {
  if (rule.subjectType === 'USER') {
    const user = users.value.find(item => item.id === rule.subjectId)
    return user ? `${user.displayName} (${user.login})` : rule.subjectId
  }
  const role = roles.value.find(item => item.code === rule.subjectId)
  return role ? `${role.name} (${role.code})` : rule.subjectId
}
function saveEmbedding() { embeddingSaved.value = false; embeddingSave.mutate() }
</script>

<template>
  <div class="model-page">
    <div class="page-head">
      <div>
        <h1>模型管理</h1>
        <p>管理模型供应商、模型目录与知识库 Embedding 配置。</p>
      </div>
      <div class="head-actions">
        <RefreshButton :loading="refreshing" @refresh="refreshProviders" />
        <button class="btn primary" type="button" @click="providerOpen = true">＋ 新建供应商</button>
      </div>
    </div>

    <div class="toolbar">
      <label class="search"><input v-model="supplierSearch" placeholder="搜索供应商名称或类型" /></label>
      <span class="count">{{ filteredProviders.length }} 个供应商</span>
      <span class="grow" />
      <span class="count">点击供应商行查看模型目录</span>
    </div>

    <div class="panel">
      <table class="supplier-table">
        <ResizableHead storage-key="admin.models.columns" :columns="supplierColumns" />
        <tbody>
          <SkeletonRows v-if="providersQuery.isPending.value" :rows="5" :cols="7" />
          <tr v-for="provider in filteredProviders" v-else :key="provider.id" class="row" tabindex="0" @click="openCatalog(provider)" @keydown.enter.prevent="openCatalog(provider)">
            <td>
              <div class="name">
                <span class="mark">{{ provider.name.slice(0, 2).toUpperCase() }}</span>
                <div>{{ provider.name }}<div class="sub">模型服务商</div></div>
              </div>
            </td>
            <td><span class="chip blue">{{ provider.kind }}</span></td>
            <td class="base-url"><span class="sub">{{ provider.baseUrl }}</span></td>
            <td><span class="chip" :class="provider.hasApiKey ? 'green' : 'red'">{{ provider.hasApiKey ? '已配置' : '缺失' }}</span></td>
            <td class="num">{{ modelCounts[provider.id] ?? '—' }}</td>
            <td><span class="chip" :class="provider.enabled ? 'green' : 'red'">{{ provider.enabled ? '启用' : '停用' }}</span></td>
            <td><ActionMenu :actions="providerActions(provider)" :inline="2" @select="key => onProviderAction(provider, key)" /></td>
          </tr>
        </tbody>
      </table>
      <div v-if="!providersQuery.isPending.value && filteredProviders.length === 0" class="empty">没有匹配的供应商。</div>
    </div>

    <div v-if="catalogOpen" class="backdrop" @click.self="catalogOpen = false">
      <aside class="drawer drawer--wide" aria-label="模型目录" @click.stop>
        <div class="drawer-head">
          <div class="drawer-top">
            <span class="mark big">{{ selectedProvider?.name.slice(0, 2).toUpperCase() }}</span>
            <div>
              <h2>{{ selectedProvider?.name }}</h2>
              <div class="sub">{{ selectedProvider?.kind }} · {{ selectedProvider?.baseUrl }}</div>
            </div>
            <button class="close" type="button" aria-label="关闭" @click="catalogOpen = false">×</button>
          </div>
          <div class="tabs">
            <button type="button" class="tab" :class="{ active: modelTab === 'chat' }" @click="modelTab = 'chat'">对话模型 <span class="tab-count">{{ models.length }}</span></button>
            <button v-if="selectedProvider?.kind === 'QWEN'" type="button" class="tab" :class="{ active: modelTab === 'embedding' }" @click="modelTab = 'embedding'">Embedding 模型 <span class="tab-count">1</span></button>
            <button type="button" class="tab" :class="{ active: modelTab === 'rerank' }" @click="modelTab = 'rerank'">重排模型 <span class="tab-count">0</span></button>
          </div>
        </div>

        <div class="drawer-body">
          <div v-if="modelTab === 'chat'">
            <div class="drawer-tools">
              <span class="desc">该供应商下的对话模型目录。</span>
              <button class="btn sm" type="button" @click="models.length && openRules(models[0])">访问规则</button>
              <button class="btn primary sm" type="button" @click="modelOpen = true">＋ 新建模型</button>
            </div>
            <div class="table-wrap">
              <table>
                <ResizableHead storage-key="admin.models.catalog.columns" :columns="modelColumns" />
                <tbody>
                  <SkeletonRows v-if="modelsQuery.isPending.value" :rows="4" :cols="7" />
                  <tr v-for="model in models" v-else :key="model.id">
                    <td><b>{{ model.displayName }}</b></td>
                    <td><code>{{ model.upstreamName }}</code></td>
                    <td class="num">{{ model.contextWindow.toLocaleString() }}</td>
                    <td class="num">{{ model.maxOutputTokens.toLocaleString() }}</td>
                    <td><span v-for="capability in model.capabilities" :key="capability" class="chip" :class="capability === 'text' ? 'blue' : ''">{{ capability }}</span></td>
                    <td><span class="chip" :class="model.enabled ? 'green' : 'red'">{{ model.enabled ? '启用' : '停用' }}</span></td>
                    <td><ActionMenu :actions="modelActions()" :inline="3" @select="key => onModelAction(model, key)" /></td>
                  </tr>
                </tbody>
              </table>
              <div v-if="!modelsQuery.isPending.value && models.length === 0" class="empty">该供应商还没有模型。</div>
            </div>
          </div>

          <div v-else-if="modelTab === 'embedding' && selectedProvider?.kind === 'QWEN'">
            <div class="drawer-tools">
              <span class="desc">Embedding 用于文档分块和用户问题的向量化。</span>
              <button class="btn primary sm" type="button" @click="embeddingOpen = true">配置 Embedding</button>
            </div>
            <div class="table-wrap">
              <table>
                <ResizableHead storage-key="admin.models.embedding.columns" :columns="embeddingColumns" />
                <tbody>
                  <tr>
                    <td><b>{{ embeddingForm.model }}</b><div class="sub">Qwen3-Embedding 系列</div></td>
                    <td>QWEN</td>
                    <td>{{ embeddingForm.dimensions }}</td>
                    <td><span class="chip" :class="embeddingForm.enabled ? 'green' : 'red'">{{ embeddingForm.enabled ? '启用' : '停用' }}</span></td>
                    <td>{{ reindexState?.embedded ?? '—' }} / {{ reindexState?.total ?? '—' }}</td>
                    <td><div class="row-actions">
                      <button class="btn sm" type="button" @click="embeddingOpen = true">配置</button>
                      <button class="btn sm" type="button" :disabled="reindexMutation.isPending.value || reindexState?.running" @click="reindexMutation.mutate()">
                        {{ reindexState?.running ? `重建中 ${reindexState.processed}/${reindexState.total}` : '重建索引' }}
                      </button>
                    </div></td>                  </tr>
                </tbody>
              </table>
            </div>
            <div v-if="reindexState?.error" class="warn">{{ reindexState.error }}</div>
            <div class="warn">修改模型或向量维度后，旧向量不可继续使用，必须重建索引。</div>
          </div>

          <div v-else class="empty">尚未启用重排模型。</div>
        </div>
      </aside>
    </div>

    <v-dialog v-model="providerOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>新建供应商</v-card-title>
        <v-card-text>
          <v-alert v-if="providerError" type="error" variant="tonal" density="compact" class="mb-4">{{ providerError }}</v-alert>
          <v-text-field v-model="providerForm.name" label="名称" />
          <v-select v-model="providerForm.kind" :items="kindOptions" label="类型" />
          <v-text-field v-model="providerForm.baseUrl" label="Base URL" />
          <v-text-field v-model="providerForm.apiKey" label="API Key" type="password" />
          <v-switch v-model="providerForm.enabled" label="启用" color="primary" />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="providerOpen = false">取消</v-btn><v-btn color="primary" :disabled="!providerReady" :loading="createProviderMutation.isPending.value" @click="submitProvider">创建</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="editOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>编辑供应商 · {{ editingName }}</v-card-title>
        <v-card-text>
          <v-alert v-if="editError" type="error" variant="tonal" density="compact" class="mb-4">{{ editError }}</v-alert>
          <v-text-field v-model="editForm.name" label="名称" />
          <v-select v-model="editForm.kind" :items="kindOptions" label="类型" />
          <v-text-field v-model="editForm.baseUrl" label="Base URL" />
          <v-text-field v-model="editForm.apiKey" label="新 API Key（留空则保留当前密钥）" type="password" />
          <v-switch v-model="editForm.enabled" label="启用" color="primary" />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="editOpen = false">取消</v-btn><v-btn color="primary" :disabled="!editReady" :loading="editProviderMutation.isPending.value" @click="submitEditProvider">保存</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="modelOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>新建模型</v-card-title>
        <v-card-text>
          <v-alert v-if="modelError" type="error" variant="tonal" density="compact" class="mb-4">{{ modelError }}</v-alert>
          <v-text-field v-model="modelForm.upstreamName" label="上游模型名" />
          <v-text-field v-model="modelForm.displayName" label="显示名" />
          <v-text-field v-model.number="modelForm.contextWindow" label="上下文窗口" type="number" />
          <v-text-field v-model.number="modelForm.maxOutputTokens" label="最大输出 token" type="number" />
          <v-select v-model="modelForm.capabilities" :items="capabilityOptions" label="能力" multiple chips />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="modelOpen = false">取消</v-btn><v-btn color="primary" :disabled="!modelReady" :loading="createModelMutation.isPending.value" @click="submitModel">创建</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="editModelOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>编辑模型</v-card-title>
        <v-card-text>
          <v-alert v-if="editModelError" type="error" variant="tonal" density="compact" class="mb-4">{{ editModelError }}</v-alert>
          <v-text-field v-model="editModelForm.upstreamName" label="上游模型名" />
          <v-text-field v-model="editModelForm.displayName" label="显示名" />
          <v-text-field v-model.number="editModelForm.contextWindow" label="上下文窗口" type="number" />
          <v-text-field v-model.number="editModelForm.maxOutputTokens" label="最大输出 token" type="number" />
          <v-select v-model="editModelForm.capabilities" :items="capabilityOptions" label="能力" multiple chips />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="editModelOpen = false">取消</v-btn><v-btn color="primary" :disabled="!editModelReady" :loading="editModelMutation.isPending.value" @click="submitEditModel">保存</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="embeddingOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>Embedding 配置</v-card-title>
        <v-card-text>
          <v-alert v-if="embeddingError" type="error" variant="tonal" density="compact" class="mb-4">{{ embeddingError }}</v-alert>
          <v-text-field v-model="embeddingForm.model" label="上游模型名" hint="例如 text-embedding-v4" persistent-hint />
          <v-text-field v-model.number="embeddingForm.dimensions" label="向量维度" type="number" hint="必须与模型实际输出维度一致" persistent-hint />
          <v-switch v-model="embeddingForm.enabled" label="启用 Embedding" color="primary" />
          <v-alert type="warning" variant="tonal" density="compact">修改模型或维度后，需要重建历史向量索引。</v-alert>
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="embeddingOpen = false">取消</v-btn><v-btn color="primary" :loading="embeddingSave.isPending.value" @click="saveEmbedding">保存配置</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="rulesOpen" max-width="720">
      <v-card class="pa-2">
        <v-card-title>访问规则 · {{ rulesModel?.displayName }}</v-card-title>
        <v-card-text>
          <v-alert v-if="rulesError" type="error" variant="tonal" density="compact" class="mb-4">{{ rulesError }}</v-alert>
          <div class="d-flex ga-3 align-center mb-4">
            <v-select v-model="ruleForm.subjectType" :items="[{ title: '用户', value: 'USER' }, { title: '角色', value: 'ROLE' }]" label="主体类型" density="compact" hide-details style="max-width: 150px" @update:model-value="onRuleTypeChange" />
            <v-select v-model="ruleForm.subjectId" :items="subjectOptions" item-title="title" item-value="value" label="主体" density="compact" hide-details />
            <v-text-field v-model.number="ruleForm.tokenQuota" label="Token 配额（可选）" type="number" density="compact" hide-details style="max-width: 180px" />
            <v-btn color="primary" :disabled="!ruleForm.subjectId" :loading="createRuleMutation.isPending.value" @click="submitRule">添加</v-btn>
          </div>
          <v-data-table :headers="[{ title: '主体类型', key: 'subjectType' }, { title: '主体', key: 'subject' }, { title: 'Token 配额', key: 'tokenQuota' }, { title: '操作', key: 'actions', sortable: false }]" :items="accessRules" :loading="rulesQuery.isPending.value" item-value="id" density="compact">
            <template #[`item.subjectType`]="{ item }">{{ item.subjectType === 'USER' ? '用户' : '角色' }}</template>
            <template #[`item.subject`]="{ item }">{{ subjectLabel(item) }}</template>
            <template #[`item.tokenQuota`]="{ item }">{{ item.tokenQuota ?? '不限' }}</template>
            <template #[`item.actions`]="{ item }"><v-btn size="small" variant="text" color="error" :loading="deleteRuleMutation.isPending.value" @click="removeRule(item)">删除</v-btn></template>
            <template #no-data><div class="py-6 text-body-2 text-medium-emphasis">暂无规则。没有规则时，该组织所有启用模型都可见。</div></template>
          </v-data-table>
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="rulesOpen = false">关闭</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-snackbar v-model="snackbar" :color="snackbarColor" timeout="3000">{{ snackbarText }}</v-snackbar>
  </div>
</template>

<style scoped>
.model-page { color: var(--adm-text); }
.base-url { max-width: 420px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.drawer-head .tabs { margin-top: var(--adm-space-18); margin-bottom: 0; }
.drawer-tools { display: flex; align-items: center; gap: var(--adm-space-10); margin-bottom: var(--adm-space-14); }
.desc { color: var(--adm-text-secondary); font-size: var(--adm-font-sub); margin-right: auto; }
.table-wrap { margin-bottom: var(--adm-space-12); }
@media (max-width: 760px) {
  .base-url { max-width: 180px; }
  .drawer-head .tabs { overflow: auto; }
  .drawer--wide { width: 100vw; }
}
</style>
