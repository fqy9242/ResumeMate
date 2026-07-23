<template>
  <section class="page-container settings-page">
    <div class="page-heading">
      <h1>系统设置</h1>
      <p>只保留当前系统真实生效的配置和入口，避免没有接入的选项干扰使用。</p>
    </div>

    <div class="settings-overview">
      <article class="glass-card settings-stat">
        <span class="settings-icon"><Icon name="key" :size="22" /></span>
        <div>
          <p>当前账号</p>
          <strong>{{ session?.username || '未登录' }}</strong>
        </div>
      </article>
      <article class="glass-card settings-stat">
        <span class="settings-icon"><Icon name="document" :size="22" /></span>
        <div>
          <p>已保存简历</p>
          <strong>{{ resumeCount }} 份</strong>
        </div>
      </article>
      <article class="glass-card settings-stat">
        <span class="settings-icon"><Icon name="code" :size="22" /></span>
        <div>
          <p>可用模板</p>
          <strong>{{ templateCount }} 个</strong>
        </div>
      </article>
    </div>

    <div class="settings-board">
      <section class="glass-card settings-card">
        <div class="settings-section-header">
          <span class="settings-icon"><Icon name="user" :size="24" /></span>
          <div>
            <h2>账号与基础资料</h2>
            <p>账号用于登录系统；简历展示信息在个人信息页维护。</p>
          </div>
        </div>
        <div class="settings-list">
          <div class="settings-item">
            <div>
              <strong>登录账号</strong>
              <span>{{ session?.username || '未登录' }}</span>
            </div>
            <button type="button" class="outline-button compact" @click="logout">退出登录</button>
          </div>
          <div class="settings-item">
            <div>
              <strong>简历姓名</strong>
              <span>{{ profile.name || '未填写' }}</span>
            </div>
            <button type="button" class="outline-button compact" @click="go('personal')">编辑资料</button>
          </div>
          <div class="settings-item">
            <div>
              <strong>联系方式</strong>
              <span>{{ contactText }}</span>
            </div>
            <button type="button" class="outline-button compact" @click="go('personal')">维护</button>
          </div>
        </div>
      </section>

      <section class="glass-card settings-card">
        <div class="settings-section-header">
          <span class="settings-icon"><Icon name="document" :size="24" /></span>
          <div>
            <h2>简历与分享</h2>
            <p>生成、下载、公开分享和二维码都按单份简历管理。</p>
          </div>
        </div>
        <div class="settings-action-grid">
          <button type="button" class="settings-action" @click="go('generate')">
            <Icon name="sparkle" :size="22" />
            <span>
              <strong>生成新简历</strong>
              <small>填写本次投递职位并生成 PDF</small>
            </span>
          </button>
          <button type="button" class="settings-action" @click="go('resumes')">
            <Icon name="link" :size="22" />
            <span>
              <strong>管理分享链接</strong>
              <small>公开简历、复制链接、查看二维码</small>
            </span>
          </button>
        </div>
      </section>

      <!-- <section class="glass-card settings-card settings-card-wide">
        <div class="settings-section-header">
          <span class="settings-icon"><Icon name="database" :size="24" /></span>
          <div>
            <h2>运行配置</h2>
            <p>这些配置由后端配置文件或环境变量控制，前端只展示真实接入项。</p>
          </div>
        </div>
        <div class="settings-config-grid">
          <div class="settings-config-item">
            <strong>数据库</strong>
            <span>MySQL，完整脚本在 /sql/resumemate.sql。</span>
            <em>已接入</em>
          </div>
          <div class="settings-config-item">
            <strong>文件上传</strong>
            <span>通过 resumemate.upload.type 在 local / oss 之间切换。</span>
            <em>可切换</em>
          </div>
          <div class="settings-config-item">
            <strong>AI 服务</strong>
            <span>通过 OPENAI_BASE_URL、OPENAI_API_KEY、OPENAI_CHAT_MODEL 控制。</span>
            <em>后端配置</em>
          </div>
        </div>
      </section> -->
    </div>
  </section>
</template>

<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { clearAuthSession, getAuthSession } from '../auth'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const session = ref(getAuthSession())
const profile = ref({
  name: '',
  email: '',
  phone: '',
})
const resumeCount = ref(0)
const templateCount = ref(0)

const contactText = computed(() => {
  const values = [profile.value.phone, profile.value.email].filter(Boolean)
  return values.length ? values.join(' / ') : '未填写'
})

const go = (target) => {
  router.push('/' + target)
}

const logout = async () => {
  try {
    await api.logout()
  } catch (error) {
    console.warn('Logout failed', error)
  } finally {
    clearAuthSession()
    router.replace('/login')
  }
}

onMounted(async () => {
  try {
    const [profileData, documents, templates] = await Promise.all([
      api.getProfile(),
      api.getResumeDocuments(),
      api.getTemplates(),
    ])
    profile.value = {
      name: profileData?.name || '',
      email: profileData?.email || '',
      phone: profileData?.phone || '',
    }
    resumeCount.value = Array.isArray(documents) ? documents.length : 0
    templateCount.value = Array.isArray(templates) ? templates.length : 0
  } catch (error) {
    console.warn('Failed to load settings page data', error)
  }
})
</script>

<style scoped>
.settings-page {
  width: min(100%, 1120px);
}

.settings-page :deep(.glass-card:hover) {
  transform: none;
}

.settings-overview {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 24px;
}

.settings-stat {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 0;
  padding: 20px;
}

.settings-stat p {
  margin: 0 0 6px;
  color: #64748b;
  font-size: 14px;
}

.settings-stat strong {
  display: block;
  overflow: hidden;
  color: #111827;
  font-size: 20px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.settings-board {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
  align-items: start;
}

.settings-card {
  min-width: 0;
  padding: 24px;
}

.settings-card-wide {
  grid-column: 1 / -1;
}

.settings-section-header {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  margin-bottom: 18px;
  padding-bottom: 16px;
  border-bottom: 1px solid #e2e8f0;
}

.settings-icon {
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  color: #0758d8;
  background: #dbe8ff;
  border-radius: 10px;
  flex: 0 0 auto;
}

.settings-section-header h2 {
  margin: 0;
  color: #111827;
  font-size: 20px;
}

.settings-section-header p {
  margin: 5px 0 0;
  color: #64748b;
  line-height: 1.6;
}

.settings-list {
  display: grid;
  gap: 12px;
}

.settings-item {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 14px;
  min-width: 0;
  padding: 14px 0;
  border-bottom: 1px solid #edf0f5;
}

.settings-item:last-child {
  border-bottom: 0;
}

.settings-item strong {
  display: block;
  margin-bottom: 6px;
  color: #111827;
}

.settings-item span {
  display: block;
  overflow-wrap: anywhere;
  color: #475569;
  line-height: 1.6;
}

.settings-action-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.settings-action {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  min-width: 0;
  min-height: 96px;
  padding: 18px;
  text-align: left;
  color: #111827;
  background: #f8fafc;
  border: 1px solid #d8dee9;
  border-radius: 10px;
}

.settings-action .svg-icon {
  color: #0758d8;
}

.settings-action strong,
.settings-action small {
  display: block;
}

.settings-action span {
  min-width: 0;
}

.settings-action small {
  margin-top: 6px;
  color: #64748b;
  line-height: 1.5;
}

.settings-config-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.settings-config-item {
  min-width: 0;
  padding: 18px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
}

.settings-config-item strong,
.settings-config-item span,
.settings-config-item em {
  display: block;
}

.settings-config-item strong {
  color: #111827;
}

.settings-config-item span {
  margin-top: 8px;
  min-height: 48px;
  color: #475569;
  line-height: 1.6;
}

.settings-config-item em {
  width: fit-content;
  margin-top: 14px;
  padding: 6px 10px;
  color: #0758d8;
  background: #eaf2ff;
  border-radius: 999px;
  font-size: 13px;
  font-style: normal;
  font-weight: 700;
}

@media (max-width: 980px) {
  .settings-overview,
  .settings-board,
  .settings-action-grid,
  .settings-config-grid {
    grid-template-columns: 1fr;
  }

  .settings-card-wide {
    grid-column: auto;
  }
}

@media (max-width: 620px) {
  .settings-item {
    grid-template-columns: 1fr;
  }

  .settings-section-header,
  .settings-stat {
    align-items: flex-start;
  }
}
</style>
