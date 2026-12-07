<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  createDepartment,
  deleteDepartment,
  fetchDepartments,
  updateDepartment,
  type DepartmentInput,
  type DepartmentNode,
} from '../../api/organization'
import {
  createUser,
  deleteUser,
  fetchRoles,
  fetchUserRoles,
  fetchUsers,
  restoreUser,
  updateUser,
  updateUserRoles,
  type RoleSummary,
  type UserSummary,
} from '../../api/users'

interface FlatDepartment {
  node: DepartmentNode
  depth: number
  hasChildren: boolean
}

const tree = ref<DepartmentNode[]>([])
const selectedId = ref('')
const expanded = ref<Set<string>>(new Set())
const users = ref<UserSummary[]>([])
const memberRoles = ref<Record<string, string[]>>({})
const roles = ref<RoleSummary[]>([])
const loadingTree = ref(false)
const loadingUsers = ref(false)
const search = ref('')
const status = ref<string | null>(null)
const includeDeleted = ref(false)
const includeSub = ref(true)
const snackbar = ref(false)
const snackbarText = ref('')
const snackbarColor = ref<'success' | 'error'>('success')

const departmentDialog = ref(false)
const editingDepartment = ref<DepartmentNode | null>(null)
const departmentError = ref('')
const departmentForm = reactive<DepartmentInput>({
  name: '',
  parentId: null,
  code: '',
  sortOrder: 100,
  status: 'ACTIVE',
})

const confirmDialog = ref(false)
const confirmTitle = ref('')
const confirmText = ref('')
const confirmAction = ref<(() => Promise<void>) | null>(null)
const confirmBusy = ref(false)

const userDialog = ref(false)
const editingUser = ref<UserSummary | null>(null)
const userError = ref('')
const userForm = reactive({
  login: '',
  displayName: '',
  password: '',
  departmentId: '',
  status: 'ACTIVE',
  roleCodes: ['USER'] as string[],
})

const addMembersDialog = ref(false)
const candidates = ref<UserSummary[]>([])
const addSelection = ref<string[]>([])
const addTarget = ref('')

const flat = computed<FlatDepartment[]>(() => {
  const rows: FlatDepartment[] = []
  const walk = (nodes: DepartmentNode[], depth: number) => {
    for (const node of nodes) {
      rows.push({ node, depth, hasChildren: node.children.length > 0 })
      if (expanded.value.has(node.id)) walk(node.children, depth + 1)
    }
  }
  walk(tree.value, 0)
  return rows
})

const selected = computed<DepartmentNode | null>(() => {
  const find = (nodes: DepartmentNode[]): DepartmentNode | null => {
    for (const node of nodes) {
      if (node.id === selectedId.value) return node
      const child = find(node.children)
      if (child) return child
    }
    return null
  }
  return find(tree.value)
})

const disabledUsers = computed(() => users.value.filter(user => user.status === 'DELETED'))

const parentOptions = computed(() => {
  const rows: Array<{ id: string; title: string }> = []
  const walk = (nodes: DepartmentNode[], depth: number) => {
    for (const node of nodes) {
      if (!editingDepartment.value || (node.id !== editingDepartment.value.id
        && !containsNode(editingDepartment.value, node.id))) {
        rows.push({ id: node.id, title: `${'　'.repeat(depth)}${node.name}` })
      }
      walk(node.children, depth + 1)
    }
  }
  walk(tree.value, 0)
  return rows
})

function containsNode(node: DepartmentNode, id: string): boolean {
  return node.children.some(child => child.id === id || containsNode(child, id))
}

function depthLabel(depth: number): string {
  return `${depth * 12 + 8}px`
}

function statusText(value: string): string {
  if (value === 'ACTIVE') return '启用'
  if (value === 'DELETED') return '已删除'
  return '禁用'
}

function statusColor(value: string): string {
  if (value === 'ACTIVE') return 'success'
  if (value === 'DELETED') return 'error'
  return 'warning'
}
function roleName(code: string): string {
  return roles.value.find(role => role.code === code)?.name ?? code
}
function memberStatusText(value: string): string {
  if (value === 'ACTIVE') return '启用'
  if (value === 'DELETED') return '已删除'
  return '禁用'
}
function memberStatusClass(value: string): string {
  if (value === 'ACTIVE') return 'green'
  if (value === 'DELETED') return 'red'
  return 'amber'
}

function formatDate(value: string): string {
  return new Date(value).toLocaleString()
}

function departmentPath(id: string): string {
  const walk = (nodes: DepartmentNode[], prefix: string[]): string[] | null => {
    for (const node of nodes) {
      const next = [...prefix, node.name]
      if (node.id === id) return next
      const found = walk(node.children, next)
      if (found) return found
    }
    return null
  }
  return (walk(tree.value, []) ?? []).join(' / ')
}

function notify(text: string, color: 'success' | 'error' = 'success'): void {
  snackbarText.value = text
  snackbarColor.value = color
  snackbar.value = true
}

async function loadTree(): Promise<void> {
  loadingTree.value = true
  try {
    tree.value = await fetchDepartments()
    expanded.value = new Set(tree.value.map(node => node.id))
    if (!selected.value) selectedId.value = tree.value[0]?.id ?? ''
    if (selectedId.value) await loadUsers()
  } catch (error) {
    notify(problemDetail(error, '部门加载失败'), 'error')
  } finally {
    loadingTree.value = false
  }
}

async function loadUsers(): Promise<void> {
  if (!selectedId.value) {
    users.value = []
    return
  }
  loadingUsers.value = true
  try {
    const ids = includeSub.value && selected.value
      ? [selectedId.value, ...descendantIds(selected.value)]
      : [selectedId.value]
    const fetchOne = async (departmentId: string): Promise<UserSummary[]> => {
      const base = {
        page: 0,
        size: 100,
        departmentId,
        query: search.value.trim() || undefined,
      }
      if (includeDeleted.value) {
        const [current, deleted] = await Promise.all([
          fetchUsers({ ...base, status: status.value ?? undefined }),
          fetchUsers({ ...base, status: 'DELETED' }),
        ])
        return [...current.items, ...deleted.items]
      }
      return (await fetchUsers({ ...base, status: status.value ?? undefined })).items
    }
    const rows = await Promise.all(ids.map(fetchOne))
    const merged = new Map<string, UserSummary>()
    for (const row of rows.flat()) merged.set(row.id, row)
    users.value = [...merged.values()]
    const roleEntries = await Promise.all(users.value.map(async (user) => {
      try { return [user.id, await fetchUserRoles(user.id)] as const } catch { return [user.id, []] as const }
    }))
    memberRoles.value = Object.fromEntries(roleEntries)
  } catch (error) {
    notify(problemDetail(error, '成员加载失败'), 'error')
  } finally {
    loadingUsers.value = false
  }
}

function descendantIds(node: DepartmentNode): string[] {
  return node.children.flatMap(child => [child.id, ...descendantIds(child)])
}

function selectDepartment(node: DepartmentNode): void {
  selectedId.value = node.id
  search.value = ''
  status.value = null
  includeDeleted.value = false
  void loadUsers()
}

function toggleDepartment(node: DepartmentNode): void {
  const next = new Set(expanded.value)
  if (next.has(node.id)) next.delete(node.id)
  else next.add(node.id)
  expanded.value = next
}

function openDepartmentDialog(node: DepartmentNode | null, parentId?: string | null): void {
  editingDepartment.value = node
  departmentError.value = ''
  departmentForm.name = node?.name ?? ''
  departmentForm.parentId = parentId ?? node?.parentId ?? selectedId.value ?? null
  departmentForm.code = node?.code ?? ''
  departmentForm.sortOrder = node?.sortOrder ?? 100
  departmentForm.status = node?.status ?? 'ACTIVE'
  departmentDialog.value = true
}

async function saveDepartment(): Promise<void> {
  departmentError.value = ''
  try {
    if (editingDepartment.value) {
      await updateDepartment(editingDepartment.value.id, { ...departmentForm })
      notify('部门已保存')
    } else {
      await createDepartment({ ...departmentForm })
      notify('部门已创建')
    }
    departmentDialog.value = false
    await loadTree()
  } catch (error) {
    departmentError.value = problemDetail(error, '保存部门失败')
  }
}

function askDeleteDepartment(node: DepartmentNode): void {
  if (node.parentId === null) {
    notify('根部门不能删除', 'error')
    return
  }
  confirmTitle.value = '删除部门'
  confirmText.value = `确定删除部门「${node.name}」吗？有子部门或成员时不能删除。`
  confirmAction.value = async () => {
    await deleteDepartment(node.id)
    if (selectedId.value === node.id) selectedId.value = node.parentId ?? ''
    notify('部门已删除')
    await loadTree()
  }
  confirmDialog.value = true
}

async function openUserDialog(user: UserSummary | null): Promise<void> {
  editingUser.value = user
  userError.value = ''
  userForm.login = user?.login ?? ''
  userForm.displayName = user?.displayName ?? ''
  userForm.password = ''
  userForm.departmentId = user?.departmentId ?? selectedId.value
  userForm.status = user?.status === 'DELETED' ? 'ACTIVE' : (user?.status ?? 'ACTIVE')
  userForm.roleCodes = user ? await fetchUserRoles(user.id) : ['USER']
  userDialog.value = true
}

async function saveUser(): Promise<void> {
  userError.value = ''
  try {
    if (editingUser.value) {
      await updateUser(editingUser.value.id, {
        displayName: userForm.displayName.trim(),
        departmentId: userForm.departmentId,
        status: userForm.status,
      })
      await updateUserRoles(editingUser.value.id, userForm.roleCodes)
      notify('用户已保存')
    } else {
      await createUser({
        login: userForm.login.trim(),
        displayName: userForm.displayName.trim(),
        password: userForm.password,
        departmentId: userForm.departmentId,
        roleCodes: userForm.roleCodes,
      })
      notify('用户已创建')
    }
    userDialog.value = false
    await loadTree()
  } catch (error) {
    userError.value = problemDetail(error, '保存用户失败')
  }
}

function askDeleteUser(user: UserSummary): void {
  confirmTitle.value = '删除用户'
  confirmText.value = `确定删除用户「${user.displayName}（${user.login}）」吗？删除后可恢复，历史数据保留。`
  confirmAction.value = async () => {
    await deleteUser(user.id)
    notify('用户已删除')
    await loadTree()
  }
  confirmDialog.value = true
}

function askRestoreUser(user: UserSummary): void {
  confirmTitle.value = '恢复用户'
  confirmText.value = `确定恢复用户「${user.displayName}（${user.login}）」吗？恢复后账号为启用状态。`
  confirmAction.value = async () => {
    await restoreUser(user.id)
    notify('用户已恢复')
    await loadTree()
  }
  confirmDialog.value = true
}

async function confirmExecute(): Promise<void> {
  if (!confirmAction.value) return
  confirmBusy.value = true
  try {
    await confirmAction.value()
    confirmDialog.value = false
  } catch (error) {
    notify(problemDetail(error, '操作失败'), 'error')
  } finally {
    confirmBusy.value = false
  }
}

async function openAddMembers(): Promise<void> {
  addSelection.value = []
  addTarget.value = selectedId.value
  const result = await fetchUsers({ page: 0, size: 100, status: 'ACTIVE', departmentId: undefined })
  candidates.value = result.items.filter(user => user.departmentId !== selectedId.value)
  if (!candidates.value.length) {
    notify('没有可添加的成员', 'error')
    return
  }
  addMembersDialog.value = true
}

async function saveAddMembers(): Promise<void> {
  if (!addSelection.value.length) {
    notify('请选择至少一名成员', 'error')
    return
  }
  try {
    for (const id of addSelection.value) {
      const user = candidates.value.find(item => item.id === id)
      if (!user) continue
      await updateUser(user.id, {
        displayName: user.displayName,
        departmentId: addTarget.value,
        status: user.status,
      })
    }
    addMembersDialog.value = false
    notify(`已添加 ${addSelection.value.length} 名成员`)
    await loadTree()
  } catch (error) {
    notify(problemDetail(error, '添加成员失败'), 'error')
  }
}

function problemDetail(error: unknown, fallback: string): string {
  return (error as { response?: { data?: { detail?: string } } }).response?.data?.detail ?? fallback
}

onMounted(async () => {
  await Promise.all([loadTree(), fetchRoles().then(value => { roles.value = value }).catch(() => undefined)])
})
</script>

<template>
  <div class="org-page">
    <div class="page-head">
      <div>
        <h1>组织管理</h1>
        <p>维护部门结构、部门成员，以及用户的创建、修改与删除。</p>
      </div>
      <div class="head-actions">
        <button class="btn" type="button" :disabled="loadingTree" @click="loadTree">↻ 刷新</button>
      </div>
    </div>

    <v-row dense>
      <v-col cols="12" md="4" lg="3">
        <v-card variant="outlined" class="org-card">
          <v-card-title class="d-flex align-center text-body-1 font-weight-medium">
            组织架构
            <v-chip class="ml-2" size="x-small" variant="tonal">{{ flat.length }} 个部门</v-chip>
            <v-spacer />
            <v-btn icon="mdi-plus" size="small" variant="text" aria-label="新建一级部门" @click="openDepartmentDialog(null)" />
          </v-card-title>
          <v-divider />
          <v-list density="compact" nav class="py-2 org-tree">
            <v-list-item
              v-for="row in flat"
              :key="row.node.id"
              :active="row.node.id === selectedId"
              :style="{ paddingLeft: depthLabel(row.depth) }"
              @click="selectDepartment(row.node)"
            >
              <template #prepend>
                <v-btn
                  v-if="row.hasChildren"
                  :icon="expanded.has(row.node.id) ? 'mdi-chevron-down' : 'mdi-chevron-right'"
                  size="x-small"
                  variant="text"
                  density="compact"
                  class="mr-1"
                  :aria-label="expanded.has(row.node.id) ? '收起部门' : '展开部门'"
                  @click.stop="toggleDepartment(row.node)"
                />
                <v-icon v-else size="18" class="mr-1 text-medium-emphasis">mdi-folder-outline</v-icon>
                <v-icon v-if="row.hasChildren" size="18" class="mr-1 text-medium-emphasis">mdi-folder-outline</v-icon>
              </template>
              <v-list-item-title class="text-body-2">{{ row.node.name }}</v-list-item-title>
              <template #append>
                <span class="text-caption text-medium-emphasis mr-2">{{ row.node.memberCount }}</span>
                <v-menu location="bottom end">
                  <template #activator="{ props }">
                    <v-btn v-bind="props" icon="mdi-dots-horizontal" size="x-small" variant="text" aria-label="部门操作" @click.stop />
                  </template>
                  <v-list density="compact">
                    <v-list-item title="新建子部门" prepend-icon="mdi-plus" @click="openDepartmentDialog(null, row.node.id)" />
                    <v-list-item title="编辑部门" prepend-icon="mdi-pencil-outline" @click="openDepartmentDialog(row.node)" />
                    <v-list-item v-if="row.node.parentId !== null" title="删除部门" prepend-icon="mdi-trash-can-outline" @click="askDeleteDepartment(row.node)" />
                  </v-list>
                </v-menu>
              </template>
            </v-list-item>
          </v-list>
        </v-card>
      </v-col>

      <v-col cols="12" md="8" lg="9">
        <div class="member-card">
          <div class="member-head">
            <div>
              <div class="member-path">{{ selected ? departmentPath(selected.id) : '请选择部门' }}</div>
              <div class="member-count">{{ selected ? `共 ${users.length} 人${includeSub ? '（含子部门）' : ''}` : '请选择部门' }}</div>
            </div>
            <div class="head-actions">
              <button class="btn" type="button" :disabled="!selected" @click="openAddMembers">＋ 添加成员</button>
              <button class="btn primary" type="button" :disabled="!selected" @click="openUserDialog(null)">＋ 新建用户</button>
            </div>
          </div>
          <div class="member-tools">
            <label class="search"><input v-model="search" placeholder="搜索账号或显示名" @keyup.enter="loadUsers" /></label>
            <select v-model="status" class="select" @change="loadUsers">
              <option :value="null">全部状态</option>
              <option value="ACTIVE">启用</option>
              <option value="DISABLED">禁用</option>
            </select>
            <span class="member-total">{{ users.length }} 位成员</span>
            <label class="check"><input v-model="includeSub" type="checkbox" @change="loadUsers" /> 包含子部门</label>
            <label class="check"><input v-model="includeDeleted" type="checkbox" @change="loadUsers" /> 显示已删除</label>
            <span class="grow" />
            <button class="btn sm primary" type="button" @click="loadUsers">搜索</button>
          </div>

          <div class="member-table-wrap">
            <table class="member-table">
              <thead><tr><th>成员</th><th>部门</th><th>角色</th><th>创建时间</th><th>状态</th><th></th></tr></thead>
              <tbody>
                <tr v-for="user in users" :key="user.id">
                  <td><div class="member-name"><span class="avatar">{{ user.displayName.slice(0, 1) }}</span><div>{{ user.displayName }}<div class="sub">{{ user.login }}</div></div></div></td>
                  <td>{{ user.departmentId ? departmentPath(user.departmentId) : '—' }}</td>
                  <td><span v-for="code in (memberRoles[user.id] ?? [])" :key="code" class="chip" :class="code === 'ADMIN' ? 'blue' : ''">{{ roleName(code) }}</span></td>
                  <td class="sub">{{ formatDate(user.createdAt) }}</td>
                  <td><span class="chip" :class="memberStatusClass(user.status)">{{ memberStatusText(user.status) }}</span></td>
                  <td><div class="row-actions">
                    <template v-if="user.status === 'DELETED'"><button class="btn sm" type="button" @click="askRestoreUser(user)">恢复</button></template>
                    <template v-else>
                      <button class="btn sm" type="button" @click="openUserDialog(user)">编辑</button>
                      <button class="btn sm" type="button" @click="openUserDialog(user)">分配部门</button>
                      <button class="btn sm danger" type="button" @click="askDeleteUser(user)">删除</button>
                    </template>
                  </div></td>
                </tr>
              </tbody>
            </table>
            <div v-if="loadingUsers" class="member-empty">正在加载成员…</div>
            <div v-else-if="!users.length" class="member-empty">{{ includeDeleted ? '没有匹配的用户。' : '该部门暂无成员，可以添加已有成员或新建用户。' }}</div>
          </div>
          <div class="member-foot">共 {{ users.length }} 条 · {{ includeSub ? '当前部门及子部门' : '当前部门直属成员' }}<span v-if="disabledUsers.length"> · 含 {{ disabledUsers.length }} 个已删除用户</span></div>
        </div>
      </v-col>
    </v-row>

    <v-dialog v-model="departmentDialog" max-width="560">
      <v-card>
        <v-card-title>{{ editingDepartment ? '编辑部门' : '新建部门' }}</v-card-title>
        <v-card-text>
          <v-alert v-if="departmentError" type="error" variant="tonal" class="mb-4">{{ departmentError }}</v-alert>
          <v-text-field v-model="departmentForm.name" label="部门名称" variant="outlined" density="comfortable" class="mb-3" />
          <v-select v-model="departmentForm.parentId" :items="parentOptions" item-title="title" item-value="id" label="上级部门" variant="outlined" density="comfortable" class="mb-3" :disabled="editingDepartment?.parentId === null" />
          <v-row dense>
            <v-col cols="6"><v-text-field v-model="departmentForm.code" label="部门编码" variant="outlined" density="comfortable" /></v-col>
            <v-col cols="6"><v-text-field v-model.number="departmentForm.sortOrder" label="排序" type="number" variant="outlined" density="comfortable" /></v-col>
          </v-row>
          <v-select v-model="departmentForm.status" :items="[{ title: '启用', value: 'ACTIVE' }, { title: '停用', value: 'DISABLED' }]" label="状态" variant="outlined" density="comfortable" />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="departmentDialog = false">取消</v-btn>
          <v-btn color="primary" @click="saveDepartment">{{ editingDepartment ? '保存' : '创建部门' }}</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="userDialog" max-width="600">
      <v-card>
        <v-card-title>{{ editingUser ? '编辑用户' : '新建用户' }}</v-card-title>
        <v-card-text>
          <v-alert v-if="userError" type="error" variant="tonal" class="mb-4">{{ userError }}</v-alert>
          <v-text-field v-model="userForm.login" label="登录账号" variant="outlined" density="comfortable" class="mb-3" :disabled="!!editingUser" />
          <v-text-field v-model="userForm.displayName" label="显示名称" variant="outlined" density="comfortable" class="mb-3" />
          <v-text-field v-if="!editingUser" v-model="userForm.password" label="初始密码" type="password" variant="outlined" density="comfortable" class="mb-3" hint="至少 8 位" />
          <v-select v-model="userForm.departmentId" :items="parentOptions" item-title="title" item-value="id" label="所属部门" variant="outlined" density="comfortable" class="mb-3" />
          <v-select v-model="userForm.status" :items="[{ title: '启用', value: 'ACTIVE' }, { title: '禁用', value: 'DISABLED' }]" label="状态" variant="outlined" density="comfortable" class="mb-3" />
          <v-checkbox v-for="role in roles" :key="role.code" v-model="userForm.roleCodes" :label="role.name" :value="role.code" density="compact" hide-details />
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="userDialog = false">取消</v-btn>
          <v-btn color="primary" @click="saveUser">{{ editingUser ? '保存' : '创建用户' }}</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="addMembersDialog" max-width="620">
      <v-card>
        <v-card-title>添加已有成员</v-card-title>
        <v-card-text>
          <v-select v-model="addTarget" :items="parentOptions" item-title="title" item-value="id" label="目标部门" variant="outlined" density="comfortable" class="mb-3" />
          <v-list max-height="360" class="overflow-y-auto border rounded">
            <v-list-item v-for="user in candidates" :key="user.id">
              <template #prepend>
                <v-checkbox v-model="addSelection" :value="user.id" density="compact" hide-details />
              </template>
              <v-list-item-title>{{ user.displayName }} <span class="text-caption text-medium-emphasis">{{ user.login }}</span></v-list-item-title>
              <v-list-item-subtitle>{{ user.departmentId ? departmentPath(user.departmentId) : '未分配部门' }}</v-list-item-subtitle>
            </v-list-item>
          </v-list>
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="addMembersDialog = false">取消</v-btn>
          <v-btn color="primary" @click="saveAddMembers">添加成员</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-dialog v-model="confirmDialog" max-width="460">
      <v-card>
        <v-card-title>{{ confirmTitle }}</v-card-title>
        <v-card-text>{{ confirmText }}</v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn variant="text" @click="confirmDialog = false">取消</v-btn>
          <v-btn color="error" :loading="confirmBusy" @click="confirmExecute">确认</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <v-snackbar v-model="snackbar" :color="snackbarColor" timeout="2600">{{ snackbarText }}</v-snackbar>
  </div>
</template>

<style scoped>
.org-card { border-radius: 12px; }
.org-tree { max-height: 620px; overflow-y: auto; }
</style>

<style scoped>
.org-page { color: #1f2937; }
.page-head { display: flex; align-items: flex-start; gap: 20px; margin-bottom: 20px; }
.page-head h1 { margin: 0 0 6px; font-size: 26px; font-weight: 650; letter-spacing: -.2px; }
.page-head p { margin: 0; color: #667085; font-size: 14px; }
.head-actions { margin-left: auto; display: flex; gap: 10px; }
.btn { border: 1px solid #e6ebf2; background: #fff; color: #1f2937; border-radius: 7px; padding: 8px 13px; cursor: pointer; font: inherit; font-weight: 400; }
.btn.primary { border-color: #1677ff; background: #1677ff; color: #fff; }
.btn:disabled { opacity: .55; }
.org-card { border-radius: 10px !important; border: 1px solid #e6ebf2 !important; box-shadow: none !important; }
.org-tree { max-height: 620px; overflow-y: auto; }
.org-page :deep(.v-card-title) { font-size: 15px; font-weight: 600; color: #1f2937; }
.org-page :deep(.v-data-table) { background: #fff; }
.org-page :deep(.v-data-table th) { background: #fafbfd; color: #667085; font-size: 12px; font-weight: 600; }
.org-page :deep(.v-data-table td) { border-bottom: 1px solid #f1f4f8; }
.org-page :deep(.v-data-table-footer) { display: none; }
.org-page :deep(.v-btn) { text-transform: none; letter-spacing: 0; }
.org-page :deep(.v-field) { border-radius: 7px; }
@media (max-width: 760px) { .page-head { flex-wrap: wrap; } .head-actions { width: 100%; margin-left: 0; } }
</style>

.member-tools { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 16px; }
.member-tools .search { flex: 1; max-width: 280px; position: relative; }
.member-tools .search::before { content: "⌕"; position: absolute; left: 10px; top: 6px; color: #98a2b3; font-size: 18px; }
.member-tools .search input { width: 100%; border: 1px solid #e6ebf2; border-radius: 7px; padding: 8px 11px 8px 31px; outline: none; background: #fff; }
.member-tools .search input:focus { border-color: #9cc4ff; box-shadow: 0 0 0 3px #eef6ff; }
.member-tools .select { border: 1px solid #e6ebf2; border-radius: 7px; padding: 8px 10px; background: #fff; color: #475467; font-size: 12px; }
.member-tools .check { display: inline-flex; align-items: center; gap: 6px; color: #475467; font-size: 12px; white-space: nowrap; }
.member-tools .check input { accent-color: #1677ff; }
.member-tools .btn.sm { padding: 7px 11px; }

.member-card { background: #fff; border: 1px solid #e6ebf2; border-radius: 10px; overflow: hidden; }
.member-head { display: flex; align-items: flex-start; gap: 16px; padding: 16px 18px 8px; }
.member-path { font-size: 15px; font-weight: 600; color: #1f2937; }
.member-count { color: #667085; font-size: 12px; margin-top: 3px; }
.member-head .head-actions { margin-left: auto; display: flex; gap: 8px; }
.member-tools { display: flex; align-items: center; gap: 10px; padding: 10px 18px 14px; flex-wrap: wrap; }
.member-tools .search { flex: 1; max-width: 300px; position: relative; }
.member-tools .search::before { content: "⌕"; position: absolute; left: 10px; top: 6px; color: #98a2b3; font-size: 18px; }
.member-tools .search input { width: 100%; border: 1px solid #e6ebf2; border-radius: 7px; padding: 8px 11px 8px 31px; outline: none; background: #fff; font-size: 12px; }
.member-tools .search input:focus { border-color: #9cc4ff; box-shadow: 0 0 0 3px #eef6ff; }
.member-tools .select { border: 1px solid #e6ebf2; border-radius: 7px; padding: 8px 10px; background: #fff; color: #475467; font-size: 12px; }
.member-total { color: #667085; font-size: 12px; }
.member-tools .check { display: inline-flex; align-items: center; gap: 6px; color: #475467; font-size: 12px; white-space: nowrap; }
.member-tools .check input { accent-color: #1677ff; }
.member-tools .grow { flex: 1; }
.member-tools .btn.sm { padding: 6px 10px; }
.member-table-wrap { margin: 0 18px; border: 1px solid #e6ebf2; border-radius: 8px; overflow: hidden; background: #fff; }
.member-table { width: 100%; border-collapse: collapse; }
.member-table th { text-align: left; font-size: 11px; font-weight: 600; color: #667085; background: #fafbfd; padding: 10px 13px; border-bottom: 1px solid #e6ebf2; white-space: nowrap; }
.member-table td { padding: 11px 13px; border-bottom: 1px solid #f1f4f8; color: #475467; font-size: 12px; vertical-align: middle; }
.member-table tr:last-child td { border-bottom: 0; }
.member-table tr:hover { background: #f8fbff; }
.member-name { display: flex; align-items: center; gap: 10px; font-weight: 600; color: #1f2937; }
.member-name .avatar { width: 30px; height: 30px; border-radius: 50%; background: #eef6ff; color: #175cd3; display: grid; place-items: center; font-size: 12px; font-weight: 600; flex: none; }
.member-table .sub { color: #98a2b3; font-size: 11px; font-weight: 400; margin-top: 2px; }
.member-table .chip { display: inline-flex; align-items: center; border-radius: 999px; padding: 3px 8px; font-size: 11px; background: #f2f4f7; color: #475467; margin-right: 3px; }
.member-table .chip.green { color: #067647; background: #ecfdf3; }
.member-table .chip.red { color: #b42318; background: #fef3f2; }
.member-table .chip.amber { color: #b54708; background: #fffaeb; }
.member-table .chip.blue { color: #175cd3; background: #eef6ff; }
.member-table .row-actions { display: flex; gap: 2px; justify-content: flex-end; }
.member-table .btn.sm { padding: 5px 8px; font-size: 11px; }
.member-empty { padding: 40px; text-align: center; color: #98a2b3; font-size: 12px; }
.member-foot { padding: 10px 18px 14px; color: #98a2b3; font-size: 11px; }
