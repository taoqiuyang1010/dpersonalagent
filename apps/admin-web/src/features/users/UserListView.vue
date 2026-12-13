<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import {
  createRole,
  createUser,
  deleteRole,
  deleteUser,
  fetchRoles,
  fetchUserRoles,
  fetchUsers,
  restoreUser,
  updateRole,
  updateUser,
  resetUserPassword,
  updateUserRoles,
  updateUserStatus,
  type CreateUserInput,
  type RoleSummary,
  type UserSummary,
} from '../../api/users'
import { fetchDepartments, type DepartmentNode } from '../../api/organization'
import { createAccessRule, deleteAccessRule, fetchAccessRules, type AccessRule } from '../../api/accessRules'
import { fetchOrgModels, type OrgModelSummary } from '../../api/models'
import ActionMenu from '../../components/ActionMenu.vue'
import RefreshButton from '../../components/RefreshButton.vue'
import ResizableHead from '../../components/ResizableHead.vue'
import SkeletonRows from '../../components/SkeletonRows.vue'
import type { RowAction } from '../../components/rowActions'
import type { HeadColumn } from '../../components/tableColumns'
import { askConfirm } from '../../composables/useConfirm'

const queryClient = useQueryClient()
const peopleColumns: HeadColumn[] = [
  { key: 'member', label: '成员', min: 160 },
  { key: 'department', label: '部门', min: 120 },
  { key: 'roles', label: '角色', min: 80 },
  { key: 'createdAt', label: '创建时间', min: 140, class: 'hide-sm' },
  { key: 'status', label: '状态', min: 80 },
  { key: 'actions', label: '操作', min: 96 },
]
const roleColumns: HeadColumn[] = [
  { key: 'role', label: '角色', min: 160 },
  { key: 'code', label: '编码', min: 100 },
  { key: 'kind', label: '类型', min: 80 },
  { key: 'members', label: '成员数', min: 80 },
  { key: 'description', label: '说明', min: 160, class: 'hide-sm' },
  { key: 'actions', label: '操作', min: 96 },
]
const activeTab = ref<'people' | 'roles'>('people')
const page = ref(1)
const size = ref(20)
const search = ref('')
const searchDraft = ref('')
const status = ref<string | null>(null)
const statusOptions = [
  { title: '全部状态', value: null },
  { title: '启用', value: 'ACTIVE' },
  { title: '暂停', value: 'SUSPENDED' },
  { title: '禁用', value: 'DISABLED' },
  { title: '已删除', value: 'DELETED' },
]

const query = useQuery({
  queryKey: computed(() => ['users', page.value, size.value, search.value, status.value] as const),
  queryFn: () => fetchUsers({ page: page.value - 1, size: size.value, query: search.value, status: status.value ?? undefined }),
})
const rolesQuery = useQuery({ queryKey: ['roles'], queryFn: fetchRoles })
const refreshing = ref(false)
const users = computed(() => query.data.value?.items ?? [])
const total = computed(() => query.data.value?.total ?? 0)
const roles = computed(() => rolesQuery.data.value ?? [])
const rolesById = computed(() => new Map(roles.value.map(role => [role.code, role])))
const userRoles = reactive<Record<string, string[]>>({})
watch(users, async (list) => {
  await Promise.all(list.map(async (user) => {
    try { userRoles[user.id] = await fetchUserRoles(user.id) } catch { userRoles[user.id] = [] }
  }))
}, { immediate: true })

const roleSearch = ref('')
const filteredRoles = computed(() => {
  const q = roleSearch.value.trim().toLowerCase()
  return q === '' ? roles.value : roles.value.filter(role => `${role.name} ${role.code}`.toLowerCase().includes(q))
})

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
function statusText(value: string): string {
  if (value === 'ACTIVE') return '启用'
  if (value === 'SUSPENDED') return '暂停'
  if (value === 'DELETED') return '已删除'
  return '禁用'
}
function statusClass(value: string): string {
  if (value === 'ACTIVE') return 'green'
  if (value === 'SUSPENDED') return 'amber'
  if (value === 'DELETED') return 'red'
  return 'red'
}
function formatDate(value: string): string { return new Date(value).toLocaleString() }
function roleLabel(code: string): string { return rolesById.value.get(code)?.name ?? code }

const createOpen = ref(false)
const createForm = reactive<CreateUserInput>({ login: '', displayName: '', password: '', departmentId: '', roleCodes: ['USER'] })
const createError = ref('')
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
}).catch(() => undefined)
const createMutation = useMutation({
  mutationFn: (input: CreateUserInput) => createUser(input),
  onSuccess: async created => {
    createOpen.value = false; resetCreateForm()
    notify(`已创建用户 ${created.login}`)
    await queryClient.invalidateQueries({ queryKey: ['users'] })
  },
  onError: error => { createError.value = problemDetail(error, '创建用户失败') },
})
const createReady = computed(() => createForm.login.trim() !== '' && createForm.displayName.trim() !== '' && createForm.password.length >= 8 && createForm.departmentId !== '' && createForm.roleCodes.length > 0)

/**
 * Empty the create form so reopening after a cancel or a failed attempt starts clean.
 * The department stays unset: an implicit default would file the new user under a
 * department the operator never chose.
 * @returns nothing; the form state is replaced in place
 */
function resetCreateForm(): void {
  createForm.login = ''
  createForm.displayName = ''
  createForm.password = ''
  createForm.roleCodes = ['USER']
  createForm.departmentId = ''
  createError.value = ''
}

function openCreate(): void {
  resetCreateForm()
  createOpen.value = true
}

function closeCreate(): void {
  createOpen.value = false
  resetCreateForm()
}

const userDrawerOpen = ref(false)
const drawerUser = ref<UserSummary | null>(null)
const drawerRoles = ref<string[]>([])
const drawerError = ref('')
const drawerModels = ref<string[]>([])
const drawerModelsLoading = ref(false)
const orgModels = ref<OrgModelSummary[]>([])
const orgRules = ref<AccessRule[]>([])
const modelOptions = computed(() => orgModels.value.map(model => ({
  title: `${model.providerName} / ${model.displayName}${model.enabled ? '' : '（已停用）'}`,
  value: model.id,
})))
const modelTitles = computed(() => new Map(orgModels.value.map(model => [model.id, model.displayName])))
/** Models the member inherits from a role; the drawer lists them beside the direct grants. */
const inheritedModelNames = computed(() => {
  const codes = new Set(drawerRoles.value)
  const names = orgRules.value
    .filter(rule => rule.subjectType === 'ROLE' && codes.has(rule.subjectId))
    .map(rule => modelTitles.value.get(rule.modelId) ?? rule.modelId)
  return [...new Set(names)]
})
const editForm = reactive({ displayName: '', departmentId: '', status: 'ACTIVE' })
function openUser(user: UserSummary) {
  drawerUser.value = user
  editForm.displayName = user.displayName
  editForm.departmentId = user.departmentId ?? departmentOptions.value[0]?.value ?? ''
  editForm.status = user.status === 'DELETED' ? 'ACTIVE' : user.status
  drawerRoles.value = []
  drawerModels.value = []
  drawerError.value = ''
  userDrawerOpen.value = true
  void loadDrawerRoles(user)
  void loadDrawerGrants(user)
}
async function loadDrawerRoles(user: UserSummary) {
  try { drawerRoles.value = await fetchUserRoles(user.id) } catch { drawerRoles.value = [] }
}
async function loadDrawerGrants(user: UserSummary) {
  drawerModelsLoading.value = true
  try {
    const [rules, models] = await Promise.all([fetchAccessRules(), fetchOrgModels()])
    orgRules.value = rules
    orgModels.value = models
    drawerModels.value = rules
      .filter(rule => rule.subjectType === 'USER' && rule.subjectId === user.id)
      .map(rule => rule.modelId)
  } catch (error) {
    drawerError.value = problemDetail(error, '读取可用模型失败')
  } finally {
    drawerModelsLoading.value = false
  }
}
/**
 * Make the member's direct model grants match the drawer selection.
 * Existing rules keep their token quota; only added and removed models change.
 * @param userId the member whose direct access rules are reconciled
 * @returns completion after every rule write
 */
async function saveModelGrants(userId: string): Promise<void> {
  const desired = new Set(drawerModels.value)
  const current = orgRules.value.filter(rule => rule.subjectType === 'USER' && rule.subjectId === userId)
  const granted = new Set(current.map(rule => rule.modelId))
  for (const rule of current) {
    if (!desired.has(rule.modelId)) await deleteAccessRule(rule.id)
  }
  for (const modelId of desired) {
    if (granted.has(modelId)) continue
    await createAccessRule({ modelId, subjectType: 'USER', subjectId: userId, tokenQuota: null })
  }
}
const drawerSaveMutation = useMutation({
  mutationFn: async () => {
    if (!drawerUser.value) throw new Error('No user')
    await updateUser(drawerUser.value.id, {
      displayName: editForm.displayName.trim(),
      departmentId: editForm.departmentId,
      status: editForm.status,
    })
    await updateUserRoles(drawerUser.value.id, drawerRoles.value)
    await saveModelGrants(drawerUser.value.id)
  },
  onSuccess: async () => {
    userDrawerOpen.value = false
    notify('成员已保存')
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['users'] }),
      queryClient.invalidateQueries({ queryKey: ['access-rules'] }),
    ])
  },
  onError: error => { drawerError.value = problemDetail(error, '保存成员失败') },
})
const deleteMutation = useMutation({
  mutationFn: (id: string) => deleteUser(id),
  onSuccess: async () => { notify('用户已删除，可在“已删除”状态中恢复'); await queryClient.invalidateQueries({ queryKey: ['users'] }) },
  onError: error => notify(problemDetail(error, '删除用户失败'), true),
})
const restoreMutation = useMutation({
  mutationFn: (id: string) => restoreUser(id),
  onSuccess: async () => { notify('用户已恢复'); await queryClient.invalidateQueries({ queryKey: ['users'] }) },
  onError: error => notify(problemDetail(error, '恢复用户失败'), true),
})
const statusMutation = useMutation({
  mutationFn: ({ id, next }: { id: string; next: string }) => updateUserStatus(id, next),
  onSuccess: async () => { notify('用户状态已更新'); await queryClient.invalidateQueries({ queryKey: ['users'] }) },
  onError: error => notify(problemDetail(error, '更新状态失败'), true),
})
async function removeUser(user: UserSummary) {
  const confirmed = await askConfirm({
    title: '删除用户',
    message: `确定删除用户“${user.displayName}（${user.login}）”吗？删除后可恢复。`,
    confirmLabel: '删除',
  })
  if (!confirmed) return
  deleteMutation.mutate(user.id)
}
async function restoreDeleted(user: UserSummary) {
  const confirmed = await askConfirm({
    title: '恢复用户',
    message: `确定恢复用户“${user.displayName}（${user.login}）”吗？`,
    confirmLabel: '恢复',
    tone: 'default',
  })
  if (!confirmed) return
  restoreMutation.mutate(user.id)
}
function toggleStatus(user: UserSummary) { statusMutation.mutate({ id: user.id, next: user.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE' }) }
function actionsFor(user: UserSummary): RowAction[] {
  if (user.status === 'DELETED') return [{ key: 'restore', label: '恢复', tone: 'ok' }]
  return [
    { key: 'roles', label: '角色' },
    { key: 'edit', label: '编辑' },
    { key: 'password', label: '重置密码' },
    { key: 'status', label: user.status === 'ACTIVE' ? '停用' : '启用', tone: user.status === 'ACTIVE' ? 'danger' : 'ok' },
    { key: 'delete', label: '删除', tone: 'danger' },
  ]
}
function onAction(user: UserSummary, key: string) {
  if (key === 'restore') void restoreDeleted(user)
  else if (key === 'roles') void openRoles(user)
  else if (key === 'edit') openUser(user)
  else if (key === 'password') openResetPassword(user)
  else if (key === 'status') toggleStatus(user)
  else if (key === 'delete') void removeUser(user)
}

const passwordOpen = ref(false)
const passwordUser = ref<UserSummary | null>(null)
const passwordValue = ref('')
const passwordError = ref('')
const passwordMutation = useMutation({
  mutationFn: () => passwordUser.value === null
    ? Promise.reject(new Error('未选择用户'))
    : resetUserPassword(passwordUser.value.id, passwordValue.value),
  onSuccess: async () => { passwordOpen.value = false; notify('密码已重置'); await queryClient.invalidateQueries({ queryKey: ['users'] }) },
  onError: error => { passwordError.value = problemDetail(error, '重置密码失败') },
})

/**
 * Open the reset dialog for one user with an empty password field.
 * @param user the member whose password is being replaced
 */
function openResetPassword(user: UserSummary): void {
  passwordUser.value = user
  passwordValue.value = ''
  passwordError.value = ''
  passwordOpen.value = true
}
const rolesOpen = ref(false)
const rolesUser = ref<UserSummary | null>(null)
const rolesSelection = ref<string[]>([])
const rolesLoading = ref(false)
const rolesError = ref('')
const rolesMutation = useMutation({
  mutationFn: () => rolesUser.value ? updateUserRoles(rolesUser.value.id, rolesSelection.value) : Promise.reject(new Error('No user')),
  onSuccess: async () => { rolesOpen.value = false; notify('角色已更新'); await queryClient.invalidateQueries({ queryKey: ['users'] }) },
  onError: error => { rolesError.value = problemDetail(error, '更新角色失败') },
})
async function openRoles(user: UserSummary) {
  rolesUser.value = user; rolesSelection.value = []; rolesError.value = ''; rolesOpen.value = true; rolesLoading.value = true
  try { rolesSelection.value = await fetchUserRoles(user.id) } catch (error) { rolesError.value = problemDetail(error, '读取角色失败') } finally { rolesLoading.value = false }
}

const roleDialogOpen = ref(false)
const roleCreateForm = reactive({ name: '', code: '', description: '' })
const roleDialogError = ref('')

/**
 * Empty the role dialog so reopening starts clean.
 * @returns nothing; the form state is replaced in place
 */
function resetRoleForm(): void {
  roleCreateForm.name = ''
  roleCreateForm.code = ''
  roleCreateForm.description = ''
  roleDialogError.value = ''
}

function openRoleDialog(): void {
  resetRoleForm()
  roleDialogOpen.value = true
}

function closeRoleDialog(): void {
  roleDialogOpen.value = false
  resetRoleForm()
}

const roleCreateMutation = useMutation({
  mutationFn: () => createRole({ name: roleCreateForm.name.trim(), code: roleCreateForm.code.trim().toUpperCase(), description: roleCreateForm.description.trim() }),
  onSuccess: async () => {
    roleDialogOpen.value = false; resetRoleForm()
    notify('角色已创建'); await queryClient.invalidateQueries({ queryKey: ['roles'] })
  },
  onError: error => { roleDialogError.value = problemDetail(error, '创建角色失败') },
})
const roleDrawerOpen = ref(false)
const selectedRole = ref<RoleSummary | null>(null)
const roleEditForm = reactive({ name: '', description: '' })
const roleEditError = ref('')
const roleUpdateMutation = useMutation({
  mutationFn: () => selectedRole.value ? updateRole(selectedRole.value.id, { name: roleEditForm.name.trim(), description: roleEditForm.description.trim() }) : Promise.reject(new Error('No role')),
  onSuccess: async updated => {
    selectedRole.value = updated; notify('角色已保存'); await queryClient.invalidateQueries({ queryKey: ['roles'] })
  },
  onError: error => { roleEditError.value = problemDetail(error, '保存角色失败') },
})
const roleDeleteMutation = useMutation({
  mutationFn: (id: string) => deleteRole(id),
  onSuccess: async () => { roleDrawerOpen.value = false; notify('角色已删除'); await queryClient.invalidateQueries({ queryKey: ['roles'] }) },
  onError: error => notify(problemDetail(error, '删除角色失败'), true),
})
function openRole(role: RoleSummary) {
  selectedRole.value = role
  roleEditForm.name = role.name
  roleEditForm.description = role.description ?? ''
  roleEditError.value = ''
  roleDrawerOpen.value = true
}
async function removeRole(role: RoleSummary | null) {
  if (!role) return
  const confirmed = await askConfirm({ title: '删除角色', message: `确定删除角色“${role.name}”吗？`, confirmLabel: '删除' })
  if (!confirmed) return
  roleDeleteMutation.mutate(role.id)
}
function roleActions(role: RoleSummary): RowAction[] {
  return [
    { key: 'view', label: '查看' },
    { key: 'delete', label: '删除', tone: 'danger', disabled: role.builtIn || role.userCount > 0 },
  ]
}
function onRoleAction(role: RoleSummary, key: string) {
  if (key === 'delete') void removeRole(role)
  else openRole(role)
}
function saveRole() { roleEditError.value = ''; roleUpdateMutation.mutate() }
const roleCreateReady = computed(() => roleCreateForm.name.trim().length >= 2 && /^[A-Z][A-Z0-9_]{1,63}$/.test(roleCreateForm.code.trim().toUpperCase()))
function applySearch() { page.value = 1; search.value = searchDraft.value.trim() }
function changeStatus() { page.value = 1 }
async function refreshAll() {
  refreshing.value = true
  try {
    await Promise.all([query.refetch(), rolesQuery.refetch()])
  } finally {
    refreshing.value = false
  }
}
</script>

<template>
  <div class="people-page">
    <div class="page-head">
      <div><h1>人员管理</h1><p>管理组织成员、部门归属与角色权限。</p></div>
      <div class="head-actions">
        <RefreshButton :loading="refreshing" @refresh="refreshAll" />
        <button v-if="activeTab === 'people'" class="btn primary" type="button" @click="openCreate">＋ 新建用户</button>
        <button v-else class="btn primary" type="button" @click="openRoleDialog">＋ 新建角色</button>
      </div>
    </div>

    <div class="tabs">
      <button type="button" class="tab" :class="{ active: activeTab === 'people' }" @click="activeTab = 'people'">人员 <span class="tab-count">{{ total }}</span></button>
      <button type="button" class="tab" :class="{ active: activeTab === 'roles' }" @click="activeTab = 'roles'">角色 <span class="tab-count">{{ roles.length }}</span></button>
    </div>

    <template v-if="activeTab === 'people'">
      <div class="toolbar">
        <label class="search"><input v-model="searchDraft" placeholder="搜索账号或显示名" @keyup.enter="applySearch" /></label>
        <select v-model="status" class="select" @change="changeStatus">
          <option v-for="option in statusOptions" :key="String(option.value)" :value="option.value">{{ option.title }}</option>
        </select>
        <span class="count">{{ total }} 位成员</span>
        <span class="grow" />
        <button class="btn sm" type="button" @click="applySearch">搜索</button>
      </div>
      <div class="panel">
        <table>
          <ResizableHead storage-key="admin.users.columns" :columns="peopleColumns" />
          <tbody>
            <SkeletonRows v-if="query.isPending.value" :rows="6" :cols="6" />
            <tr v-for="user in users" v-else :key="user.id" class="row" tabindex="0" @click="openUser(user)" @keydown.enter.prevent="openUser(user)">
              <td><div class="name"><span class="mark">{{ user.displayName.slice(0, 1) }}</span><div>{{ user.displayName }}<div class="sub">{{ user.login }}</div></div></div></td>
              <td>{{ departmentOptions.find(item => item.value === user.departmentId)?.title?.replaceAll('　', '') ?? '—' }}</td>
              <td><span v-for="code in (userRoles[user.id] ?? [])" :key="code" class="chip" :class="code === 'ADMIN' ? 'blue' : ''">{{ roleLabel(code) }}</span></td>
              <td class="hide-sm"><span class="sub">{{ formatDate(user.createdAt) }}</span></td>
              <td><span class="chip" :class="statusClass(user.status)">{{ statusText(user.status) }}</span></td>
              <td><ActionMenu :actions="actionsFor(user)" :inline="3" @select="key => onAction(user, key)" /></td>
            </tr>
          </tbody>
        </table>
        <div v-if="!query.isPending.value && users.length === 0" class="empty">没有匹配的用户。</div>
      </div>
      <div class="footer">
        <span class="sub">第 {{ page }} 页 · 共 {{ total }} 位成员</span>
        <div class="pager">
          <button class="btn sm" type="button" :disabled="page <= 1" @click="page--">上一页</button>
          <button class="btn sm" type="button" :disabled="page * size >= total" @click="page++">下一页</button>
        </div>
      </div>
    </template>

    <template v-else>
      <div class="toolbar">
        <label class="search"><input v-model="roleSearch" placeholder="搜索角色名称或编码" /></label>
        <span class="count">{{ filteredRoles.length }} 个角色</span>
        <span class="grow" />
        <span class="count">内置角色不可删除或修改编码</span>
      </div>
      <div class="panel">
        <table>
          <ResizableHead storage-key="admin.users.roles.columns" :columns="roleColumns" />
          <tbody>
            <SkeletonRows v-if="rolesQuery.isPending.value" :rows="5" :cols="6" />
            <tr v-for="role in filteredRoles" v-else :key="role.id" class="row" tabindex="0" @click="openRole(role)" @keydown.enter.prevent="openRole(role)">
              <td><div class="name"><span class="mark">{{ role.name.slice(0, 1) }}</span><div>{{ role.name }}<div class="sub">{{ role.builtIn ? '系统内置角色' : '自定义角色' }}</div></div></div></td>
              <td><code>{{ role.code }}</code></td>
              <td><span class="chip" :class="role.builtIn ? 'blue' : 'green'">{{ role.builtIn ? '内置' : '自定义' }}</span></td>
              <td>{{ role.userCount }}</td>
              <td class="hide-sm"><span class="sub">{{ role.description || '—' }}</span></td>
              <td><ActionMenu :actions="roleActions(role)" :inline="2" @select="key => onRoleAction(role, key)" /></td>
            </tr>
          </tbody>
        </table>
        <div v-if="!rolesQuery.isPending.value && filteredRoles.length === 0" class="empty">没有匹配的角色。</div>
      </div>
      <div class="foot-note">删除角色前必须先移除该角色的全部成员；内置 ADMIN / USER 受系统保护。</div>
    </template>

    <div v-if="roleDrawerOpen" class="backdrop" @click.self="roleDrawerOpen = false">
      <aside class="drawer" @click.stop>
        <div class="drawer-head"><div class="drawer-top"><span class="mark big">{{ selectedRole?.name.slice(0, 1) }}</span><div><h2>{{ selectedRole?.name }}</h2><div class="sub">{{ selectedRole?.code }} · {{ selectedRole?.userCount }} 位成员</div></div><button class="close" type="button" @click="roleDrawerOpen = false">×</button></div></div>
        <div class="drawer-body">
          <v-alert v-if="roleEditError" type="error" variant="tonal" density="compact" class="mb-4">{{ roleEditError }}</v-alert>
          <v-text-field v-model="roleEditForm.name" label="角色名称" />
          <v-text-field :model-value="selectedRole?.code" label="角色编码" disabled hint="编码创建后不可修改，系统权限和访问规则会引用它。" persistent-hint class="mt-3" />
          <v-textarea v-model="roleEditForm.description" label="说明" rows="3" />
          <div class="d-flex ga-2 mt-2"><button class="btn primary" type="button" :disabled="roleEditForm.name.trim().length < 2" :loading="roleUpdateMutation.isPending.value" @click="saveRole">保存角色</button><button class="btn" type="button" @click="roleDrawerOpen = false">取消</button></div>
          <div class="danger-zone">
            <b>删除角色</b>
            <div v-if="selectedRole?.builtIn" class="warn">内置角色受系统保护，不能删除。</div>
            <div v-else-if="(selectedRole?.userCount ?? 0) > 0" class="warn">该角色仍有 {{ selectedRole?.userCount }} 位成员，必须先移除成员后才能删除。</div>
            <div v-else class="sub" style="margin:6px 0 10px">该角色没有成员，可以安全删除。</div>
            <button class="btn sm danger" type="button" :disabled="selectedRole?.builtIn || (selectedRole?.userCount ?? 0) > 0" @click="removeRole(selectedRole)">删除角色</button>
          </div>
        </div>
      </aside>
    </div>

    <div v-if="userDrawerOpen" class="backdrop" @click.self="userDrawerOpen = false">
      <aside class="drawer" @click.stop>
        <div class="drawer-head"><div class="drawer-top"><span class="mark big">{{ drawerUser?.displayName.slice(0, 1) }}</span><div><h2>{{ drawerUser?.displayName }}</h2><div class="sub">{{ drawerUser?.login }} · {{ departmentOptions.find(item => item.value === drawerUser?.departmentId)?.title?.replaceAll('　', '') ?? '—' }}</div></div><button class="close" type="button" @click="userDrawerOpen = false">×</button></div></div>
        <div class="drawer-body">
          <v-alert v-if="drawerError" type="error" variant="tonal" density="compact" class="mb-4">{{ drawerError }}</v-alert>
          <v-text-field v-model="editForm.displayName" label="显示名" />
          <v-select v-model="editForm.departmentId" :items="departmentOptions" label="所属部门" />
          <v-select v-model="drawerRoles" :items="roles" item-title="name" item-value="code" label="角色" multiple chips />
          <div class="grant-block">
            <div class="grant-head">
              <b>可用模型</b>
              <span class="sub">客户端只返回勾选的模型；未勾选的成员没有可用模型。</span>
            </div>
            <v-select
              v-model="drawerModels"
              :items="modelOptions"
              item-title="title"
              item-value="value"
              label="可用模型"
              multiple
              chips
              :loading="drawerModelsLoading"
              :disabled="modelOptions.length === 0"
              :hint="modelOptions.length === 0 ? '先在模型管理里配置模型。' : '取消勾选即可收回该成员的模型授权。'"
              persistent-hint
            />
            <div v-if="inheritedModelNames.length" class="sub inherited">
              角色授予：{{ inheritedModelNames.join('、') }}
            </div>
          </div>
          <v-select v-model="editForm.status" :items="[{ title: '启用', value: 'ACTIVE' }, { title: '暂停', value: 'SUSPENDED' }, { title: '禁用', value: 'DISABLED' }]" label="状态" />
          <div class="d-flex ga-2 mt-2"><button class="btn primary" type="button" :disabled="editForm.displayName.trim().length < 2" :loading="drawerSaveMutation.isPending.value" @click="drawerSaveMutation.mutate()">保存成员</button><button class="btn" type="button" @click="userDrawerOpen = false">取消</button></div>
          <div class="danger-zone">
            <b>删除成员</b>
            <div class="sub" style="margin:6px 0 10px">删除后成员无法登录，但可在“已删除”状态中恢复。</div>
            <button class="btn sm danger" type="button" :disabled="drawerUser?.status === 'DELETED'" @click="drawerUser && removeUser(drawerUser)">删除成员</button>
          </div>
        </div>
      </aside>
    </div>

    <v-dialog v-model="roleDialogOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>新建角色</v-card-title>
        <v-card-text>
          <v-alert v-if="roleDialogError" type="error" variant="tonal" density="compact" class="mb-4">{{ roleDialogError }}</v-alert>
          <v-text-field v-model="roleCreateForm.name" label="角色名称" />
          <v-text-field v-model="roleCreateForm.code" label="角色编码" hint="大写字母、数字和下划线；创建后不可修改。" persistent-hint />
          <v-textarea v-model="roleCreateForm.description" label="说明（可选）" rows="3" />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="closeRoleDialog">取消</v-btn><v-btn color="primary" :disabled="!roleCreateReady" :loading="roleCreateMutation.isPending.value" @click="roleCreateMutation.mutate()">创建角色</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="createOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>新建用户</v-card-title>
        <v-card-text>
          <v-alert v-if="createError" type="error" variant="tonal" density="compact" class="mb-4">{{ createError }}</v-alert>
          <v-text-field v-model="createForm.login" label="登录账号" name="new-user-login" autocomplete="off" />
          <v-text-field v-model="createForm.displayName" label="显示名" name="new-user-display-name" autocomplete="off" />
          <v-text-field v-model="createForm.password" label="初始密码（至少 8 位）" type="password" name="new-user-password" autocomplete="new-password" />
          <v-select v-model="createForm.departmentId" :items="departmentOptions" label="所属部门" />
          <v-select v-model="createForm.roleCodes" :items="roles" item-title="name" item-value="code" label="角色" multiple chips />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="closeCreate">取消</v-btn><v-btn color="primary" :disabled="!createReady" :loading="createMutation.isPending.value" @click="createMutation.mutate({ ...createForm, login: createForm.login.trim(), displayName: createForm.displayName.trim() })">创建</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="rolesOpen" max-width="520">
      <v-card class="pa-2">
        <v-card-title>分配角色 · {{ rolesUser?.displayName }}</v-card-title>
        <v-card-text>
          <v-alert v-if="rolesError" type="error" variant="tonal" density="compact" class="mb-4">{{ rolesError }}</v-alert>
          <v-select v-model="rolesSelection" :items="roles" item-title="name" item-value="code" label="角色" multiple chips :loading="rolesLoading" />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="rolesOpen = false">取消</v-btn><v-btn color="primary" :loading="rolesMutation.isPending.value" @click="rolesMutation.mutate()">保存</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="passwordOpen" max-width="520">
      <v-card class="pa-2">
        <v-card-title>重置密码 · {{ passwordUser?.displayName }}</v-card-title>
        <v-card-text>
          <v-alert v-if="passwordError" type="error" variant="tonal" density="compact" class="mb-4">{{ passwordError }}</v-alert>
          <v-text-field
            v-model="passwordValue"
            label="新密码（至少 8 位）"
            type="password"
            autocomplete="new-password"
            name="reset-user-password"
            hint="重置后请把新密码告知该成员，他下次登录即可使用。"
            persistent-hint
          />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="passwordOpen = false">取消</v-btn>
          <v-btn color="primary" :disabled="passwordValue.length < 8" :loading="passwordMutation.isPending.value" @click="passwordMutation.mutate()">重置密码</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-snackbar v-model="snackbar" :color="snackbarColor" timeout="3000">{{ snackbarText }}</v-snackbar>
  </div>
</template>

<style scoped>
.people-page { color: var(--adm-text); }
.grant-block { margin: 4px 0 8px; }
.grant-head { display: flex; flex-direction: column; gap: 2px; margin-bottom: 4px; }
.grant-head .sub { font-size: 12px; }
.inherited { margin-top: 4px; font-size: 12px; }
</style>
