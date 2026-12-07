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
  <div class="login-page">
    <form class="login-card" @submit.prevent="submit">
      <div class="brand-row">
        <div class="brand-mark">D</div>
        <div>
          <div class="brand-title">Deepersonal Console</div>
          <div class="brand-sub">企业级 Personal Agent 管理后台</div>
        </div>
      </div>

      <div v-if="error" class="login-error">{{ error }}</div>

      <label class="field">
        <span class="field-label">账号</span>
        <span class="input-wrap">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" aria-hidden="true"><circle cx="12" cy="8" r="3.4" stroke="currentColor" stroke-width="1.6"/><path d="M5.5 19c.8-3.3 3-5 6.5-5s5.7 1.7 6.5 5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/></svg>
          <input v-model="login" autocomplete="username" :disabled="loading" placeholder="请输入账号" />
        </span>
      </label>

      <label class="field">
        <span class="field-label">密码</span>
        <span class="input-wrap">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" aria-hidden="true"><rect x="5" y="10" width="14" height="10" rx="2" stroke="currentColor" stroke-width="1.6"/><path d="M8 10V7.5a4 4 0 0 1 8 0V10" stroke="currentColor" stroke-width="1.6"/><circle cx="12" cy="15" r="1.4" fill="currentColor"/></svg>
          <input v-model="password" type="password" autocomplete="current-password" :disabled="loading" placeholder="请输入密码" />
        </span>
      </label>

      <button class="login-submit" type="submit" :disabled="loading">
        {{ loading ? '登录中…' : '登录' }}
      </button>
    </form>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: #f5f7fb;
}
.login-card {
  width: min(440px, 100%);
  padding: 32px;
  border: 1px solid #e6ebf2;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 18px 50px rgba(16, 24, 40, 0.08);
}
.brand-row { display: flex; align-items: center; gap: 12px; margin-bottom: 26px; }
.brand-mark { width: 42px; height: 42px; border-radius: 10px; display: grid; place-items: center; color: #fff; font-size: 22px; font-weight: 700; background: linear-gradient(145deg, #1677ff, #0b4fd6); }
.brand-title { color: #1f2937; font-size: 20px; font-weight: 600; line-height: 1.3; }
.brand-sub { color: #667085; font-size: 12px; margin-top: 2px; }
.login-error { margin-bottom: 16px; padding: 9px 12px; border: 1px solid #fecdca; border-radius: 7px; background: #fef3f2; color: #b42318; font-size: 12px; }
.field { display: block; margin-bottom: 16px; }
.field-label { display: block; margin-bottom: 7px; color: #344054; font-size: 12px; }
.input-wrap { display: flex; align-items: center; gap: 10px; height: 44px; padding: 0 12px; border: 1px solid #dfe5ee; border-radius: 8px; background: #fff; color: #98a2b3; transition: border-color .15s, box-shadow .15s; }
.input-wrap:focus-within { border-color: #1677ff; box-shadow: 0 0 0 3px #eef6ff; }
.input-wrap input { flex: 1; min-width: 0; height: 100%; border: 0; outline: none; background: transparent; color: #1f2937; font: inherit; font-size: 14px; }
.input-wrap input::placeholder { color: #98a2b3; }
.login-submit { width: 100%; height: 44px; margin-top: 8px; border: 1px solid #1677ff; border-radius: 8px; background: #1677ff; color: #fff; font: inherit; font-size: 14px; font-weight: 500; cursor: pointer; }
.login-submit:hover { background: #0e66df; }
.login-submit:disabled { opacity: .65; cursor: default; }
</style>
