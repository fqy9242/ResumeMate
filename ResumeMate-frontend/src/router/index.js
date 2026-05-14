import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', component: () => import('../views/Login.vue') },
  {
    path: '/',
    component: () => import('../views/Layout.vue'),
    children: [
      { path: 'dashboard', component: () => import('../views/Dashboard.vue') },
      { path: 'personal', component: () => import('../views/Personal.vue') },
      { path: 'projects', component: () => import('../views/Projects.vue') },
      { path: 'skills', component: () => import('../views/Skills.vue') },
      { path: 'jd', component: () => import('../views/Jd.vue') },
      { path: 'generate', component: () => import('../views/Generate.vue') },
      { path: 'match', component: () => import('../views/Match.vue') },
      { path: 'optimize', component: () => import('../views/Optimize.vue') },
      { path: 'preview', component: () => import('../views/Preview.vue') },
      { path: 'history', component: () => import('../views/History.vue') },
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
