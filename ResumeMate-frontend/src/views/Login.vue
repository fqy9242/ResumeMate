<template>
  <section class="login-page">
    <div class="login-card">
      <aside class="login-brand">
        <div class="login-brand-header">
          <div class="login-brand-mark">
            <img src="@/assets/logo.png" class="logo-img" alt="logo" draggable="false" />
          </div>
          <div class="login-brand-name">
            <strong>ResumeMate</strong>
            <span>您的简历伴侣</span>
          </div>
        </div>
        <div class="login-brand-copy">
          <p class="login-kicker">简历工作台</p>
          <h1>把时间用在<br />准备更好的简历上。</h1>
          <p class="login-desc">统一整理个人信息、管理简历版本，并记录每一次求职准备。</p>
          <div class="login-brand-features">
            <div class="login-brand-feature">
              <span class="login-brand-feature-label">资料</span>
              <div>
                <strong>个人信息集中维护</strong>
                <span>教育经历、技能和项目随时更新。</span>
              </div>
            </div>
            <div class="login-brand-feature">
              <span class="login-brand-feature-label">简历</span>
              <div>
                <strong>不同岗位分别准备</strong>
                <span>保留每个版本，修改记录清晰可查。</span>
              </div>
            </div>
            <div class="login-brand-feature">
              <span class="login-brand-feature-label">岗位</span>
              <div>
                <strong>围绕目标岗位整理</strong>
                <span>从岗位要求出发完善求职材料。</span>
              </div>
            </div>
          </div>
        </div>
        <div class="login-brand-divider"></div>
        <p class="login-brand-footer">简历管理 · 岗位分析 · 求职准备</p>
      </aside>

      <main class="login-form-panel">
        <div class="login-form">
          <div class="login-form-head">
            <h2>{{ authMode === 'login' ? '登录 ResumeMate' : '创建 ResumeMate 账号' }}</h2>
            <p>{{ authMode === 'login' ? '登录后继续管理你的简历和求职进度。' : '创建账号，开始整理你的求职资料。' }}</p>
          </div>
          <div class="login-tabs">
            <button type="button" class="login-tab" :class="{ active: authMode === 'login' }" @click="switchMode('login')">登录</button>
            <button type="button" class="login-tab" :class="{ active: authMode === 'register' }" @click="switchMode('register')">注册</button>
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
            <!-- <p class="login-hint">没有账号请先注册；登录只校验数据库中的真实用户。</p> -->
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
.login-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 40px 24px;
  background: #f6f7f9;
}

.login-card {
  width: min(100%, 1040px);
  min-height: 600px;
  display: grid;
  grid-template-columns: minmax(340px, 0.92fr) minmax(440px, 1.08fr);
  overflow: hidden;
  border: 1px solid #dfe6f0;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 14px 34px rgba(24, 39, 63, 0.08);
}

.login-brand {
  display: flex;
  flex-direction: column;
  padding: 42px 44px 36px;
  color: #17233a;
  background: #f8fafc;
  border-right: 1px solid #e4e9f0;
}

.login-brand::after {
  display: none;
}

.login-brand-header {
  display: flex;
  align-items: center;
  gap: 13px;
}

.login-brand-mark {
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  flex: 0 0 48px;
  border: 1px solid #d9e1ed;
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 3px 8px rgba(25, 46, 78, 0.08);
  animation: none;
}

.login-brand-mark .logo-img {
  width: 32px;
  height: 32px;
  object-fit: contain;
}

.login-brand-name {
  display: grid;
  gap: 3px;
}

.login-brand-name strong {
  color: #1457bd;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.login-brand-name span {
  color: #7a8799;
  font-size: 12px;
}

.login-brand-copy {
  margin-top: 64px;
}

.login-kicker {
  margin: 0 0 15px;
  color: #6f7d91;
  font-size: 13px;
  font-weight: 600;
}

.login-brand h1 {
  margin: 0;
  color: #17233a;
  font-size: clamp(28px, 2.7vw, 36px);
  line-height: 1.38;
  font-weight: 650;
  letter-spacing: 0;
}

.login-desc {
  max-width: 300px;
  margin: 18px 0 0;
  color: #66748b;
  font-size: 14px;
  line-height: 1.8;
}

.login-brand-features {
  display: grid;
  gap: 0;
  margin-top: 30px;
}

.login-brand-feature {
  display: grid;
  grid-template-columns: 42px 1fr;
  gap: 12px;
  align-items: center;
  padding: 9px 0;
  border-top: 1px solid #e2e8f0;
}

.login-brand-feature-label {
  color: #1457bd;
  font-size: 12px;
  font-weight: 700;
}

.login-brand-feature strong,
.login-brand-feature span {
  display: block;
}

.login-brand-feature strong {
  color: #344258;
  font-size: 13px;
  font-weight: 600;
}

.login-brand-feature div span {
  margin-top: 3px;
  color: #7c899b;
  font-size: 12px;
  line-height: 1.5;
}

.login-brand-divider {
  width: 100%;
  height: 1px;
  margin-top: auto;
  background: #e0e6ee;
}

.login-brand-footer {
  margin: 16px 0 0;
  color: #8a96a7;
  font-size: 12px;
}

.login-form-panel {
  display: grid;
  place-items: center;
  padding: 48px 64px;
  background: #fff;
}

.login-form {
  width: min(100%, 390px);
}

.login-form-head {
  margin-bottom: 26px;
}

.login-form-head h2 {
  margin: 0 0 8px;
  color: #17233a;
  font-size: 28px;
  line-height: 1.3;
  font-weight: 700;
  letter-spacing: 0;
}

.login-form-head p {
  margin: 0;
  color: #66748b;
  font-size: 14px;
  line-height: 1.65;
}

.login-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px;
  margin-bottom: 28px;
  padding: 4px;
  border: 1px solid #dce4ef;
  border-radius: 10px;
  background: #f5f7fa;
}

.login-tab {
  min-height: 38px;
  margin: 0;
  padding: 0 12px;
  border: 0;
  border-radius: 7px;
  color: #66748b;
  background: transparent;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}

.login-tab:hover {
  color: #0758d8;
}

.login-tab.active {
  color: #0758d8;
  background: #fff;
  box-shadow: 0 2px 7px rgba(24, 45, 75, 0.1);
}

.auth-form {
  display: grid;
  gap: 18px;
}

.auth-field {
  display: grid;
  gap: 8px;
}

.form-label {
  margin: 0;
  color: #334155;
  font-size: 13px;
  font-weight: 600;
}

.input-with-icon {
  width: 100%;
  height: 48px;
  display: flex;
  align-items: center;
  padding: 0 14px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: #fff;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.input-with-icon:hover {
  border-color: #9aabc1;
}

.input-with-icon:focus-within {
  border-color: #1769e0;
  box-shadow: 0 0 0 3px rgba(23, 105, 224, 0.14);
}

.input-with-icon input {
  width: 100%;
  height: 100%;
  min-height: 0;
  padding: 0;
  border: 0;
  outline: 0;
  color: #17233a;
  background: transparent;
  box-shadow: none;
  font-size: 14px;
  transform: none;
}

.input-with-icon input::placeholder {
  color: #9aa8bb;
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
  -webkit-box-shadow: 0 0 0 1000px #fff inset;
  -webkit-text-fill-color: #17233a;
  caret-color: #17233a;
  transition: background-color 9999s ease-out;
}

.login-options {
  display: flex;
  align-items: center;
  margin: -2px 0 0;
}

.checkbox-row {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: #536176;
  font-size: 13px;
  cursor: pointer;
  user-select: none;
}

.checkbox-row input {
  width: 16px;
  height: 16px;
  margin: 0;
  accent-color: #1769e0;
  cursor: pointer;
}

.login-hint {
  margin: -3px 0 0;
  color: #7b8798;
  font-size: 12px;
  line-height: 1.6;
}

.login-error {
  margin: -2px 0 0 !important;
  color: #b42318 !important;
  font-size: 13px !important;
  line-height: 1.55;
}

.login-error.success {
  color: #047857 !important;
}

.login-submit {
  min-height: 48px;
  margin-top: 2px;
  border-radius: 8px;
  color: #fff;
  background: #1769e0;
  box-shadow: 0 8px 16px rgba(23, 105, 224, 0.2);
  font-size: 15px;
  font-weight: 650;
  letter-spacing: 0;
  transition: background 0.2s ease, box-shadow 0.2s ease, transform 0.15s ease;
}

.login-submit:hover:not(:disabled) {
  background: #0e58c4;
  box-shadow: 0 10px 20px rgba(23, 105, 224, 0.26);
  transform: translateY(-1px);
}

.login-submit:active:not(:disabled) {
  transform: translateY(0);
}

.login-submit:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

@media (max-width: 900px) {
  .login-page {
    padding: 24px 16px;
  }

  .login-card {
    grid-template-columns: minmax(280px, 0.85fr) minmax(360px, 1.15fr);
  }

  .login-brand {
    padding: 36px 32px 30px;
  }

  .login-form-panel {
    padding: 40px 32px;
  }
}

@media (max-width: 700px) {
  .login-card {
    grid-template-columns: 1fr;
  }

  .login-brand {
    min-height: 330px;
  }

  .login-brand-copy { margin-top: 50px; }
}

@media (max-width: 480px) {
  .login-page {
    display: block;
    padding: 0;
  }

  .login-card {
    min-height: 100vh;
    border: 0;
    border-radius: 0;
    box-shadow: none;
  }

  .login-brand {
    min-height: 300px;
    padding: 30px 24px 26px;
  }

  .login-kicker {
    margin-bottom: 12px;
  }

  .login-brand h1 {
    font-size: 30px;
  }

  .login-form-panel {
    padding: 34px 24px 42px;
  }
}
</style>
