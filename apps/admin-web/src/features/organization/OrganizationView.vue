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
import ActionMenu from '../../components/ActionMenu.vue'
import ColumnResizer from '../../components/ColumnResizer.vue'
import RefreshButton from '../../components/RefreshButton.vue'
import type { RowAction } from '../../components/rowActions'
import { useColumnWidths } from '../../composables/useColumnWidths'

interface FlatDepartment {
  node: DepartmentNode
  depth: number
  hasChildren: boolean
}

const { widths: memberWidths, startResize: resizeMemberColumn, nudge: nudgeMemberColumn } = useColumnWidths('admin.org.members.columns', [
  { key: 'displayName', min: 160 },
  { key: 'status', min: 80 },
  { key: 'roles', min: 72 },
  { key: 'departmentId', min: 120 },
  { key: 'createdAt', min: 140 },
  { key: 'actions', min: 96 },
])
const memberHeaders = computed(() => [
  { title: '成员', key: 'displayName', minWidth: 180, width: memberWidths.displayName },
  { title: '操作', key: 'actions', sortable: false, width: memberWidths.actions },
  { title: '状态', key: 'status', width: memberWidths.status },
  { title: '角色', key: 'roles', width: memberWidths.roles },
  { title: '所属部门', key: 'departmentId', minWidth: 160, width: memberWidths.departmentId },
  { title: '创建时间', key: 'createdAt', width: memberWidths.createdAt },
])

const tree = ref<DepartmentNode[]>([])
const selectedId = ref('')
const expanded = ref<Set<string>>(new Set())
const users = ref<UserSummary[]>([])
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
  departmentForm.parentId = parentId !== undefined
    ? parentId
    : (node !== null ? node.parentId : null)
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

function memberActions(user: UserSummary): RowAction[] {
  if (user.status === 'DELETED') return [{ key: 'restore', label: '恢复', tone: 'ok' }]
  return [
    { key: 'edit', label: '编辑' },
    { key: 'department', label: '分配部门' },
    { key: 'delete', label: '删除', tone: 'danger' },
  ]
}

function onMemberAction(user: UserSummary, key: string): void {
  if (key === 'delete') askDeleteUser(user)
  else if (key === 'restore') askRestoreUser(user)
  else void openUserDialog(user)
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
        <RefreshButton :loading="loadingTree" @refresh="loadTree" />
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
        <v-card variant="outlined" class="org-card">
          <v-card-title class="d-flex align-center">
            <div>
              <div class="text-caption text-medium-emphasis">
                {{ selected ? `${departmentPath(selected.id)} · 共 ${users.length} 人${includeSub ? '（含子部门）' : ''}` : '请选择部门' }}
              </div>
            </div>
            <v-spacer />
            <div class="d-flex ga-2">
              <button class="btn" type="button" :disabled="!selected" @click="openAddMembers">＋ 添加成员</button>
              <button class="btn primary" type="button" :disabled="!selected" @click="openUserDialog(null)">＋ 新建用户</button>
            </div>
          </v-card-title>
          <v-card-text>
            <div class="member-toolbar">
              <label class="search"><input v-model="search" placeholder="搜索账号或显示名" @keyup.enter="loadUsers" /></label>
              <select v-model="status" class="select" @change="loadUsers">
                <option :value="null">全部状态</option>
                <option value="ACTIVE">启用</option>
                <option value="DISABLED">禁用</option>
              </select>
              <label class="check"><input v-model="includeSub" type="checkbox" @change="loadUsers" /> 包含子部门</label>
              <label class="check"><input v-model="includeDeleted" type="checkbox" @change="loadUsers" /> 显示已删除</label>
              <span class="grow" />
              <button class="btn sm" type="button" @click="loadUsers">搜索</button>
            </div>

            <v-alert v-if="!loadingUsers && !users.length" type="info" variant="tonal" class="mb-4">
              {{ includeDeleted ? '没有匹配的用户。' : '该部门暂无成员，可以添加已有成员或新建用户。' }}
            </v-alert>

            <v-data-table
              :headers="memberHeaders"
              :items="users"
              :loading="loadingUsers"
              item-value="id"
              density="compact"
            >
              <template #header.displayName>
                <span class="thCell">成员<ColumnResizer column="displayName" label="成员" @start="resizeMemberColumn" @nudge="nudgeMemberColumn" /></span>
              </template>
              <template #header.actions>
                <span class="thCell">操作<ColumnResizer column="actions" label="操作" @start="resizeMemberColumn" @nudge="nudgeMemberColumn" /></span>
              </template>
              <template #header.status>
                <span class="thCell">状态<ColumnResizer column="status" label="状态" @start="resizeMemberColumn" @nudge="nudgeMemberColumn" /></span>
              </template>
              <template #header.roles>
                <span class="thCell">角色<ColumnResizer column="roles" label="角色" @start="resizeMemberColumn" @nudge="nudgeMemberColumn" /></span>
              </template>
              <template #header.departmentId>
                <span class="thCell">所属部门<ColumnResizer column="departmentId" label="所属部门" @start="resizeMemberColumn" @nudge="nudgeMemberColumn" /></span>
              </template>
              <template #[`item.displayName`]="{ item }">
                <div class="d-flex align-center ga-2 py-1">
                  <v-avatar size="28" color="blue-lighten-5" class="text-primary text-caption">{{ item.displayName.slice(0, 1) }}</v-avatar>
                  <div>
                    <div class="text-body-2">{{ item.displayName }}</div>
                    <div class="text-caption text-medium-emphasis">{{ item.login }}</div>
                  </div>
                </div>
              </template>
              <template #[`item.status`]="{ item }">
                <v-chip :color="statusColor(item.status)" size="x-small" variant="tonal">{{ statusText(item.status) }}</v-chip>
              </template>
              <template #[`item.roles`]="{ item }">
                <span class="text-body-2">{{ item.status === 'DELETED' ? '—' : '用户' }}</span>
              </template>
              <template #[`item.departmentId`]="{ item }">
                <span class="text-body-2">{{ item.departmentId ? departmentPath(item.departmentId) : '—' }}</span>
              </template>
              <template #[`item.createdAt`]="{ item }">
                <span class="text-body-2 nowrap">{{ formatDate(item.createdAt) }}</span>
              </template>
              <template #[`item.actions`]="{ item }">
                <ActionMenu :actions="memberActions(item)" :inline="1" @select="key => onMemberAction(item, key)" />
              </template>
            </v-data-table>
            <div class="text-caption text-medium-emphasis mt-2">共 {{ users.length }} 条 · {{ includeSub ? '当前部门及子部门' : '当前部门直属成员' }}</div>
            <div v-if="disabledUsers.length" class="text-caption text-medium-emphasis mt-1">含 {{ disabledUsers.length }} 个已删除用户</div>
          </v-card-text>
        </v-card>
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
          <v-text-field v-model="userForm.login" label="登录账号" variant="outlined" density="comfortable" class="mb-3" name="new-user-login" autocomplete="off" :disabled="!!editingUser" />
          <v-text-field v-model="userForm.displayName" label="显示名称" variant="outlined" density="comfortable" class="mb-3" name="new-user-display-name" autocomplete="off" />
          <v-text-field v-if="!editingUser" v-model="userForm.password" label="初始密码" type="password" variant="outlined" density="comfortable" class="mb-3" hint="至少 8 位" name="new-user-password" autocomplete="new-password" />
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
.org-page { color: var(--adm-text); }
.org-card { border-radius: var(--adm-radius-xl) !important; border: 1px solid var(--adm-border) !important; box-shadow: none !important; }
.org-tree { max-height: 620px; overflow-y: auto; }
.org-page :deep(.v-card-title) { font-size: var(--adm-font-body); font-weight: var(--adm-weight-strong); color: var(--adm-text); }
.org-page :deep(.v-data-table) { background: var(--adm-surface); }
.org-page :deep(.v-data-table th) { background: var(--adm-surface-head); color: var(--adm-text-secondary); font-size: var(--adm-font-sub); font-weight: var(--adm-weight-strong); white-space: nowrap; position: relative; }
.org-page :deep(.v-data-table td) { border-bottom: 1px solid var(--adm-divider); font-size: var(--adm-font-cell); vertical-align: middle; }
.org-page :deep(.v-data-table tbody tr:hover) { background: var(--adm-surface-hover); }
.nowrap { white-space: nowrap; }
.thCell { position: relative; display: flex; align-items: center; width: 100%; }
.org-page :deep(.v-data-table .row-actions) { justify-content: flex-start; }
.org-page :deep(.v-data-table-footer) { display: none; }
.org-page :deep(.v-btn) { text-transform: none; letter-spacing: 0; }
.org-page :deep(.v-field) { border-radius: var(--adm-radius-sm); }
.member-toolbar { display: flex; gap: var(--adm-space-12); align-items: center; padding: var(--adm-space-14) var(--adm-space-16) var(--adm-space-10); flex-wrap: wrap; }
.member-toolbar .check { display: inline-flex; align-items: center; gap: 7px; color: var(--adm-text-label); font-size: var(--adm-font-sub); white-space: nowrap; }
.member-toolbar .check input { width: 15px; height: 15px; accent-color: var(--adm-primary); }
@media (max-width: 760px) {
  .page-head { flex-wrap: wrap; }
  .head-actions { width: 100%; margin-left: 0; }
}
</style>
