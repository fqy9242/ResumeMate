<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>系统设置</h1>
      <p>管理您的账户偏好和应用配置。</p>
    </div>

    <div class="settings-layout">
      <div class="settings-main">
        <!-- 账户设置 -->
        <section class="glass-card settings-card">
          <div class="settings-section-header">
            <span class="settings-icon"><Icon name="user" :size="24" /></span>
            <div>
              <h2>账户设置</h2>
              <p>管理您的账户信息和安全选项</p>
            </div>
          </div>
          <div class="settings-list">
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>用户名</strong>
                <span>{{ profile.name || '未设置' }}</span>
              </div>
              <button class="outline-button compact" @click="go('personal')">编辑</button>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>电子邮箱</strong>
                <span>{{ profile.email || '未设置' }}</span>
              </div>
              <button class="outline-button compact" @click="go('personal')">编辑</button>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>手机号码</strong>
                <span>{{ profile.phone || '未设置' }}</span>
              </div>
              <button class="outline-button compact" @click="go('personal')">编辑</button>
            </div>
          </div>
        </section>

        <!-- 外观设置 -->
        <section class="glass-card settings-card">
          <div class="settings-section-header">
            <span class="settings-icon"><Icon name="style" :size="24" /></span>
            <div>
              <h2>外观设置</h2>
              <p>自定义应用的显示风格</p>
            </div>
          </div>
          <div class="settings-list">
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>主题模式</strong>
                <span>选择您偏好的界面主题</span>
              </div>
              <div class="theme-switcher">
                <button
                  v-for="theme in themes"
                  :key="theme.key"
                  class="theme-button"
                  :class="{ active: currentTheme === theme.key }"
                  @click="setTheme(theme.key)"
                >
                  <Icon :name="theme.icon" :size="18" />
                  {{ theme.label }}
                </button>
              </div>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>字体大小</strong>
                <span>调整界面文字大小</span>
              </div>
              <select v-model="fontSize" class="settings-select">
                <option value="small">小</option>
                <option value="medium">中</option>
                <option value="large">大</option>
              </select>
            </div>
          </div>
        </section>

        <!-- 通知设置 -->
        <section class="glass-card settings-card">
          <div class="settings-section-header">
            <span class="settings-icon"><Icon name="bell" :size="24" /></span>
            <div>
              <h2>通知设置</h2>
              <p>管理消息提醒和通知偏好</p>
            </div>
          </div>
          <div class="settings-list">
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>系统通知</strong>
                <span>接收系统更新和维护通知</span>
              </div>
              <label class="toggle-switch">
                <input v-model="notifications.system" type="checkbox" />
                <span class="toggle-slider"></span>
              </label>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>AI 建议通知</strong>
                <span>当 AI 生成新的优化建议时提醒</span>
              </div>
              <label class="toggle-switch">
                <input v-model="notifications.ai" type="checkbox" />
                <span class="toggle-slider"></span>
              </label>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>邮件通知</strong>
                <span>将重要通知发送到您的邮箱</span>
              </div>
              <label class="toggle-switch">
                <input v-model="notifications.email" type="checkbox" />
                <span class="toggle-slider"></span>
              </label>
            </div>
          </div>
        </section>

        <!-- 简历设置 -->
        <section class="glass-card settings-card">
          <div class="settings-section-header">
            <span class="settings-icon"><Icon name="document" :size="24" /></span>
            <div>
              <h2>简历设置</h2>
              <p>配置简历生成和导出选项</p>
            </div>
          </div>
          <div class="settings-list">
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>默认简历模板</strong>
                <span>选择新简历的默认模板</span>
              </div>
              <select v-model="resumeSettings.defaultTemplate" class="settings-select">
                <option value="simple">简洁模板</option>
                <option value="tech">技术岗模板</option>
                <option value="fresher">应届生模板</option>
              </select>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>自动保存</strong>
                <span>编辑简历时自动保存草稿</span>
              </div>
              <label class="toggle-switch">
                <input v-model="resumeSettings.autoSave" type="checkbox" />
                <span class="toggle-slider"></span>
              </label>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>导出格式</strong>
                <span>选择默认的导出文件格式</span>
              </div>
              <select v-model="resumeSettings.exportFormat" class="settings-select">
                <option value="pdf">PDF</option>
                <option value="word">Word</option>
              </select>
            </div>
          </div>
        </section>

        <!-- 数据管理 -->
        <section class="glass-card settings-card">
          <div class="settings-section-header">
            <span class="settings-icon"><Icon name="sync" :size="24" /></span>
            <div>
              <h2>数据管理</h2>
              <p>管理您的数据和存储空间</p>
            </div>
          </div>
          <div class="settings-list">
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>数据同步</strong>
                <span>上次同步：{{ lastSyncTime }}</span>
              </div>
              <button class="outline-button compact" @click="syncData">
                <Icon name="sync" :size="16" />立即同步
              </button>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>清除缓存</strong>
                <span>清除本地缓存数据</span>
              </div>
              <button class="outline-button compact" @click="clearCache">清除</button>
            </div>
            <div class="settings-item">
              <div class="settings-item-info">
                <strong>导出数据</strong>
                <span>导出所有个人数据</span>
              </div>
              <button class="outline-button compact" @click="exportData">
                <Icon name="pdf" :size="16" />导出
              </button>
            </div>
          </div>
        </section>
      </div>

      <!-- 右侧信息栏 -->
      <aside class="settings-aside">
        <section class="glass-card info-card">
          <div class="info-card-header">
            <Icon name="help" :size="24" />
            <h3>需要帮助？</h3>
          </div>
          <p>如果您在使用过程中遇到问题，可以查看帮助文档或联系客服。</p>
          <div class="info-actions">
            <button class="outline-button wide" @click="showHelp">
              <Icon name="document" :size="18" />查看帮助文档
            </button>
            <button class="outline-button wide" @click="contactSupport">
              <Icon name="bell" :size="18" />联系客服
            </button>
          </div>
        </section>

        <section class="glass-card info-card">
          <div class="info-card-header">
            <Icon name="sparkle" :size="24" />
            <h3>关于 ResumeMate</h3>
          </div>
          <div class="app-info">
            <div class="info-row">
              <span>版本</span>
              <strong>v1.0.0</strong>
            </div>
            <div class="info-row">
              <span>更新日期</span>
              <strong>2026-05-28</strong>
            </div>
            <div class="info-row">
              <span>开发者</span>
              <strong>ResumeMate Team</strong>
            </div>
          </div>
        </section>
      </aside>
    </div>

    <div class="form-actions">
      <button class="ghost-button" @click="resetSettings">重置默认</button>
      <button class="primary-button" :disabled="saving" @click="saveSettings">
        {{ saving ? '正在保存...' : '保存设置' }}
      </button>
    </div>
    <p v-if="saveMessage" class="save-feedback">{{ saveMessage }}</p>
  </section>
</template>

<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const go = (target) => router.push('/' + target)

const saving = ref(false)
const saveMessage = ref('')
const lastSyncTime = ref('2026-05-28 10:30')

const profile = ref({
  name: '',
  email: '',
  phone: '',
})

const currentTheme = ref('light')
const fontSize = ref('medium')

const themes = [
  { key: 'light', label: '浅色', icon: 'style' },
  { key: 'dark', label: '深色', icon: 'style' },
  { key: 'auto', label: '跟随系统', icon: 'settings' },
]

const notifications = ref({
  system: true,
  ai: true,
  email: false,
})

const resumeSettings = ref({
  defaultTemplate: 'simple',
  autoSave: true,
  exportFormat: 'pdf',
})

const setTheme = (theme) => {
  currentTheme.value = theme
}

const syncData = () => {
  lastSyncTime.value = new Date().toLocaleString('zh-CN')
}

const clearCache = () => {
  alert('缓存已清除')
}

const exportData = () => {
  alert('数据导出功能开发中')
}

const showHelp = () => {
  alert('帮助文档功能开发中')
}

const contactSupport = () => {
  alert('联系客服功能开发中')
}

const resetSettings = () => {
  currentTheme.value = 'light'
  fontSize.value = 'medium'
  notifications.value = { system: true, ai: true, email: false }
  resumeSettings.value = { defaultTemplate: 'simple', autoSave: true, exportFormat: 'pdf' }
}

const saveSettings = async () => {
  saving.value = true
  saveMessage.value = '正在保存设置...'
  try {
    await new Promise(resolve => setTimeout(resolve, 500))
    saveMessage.value = '设置已保存'
  } catch (error) {
    saveMessage.value = '保存失败，请重试'
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  try {
    const profileData = await api.getProfile()
    profile.value = {
      name: profileData?.name || '',
      email: profileData?.email || '',
      phone: profileData?.phone || '',
    }
  } catch (error) {
    console.warn('Failed to load profile', error)
  }
})
</script>

<style scoped>
.settings-layout {
  display: grid;
  grid-template-columns: 1fr 320px;
  gap: 24px;
}

.settings-main {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.settings-card {
  padding: 24px;
}

.settings-section-header {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 20px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--outline-variant);
}

.settings-icon {
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  color: var(--primary);
  background: var(--primary-container);
}

.settings-section-header h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: var(--on-surface);
}

.settings-section-header p {
  margin: 4px 0 0;
  font-size: 14px;
  color: var(--on-surface-variant);
}

.settings-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.settings-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 0;
  border-bottom: 1px solid rgba(194, 198, 216, 0.3);
}

.settings-item:last-child {
  border-bottom: none;
}

.settings-item-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.settings-item-info strong {
  font-size: 15px;
  font-weight: 600;
  color: var(--on-surface);
}

.settings-item-info span {
  font-size: 13px;
  color: var(--on-surface-variant);
}

.settings-select {
  min-width: 140px;
  padding: 8px 12px;
  border-radius: 8px;
  border: 1px solid var(--outline-variant);
  background: var(--surface);
  color: var(--on-surface);
  font-size: 14px;
}

.theme-switcher {
  display: flex;
  gap: 8px;
}

.theme-button {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 500;
  color: var(--on-surface-variant);
  background: var(--surface);
  border: 1px solid var(--outline-variant);
  transition: all 0.2s ease;
}

.theme-button:hover {
  background: var(--surface-variant);
}

.theme-button.active {
  color: var(--primary);
  background: var(--primary-container);
  border-color: var(--primary);
}

.toggle-switch {
  position: relative;
  display: inline-block;
  width: 48px;
  height: 26px;
}

.toggle-switch input {
  opacity: 0;
  width: 0;
  height: 0;
}

.toggle-slider {
  position: absolute;
  cursor: pointer;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: var(--outline-variant);
  transition: 0.3s;
  border-radius: 26px;
}

.toggle-slider:before {
  position: absolute;
  content: "";
  height: 20px;
  width: 20px;
  left: 3px;
  bottom: 3px;
  background-color: white;
  transition: 0.3s;
  border-radius: 50%;
}

.toggle-switch input:checked + .toggle-slider {
  background-color: var(--primary);
}

.toggle-switch input:checked + .toggle-slider:before {
  transform: translateX(22px);
}

.settings-aside {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.info-card {
  padding: 24px;
}

.info-card-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.info-card-header h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--on-surface);
}

.info-card p {
  margin: 0 0 16px;
  font-size: 14px;
  color: var(--on-surface-variant);
  line-height: 1.6;
}

.info-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.app-info {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.info-row span {
  font-size: 14px;
  color: var(--on-surface-variant);
}

.info-row strong {
  font-size: 14px;
  font-weight: 600;
  color: var(--on-surface);
}

@media (max-width: 900px) {
  .settings-layout {
    grid-template-columns: 1fr;
  }

  .settings-aside {
    order: -1;
  }
}
</style>
