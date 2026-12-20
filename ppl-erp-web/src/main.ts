import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import 'element-plus/dist/index.css'
import './style.css'
import App from './App.vue'
import { canAdmin, endInvalidSession, identity, refreshIdentity } from './auth'
import { ApiError, handleUnauthorized, request } from './api/http'
import { businessGroups, canReadSetting, partnerLegacyRoutes, settingsGroups } from './settings'

const businessRoutes = businessGroups.flatMap(({ routes }) => routes)
const settingsRoutes = settingsGroups.flatMap(({ routes }) => routes)

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', meta: { title: '登录' }, component: () => import('./views/Login.vue') },
    {
      path: '/change-password', name: 'change-password', meta: { title: '修改初始密码' },
      component: () => import('./views/ChangePassword.vue'),
    },
    { path: '/', name: 'home', meta: { title: '工作台' }, component: () => import('./views/WorkspaceHome.vue') },
    ...businessRoutes,
    ...settingsRoutes,
    ...partnerLegacyRoutes,
    {
      path: '/security',
      meta: { title: '权限配置', category: '系统管理', admin: true },
      component: () => import('./views/security/SecuritySettings.vue'),
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach(async (to) => {
  const session = await refreshIdentity().catch(() => null)
  if (!session) return to.name === 'login' ? true : { name: 'login', query: { redirect: to.fullPath } }
  if (session.passwordChangeRequired) return to.name === 'change-password' ? true : { name: 'change-password' }
  if (to.name === 'login' || to.name === 'change-password') return { name: 'home' }
  if ((to.meta.admin && !canAdmin()) || !canReadSetting(to.meta.permission)) {
    return { name: 'home' }
  }
  if (to.name === 'home') {
    const firstModule = [...businessRoutes, ...settingsRoutes].find(({ meta }) => meta.permission && canReadSetting(meta.permission))
    if (firstModule) return firstModule.path
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · PPL ERP` : 'PPL ERP'
})

function onUnauthorized(error: ApiError) {
  endInvalidSession(error)
  const route = router.currentRoute.value
  if (route.name !== 'login') {
    void router.replace({ name: 'login', query: { redirect: route.fullPath } })
  }
}

handleUnauthorized(onUnauthorized)

let checkingSession = false
async function checkSession() {
  const current = identity.value
  if (!current || checkingSession || document.visibilityState !== 'visible') return
  checkingSession = true
  try {
    await request<void>('/api/auth/session-status', { cache: 'no-store', signal: AbortSignal.timeout(8000) }, false)
  } catch (error) {
    if (error instanceof ApiError && error.status === 401 && identity.value === current) {
      onUnauthorized(error)
    }
  } finally {
    checkingSession = false
  }
}

window.setInterval(checkSession, 10_000)
window.addEventListener('focus', checkSession)
document.addEventListener('visibilitychange', checkSession)

createApp(App).use(router).mount('#app')
