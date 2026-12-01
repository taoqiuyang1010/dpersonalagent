<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const login = ref('')
const password = ref('')
const error = ref('')
const loading = ref(false)

async function submit() {
  error.value = ''
  loading.value = true
  try {
    await auth.login(login.value, password.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/organization'
    await router.replace(redirect)
  } catch (cause) {
    const detail = (cause as { response?: { data?: { detail?: string } } }).response?.data?.detail
    error.value = detail ?? '登录失败，请检查账号或密码'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <v-container class="login-page" fluid>
    <v-card class="login-card pa-8" max-width="420" width="100%" elevation="0">
      <div class="text-h5 mb-1">Deepersonal Console</div>
      <div class="text-body-2 text-medium-emphasis mb-6">企业级 Personal Agent 管理后台</div>

      <v-alert v-if="error" type="error" variant="tonal" density="compact" class="mb-4">
        {{ error }}
      </v-alert>

      <v-form @submit.prevent="submit">
        <v-text-field
          v-model="login"
          label="账号"
          prepend-inner-icon="mdi-account-outline"
          autocomplete="username"
          :disabled="loading"
        />
        <v-text-field
          v-model="password"
          label="密码"
          type="password"
          prepend-inner-icon="mdi-lock-outline"
          autocomplete="current-password"
          :disabled="loading"
        />
        <v-btn type="submit" color="primary" block class="mt-2" :loading="loading">
          登录
        </v-btn>
      </v-form>
    </v-card>
  </v-container>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgb(var(--v-theme-background));
}

.login-card {
  border: 0.5px solid rgb(var(--v-theme-outline));
  border-radius: 20px !important;
}
</style>
