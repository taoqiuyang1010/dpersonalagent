<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const isLogin = computed(() => route.name === 'login')

const nav = [
  { title: '组织管理', path: '/organization', icon: 'mdi-sitemap-outline' },
  { title: '人员管理', path: '/users', icon: 'mdi-account-group-outline' },
  { title: '模型管理', path: '/models', icon: 'mdi-robot-outline' },
  { title: '知识库设置', path: '/rag-settings', icon: 'mdi-database-cog-outline' },
  { title: '监控', path: '/monitoring', icon: 'mdi-chart-line' },
]

async function signOut() {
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
      <v-app-bar-nav-icon />
      <v-app-bar-title class="text-body-1 font-weight-medium">Enterprise Console</v-app-bar-title>
      <v-spacer />
      <v-btn icon="mdi-theme-light-dark" variant="text" aria-label="切换主题" />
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
      <v-container class="pa-6" max-width="1600">
        <router-view />
      </v-container>
    </v-main>
  </v-app>
</template>

<style scoped>
.admin-app { background: #f5f7fb; }
.admin-drawer { background: #fff !important; border-right: 1px solid #e8edf3; }
.admin-brand { display: flex; align-items: center; gap: 10px; padding: 22px 20px 24px; border-bottom: 1px solid #f1f4f8; }
.admin-brand-mark { width: 38px; height: 38px; border-radius: 10px; display: grid; place-items: center; color: #fff; font-size: 22px; font-weight: 700; background: linear-gradient(145deg, #1677ff, #0b4fd6); }
.admin-brand-name { color: #1f2937; font-size: 20px; font-weight: 600; line-height: 1.2; }
.admin-brand-sub { margin-top: 2px; color: #98a2b3; font-size: 10px; letter-spacing: .1em; }
.admin-nav { padding: 10px 10px; }
.admin-nav :deep(.v-list-item) { min-height: 46px; border-radius: 8px; color: #4b5563; font-size: 15px; margin-bottom: 3px; }
.admin-nav :deep(.v-list-item:hover) { background: #f5f7fa; }
.admin-nav :deep(.v-list-item--active) { color: #1677ff; background: #eef6ff; font-weight: 500; }
.admin-nav :deep(.v-list-item--active .v-icon) { color: #1677ff; }
.admin-user { display: flex; align-items: center; gap: 9px; padding: 14px 18px; border-top: 1px solid #f1f4f8; color: #4b5563; font-size: 13px; }
.admin-topbar { background: #fff !important; border-bottom: 1px solid #e8edf3; }
.admin-main { background: #f5f7fb; }
</style>
