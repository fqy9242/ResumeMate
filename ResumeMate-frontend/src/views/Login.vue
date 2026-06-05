<template>
  <section class="login-page">
    <div class="login-card">
      <aside class="login-brand">
        <div class="login-brand-mark">
          <img src="@/assets/logo.png" class="logo-img" alt="logo" draggable="false" />
        </div>
        <p class="login-kicker">AI CAREER PLATFORM</p>
        <h1>ResumeMate<br /></h1>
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
          <div class="login-form-head">
            <h2>{{ authMode === 'login' ? '欢迎登录' : '创建账号' }}</h2>
            <p>{{ authMode === 'login' ? '登录后进入 ResumeMate 工作台。' : '注册后会自动进入系统。' }}</p>
          </div>
          <div class="login-tabs">
            <button type="button" class="login-tab" :class="{ active: authMode === 'login' }" @click="switchMode('login')">账号登录</button>
            <button type="button" class="login-tab" :class="{ active: authMode === 'register' }" @click="switchMode('register')">注册账号</button>
          </div>
          
          <form v-if="authMode === 'login'" class="auth-form" @submit.prevent="submitLogin">
            <label class="auth-field">
              <span class="form-label">账号</span>
              <div class="input-with-icon">
                <input v-model.trim="loginForm.username" autocomplete="username" placeholder="请输入已注册账号" />
              </div>
            </label>
            <label class="auth-field">
              <span class="form-label">密码</span>
              <div class="input-with-icon">
                <input v-model="loginForm.password" autocomplete="current-password" type="password" placeholder="请输入密码" />
              </div>
            </label>
            <p class="login-hint">没有账号请先注册；登录只校验数据库中的真实用户。</p>
            <p v-if="message" class="login-error" :class="{ success: !messageIsError }">{{ message }}</p>
            <button class="primary-button block login-submit" type="submit" :disabled="submitting">
              {{ submitting ? '登录中...' : '登 录' }}
            </button>
          </form>
          <form v-else class="auth-form" @submit.prevent="submitRegister">
            <label class="auth-field">
              <span class="form-label">账号</span>
              <div class="input-with-icon">
                <input v-model.trim="registerForm.username" autocomplete="username" placeholder="3-64 位账号、邮箱或手机号" />
              </div>
            </label>
            <label class="auth-field">
              <span class="form-label">密码</span>
              <div class="input-with-icon">
                <input v-model="registerForm.password" autocomplete="new-password" type="password" placeholder="至少 6 位密码" />
              </div>
            </label>
            <label class="auth-field">
              <span class="form-label">确认密码</span>
              <div class="input-with-icon">
                <input v-model="registerForm.confirmPassword" autocomplete="new-password" type="password" placeholder="再次输入密码" />
              </div>
            </label>
            <p v-if="message" class="login-error" :class="{ success: !messageIsError }">{{ message }}</p>
            <button class="primary-button block login-submit" type="submit" :disabled="submitting">
              {{ submitting ? '注册中...' : '注册并进入系统' }}
            </button>
          </form>
        </div>
      </main>
    </div>
  </section>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { setAuthSession } from '../auth'

const authMode = ref('login')
const loginForm = reactive({
  username: '',
  password: '',
})
const registerForm = reactive({
  username: '',
  password: '',
  confirmPassword: '',
})
const submitting = ref(false)
const message = ref('')
const messageIsError = ref(true)
const router = useRouter()

const switchMode = (mode) => {
  authMode.value = mode
  message.value = ''
  messageIsError.value = true
}

const submitLogin = async () => {
  if (!loginForm.username || !loginForm.password) {
    setMessage('请输入账号和密码', true)
    return
  }
  try {
    submitting.value = true
    setMessage('', true)
    const session = await api.login({
      username: loginForm.username,
      password: loginForm.password,
    })
    setAuthSession(session)
    router.replace('/dashboard')
  } catch (error) {
    setMessage('账号或密码错误', true)
    console.warn('Login failed', error)
  } finally {
    submitting.value = false
  }
}

const submitRegister = async () => {
  if (!registerForm.username || !registerForm.password || !registerForm.confirmPassword) {
    setMessage('请完整填写注册信息', true)
    return
  }
  if (registerForm.password !== registerForm.confirmPassword) {
    setMessage('两次输入的密码不一致', true)
    return
  }
  try {
    submitting.value = true
    setMessage('', true)
    const session = await api.register({
      username: registerForm.username,
      password: registerForm.password,
    })
    setAuthSession(session)
    router.replace('/dashboard')
  } catch (error) {
    setMessage(error.message || '注册失败，请换一个账号重试', true)
    console.warn('Register failed', error)
  } finally {
    submitting.value = false
  }
}

const setMessage = (value, isError) => {
  message.value = value
  messageIsError.value = isError
}
</script>

<style scoped>
.login-form {
  width: min(100%, 420px);
}

.login-form-head {
  margin-bottom: 22px;
}

.login-form-head h2 {
  margin: 0 0 8px;
  color: #111827;
  font-size: 32px;
  line-height: 1.2;
  font-weight: 900;
  letter-spacing: 0;
}

.login-form-head p {
  margin: 0;
  color: #64748b;
  line-height: 1.6;
}

.login-tabs {
  gap: 6px;
  margin-bottom: 24px;
  padding: 4px;
  background: #eef2f7;
  border: 1px solid #dbe2ef;
  border-radius: 12px;
}

.login-tab {
  flex: 1;
  height: 42px;
  margin: 0;
  padding: 0 12px;
  border: 0;
  border-radius: 9px;
  font-size: 15px;
}

.login-tab.active {
  color: #0758d8;
  background: #fff;
  border-bottom-color: transparent;
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.08);
}

.auth-form {
  display: grid;
  gap: 15px;
}

.auth-field {
  display: grid;
  gap: 8px;
}

.form-label {
  margin: 0;
  color: #334155;
  font-size: 14px;
  font-weight: 700;
}

.input-with-icon {
  height: 50px;
  padding: 0 14px;
  border-radius: 10px;
  transition: border-color 0.2s ease, box-shadow 0.2s ease, background 0.2s ease;
}

.input-with-icon:focus-within {
  border-color: rgba(0, 102, 255, 0.42);
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 0 0 4px rgba(0, 102, 255, 0.08);
}

.input-with-icon input {
  height: auto;
  min-height: 0;
  padding: 0;
  font-size: 15px;
  background: transparent;
  box-shadow: none;
  transform: none;
}

.input-with-icon input:focus,
.input-with-icon input:focus-visible {
  background: transparent;
  box-shadow: none;
  outline: 0;
  transform: none;
}

.input-with-icon input:-webkit-autofill,
.input-with-icon input:-webkit-autofill:hover,
.input-with-icon input:-webkit-autofill:focus {
  -webkit-box-shadow: 0 0 0 1000px transparent inset;
  -webkit-text-fill-color: #111827;
  caret-color: #111827;
  transition: background-color 9999s ease-out;
}

.login-hint {
  margin: -3px 0 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.5;
}

.login-error {
  margin: 0 !important;
  line-height: 1.5;
}

.login-error.success {
  color: #047857 !important;
}

.login-submit {
  min-height: 50px;
  margin-top: 2px;
}
</style>
