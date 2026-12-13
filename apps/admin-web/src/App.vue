<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from './stores/auth'
import ConfirmDialog from './components/ConfirmDialog.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const isLogin = computed(() => route.name === 'login')

const nav = [
  { title: '工作台', path: '/workbench', icon: 'mdi-view-dashboard-outline' },
  { title: '组织管理', path: '/organization', icon: 'mdi-sitemap-outline' },
  { title: '人员管理', path: '/users', icon: 'mdi-account-group-outline' },
  { title: '模型管理', path: '/models', icon: 'mdi-robot-outline' },
  { title: '知识库设置', path: '/rag-settings', icon: 'mdi-database-cog-outline' },
  { title: 'SKILL 审核', path: '/skills', icon: 'mdi-shield-check-outline' },
  { title: '监控', path: '/monitoring', icon: 'mdi-chart-line' },
]
const titleOf: Record<string, string> = Object.fromEntries(nav.map(item => [item.path, item.title]))
interface PageTab { path: string; title: string }
const tabs = ref<PageTab[]>([])
const activePath = computed(() => route.path)

function rememberRoute(): void {
  if (route.name === 'login' || !titleOf[route.path]) return
  if (!tabs.value.some(tab => tab.path === route.path)) {
    tabs.value.push({ path: route.path, title: titleOf[route.path] })
  }
}
watch(() => route.fullPath, rememberRoute, { immediate: true })
function closeTab(tab: PageTab): void {
  const index = tabs.value.findIndex(item => item.path === tab.path)
  if (index < 0) return
  tabs.value.splice(index, 1)
  if (activePath.value === tab.path) {
    const next = tabs.value[Math.max(0, index - 1)]
    void router.push(next?.path ?? '/workbench')
  }
}

async function signOut() {
  tabs.value = []
  await auth.logout()
  await router.replace('/login')
}
</script>

<template>
  <router-view v-if="isLogin" />

  <v-app v-else class="admin-app">
    <v-navigation-drawer width="248" class="admin-drawer">
      <div class="admin-brand">
        <div class="admin-brand-mark">D</div>
        <div>
          <div class="admin-brand-name">Deepersonal</div>
          <div class="admin-brand-sub">ADMIN CONSOLE</div>
        </div>
      </div>
      <v-list density="compact" nav class="admin-nav">
        <v-list-item
          v-for="item in nav"
          :key="item.path"
          :to="item.path"
          :prepend-icon="item.icon"
          :title="item.title"
        />
      </v-list>
      <template #append>
        <div class="admin-user">
          <v-avatar size="28" color="blue-lighten-5" class="text-primary text-caption">{{ (auth.user?.login ?? 'A').slice(0, 1).toUpperCase() }}</v-avatar>
          <span>{{ auth.user?.login ?? 'Account' }}</span>
        </div>
      </template>
    </v-navigation-drawer>

    <v-app-bar flat height="64" class="admin-topbar">
      <v-spacer />
      <v-menu>
        <template #activator="{ props }">
          <v-btn v-bind="props" variant="text" prepend-icon="mdi-account-circle-outline">
            {{ auth.user?.login ?? 'Account' }}
          </v-btn>
        </template>
        <v-list density="compact">
          <v-list-item :title="auth.user?.login ?? 'Account'" />
          <v-divider />
          <v-list-item title="退出登录" prepend-icon="mdi-logout" @click="signOut" />
        </v-list>
      </v-menu>
    </v-app-bar>

    <v-main class="admin-main">
      <div v-if="tabs.length" class="page-tabs">
        <button
          v-for="tab in tabs"
          :key="tab.path"
          type="button"
          class="page-tab"
          :class="{ active: tab.path === activePath }"
          @click="router.push(tab.path)"
        >
          <span>{{ tab.title }}</span>
          <span class="page-tab-close" role="button" aria-label="关闭页面" @click.stop="closeTab(tab)">×</span>
        </button>
      </div>
      <div v-if="tabs.length" class="page-tabs-gap" aria-hidden="true" />
      <v-container class="pa-6" max-width="1600">
        <router-view v-slot="{ Component }">
          <keep-alive>
            <component :is="Component" />
          </keep-alive>
        </router-view>
      </v-container>
    </v-main>
    <ConfirmDialog />
  </v-app>
</template>

<style scoped>
.admin-app { background: var(--adm-bg); }
.admin-drawer { background: var(--adm-surface) !important; border-right: 1px solid var(--adm-border); }
.admin-brand { display: flex; align-items: center; gap: var(--adm-space-10); padding: 22px 20px 24px; border-bottom: 1px solid var(--adm-divider); }
.admin-brand-mark { width: 38px; height: 38px; border-radius: var(--adm-radius-xl); display: grid; place-items: center; color: var(--adm-on-primary); font-size: 22px; font-weight: 700; background: linear-gradient(145deg, var(--adm-primary), var(--adm-primary-deep)); }
.admin-brand-name { color: var(--adm-text); font-size: var(--adm-font-drawer-title); font-weight: var(--adm-weight-strong); line-height: 1.2; }
.admin-brand-sub { margin-top: 2px; color: var(--adm-text-muted); font-size: var(--adm-font-sub); letter-spacing: .1em; }
.admin-nav { padding: var(--adm-space-10); }
.admin-nav :deep(.v-list-item) { min-height: 46px; border-radius: var(--adm-radius-md); color: var(--adm-text-label); font-size: var(--adm-font-body); margin-bottom: 3px; }
.admin-nav :deep(.v-list-item:hover) { background: var(--adm-surface-fill); }
.admin-nav :deep(.v-list-item--active) { color: var(--adm-primary); background: var(--adm-primary-soft); font-weight: var(--adm-weight-medium); }
.admin-nav :deep(.v-list-item--active .v-icon) { color: var(--adm-primary); }
.admin-user { display: flex; align-items: center; gap: 9px; padding: 14px 18px; border-top: 1px solid var(--adm-divider); color: var(--adm-text-label); font-size: var(--adm-font-cell); }
.admin-topbar { background: var(--adm-surface) !important; border-bottom: 1px solid var(--adm-border); }
.admin-main { background: var(--adm-surface); }
.page-tabs { display: flex; align-items: stretch; gap: 4px; padding: 0 24px; background: var(--adm-surface); min-height: var(--adm-page-tabs-height); overflow-x: auto; }
.page-tabs-gap { height: var(--adm-space-10); background: var(--adm-bg); }
.page-tab { display: inline-flex; align-items: center; gap: 8px; border: 0; border-bottom: 2px solid transparent; background: transparent; color: var(--adm-text-secondary); padding: 10px 12px 9px; cursor: pointer; white-space: nowrap; font: inherit; font-size: var(--adm-font-cell); }
.page-tab:hover { color: var(--adm-primary-strong); background: var(--adm-surface-hover); }
.page-tab.active { color: var(--adm-primary); border-bottom-color: var(--adm-primary); font-weight: var(--adm-weight-medium); }
.page-tab:focus-visible, .page-tab-close:focus-visible { outline: 2px solid var(--adm-primary); outline-offset: -2px; }
.page-tab-close { color: var(--adm-text-muted); font-size: 15px; line-height: 1; padding: 1px 3px; border-radius: var(--adm-radius-xs); }
.page-tab-close:hover { color: var(--adm-danger); background: var(--adm-danger-soft); }
</style>

<style>
/* Shared admin controls: every management page uses the same radii and typography. */
.v-btn { border-radius: var(--adm-radius-sm) !important; text-transform: none !important; letter-spacing: 0 !important; font-weight: var(--adm-weight-body) !important; }
.v-btn--size-small { border-radius: var(--adm-radius-xs) !important; }
.v-card { border-radius: var(--adm-radius-xl) !important; }
.v-field { border-radius: var(--adm-radius-sm) !important; }
.v-data-table { background: var(--adm-surface); }
.v-data-table th { background: var(--adm-surface-head) !important; color: var(--adm-text-secondary) !important; font-size: var(--adm-font-sub) !important; font-weight: var(--adm-weight-strong) !important; }
.v-data-table td { font-size: var(--adm-font-cell); }
.v-data-table-footer { display: none !important; }
.v-tabs { --v-tabs-height: 42px; }
.v-tab { text-transform: none !important; letter-spacing: 0 !important; font-size: var(--adm-font-cell) !important; }
.v-dialog .v-card { border-radius: var(--adm-radius-dialog) !important; }
</style>
