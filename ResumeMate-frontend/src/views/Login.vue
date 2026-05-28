<template>
  <section class="login-page">
    <div class="login-card">
      <aside class="login-brand">
        <div class="login-brand-mark">
          <img src="@/assets/logo.png" class="logo-img" alt="logo" draggable="false" />
        </div>
        <p class="login-kicker">AI CAREER PLATFORM</p>
        <h1>智能简历生成<br />与岗位匹配分析系统</h1>
        <p class="login-desc">让 AI 帮你生成更匹配岗位的简历。精准分析，智能优化，助你脱颖而出。</p>
        <div class="login-meter glass-panel">
          <div class="login-meter-head">
            <span>匹配度分析</span>
            <strong>98%</strong>
          </div>
          <div class="meter-track"><span style="width: 98%"></span></div>
          <div class="login-meter-tags">
            <span>技能对齐</span>
            <span>经验匹配</span>
          </div>
        </div>
      </aside>

      <main class="login-form-panel">
        <div class="login-form">
          <div class="login-tabs">
            <button class="login-tab" :class="{ active: loginMode === 'pwd' }" @click="loginMode = 'pwd'">密码登录</button>
            <button class="login-tab" :class="{ active: loginMode === 'sms' }" @click="loginMode = 'sms'">验证码登录</button>
          </div>
          
          <form v-if="loginMode === 'pwd'" class="form-body" @submit.prevent="submitLogin">
            <label class="form-label">手机号 / 账号</label>
            <div class="input-with-icon">
              <input v-model.trim="username" autocomplete="username" placeholder="默认账号：admin" />
            </div>
            <label class="form-label">密码</label>
            <div class="input-with-icon">
              <input v-model="password" autocomplete="current-password" type="password" placeholder="默认密码：123456" />
            </div>
            <p v-if="loginError" class="login-error">{{ loginError }}</p>
            <button class="primary-button block" type="submit" :disabled="loggingIn">
              {{ loggingIn ? '登录中...' : '登 录' }}
            </button>
          </form>
          <div v-else class="form-body login-mode-placeholder">
            验证码登录暂未接入，请使用账号密码登录。
          </div>
        </div>
      </main>
    </div>
  </section>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { setAuthSession } from '../auth'

const loginMode = ref('pwd')
const username = ref('')
const password = ref('')
const loggingIn = ref(false)
const loginError = ref('')
const router = useRouter()
const route = useRoute()

const submitLogin = async () => {
  if (!username.value || !password.value) {
    loginError.value = '请输入账号和密码'
    return
  }
  try {
    loggingIn.value = true
    loginError.value = ''
    const session = await api.login({
      username: username.value,
      password: password.value,
    })
    setAuthSession(session)
    router.replace(route.query.redirect || '/dashboard')
  } catch (error) {
    loginError.value = '账号或密码错误'
    console.warn('Login failed', error)
  } finally {
    loggingIn.value = false
  }
}
</script>
