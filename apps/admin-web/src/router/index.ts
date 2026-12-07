import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/workbench' },
    {
      path: '/workbench',
      name: 'workbench',
      component: () => import('../features/workbench/WorkbenchView.vue'),
    },
    {
      path: '/organization',
      name: 'organization',
      component: () => import('../features/organization/OrganizationView.vue'),
    },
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
      path: '/skills',
      name: 'skills',
      component: () => import('../features/skills/SkillReviewView.vue'),
    },
    {
      path: '/monitoring',
      name: 'monitoring',
      component: () => import('../features/monitoring/MonitoringView.vue'),
    },
    {
      path: '/rag-settings',
      name: 'rag-settings',
      component: () => import('../features/settings/RagSettingsView.vue'),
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
    return { name: 'workbench' }
  }
  return true
})

export default router
