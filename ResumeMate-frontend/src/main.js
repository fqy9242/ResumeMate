import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import { AUTH_EXPIRED_EVENT } from './auth'
import '@/styles/styles.css'

const app = createApp(App)
app.use(router)

let authRedirectPromise = null
window.addEventListener(AUTH_EXPIRED_EVENT, () => {
  if (router.currentRoute.value.path === '/login' || authRedirectPromise) {
    return
  }
  const redirect = router.currentRoute.value.fullPath
  authRedirectPromise = router.replace({
    path: '/login',
    query: redirect && redirect !== '/login' ? { redirect } : {},
  }).finally(() => {
    authRedirectPromise = null
  })
})

app.mount('#app')
