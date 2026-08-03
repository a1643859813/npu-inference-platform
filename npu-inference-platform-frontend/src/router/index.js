import { createRouter, createWebHistory } from 'vue-router'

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
      { path: 'users', name: 'Users', component: () => import('@/views/UserManagement.vue') },
      { path: 'redis', name: 'Redis', component: () => import('@/views/RedisTest.vue') }
    ]
  }
]

const router = createRouter({ history: createWebHistory(), routes })

router.beforeEach((to, from, next) => {
  if (to.meta.noAuth) return next()
  if (!localStorage.getItem('token')) return next('/login')
  next()
})

export default router