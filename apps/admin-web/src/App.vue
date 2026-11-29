<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const isLogin = computed(() => route.name === 'login')

const nav = [
  { title: '模型管理', path: '/models', icon: 'mdi-robot-outline' },
  { title: '人员管理', path: '/users', icon: 'mdi-account-group-outline' },
  { title: '监控', path: '/monitoring', icon: 'mdi-chart-line' },
]

async function signOut() {
  await auth.logout()
  await router.replace('/login')
}
</script>

<template>
  <router-view v-if="isLogin" />

  <v-app v-else>
    <v-navigation-drawer width="240">
      <div class="brand px-4 py-4 text-h6 font-weight-medium">Deepersonal</div>
      <v-list density="compact" nav>
        <v-list-item
          v-for="item in nav"
          :key="item.path"
          :to="item.path"
          :prepend-icon="item.icon"
          :title="item.title"
        />
      </v-list>
    </v-navigation-drawer>

    <v-app-bar flat height="56">
      <v-app-bar-nav-icon />
      <v-app-bar-title>Enterprise Console</v-app-bar-title>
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

    <v-main>
      <v-container class="pa-6" max-width="1600">
        <router-view />
      </v-container>
    </v-main>
  </v-app>
</template>

<style scoped>
.brand {
  border-bottom: 0.5px solid rgb(var(--v-theme-outline));
}
</style>
