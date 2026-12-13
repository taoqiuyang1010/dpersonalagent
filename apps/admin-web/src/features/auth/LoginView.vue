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
    <div class="login-shell">
      <aside class="login-brand">
        <div class="brand-lockup">
          <div class="brand-mark">D</div>
          <div>
            <div class="brand-name">Deepersonal</div>
            <div class="brand-caption">CONSOLE</div>
          </div>
        </div>
        <div class="brand-message">
          <h1>让知识、技能与数字员工<br />协同工作</h1>
          <p>统一管理组织知识、SKILL、数字员工和会话数据</p>
        </div>
        <div class="brand-dots" aria-hidden="true"><i /><i /><i /></div>
      </aside>

      <section class="login-form">
        <div class="form-inner">
          <h2>欢迎回来</h2>
          <p class="form-hint">登录企业管理后台</p>

          <div v-if="error" class="login-error">{{ error }}</div>

          <form @submit.prevent="submit">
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

          <p class="form-footer">苏州诺玛智能科技有限公司</p>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background-color: var(--adm-bg);
  background-image:
    radial-gradient(circle at 18% 12%, rgba(22, 119, 255, 0.07), transparent 42%),
    radial-gradient(circle at 82% 88%, rgba(22, 119, 255, 0.05), transparent 40%),
    linear-gradient(rgba(148, 163, 184, 0.08) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.08) 1px, transparent 1px);
  background-size: auto, auto, 32px 32px, 32px 32px;
}
.login-shell {
  width: min(960px, 100%);
  min-height: 560px;
  display: flex;
  overflow: hidden;
  border: 1px solid var(--adm-border);
  border-radius: var(--adm-radius-dialog);
  background: var(--adm-surface);
  box-shadow: var(--adm-shadow-popover);
}
.login-brand {
  width: 44%;
  display: flex;
  flex-direction: column;
  padding: 32px 30px;
  color: var(--adm-on-primary);
  background: linear-gradient(155deg, var(--adm-primary-deep) 0%, var(--adm-primary) 58%, var(--adm-primary-light) 100%);
}
.brand-lockup { display: flex; align-items: center; gap: 11px; }
.brand-mark { width: 40px; height: 40px; border-radius: var(--adm-radius-xl); display: grid; place-items: center; font-size: 21px; font-weight: 700; background: rgba(255, 255, 255, 0.18); border: 1px solid rgba(255, 255, 255, 0.3); }
.brand-name { font-size: 19px; font-weight: var(--adm-weight-strong); line-height: 1.2; }
.brand-caption { margin-top: 2px; font-size: var(--adm-font-sub); letter-spacing: 0.14em; color: var(--adm-primary-soft); }
.brand-message { margin-top: 74px; }
.brand-message h1 { margin: 0 0 12px; font-size: 29px; line-height: 1.35; font-weight: var(--adm-weight-strong); }
.brand-message p { margin: 0; max-width: 290px; color: var(--adm-primary-soft); font-size: var(--adm-font-sub); line-height: 1.85; }
.brand-dots { display: flex; gap: 6px; margin-top: auto; }
.brand-dots i { width: 5px; height: 5px; border-radius: 50%; background: rgba(255, 255, 255, 0.45); }
.login-form { flex: 1; display: flex; align-items: center; justify-content: center; padding: 40px 44px; background: var(--adm-surface); }
.form-inner { width: 100%; max-width: 320px; }
.form-inner h2 { margin: 0 0 4px; color: var(--adm-text); font-size: 24px; font-weight: var(--adm-weight-strong); }
.form-hint { margin: 0 0 24px; color: var(--adm-text-muted); font-size: var(--adm-font-sub); }
.login-error { margin-bottom: 14px; padding: 9px 12px; border: 1px solid var(--adm-danger-line); border-radius: var(--adm-radius-sm); background: var(--adm-danger-soft); color: var(--adm-danger); font-size: var(--adm-font-sub); }
.field { display: block; margin-bottom: 15px; }
.field-label { display: block; margin-bottom: 7px; color: var(--adm-text-label); font-size: var(--adm-font-sub); }
.input-wrap { display: flex; align-items: center; gap: 10px; height: 44px; padding: 0 12px; border: 1px solid var(--adm-border); border-radius: var(--adm-radius-md); background: var(--adm-surface); color: var(--adm-text-muted); transition: border-color .15s, box-shadow .15s; }
.input-wrap:focus-within { border-color: var(--adm-primary); box-shadow: 0 0 0 3px var(--adm-primary-soft); }
.input-wrap input { flex: 1; min-width: 0; height: 100%; border: 0; outline: none; background: transparent; color: var(--adm-text); font: inherit; font-size: var(--adm-font-body); }
.input-wrap input::placeholder { color: var(--adm-text-muted); }
.login-submit { width: 100%; height: 44px; margin-top: 8px; border: 1px solid var(--adm-primary); border-radius: var(--adm-radius-md); background: var(--adm-primary); color: var(--adm-on-primary); font: inherit; font-size: var(--adm-font-body); font-weight: var(--adm-weight-medium); cursor: pointer; }
.login-submit:hover { background: var(--adm-primary-deep); }
.login-submit:focus-visible { outline: 2px solid var(--adm-primary); outline-offset: 2px; }
.login-submit:disabled { opacity: .45; cursor: default; }
.form-footer { margin: 18px 0 0; color: var(--adm-text-muted); font-size: var(--adm-font-sub); text-align: center; }
@media (max-width: 760px) {
  .login-shell { min-height: 0; }
  .login-brand { display: none; }
  .login-form { padding: 32px 24px; }
}
</style>
