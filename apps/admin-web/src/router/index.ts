import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/models' },
    {
      path: '/login',
      name: 'login',
      component: () => import('../features/auth/LoginView.vue'),
    },
    {
      path: '/models',
      name: 'models',
      component: () => import('../features/models/ModelListView.vue'),
    },
    {
      path: '/users',
      name: 'users',
      component: () => import('../features/users/UserListView.vue'),
    },
    {
      path: '/monitoring',
      name: 'monitoring',
      component: () => import('../features/monitoring/MonitoringView.vue'),
    },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (!auth.ready) {
    await auth.load()
  }
  if (to.name !== 'login' && !auth.authenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'login' && auth.authenticated) {
    return { name: 'models' }
  }
  return true
})

export default router
