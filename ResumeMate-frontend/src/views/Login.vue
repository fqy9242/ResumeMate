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
          
          <div v-if="loginMode === 'pwd'" class="form-body">
            <label class="form-label">手机号 / 账号</label>
            <div class="input-with-icon">
              <!-- 这里如果用到 Icon 组件，别忘了导入 -->
              <input placeholder="请输入手机号或账号" />
            </div>
            <label class="form-label">密码</label>
            <div class="input-with-icon">
              <input type="password" placeholder="请输入密码" />
            </div>
            <button class="primary-button block" @click="goToDashboard">登 录</button>
          </div>
        </div>
      </main>
    </div>
  </section>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'

const loginMode = ref('pwd')
const router = useRouter()

const goToDashboard = () => {
  router.push('/dashboard')
}
</script>