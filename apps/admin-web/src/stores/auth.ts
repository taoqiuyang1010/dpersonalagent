import { defineStore } from 'pinia'
import { fetchSession, login as apiLogin, logout as apiLogout } from '../api/auth'
import { setAccessToken } from '../api/client'
import type { AdminUser } from '../api/types'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null as AdminUser | null,
    ready: false,
  }),
  getters: {
    authenticated: (state) => state.user !== null,
  },
  actions: {
    async load() {
      try {
        this.user = await fetchSession()
      } catch {
        setAccessToken(null)
        this.user = null
      } finally {
        this.ready = true
      }
    },
    async login(loginName: string, password: string) {
      const data = await apiLogin(loginName, password)
      setAccessToken(data.accessToken)
      this.user = data.user
      this.ready = true
    },
    async logout() {
      try {
        await apiLogout()
      } finally {
        setAccessToken(null)
        this.user = null
      }
    },
  },
})
