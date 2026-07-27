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
            <div class="login-options">
              <label class="checkbox-row">
                <input v-model="rememberAccount" type="checkbox" />
                <span>记住账号</span>
              </label>
            </div>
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
import { reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import {
  setAuthSession,
  getRememberedLogin,
  setRememberedLogin,
  clearRememberedLogin,
} from '../auth'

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
const rememberAccount = ref(false)
const router = useRouter()
const route = useRoute()

onMounted(() => {
  const remembered = getRememberedLogin()
  if (remembered) {
    loginForm.username = remembered.username || ''
    rememberAccount.value = true
  }
})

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
    if (rememberAccount.value) {
      setRememberedLogin(loginForm.username)
    } else {
      clearRememberedLogin()
    }
    setAuthSession(session)
    router.replace(resolveRedirect())
  } catch (error) {
    setMessage(error.message || '账号或密码错误', true)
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
    router.replace(resolveRedirect())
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

const resolveRedirect = () => {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  return redirect && redirect !== '/login' ? redirect : '/dashboard'
}
</script>

<style scoped>
/* ===== 页面背景：柔和动态光晕 ===== */
.login-page {
  position: relative;
  padding: 48px 24px;
  background:
    radial-gradient(circle at 14% 12%, rgba(0, 102, 255, 0.14), transparent 34%),
    radial-gradient(circle at 86% 88%, rgba(0, 204, 249, 0.18), transparent 36%),
    radial-gradient(circle at 50% 50%, rgba(99, 102, 241, 0.06), transparent 60%),
    linear-gradient(160deg, #eef3fb 0%, #f8fafc 60%, #eef6ff 100%);
  overflow: hidden;
}

.login-page::before,
.login-page::after {
  content: "";
  position: absolute;
  border-radius: 50%;
  filter: blur(8px);
  z-index: 0;
  pointer-events: none;
}

.login-page::before {
  width: 460px;
  height: 460px;
  top: -160px;
  left: -120px;
  background: radial-gradient(circle, rgba(0, 102, 255, 0.18), transparent 68%);
  animation: loginBlob 16s ease-in-out infinite;
}

.login-page::after {
  width: 520px;
  height: 520px;
  right: -180px;
  bottom: -200px;
  background: radial-gradient(circle, rgba(0, 204, 249, 0.2), transparent 68%);
  animation: loginBlob 20s ease-in-out infinite reverse;
}

@keyframes loginBlob {
  0%, 100% { transform: translate(0, 0) scale(1); }
  50% { transform: translate(40px, 30px) scale(1.08); }
}

/* ===== 卡片：更柔和的玻璃质感与立体阴影 ===== */
.login-card {
  position: relative;
  z-index: 1;
  width: min(100%, 1080px);
  min-height: 600px;
  border-radius: 24px;
  border: 1px solid rgba(255, 255, 255, 0.7);
  box-shadow:
    0 1px 0 rgba(255, 255, 255, 0.6) inset,
    0 30px 80px -20px rgba(15, 23, 42, 0.28),
    0 12px 28px -16px rgba(0, 102, 255, 0.22);
}

/* ===== 品牌侧栏 ===== */
.login-brand {
  padding: 52px 48px;
}

.login-brand-mark {
  width: 54px;
  height: 54px;
  display: grid;
  place-items: center;
  border-radius: 16px;
  box-shadow: 0 12px 30px rgba(0, 0, 0, 0.18);
}

.login-brand-mark .logo-img {
  width: 34px;
  height: 34px;
  object-fit: contain;
}

.login-brand h1 {
  letter-spacing: -0.03em;
}

.login-desc {
  font-size: 15px;
  line-height: 1.75;
  color: rgba(255, 255, 255, 0.92);
}

.login-meter {
  padding: 18px 20px;
  box-shadow: 0 16px 36px -20px rgba(0, 0, 0, 0.5);
}

/* ===== 表单侧栏 ===== */
.login-form-panel {
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 56px 56px;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(6px);
}

.login-form {
  width: min(100%, 372px);
}

.login-form-head {
  margin-bottom: 22px;
}

.login-form-head h2 {
  margin: 0 0 6px;
  background: linear-gradient(120deg, #0758d8 0%, #00a3ff 100%);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  color: #0758d8;
  font-size: 26px;
  line-height: 1.25;
  font-weight: 800;
  letter-spacing: -0.01em;
}

.login-form-head p {
  margin: 0;
  color: #64748b;
  font-size: 14px;
  line-height: 1.6;
}

.login-tabs {
  gap: 4px;
  margin-bottom: 22px;
  padding: 3px;
  background: #eef2f7;
  border: 1px solid #dbe2ef;
  border-radius: 10px;
}

.login-tab {
  flex: 1;
  height: 36px;
  margin: 0;
  padding: 0 12px;
  border: 0;
  border-radius: 8px;
  font-size: 14px;
  font-weight: 600;
  color: #64748b;
  background: transparent;
  cursor: pointer;
  transition: color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}

.login-tab:hover {
  color: #0758d8;
}

.login-tab.active {
  color: #0758d8;
  background: #fff;
  border-bottom-color: transparent;
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.08);
}

.auth-form {
  display: grid;
  gap: 14px;
}

.auth-field {
  display: grid;
  gap: 6px;
}

.form-label {
  margin: 0;
  color: #334155;
  font-size: 13px;
  font-weight: 600;
}

.input-with-icon {
  height: 44px;
  padding: 0 13px;
  border-radius: 10px;
  border: 1px solid #d7deea;
  background: #f7f9fc;
  transition: border-color 0.2s ease, box-shadow 0.2s ease, background 0.2s ease;
}

.input-with-icon:hover {
  border-color: #b9c5dc;
}

.input-with-icon:focus-within {
  border-color: rgba(0, 102, 255, 0.55);
  background: #fff;
  box-shadow: 0 0 0 3px rgba(0, 102, 255, 0.1);
}

.input-with-icon input {
  height: auto;
  min-height: 0;
  padding: 0;
  font-size: 14px;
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
  margin: -1px 0 0;
  color: #64748b;
  font-size: 12px;
  line-height: 1.5;
}

.login-error {
  margin: 0 !important;
  font-size: 13px;
  line-height: 1.5;
}

.login-error.success {
  color: #047857 !important;
}

.login-submit {
  min-height: 44px;
  margin-top: 8px;
  border-radius: 10px;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.04em;
  background: linear-gradient(120deg, #0758d8 0%, #0a8eff 100%);
  box-shadow: 0 10px 20px -10px rgba(7, 88, 216, 0.6);
  transition: transform 0.15s ease, box-shadow 0.2s ease, filter 0.2s ease;
}

.login-submit:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 16px 30px -10px rgba(7, 88, 216, 0.7);
  filter: brightness(1.04);
}

.login-submit:active:not(:disabled) {
  transform: translateY(0);
}

.login-submit:disabled {
  opacity: 0.7;
  cursor: not-allowed;
}

/* ===== 记住密码 ===== */
.login-options {
  display: flex;
  align-items: center;
  margin: -2px 0 0;
}

.checkbox-row {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  user-select: none;
  font-size: 13px;
  color: #334155;
}

.checkbox-row input {
  width: 16px;
  height: 16px;
  accent-color: #0758d8;
  cursor: pointer;
}

/* ===== 响应式：窄屏堆叠 ===== */
@media (max-width: 900px) {
  .login-form-panel {
    padding: 40px 28px;
  }
  .login-brand {
    padding: 44px 36px;
  }
}
</style>
