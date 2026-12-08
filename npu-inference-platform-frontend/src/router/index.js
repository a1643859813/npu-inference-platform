import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'

const routes = [
  { path: '/', redirect: '/dashboard' },
  { path: '/login', name: 'Login', component: () => import('@/views/Login.vue'), meta: { noAuth: true } },
  { path: '/register', name: 'Register', component: () => import('@/views/Register.vue'), meta: { noAuth: true } },
  {
    path: '/', component: () => import('@/views/Layout.vue'),
    children: [
      { path: 'dashboard', name: 'Dashboard', component: () => import('@/views/Dashboard.vue') },
      { path: 'ai-chat', name: 'AiChat', component: () => import('@/views/AiChat.vue') },
      { path: 'rag-chat', name: 'RagChat', component: () => import('@/views/RagChat.vue') },
      { path: 'knowledge', name: 'Knowledge', component: () => import('@/views/KnowledgeBase.vue') },
      { path: 'users', name: 'Users', component: () => import('@/views/UserManagement.vue'), meta: { roles: ['ADMIN', 'OPS'] } },
      { path: 'audit-logs', name: 'AuditLogs', component: () => import('@/views/AuditLogs.vue'), meta: { roles: ['ADMIN', 'OPS'] } },
      { path: 'models', name: 'ModelAssets', component: () => import('@/views/ModelAssets.vue') },
      { path: 'readiness', name: 'ReadinessWorkbench', component: () => import('@/views/ReadinessWorkbench.vue') },
      { path: 'tasks', name: 'TaskCenter', component: () => import('@/views/TaskCenter.vue') }
    ]
  }
]

const router = createRouter({ history: createWebHistory(), routes })

router.beforeEach((to, from, next) => {
  if (to.meta.noAuth) return next()
  if (!localStorage.getItem('token')) return next('/login')
  const role = (localStorage.getItem('userRole') || 'USER').toUpperCase()
  if (to.meta.roles && !to.meta.roles.includes(role)) {
    ElMessage.warning('权限不足，仅管理员或运维角色可访问')
    return next('/dashboard')
  }
  next()
})

export default router
