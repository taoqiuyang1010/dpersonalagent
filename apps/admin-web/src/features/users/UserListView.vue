<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  createUser,
  fetchRoles,
  fetchUserRoles,
  fetchUsers,
  updateUserRoles,
  updateUserStatus,
  type CreateUserInput,
  type UserSummary,
} from '../../api/users'
import { fetchDepartments, type DepartmentNode } from '../../api/organization'

const queryClient = useQueryClient()

const page = ref(1)
const size = ref(20)
const search = ref('')
const searchDraft = ref('')
const status = ref<string | null>(null)
const statusOptions = [
  { title: '全部状态', value: null },
  { title: 'ACTIVE', value: 'ACTIVE' },
  { title: 'SUSPENDED', value: 'SUSPENDED' },
  { title: 'DISABLED', value: 'DISABLED' },
]

const query = useQuery({
  queryKey: computed(() => ['users', page.value, size.value, search.value, status.value] as const),
  queryFn: () =>
    fetchUsers({
      page: page.value - 1,
      size: size.value,
      query: search.value,
      status: status.value ?? undefined,
    }),
})

const rolesQuery = useQuery({
  queryKey: ['roles'],
  queryFn: fetchRoles,
})

const users = computed(() => query.data.value?.items ?? [])
const total = computed(() => query.data.value?.total ?? 0)
const loading = computed(() => query.isPending.value)
const failed = computed(() => query.isError.value)
const roles = computed(() => rolesQuery.data.value ?? [])

const headers = [
  { title: '账号', key: 'login' },
  { title: '显示名', key: 'displayName' },
  { title: '状态', key: 'status' },
  { title: '组织', key: 'orgId' },
  { title: '创建时间', key: 'createdAt' },
  { title: '操作', key: 'actions', sortable: false },
]

const createOpen = ref(false)
const createForm = reactive<CreateUserInput>({
  login: '',
  displayName: '',
  password: '',
  departmentId: '',
  roleCodes: ['USER'],
})
const departments = ref<DepartmentNode[]>([])
const departmentOptions = computed(() => {
  const rows: Array<{ title: string; value: string }> = []
  const walk = (nodes: DepartmentNode[], depth: number) => {
    for (const node of nodes) {
      rows.push({ title: `${'　'.repeat(depth)}${node.name}`, value: node.id })
      walk(node.children, depth + 1)
    }
  }
  walk(departments.value, 0)
  return rows
})
fetchDepartments().then(value => {
  departments.value = value
  createForm.departmentId = value[0]?.children[0]?.id ?? value[0]?.id ?? ''
}).catch(() => undefined)
const createError = ref('')
const snackbar = ref(false)
const snackbarText = ref('')
const snackbarColor = ref<'success' | 'error'>('success')

const createMutation = useMutation({
  mutationFn: (input: CreateUserInput) => createUser(input),
  onSuccess: async (created) => {
    createOpen.value = false
    createForm.login = ''
    createForm.displayName = ''
    createForm.password = ''
    createForm.roleCodes = ['USER']
    createForm.departmentId = departments.value[0]?.children[0]?.id ?? departments.value[0]?.id ?? ''
    createError.value = ''
    snackbarText.value = `已创建用户 ${created.login}`
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['users'] })
  },
  onError: (error) => {
    createError.value = problemDetail(error, '创建用户失败')
  },
})

const statusMutation = useMutation({
  mutationFn: ({ id, next }: { id: string; next: string }) => updateUserStatus(id, next),
  onSuccess: async (updated) => {
    snackbarText.value = `已${updated.status === 'ACTIVE' ? '启用' : '停用'} ${updated.login}`
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['users'] })
  },
  onError: (error) => {
    snackbarText.value = problemDetail(error, '更新状态失败')
    snackbarColor.value = 'error'
    snackbar.value = true
  },
})

const creating = computed(() => createMutation.isPending.value)
const canSubmit = computed(() =>
  createForm.login.trim().length > 0
  && createForm.displayName.trim().length > 0
  && createForm.password.length >= 8
  && createForm.departmentId.length > 0
  && createForm.roleCodes.length > 0,
)

const rolesOpen = ref(false)
const rolesUserId = ref<string | null>(null)
const rolesLogin = ref('')
const rolesSelection = ref<string[]>([])
const rolesLoading = ref(false)
const rolesError = ref('')

const rolesMutation = useMutation({
  mutationFn: ({ id, codes }: { id: string; codes: string[] }) => updateUserRoles(id, codes),
  onSuccess: async () => {
    rolesOpen.value = false
    snackbarText.value = '角色已更新'
    snackbarColor.value = 'success'
    snackbar.value = true
    await queryClient.invalidateQueries({ queryKey: ['users'] })
  },
  onError: (error) => {
    rolesError.value = problemDetail(error, '更新角色失败')
  },
})

function applySearch() {
  page.value = 1
  search.value = searchDraft.value.trim()
}

function onStatusChange() {
  page.value = 1
}

function onOptions(options: { page: number; itemsPerPage: number }) {
  page.value = options.page
  size.value = options.itemsPerPage
}

function statusColor(value: string): string {
  if (value === 'ACTIVE') return 'success'
  if (value === 'SUSPENDED') return 'warning'
  return 'error'
}

function formatDate(value: string): string {
  return new Date(value).toLocaleString()
}

function toggleStatus(user: UserSummary) {
  const next = user.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  statusMutation.mutate({ id: user.id, next })
}

async function openRoles(user: UserSummary) {
  rolesUserId.value = user.id
  rolesLogin.value = user.login
  rolesSelection.value = []
  rolesError.value = ''
  rolesOpen.value = true
  rolesLoading.value = true
  try {
    rolesSelection.value = await fetchUserRoles(user.id)
  } catch (error) {
    rolesError.value = problemDetail(error, '读取角色失败')
  } finally {
    rolesLoading.value = false
  }
}

function saveRoles() {
  if (!rolesUserId.value) return
  rolesError.value = ''
  rolesMutation.mutate({ id: rolesUserId.value, codes: rolesSelection.value })
}

function problemDetail(error: unknown, fallback: string): string {
  return (error as { response?: { data?: { detail?: string } } }).response?.data?.detail ?? fallback
}

function submitCreate() {
  createError.value = ''
  createMutation.mutate({
    login: createForm.login.trim(),
    displayName: createForm.displayName.trim(),
    password: createForm.password,
    departmentId: createForm.departmentId,
    roleCodes: createForm.roleCodes,
  })
}
</script>

<template>
  <div>
    <div class="d-flex align-center mb-4">
      <div>
        <div class="text-h5 mb-1">人员管理</div>
        <div class="text-body-2 text-medium-emphasis">管理组织、用户、角色与配额。</div>
      </div>
      <v-spacer />
      <v-btn variant="text" prepend-icon="mdi-refresh" :loading="loading" @click="query.refetch()">
        刷新
      </v-btn>
      <v-btn color="primary" prepend-icon="mdi-account-plus" @click="createOpen = true">
        新建用户
      </v-btn>
    </div>

    <v-card variant="outlined" class="pa-4">
      <div class="d-flex ga-3 mb-4">
        <v-text-field
          v-model="searchDraft"
          label="搜索账号或显示名"
          prepend-inner-icon="mdi-magnify"
          density="comfortable"
          hide-details
          clearable
          @keyup.enter="applySearch"
          @click:clear="applySearch"
        />
        <v-select
          v-model="status"
          :items="statusOptions"
          item-title="title"
          item-value="value"
          label="状态"
          density="comfortable"
          hide-details
          style="max-width: 200px"
          @update:model-value="onStatusChange"
        />
        <v-btn color="primary" @click="applySearch">搜索</v-btn>
      </div>

      <v-alert v-if="failed" type="error" variant="tonal" class="mb-4">
        用户列表加载失败。
        <template #append>
          <v-btn variant="text" size="small" @click="query.refetch()">重试</v-btn>
        </template>
      </v-alert>

      <v-data-table-server
        :headers="headers"
        :items="users"
        :items-length="total"
        :loading="loading"
        :page="page"
        :items-per-page="size"
        item-value="id"
        density="compact"
        @update:options="onOptions"
      >
        <template #[`item.status`]="{ item }">
          <v-chip :color="statusColor(item.status)" size="small" variant="tonal">
            {{ item.status }}
          </v-chip>
        </template>
        <template #[`item.createdAt`]="{ item }">
          {{ formatDate(item.createdAt) }}
        </template>
        <template #[`item.actions`]="{ item }">
          <v-btn size="small" variant="text" @click="openRoles(item)">角色</v-btn>
          <v-btn
            size="small"
            variant="text"
            :color="item.status === 'ACTIVE' ? 'error' : 'success'"
            :loading="statusMutation.isPending.value"
            @click="toggleStatus(item)"
          >
            {{ item.status === 'ACTIVE' ? '停用' : '启用' }}
          </v-btn>
        </template>
        <template #no-data>
          <div class="py-8 text-body-2 text-medium-emphasis">没有匹配的用户。</div>
        </template>
      </v-data-table-server>
    </v-card>

    <v-dialog v-model="createOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>新建用户</v-card-title>
        <v-card-text>
          <v-alert v-if="createError" type="error" variant="tonal" density="compact" class="mb-4">
            {{ createError }}
          </v-alert>
          <v-text-field v-model="createForm.login" label="账号" />
          <v-text-field v-model="createForm.displayName" label="显示名" />
          <v-text-field
            v-model="createForm.password"
            label="初始密码（至少 8 位）"
            type="password"
          />
          <v-select
            v-model="createForm.departmentId"
            :items="departmentOptions"
            label="所属部门"
          />
          <v-select
            v-model="createForm.roleCodes"
            :items="roles"
            item-title="name"
            item-value="code"
            label="角色"
            multiple
            chips
          />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="createOpen = false">取消</v-btn>
          <v-btn
            color="primary"
            :disabled="!canSubmit"
            :loading="creating"
            @click="submitCreate"
          >
            创建
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="rolesOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>角色分配 · {{ rolesLogin }}</v-card-title>
        <v-card-text>
          <v-alert v-if="rolesError" type="error" variant="tonal" density="compact" class="mb-4">
            {{ rolesError }}
          </v-alert>
          <v-select
            v-model="rolesSelection"
            :items="roles"
            item-title="name"
            item-value="code"
            label="角色"
            multiple
            chips
            :loading="rolesLoading"
          />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="rolesOpen = false">取消</v-btn>
          <v-btn
            color="primary"
            :disabled="rolesSelection.length === 0"
            :loading="rolesMutation.isPending.value"
            @click="saveRoles"
          >
            保存
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-snackbar v-model="snackbar" :color="snackbarColor" timeout="3000">
      {{ snackbarText }}
    </v-snackbar>
  </div>
</template>
