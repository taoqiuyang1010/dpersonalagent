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
  updateUserRoles,
  updateUserStatus,
  type CreateUserInput,
  type RoleSummary,
  type UserSummary,
} from '../../api/users'
import { fetchDepartments, type DepartmentNode } from '../../api/organization'

const queryClient = useQueryClient()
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
  createForm.departmentId = value[0]?.children[0]?.id ?? value[0]?.id ?? ''
}).catch(() => undefined)
const createMutation = useMutation({
  mutationFn: (input: CreateUserInput) => createUser(input),
  onSuccess: async created => {
    createOpen.value = false; createForm.login = ''; createForm.displayName = ''; createForm.password = ''
    createForm.roleCodes = ['USER']; createError.value = ''
    notify(`已创建用户 ${created.login}`)
    await queryClient.invalidateQueries({ queryKey: ['users'] })
  },
  onError: error => { createError.value = problemDetail(error, '创建用户失败') },
})
const createReady = computed(() => createForm.login.trim() !== '' && createForm.displayName.trim() !== '' && createForm.password.length >= 8 && createForm.departmentId !== '' && createForm.roleCodes.length > 0)

const editOpen = ref(false)
const userDrawerOpen = ref(false)
const drawerUser = ref<UserSummary | null>(null)
const drawerRoles = ref<string[]>([])
const drawerError = ref('')
const editUser = ref<UserSummary | null>(null)
const editForm = reactive({ displayName: '', departmentId: '', status: 'ACTIVE' })
const editError = ref('')
const editMutation = useMutation({
  mutationFn: () => updateUser(editUser.value!.id, { displayName: editForm.displayName.trim(), departmentId: editForm.departmentId, status: editForm.status }),
  onSuccess: async () => { editOpen.value = false; notify('用户已保存'); await queryClient.invalidateQueries({ queryKey: ['users'] }) },
  onError: error => { editError.value = problemDetail(error, '保存用户失败') },
})
function openEdit(user: UserSummary) {
  editUser.value = user
  editForm.displayName = user.displayName
  editForm.departmentId = user.departmentId ?? departmentOptions.value[0]?.value ?? ''
  editForm.status = user.status === 'DELETED' ? 'ACTIVE' : user.status
  editError.value = ''
  editOpen.value = true
}
async function openUser(user: UserSummary) {
  drawerUser.value = user
  editUser.value = user
  editForm.displayName = user.displayName
  editForm.departmentId = user.departmentId ?? departmentOptions.value[0]?.value ?? ''
  editForm.status = user.status === 'DELETED' ? 'ACTIVE' : user.status
  drawerRoles.value = []
  drawerError.value = ''
  userDrawerOpen.value = true
  try { drawerRoles.value = await fetchUserRoles(user.id) } catch { drawerRoles.value = [] }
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
  },
  onSuccess: async () => { userDrawerOpen.value = false; notify('成员已保存'); await queryClient.invalidateQueries({ queryKey: ['users'] }) },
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
function removeUser(user: UserSummary) {
  if (!window.confirm(`确定删除用户“${user.displayName}（${user.login}）”吗？删除后可恢复。`)) return
  deleteMutation.mutate(user.id)
}
function restoreDeleted(user: UserSummary) {
  if (!window.confirm(`确定恢复用户“${user.displayName}（${user.login}）”吗？`)) return
  restoreMutation.mutate(user.id)
}
function toggleStatus(user: UserSummary) { statusMutation.mutate({ id: user.id, next: user.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE' }) }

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
const roleCreateMutation = useMutation({
  mutationFn: () => createRole({ name: roleCreateForm.name.trim(), code: roleCreateForm.code.trim().toUpperCase(), description: roleCreateForm.description.trim() }),
  onSuccess: async () => {
    roleDialogOpen.value = false; roleCreateForm.name = ''; roleCreateForm.code = ''; roleCreateForm.description = ''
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
function removeRole() {
  if (!selectedRole.value) return
  if (!window.confirm(`确定删除角色“${selectedRole.value.name}”吗？`)) return
  roleDeleteMutation.mutate(selectedRole.value.id)
}
function saveRole() { roleEditError.value = ''; roleUpdateMutation.mutate() }
const roleCreateReady = computed(() => roleCreateForm.name.trim().length >= 2 && /^[A-Z][A-Z0-9_]{1,63}$/.test(roleCreateForm.code.trim().toUpperCase()))
function applySearch() { page.value = 1; search.value = searchDraft.value.trim() }
function changeStatus() { page.value = 1 }
async function refreshAll() {
  await Promise.all([query.refetch(), rolesQuery.refetch()])
}
</script>

<template>
  <div class="people-page">
    <div class="page-head">
      <div><h1>人员管理</h1><p>管理组织成员、部门归属与角色权限。</p></div>
      <div class="head-actions">
        <button class="btn" type="button" @click="refreshAll">↻ 刷新</button>
        <button v-if="activeTab === 'people'" class="btn primary" type="button" @click="createOpen = true">＋ 新建用户</button>
        <button v-else class="btn primary" type="button" @click="roleDialogOpen = true">＋ 新建角色</button>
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
          <thead><tr><th>成员</th><th>部门</th><th>角色</th><th class="hide-sm">创建时间</th><th>状态</th><th></th></tr></thead>
          <tbody>
            <tr v-for="user in users" :key="user.id" class="row" @click="openUser(user)">
              <td><div class="name"><span class="mark">{{ user.displayName.slice(0, 1) }}</span><div>{{ user.displayName }}<div class="sub">{{ user.login }}</div></div></div></td>
              <td>{{ departmentOptions.find(item => item.value === user.departmentId)?.title?.replaceAll('　', '') ?? '—' }}</td>
              <td><span v-for="code in (userRoles[user.id] ?? [])" :key="code" class="chip" :class="code === 'ADMIN' ? 'blue' : ''">{{ roleLabel(code) }}</span></td>
              <td class="hide-sm"><span class="sub">{{ formatDate(user.createdAt) }}</span></td>
              <td><span class="chip" :class="statusClass(user.status)">{{ statusText(user.status) }}</span></td>
              <td><div class="row-actions" @click.stop>
                <template v-if="user.status === 'DELETED'"><button class="btn sm ok" type="button" @click="restoreDeleted(user)">恢复</button></template>
                <template v-else>
                  <button class="btn sm" type="button" @click="openRoles(user)">角色</button>
                  <button class="btn sm" type="button" @click="openUser(user)">编辑</button>
                  <button class="btn sm" type="button" :class="user.status === 'ACTIVE' ? 'danger' : 'ok'" @click="toggleStatus(user)">{{ user.status === 'ACTIVE' ? '停用' : '启用' }}</button>
                  <button class="btn sm danger" type="button" @click="removeUser(user)">删除</button>
                </template>
              </div></td>
            </tr>
          </tbody>
        </table>
        <div v-if="users.length === 0" class="empty">没有匹配的用户。</div>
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
          <thead><tr><th>角色</th><th>编码</th><th>类型</th><th>成员数</th><th class="hide-sm">说明</th><th></th></tr></thead>
          <tbody>
            <tr v-for="role in filteredRoles" :key="role.id" class="row" @click="openRole(role)">
              <td><div class="name"><span class="mark">{{ role.name.slice(0, 1) }}</span><div>{{ role.name }}<div class="sub">{{ role.builtIn ? '系统内置角色' : '自定义角色' }}</div></div></div></td>
              <td><code>{{ role.code }}</code></td>
              <td><span class="chip" :class="role.builtIn ? 'blue' : 'green'">{{ role.builtIn ? '内置' : '自定义' }}</span></td>
              <td>{{ role.userCount }}</td>
              <td class="hide-sm"><span class="sub">{{ role.description || '—' }}</span></td>
              <td><div class="row-actions" @click.stop>
                <button class="btn sm" type="button" @click="openRole(role)">查看</button>
                <button class="btn sm danger" type="button" :disabled="role.builtIn || role.userCount > 0" @click="openRole(role)">删除</button>
              </div></td>
            </tr>
          </tbody>
        </table>
        <div v-if="filteredRoles.length === 0" class="empty">没有匹配的角色。</div>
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
            <button class="btn sm danger" type="button" :disabled="selectedRole?.builtIn || (selectedRole?.userCount ?? 0) > 0" @click="removeRole">删除角色</button>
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
        <v-card-actions><v-spacer /><v-btn variant="text" @click="roleDialogOpen = false">取消</v-btn><v-btn color="primary" :disabled="!roleCreateReady" :loading="roleCreateMutation.isPending.value" @click="roleCreateMutation.mutate()">创建角色</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="createOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>新建用户</v-card-title>
        <v-card-text>
          <v-alert v-if="createError" type="error" variant="tonal" density="compact" class="mb-4">{{ createError }}</v-alert>
          <v-text-field v-model="createForm.login" label="登录账号" />
          <v-text-field v-model="createForm.displayName" label="显示名" />
          <v-text-field v-model="createForm.password" label="初始密码（至少 8 位）" type="password" />
          <v-select v-model="createForm.departmentId" :items="departmentOptions" label="所属部门" />
          <v-select v-model="createForm.roleCodes" :items="roles" item-title="name" item-value="code" label="角色" multiple chips />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="createOpen = false">取消</v-btn><v-btn color="primary" :disabled="!createReady" :loading="createMutation.isPending.value" @click="createMutation.mutate({ ...createForm, login: createForm.login.trim(), displayName: createForm.displayName.trim() })">创建</v-btn></v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="editOpen" max-width="560">
      <v-card class="pa-2">
        <v-card-title>编辑用户 · {{ editUser?.login }}</v-card-title>
        <v-card-text>
          <v-alert v-if="editError" type="error" variant="tonal" density="compact" class="mb-4">{{ editError }}</v-alert>
          <v-text-field v-model="editForm.displayName" label="显示名" />
          <v-select v-model="editForm.departmentId" :items="departmentOptions" label="所属部门" />
          <v-select v-model="editForm.status" :items="[{ title: '启用', value: 'ACTIVE' }, { title: '暂停', value: 'SUSPENDED' }, { title: '禁用', value: 'DISABLED' }]" label="状态" />
        </v-card-text>
        <v-card-actions><v-spacer /><v-btn variant="text" @click="editOpen = false">取消</v-btn><v-btn color="primary" :loading="editMutation.isPending.value" @click="editMutation.mutate()">保存</v-btn></v-card-actions>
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

    <v-snackbar v-model="snackbar" :color="snackbarColor" timeout="3000">{{ snackbarText }}</v-snackbar>
  </div>
</template>

<style scoped>
.people-page { color:#1f2937; }
.page-head { display:flex; align-items:flex-start; gap:20px; margin-bottom:20px; }
.page-head h1 { margin:0 0 6px; font-size:26px; font-weight:650; letter-spacing:-.2px; }
.page-head p { margin:0; color:#667085; font-size:14px; }
.head-actions { margin-left:auto; display:flex; gap:10px; }
.btn { border:1px solid #e6ebf2; background:#fff; color:#1f2937; border-radius:7px; padding:8px 13px; cursor:pointer; }
.btn:hover { border-color:#c7d7ee; }
.btn.primary { border-color:#1677ff; background:#1677ff; color:#fff; }
.btn.sm { padding:5px 9px; font-size:12px; border-radius:6px; }
.btn.danger { color:#f04438; }
.btn.ok { color:#067647; }
.btn:disabled { opacity:.45; cursor:not-allowed; }
.tabs { display:flex; gap:26px; border-bottom:1px solid #e6ebf2; margin-bottom:18px; }
.tab { border:0; background:transparent; padding:0 0 12px; color:#667085; cursor:pointer; border-bottom:2px solid transparent; font-weight:500; }
.tab.active { color:#1677ff; border-bottom-color:#1677ff; }
.tab-count { margin-left:7px; font-size:11px; background:#f2f4f7; color:#667085; border-radius:999px; padding:1px 6px; }
.toolbar { display:flex; gap:12px; align-items:center; background:#fff; border:1px solid #e6ebf2; border-radius:10px 10px 0 0; padding:14px 16px; }
.search { flex:1; max-width:340px; position:relative; }
.search::before { content:"⌕"; position:absolute; left:10px; top:6px; color:#98a2b3; font-size:18px; }
.search input { width:100%; border:1px solid #e6ebf2; border-radius:7px; padding:8px 11px 8px 31px; outline:none; background:#fff; }
.search input:focus { border-color:#9cc4ff; box-shadow:0 0 0 3px #eef6ff; }
.select { border:1px solid #e6ebf2; border-radius:7px; padding:8px 10px; background:#fff; color:#475467; }
.count { color:#667085; font-size:13px; }
.grow { flex:1; }
.panel { background:#fff; border:1px solid #e6ebf2; border-top:0; border-radius:0 0 10px 10px; overflow:hidden; }
table { width:100%; border-collapse:collapse; }
th { text-align:left; font-size:12px; font-weight:600; color:#667085; background:#fafbfd; padding:10px 16px; border-bottom:1px solid #e6ebf2; white-space:nowrap; }
td { padding:13px 16px; border-bottom:1px solid #f1f4f8; vertical-align:middle; }
tbody tr:last-child td { border-bottom:0; }
.row { cursor:pointer; transition:background .12s; }
.row:hover { background:#f8fbff; }
.name { display:flex; align-items:center; gap:10px; font-weight:600; }
.mark { width:31px; height:31px; border-radius:8px; background:#eef6ff; color:#1677ff; display:grid; place-items:center; font-size:12px; font-weight:700; }
.mark.big { width:38px; height:38px; font-size:13px; }
.sub { color:#667085; font-size:12px; margin-top:2px; font-weight:400; }
.chip { display:inline-flex; align-items:center; border-radius:999px; padding:3px 8px; font-size:12px; background:#f2f4f7; color:#475467; margin-right:4px; }
.chip.green { color:#067647; background:#ecfdf3; }
.chip.red { color:#b42318; background:#fef3f2; }
.chip.blue { color:#175cd3; background:#eef6ff; }
.chip.amber { color:#b54708; background:#fffaeb; }
.row-actions { display:flex; gap:2px; justify-content:flex-end; }
.empty { padding:46px; text-align:center; color:#667085; }
.footer { display:flex; align-items:center; justify-content:space-between; margin-top:12px; }
.pager { display:flex; gap:6px; }
.foot-note { margin-top:12px; color:#98a2b3; font-size:12px; }
.backdrop { position:fixed; inset:0; background:rgba(16,24,40,.38); z-index:1200; }
.drawer { position:fixed; top:0; right:0; bottom:0; width:min(760px,calc(100vw - 64px)); background:#fff; box-shadow:-18px 0 50px rgba(16,24,40,.16); z-index:1201; display:flex; flex-direction:column; }
.drawer-head { padding:20px 24px 0; border-bottom:1px solid #e6ebf2; }
.drawer-top { display:flex; align-items:flex-start; gap:14px; }
.drawer-top h2 { margin:0 0 5px; font-size:20px; font-weight:650; }
.close { margin-left:auto; border:0; background:transparent; font-size:22px; color:#98a2b3; cursor:pointer; padding:2px 4px; }
.drawer-body { padding:20px 24px 26px; overflow:auto; flex:1; }
.danger-zone { border:1px solid #fecdca; background:#fffbfa; border-radius:9px; padding:14px; margin-top:20px; }
.danger-zone b { color:#b42318; }
.warn { border:1px solid #fedf89; background:#fffaeb; color:#93370d; border-radius:8px; padding:9px 11px; font-size:12px; margin:10px 0; }
code { font-family:ui-monospace,SFMono-Regular,Consolas,monospace; font-size:12px; }
@media (max-width:760px) { .page-head{flex-wrap:wrap} .head-actions{width:100%;margin-left:0} .drawer{width:100vw} .hide-sm{display:none} .tabs{gap:16px} .toolbar{flex-wrap:wrap} }
</style>
