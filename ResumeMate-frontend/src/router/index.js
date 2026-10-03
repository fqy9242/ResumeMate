import { createRouter, createWebHistory } from 'vue-router'
import { isAuthenticated } from '../auth'

const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', component: () => import('../views/Login.vue') },
  { path: '/share/resumes/:id', component: () => import('../views/PublicResume.vue') },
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
      { path: 'resumes', component: () => import('../views/ResumeDocuments.vue') },
      { path: 'community', component: () => import('../views/Community.vue') },
      { path: 'community/:id', component: () => import('../views/CommunityDetail.vue') },
      { path: 'match', component: () => import('../views/Match.vue') },
      { path: 'optimize', component: () => import('../views/Optimize.vue') },
      { path: 'preview', component: () => import('../views/Preview.vue') },
      { path: 'history', component: () => import('../views/History.vue') },
      { path: 'points', redirect: '/personal?tab=points' },
      { path: 'settings', component: () => import('../views/Settings.vue') },
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  if (to.path === '/login') {
    return isAuthenticated() ? '/dashboard' : true
  }
  if (to.path.startsWith('/share/resumes/')) {
    return true
  }
  if (!isAuthenticated()) {
    return {
      path: '/login',
      query: { redirect: to.fullPath },
    }
  }
  return true
})

export default router
