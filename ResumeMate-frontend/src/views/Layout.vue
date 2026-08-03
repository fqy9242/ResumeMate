<template>
  <section class="app-shell">
    <aside class="sidebar">
      <div class="brand" @click="go('dashboard')">
        <div class="brand-icon">
          <img src="@/assets/logo.png" class="logo-img" alt="logo" draggable="false">
        </div>
        <!-- <div>
          <h1>ResumeMate</h1>
          <p>您的简历伴侣</p>
        </div> -->
      </div>

<!--       <button class="new-resume-button" @click="go('personal')">
        <Icon name="plus" :size="22" />
        新建简历
      </button> -->

      <nav class="side-nav">
        <button
          v-for="item in navItems"
          :key="item.route"
          type="button"
          class="side-link"
          :class="{ active: isNavActive(item.route) }"
          @click="go(item.route)"
        >
          <Icon :name="item.icon" :size="24" />
          <span>{{ item.label }}</span>
        </button>
      </nav>

      <button type="button" class="generate-button" :class="{ active: currentRoute.path === '/generate' }" @click="go('generate')">
        <Icon name="sparkle" :size="22" />
        <span>简历生成</span>
      </button>
    </aside>

    <div class="main-shell">
      <header class="topbar" :class="{ 'preview-topbar': isPreviewRoute }">
        <template v-if="isPreviewRoute">
          <button type="button" class="back-button" @click="go('optimize')">
            <Icon name="back" :size="22" />
            返回修改
          </button>
          <div class="topbar-actions export-actions">
            <button type="button" class="soft-button" @click="go('generate')"><Icon name="style" :size="20" />切换模板</button>
            <button type="button" class="soft-button" @click="saveVersion"><Icon name="save" :size="20" />保存当前版本</button>
            <span class="toolbar-divider"></span>
            <button type="button" class="outline-button" @click="exportWord"><Icon name="word" :size="20" />导出 Word</button>
            <button type="button" class="primary-button compact" @click="exportPdf"><Icon name="pdf" :size="20" />导出 PDF</button>
          </div>
        </template>
        <template v-else>
          <h2 class="system-title"></h2>
          <div class="topbar-actions">
            <div ref="notificationMenu" class="notification-menu">
              <button
                type="button"
                class="icon-button notification-button"
                :class="{ active: notificationOpen }"
                title="通知提醒"
                aria-label="通知提醒"
                @click.stop="toggleNotifications"
              >
                <Icon name="bell" :size="24" />
                <span v-if="notificationUnreadCount > 0" class="notification-badge">
                  {{ notificationUnreadLabel }}
                </span>
              </button>
              <section v-if="notificationOpen" class="notification-popover" @click.stop>
                <header class="notification-head">
                  <div>
                    <strong>通知</strong>
                    <span>{{ notificationUnreadCount > 0 ? `${notificationUnreadCount} 条未读` : '暂无未读' }}</span>
                  </div>
                  <button
                    v-if="notifications.length"
                    type="button"
                    class="notification-read-button"
                    @click="markNotificationsAsRead"
                  >
                    全部已读
                  </button>
                </header>

                <div v-if="notificationLoading" class="notification-state">加载中...</div>
                <div v-else-if="notificationError" class="notification-state error">{{ notificationError }}</div>
                <div v-else-if="!notifications.length" class="notification-state">暂无通知</div>
                <div v-else class="notification-list">
                  <div
                    v-for="item in notifications"
                    :key="item.id"
                    class="notification-item"
                    :class="{ unread: !item.read }"
                    @click="openNotification(item)"
                    role="button"
                    tabindex="0"
                    @keydown.enter="openNotification(item)"
                  >
                    <span class="notification-icon" :class="notificationTypeClass(item.type)">
                      <Icon :name="notificationIcon(item.type)" :size="17" />
                    </span>
                    <span class="notification-body">
                      <span class="notification-title">{{ item.title }}</span>
                      <span class="notification-content">{{ item.content }}</span>
                      <span class="notification-time">{{ item.createdAt }}</span>
                      <span v-if="item.type === 'CONTACT_REQUEST'" class="notification-actions">
                        <button
                          type="button"
                          class="notification-approve-button"
                          :disabled="contactApprovalBusyId === item.id || approvedNotificationIds.has(item.id)"
                          @click.stop="approveContactAccess(item)"
                        >
                          {{ approvedNotificationIds.has(item.id) ? '已同意查看' : contactApprovalBusyId === item.id ? '处理中...' : '同意查看联系方式' }}
                        </button>
                      </span>
                    </span>
                  </div>
                </div>
              </section>
            </div>
            <button type="button" class="icon-button" title="系统设置" aria-label="系统设置" @click="go('settings')"><Icon name="settings" :size="24" /></button>
            <div ref="helpMenu" class="help-menu">
              <button
                type="button"
                class="icon-button help-button"
                :class="{ active: helpOpen }"
                title="帮助中心"
                aria-label="帮助中心"
                @click.stop="toggleHelp"
              >
                <Icon name="help" :size="24" />
              </button>
              <section v-if="helpOpen" class="help-popover" @click.stop>
                <header class="help-head">
                  <div>
                    <strong>帮助中心</strong>
                    <span>查看指引或直接咨询助手</span>
                  </div>
                  <button type="button" class="help-close-button" aria-label="关闭帮助中心" @click="helpOpen = false">
                    <Icon name="close" :size="18" />
                  </button>
                </header>

                <section class="help-section help-ai-section">
                  <div class="help-section-title">
                    <h3><Icon name="robot" :size="17" />AI 助手</h3>
                    <span>可直接提问简历和求职问题</span>
                  </div>
                  <div class="help-chat-log">
                    <article
                      v-for="(message, index) in helpMessages"
                      :key="`${message.role}-${index}`"
                      class="help-chat-message"
                      :class="message.role"
                    >
                      <div class="help-chat-content" v-html="renderMarkdown(message.content)"></div>
                    </article>
                    <article v-if="helpAssistantLoading" class="help-chat-message assistant loading">
                      <div class="help-chat-content"><p>正在整理相关建议...</p></div>
                    </article>
                  </div>
                  <div class="help-ai-suggestions">
                    <button
                      v-for="item in helpAssistantSuggestions"
                      :key="item"
                      type="button"
                      @click="askHelpAssistant(item)"
                    >
                      {{ item }}
                    </button>
                  </div>
                  <form class="help-ai-form" @submit.prevent="askHelpAssistant()">
                    <input
                      v-model.trim="helpAssistantQuestion"
                      type="text"
                      placeholder="输入任何简历或求职问题..."
                      :disabled="helpAssistantLoading"
                    />
                    <button
                      type="submit"
                      :disabled="!helpAssistantQuestion.trim() || helpAssistantLoading"
                      title="发送问题"
                      aria-label="发送问题"
                    >
                      <Icon name="send" :size="17" />
                    </button>
                  </form>
                  <p v-if="helpAssistantError" class="help-ai-error">{{ helpAssistantError }}</p>
                </section>

                <section v-if="filteredHelpActions.length" class="help-section">
                  <button
                    type="button"
                    class="help-section-toggle"
                    :aria-expanded="helpActionsExpanded"
                    @click="helpActionsExpanded = !helpActionsExpanded"
                  >
                    <span>常用入口</span>
                    <span>{{ helpActionsExpanded ? '收起' : '展开' }}</span>
                  </button>
                  <div v-if="helpActionsExpanded" class="help-action-grid">
                    <button
                      v-for="item in filteredHelpActions"
                      :key="item.route"
                      type="button"
                      class="help-action"
                      @click="openHelpRoute(item.route)"
                    >
                      <span class="help-action-icon">
                        <Icon :name="item.icon" :size="18" />
                      </span>
                      <span>
                        <strong>{{ item.title }}</strong>
                        <small>{{ item.desc }}</small>
                      </span>
                    </button>
                  </div>
                </section>

                <section v-if="filteredHelpFaqs.length" class="help-section">
                  <button
                    type="button"
                    class="help-section-toggle"
                    :aria-expanded="helpFaqsExpanded"
                    @click="helpFaqsExpanded = !helpFaqsExpanded"
                  >
                    <span>常见问题</span>
                    <span>{{ helpFaqsExpanded ? '收起' : '展开' }}</span>
                  </button>
                  <template v-if="helpFaqsExpanded">
                    <details v-for="item in filteredHelpFaqs" :key="item.question" class="help-faq">
                      <summary>{{ item.question }}</summary>
                      <p>{{ item.answer }}</p>
                    </details>
                  </template>
                </section>

                <footer class="help-footer">
                  <button type="button" @click="openHelpRoute('settings')">
                    <Icon name="settings" :size="17" />
                    系统设置
                  </button>
                </footer>
              </section>
            </div>
            <div class="avatar clickable" @click="go('personal')">
              <img v-if="profileAvatarUrl" :src="profileAvatarUrl" alt="用户头像" />
              <Icon v-else name="user" :size="20" />
            </div>
          </div>
        </template>
      </header>

      <main class="page-canvas" :class="{ 'resume-preview-canvas': isPreviewRoute }">
        <router-view />
      </main>
    </div>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { navItems } from '../data'

const router = useRouter()
const currentRoute = useRoute()
const notificationMenu = ref(null)
const helpMenu = ref(null)
const notificationOpen = ref(false)
const helpOpen = ref(false)
const notificationLoading = ref(false)
const notificationError = ref('')
const notificationUnreadCount = ref(0)
const notifications = ref([])
const contactApprovalBusyId = ref('')
const approvedNotificationIds = ref(new Set())
const currentProfile = ref(null)
const helpAssistantQuestion = ref('')
const helpAssistantLoading = ref(false)
const helpAssistantError = ref('')
const helpActionsExpanded = ref(true)
const helpFaqsExpanded = ref(true)
const helpMessages = ref([
  {
    role: 'assistant',
    content: '可以直接问我系统使用、简历生成、项目表达、校招求职、JD 分析和岗位匹配等问题。',
  },
])
let notificationTimer = null

const go = (target) => {
  notificationOpen.value = false
  helpOpen.value = false
  router.push('/' + target)
}

const exportPdf = () => {
  window.dispatchEvent(new CustomEvent('resumemate:export-pdf'))
}

const exportWord = () => {
  window.dispatchEvent(new CustomEvent('resumemate:export-word'))
}

const saveVersion = () => {
  window.dispatchEvent(new CustomEvent('resumemate:save-version'))
}

const isPreviewRoute = computed(() => currentRoute.path === '/preview')
const notificationUnreadLabel = computed(() => (notificationUnreadCount.value > 99 ? '99+' : String(notificationUnreadCount.value)))
const profileAvatarUrl = computed(() => currentProfile.value?.avatarUrl || '')
const filteredHelpActions = computed(() => helpActions)
const filteredHelpFaqs = computed(() => helpFaqs)

const helpActions = [
  {
    title: '完善个人资料',
    desc: '维护照片、联系方式、教育经历',
    icon: 'user',
    route: 'personal',
    keywords: '个人信息 照片 教育 经历 手机 邮箱',
  },
  {
    title: '分析岗位 JD',
    desc: '提取岗位要求并匹配简历',
    icon: 'clipboard-search',
    route: 'jd',
    keywords: 'jd 岗位 分析 ai 匹配',
  },
  {
    title: '生成新简历',
    desc: '选择模板并保存到我的简历',
    icon: 'sparkle',
    route: 'generate',
    keywords: '生成 模板 pdf 技术岗 简历',
  },
  {
    title: '管理我的简历',
    desc: '下载、分享、公开和评分',
    icon: 'document',
    route: 'resumes',
    keywords: '我的简历 下载 分享 公开 评分 上传',
  },
  {
    title: '浏览简历社区',
    desc: '查看公开简历并互动',
    icon: 'group',
    route: 'community',
    keywords: '社区 点赞 收藏 评论 公开',
  },
  {
    title: '查看匹配分析',
    desc: '查看简历与岗位的差距',
    icon: 'chart',
    route: 'match',
    keywords: '匹配 分析 差距 分数',
  },
]

const helpFaqs = [
  {
    question: '为什么社区里看不到自己的公开简历？',
    answer: '社区列表只展示其他用户公开的简历；自己的公开状态、浏览量和互动数据在“我的简历”里查看。',
    keywords: '社区 自己 公开 简历 看不到',
  },
  {
    question: '生成后的简历保存在哪里？',
    answer: '点击生成后，简历会保存到“我的简历”，可继续下载、分享、公开或删除。',
    keywords: '生成 保存 我的简历 下载 分享 删除',
  },
  {
    question: 'AI 分析很慢或失败怎么办？',
    answer: '先检查后端服务和 AI 配置是否可用；失败时系统会返回明确错误，并尽量使用本地规则兜底。',
    keywords: 'ai 分析 失败 超时 配置',
  },
  {
    question: '简历公开后谁能看到？',
    answer: '设置为公开后，其他登录用户可在简历社区查看、点赞、收藏和评论，后续可扩展公开范围控制。',
    keywords: '公开 权限 社区 点赞 评论 收藏',
  },
]

const helpAssistantSuggestions = [
  '上传简历分享会泄露手机号吗？',
  '系统会参考哪些资料？',
  '怎么让简历公开到社区？',
]

const isNavActive = (itemRoute) => {
  const path = '/' + itemRoute
  return currentRoute.path === path
    || (currentRoute.path === '/preview' && path === '/generate')
    || (itemRoute === 'community' && currentRoute.path.startsWith('/community/'))
}

const loadNotificationCount = async () => {
  try {
    notificationUnreadCount.value = Number(await api.getNotificationUnreadCount()) || 0
  } catch (error) {
    console.warn('Failed to load notification count', error)
  }
}

const loadProfileSummary = async () => {
  try {
    currentProfile.value = await api.getProfile()
  } catch (error) {
    console.warn('Failed to load profile summary', error)
    currentProfile.value = null
  }
}

const loadNotifications = async () => {
  notificationLoading.value = true
  notificationError.value = ''
  try {
    notifications.value = await api.getNotifications()
  } catch (error) {
    console.warn('Failed to load notifications', error)
    notificationError.value = error.message || '通知加载失败'
  } finally {
    notificationLoading.value = false
  }
}

const toggleNotifications = async () => {
  notificationOpen.value = !notificationOpen.value
  if (notificationOpen.value) {
    helpOpen.value = false
  }
  if (!notificationOpen.value) {
    return
  }
  await loadNotifications()
  if (!notificationError.value && notificationUnreadCount.value > 0) {
    await markNotificationsAsRead()
  }
}

const markNotificationsAsRead = async () => {
  try {
    await api.markNotificationsRead()
    notificationUnreadCount.value = 0
    notifications.value = notifications.value.map((item) => ({ ...item, read: true }))
  } catch (error) {
    console.warn('Failed to mark notifications as read', error)
  }
}

const openNotification = (item) => {
  if (item?.type === 'CONTACT_REQUEST') {
    return
  }
  notificationOpen.value = false
  if (item?.resumeId) {
    router.push(`/community/${encodeURIComponent(item.resumeId)}`)
  }
}

const notificationIcon = (type) => {
  if (type === 'LIKE') return 'heart'
  if (type === 'FAVORITE') return 'bookmark'
  if (type === 'COMMENT') return 'comment'
  if (type === 'CONTACT_REQUEST') return 'key'
  return 'bell'
}

const notificationTypeClass = (type) => {
  if (type === 'LIKE') return 'like'
  if (type === 'FAVORITE') return 'favorite'
  if (type === 'COMMENT') return 'comment'
  if (type === 'CONTACT_REQUEST') return 'contact-request'
  return 'default'
}

const approveContactAccess = async (item) => {
  if (!item?.resumeId || !item?.id || contactApprovalBusyId.value) return
  contactApprovalBusyId.value = item.id
  try {
    await api.approveResumeContactAccess(item.resumeId, item.id)
    approvedNotificationIds.value = new Set([...approvedNotificationIds.value, item.id])
    notificationUnreadCount.value = Math.max(0, notificationUnreadCount.value - 1)
    notifications.value = notifications.value.map((notification) =>
      notification.id === item.id ? { ...notification, read: true } : notification,
    )
  } catch (error) {
    notificationError.value = error.message || '联系方式授权失败，请刷新后重试'
  } finally {
    contactApprovalBusyId.value = ''
  }
}

const toggleHelp = () => {
  helpOpen.value = !helpOpen.value
  if (helpOpen.value) {
    notificationOpen.value = false
  }
}

const openHelpRoute = (route) => {
  helpOpen.value = false
  go(route)
}

const askHelpAssistant = async (preset = '') => {
  const question = (preset || helpAssistantQuestion.value).trim()
  if (!question || helpAssistantLoading.value) {
    return
  }
  helpMessages.value.push({
    role: 'user',
    content: question,
  })
  helpAssistantQuestion.value = ''
  helpAssistantError.value = ''
  helpAssistantLoading.value = true
  try {
    const result = await api.askHelpAssistant({ question })
    helpMessages.value.push({
      role: 'assistant',
      content: result?.answer || '暂时没有可用回答。',
    })
  } catch (error) {
    console.warn('Failed to ask help assistant', error)
    helpAssistantError.value = error.message || 'AI 助手暂时不可用'
    helpMessages.value.push({
      role: 'assistant',
      content: 'AI 助手暂时不可用，请稍后重试，或先查看常见问题和常用入口。',
    })
  } finally {
    helpAssistantLoading.value = false
  }
}

const renderMarkdown = (value) => {
  const lines = escapeHtml(String(value || '')).split(/\r?\n/)
  const blocks = []
  let listItems = []
  let codeLines = []
  let inCodeBlock = false

  const flushList = () => {
    if (!listItems.length) return
    blocks.push(`<ul>${listItems.map((item) => `<li>${formatInlineMarkdown(item)}</li>`).join('')}</ul>`)
    listItems = []
  }

  const flushCodeBlock = () => {
    if (!codeLines.length) return
    blocks.push(`<pre><code>${codeLines.join('\n')}</code></pre>`)
    codeLines = []
  }

  for (const rawLine of lines) {
    const line = rawLine.trim()
    if (line.startsWith('```')) {
      if (inCodeBlock) {
        flushCodeBlock()
        inCodeBlock = false
      } else {
        flushList()
        inCodeBlock = true
      }
      continue
    }

    if (inCodeBlock) {
      codeLines.push(rawLine)
      continue
    }

    if (!line) {
      flushList()
      continue
    }

    const listMatch = line.match(/^[-*]\s+(.+)$/)
    const orderedMatch = line.match(/^\d+[.)]\s+(.+)$/)
    if (listMatch || orderedMatch) {
      listItems.push((listMatch || orderedMatch)[1])
      continue
    }

    flushList()
    blocks.push(`<p>${formatInlineMarkdown(line)}</p>`)
  }

  flushList()
  if (inCodeBlock) flushCodeBlock()

  return blocks.join('')
}

const formatInlineMarkdown = (value) => String(value || '')
  .replace(/\[([^\]]+)]\((https?:\/\/[^)\s]+)\)/g, '<a href="$2" target="_blank" rel="noreferrer">$1</a>')
  .replace(/`([^`]+)`/g, '<code>$1</code>')
  .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
  .replace(/\*([^*]+)\*/g, '<em>$1</em>')

const escapeHtml = (value) => String(value || '')
  .replace(/&/g, '&amp;')
  .replace(/</g, '&lt;')
  .replace(/>/g, '&gt;')
  .replace(/"/g, '&quot;')
  .replace(/'/g, '&#39;')

const closeFloatingMenusOnOutsideClick = (event) => {
  if (notificationOpen.value && !notificationMenu.value?.contains(event.target)) {
    notificationOpen.value = false
  }
  if (helpOpen.value && !helpMenu.value?.contains(event.target)) {
    helpOpen.value = false
  }
}

onMounted(() => {
  loadNotificationCount()
  loadProfileSummary()
  notificationTimer = window.setInterval(loadNotificationCount, 30000)
  document.addEventListener('click', closeFloatingMenusOnOutsideClick)
  window.addEventListener('resumemate:profile-updated', loadProfileSummary)
})

onBeforeUnmount(() => {
  if (notificationTimer) {
    window.clearInterval(notificationTimer)
  }
  document.removeEventListener('click', closeFloatingMenusOnOutsideClick)
  window.removeEventListener('resumemate:profile-updated', loadProfileSummary)
})

watch(
  () => currentRoute.fullPath,
  () => {
    notificationOpen.value = false
    helpOpen.value = false
    loadNotificationCount()
  }
)
</script>

<style scoped>
.notification-menu {
  position: relative;
}

.help-menu {
  position: relative;
}

.avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: inherit;
}

.notification-button {
  position: relative;
}

.help-button.active,
.notification-button.active {
  color: var(--primary);
  background: rgba(13, 110, 253, 0.1);
}

.notification-badge {
  position: absolute;
  top: 3px;
  right: 2px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 2px solid #fff;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 11px;
  font-weight: 800;
  line-height: 1;
}

.notification-popover {
  position: absolute;
  top: calc(100% + 14px);
  right: -8px;
  z-index: 40;
  width: min(390px, calc(100vw - 32px));
  max-height: 520px;
  overflow: hidden;
  border: 1px solid rgba(148, 163, 184, 0.24);
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 24px 70px rgba(15, 23, 42, 0.16);
  backdrop-filter: blur(20px);
}

.notification-popover::before {
  content: '';
  position: absolute;
  top: -7px;
  right: 22px;
  width: 14px;
  height: 14px;
  transform: rotate(45deg);
  border-left: 1px solid rgba(148, 163, 184, 0.24);
  border-top: 1px solid rgba(148, 163, 184, 0.24);
  background: rgba(255, 255, 255, 0.96);
}

.notification-head {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 18px 18px 14px;
  border-bottom: 1px solid rgba(226, 232, 240, 0.9);
}

.notification-head strong {
  display: block;
  color: #111827;
  font-size: 18px;
  line-height: 1.25;
}

.notification-head span {
  display: block;
  margin-top: 3px;
  color: #64748b;
  font-size: 13px;
}

.notification-read-button {
  flex: 0 0 auto;
  padding: 7px 10px;
  border: 1px solid rgba(13, 110, 253, 0.18);
  border-radius: 999px;
  color: var(--primary);
  background: rgba(13, 110, 253, 0.08);
  font-size: 13px;
  font-weight: 700;
}

.notification-list {
  max-height: 410px;
  overflow-y: auto;
  padding: 8px;
}

.notification-item {
  width: 100%;
  display: grid;
  grid-template-columns: 36px minmax(0, 1fr);
  gap: 12px;
  padding: 12px 10px;
  border: 0;
  border-radius: 14px;
  color: inherit;
  font: inherit;
  cursor: pointer;
  text-align: left;
  background: transparent;
  transition: background 0.16s ease, transform 0.16s ease;
}

.notification-item:hover {
  background: rgba(13, 110, 253, 0.07);
  transform: translateY(-1px);
}

.notification-item.unread .notification-title::after {
  content: '';
  width: 7px;
  height: 7px;
  margin-left: 8px;
  display: inline-block;
  vertical-align: middle;
  border-radius: 999px;
  background: #ef4444;
}

.notification-icon {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  color: #0f172a;
  background: #e2e8f0;
}

.notification-icon.like {
  color: #e11d48;
  background: #ffe4e6;
}

.notification-icon.favorite {
  color: #d97706;
  background: #fef3c7;
}

.notification-icon.comment {
  color: #0d6efd;
  background: #dbeafe;
}

.notification-icon.contact-request {
  color: #7c3aed;
  background: #ede9fe;
}

.notification-body {
  min-width: 0;
  display: grid;
  gap: 4px;
}

.notification-title {
  color: #111827;
  font-size: 14px;
  font-weight: 800;
  line-height: 1.35;
}

.notification-content {
  color: #475569;
  font-size: 13px;
  line-height: 1.5;
}

.notification-time {
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.4;
}

.notification-actions {
  display: block;
  padding-top: 4px;
}

.notification-approve-button {
  min-height: 30px;
  padding: 0 10px;
  border: 1px solid rgba(13, 110, 253, 0.22);
  border-radius: 8px;
  color: #0d6efd;
  background: #eff6ff;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}

.notification-approve-button:hover:not(:disabled) {
  color: #fff;
  background: #0d6efd;
}

.notification-approve-button:disabled {
  color: #64748b;
  background: #f1f5f9;
  cursor: default;
}

.notification-state {
  padding: 42px 18px;
  color: #64748b;
  text-align: center;
  font-size: 14px;
}

.notification-state.error {
  color: #dc2626;
}

.help-popover {
  position: absolute;
  top: calc(100% + 14px);
  right: -8px;
  z-index: 42;
  width: min(430px, calc(100vw - 32px));
  max-height: min(660px, calc(100vh - 96px));
  overflow-y: auto;
  padding: 16px;
  border: 1px solid rgba(148, 163, 184, 0.24);
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.97);
  box-shadow: 0 24px 70px rgba(15, 23, 42, 0.16);
  backdrop-filter: blur(20px);
}

.help-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 2px 2px 14px;
}

.help-head strong {
  display: block;
  color: #111827;
  font-size: 20px;
  line-height: 1.25;
}

.help-head span {
  display: block;
  margin-top: 5px;
  color: #64748b;
  font-size: 13px;
}

.help-close-button {
  width: 32px;
  height: 32px;
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 999px;
  color: #64748b;
  background: #f1f5f9;
}

.help-close-button:hover {
  color: #0f172a;
  background: #e2e8f0;
}

.help-section {
  margin-top: 18px;
}

.help-section h3 {
  margin: 0 0 10px;
  color: #334155;
  font-size: 13px;
  font-weight: 800;
}

.help-section-toggle {
  width: 100%;
  min-height: 38px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
  padding: 0 2px;
  color: #334155;
  background: transparent;
  font-size: 13px;
  font-weight: 850;
  text-align: left;
}

.help-section-toggle span:last-child {
  flex: 0 0 auto;
  color: #0d6efd;
  font-size: 12px;
  font-weight: 800;
}

.help-section-toggle:hover {
  color: #0d6efd;
}

.help-section-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.help-section-title h3 {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin: 0;
}

.help-section-title span {
  flex: 0 0 auto;
  color: #0d6efd;
  font-size: 12px;
  font-weight: 800;
}

.help-ai-section {
  padding: 12px;
  border: 1px solid rgba(13, 110, 253, 0.18);
  border-radius: 16px;
  background: linear-gradient(180deg, rgba(239, 246, 255, 0.82), rgba(255, 255, 255, 0.96));
}

.help-chat-log {
  max-height: 230px;
  display: grid;
  gap: 8px;
  overflow-y: auto;
  padding: 2px 2px 6px;
}

.help-chat-message {
  max-width: 92%;
  padding: 9px 11px;
  border-radius: 14px;
  color: #334155;
  background: #fff;
  box-shadow: 0 8px 22px rgba(15, 23, 42, 0.06);
}

.help-chat-message.user {
  justify-self: end;
  color: #fff;
  background: #0d6efd;
}

.help-chat-message.assistant {
  justify-self: start;
}

.help-chat-message.loading .help-chat-content p::after {
  content: '';
  width: 18px;
  display: inline-block;
  animation: helpTyping 1.2s steps(3, end) infinite;
}

.help-chat-content :deep(p) {
  margin: 0;
  overflow-wrap: anywhere;
  font-size: 13px;
  line-height: 1.55;
}

.help-chat-content :deep(p + p),
.help-chat-content :deep(p + ul),
.help-chat-content :deep(ul + p),
.help-chat-content :deep(pre + p),
.help-chat-content :deep(p + pre) {
  margin-top: 7px;
}

.help-chat-content :deep(ul) {
  margin: 0;
  padding-left: 18px;
  overflow-wrap: anywhere;
  font-size: 13px;
  line-height: 1.6;
}

.help-chat-content :deep(li + li) {
  margin-top: 4px;
}

.help-chat-content :deep(code) {
  padding: 1px 5px;
  border-radius: 6px;
  color: #0758d8;
  background: rgba(13, 110, 253, 0.1);
  font-family: "Consolas", "Courier New", monospace;
  font-size: 12px;
}

.help-chat-content :deep(pre) {
  max-width: 100%;
  margin: 0;
  padding: 9px 10px;
  overflow-x: auto;
  border-radius: 10px;
  background: #0f172a;
}

.help-chat-content :deep(pre code) {
  padding: 0;
  color: #e2e8f0;
  background: transparent;
}

.help-chat-content :deep(strong) {
  font-weight: 850;
}

.help-chat-content :deep(a) {
  color: #0d6efd;
  font-weight: 800;
  text-decoration: none;
}

.help-chat-message.user .help-chat-content :deep(a),
.help-chat-message.user .help-chat-content :deep(code) {
  color: #fff;
  background: rgba(255, 255, 255, 0.16);
}

.help-ai-suggestions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 10px;
}

.help-ai-suggestions button {
  padding: 6px 9px;
  border: 1px solid rgba(13, 110, 253, 0.18);
  border-radius: 999px;
  color: #1d4ed8;
  background: #eff6ff;
  font-size: 12px;
  font-weight: 750;
}

.help-ai-suggestions button:hover {
  border-color: rgba(13, 110, 253, 0.34);
  background: #dbeafe;
}

.help-ai-form {
  min-height: 42px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 38px;
  gap: 8px;
  margin-top: 10px;
}

.help-ai-form input {
  width: 100%;
  min-width: 0;
  padding: 0 12px;
  border: 1px solid rgba(148, 163, 184, 0.28);
  border-radius: 12px;
  outline: 0;
  color: #111827;
  background: #fff;
  font-size: 13px;
}

.help-ai-form input:focus {
  border-color: rgba(13, 110, 253, 0.42);
  box-shadow: 0 0 0 4px rgba(13, 110, 253, 0.1);
}

.help-ai-form button {
  width: 38px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  color: #fff;
  background: #0d6efd;
}

.help-ai-form button:disabled {
  cursor: not-allowed;
  opacity: 0.48;
}

.help-ai-error {
  margin: 8px 0 0;
  color: #dc2626;
  font-size: 12px;
  line-height: 1.45;
}

@keyframes helpTyping {
  0% {
    content: '';
  }

  33% {
    content: '.';
  }

  66% {
    content: '..';
  }

  100% {
    content: '...';
  }
}

.help-action-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.help-action {
  min-height: 84px;
  display: grid;
  grid-template-columns: 34px minmax(0, 1fr);
  gap: 10px;
  align-items: start;
  padding: 12px;
  border: 1px solid rgba(226, 232, 240, 0.95);
  border-radius: 14px;
  color: #111827;
  text-align: left;
  background: #fff;
  transition: border-color 0.16s ease, box-shadow 0.16s ease, transform 0.16s ease;
}

.help-action:hover {
  border-color: rgba(13, 110, 253, 0.32);
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.08);
  transform: translateY(-1px);
}

.help-action-icon {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  color: var(--primary);
  background: rgba(13, 110, 253, 0.1);
}

.help-action strong {
  display: block;
  overflow-wrap: anywhere;
  font-size: 14px;
  line-height: 1.35;
}

.help-action small {
  display: block;
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.45;
}

.help-faq {
  border-top: 1px solid rgba(226, 232, 240, 0.95);
}

.help-faq:last-child {
  border-bottom: 1px solid rgba(226, 232, 240, 0.95);
}

.help-faq summary {
  cursor: pointer;
  padding: 12px 2px;
  color: #111827;
  font-size: 14px;
  font-weight: 750;
  list-style: none;
}

.help-faq summary::-webkit-details-marker {
  display: none;
}

.help-faq summary::after {
  content: '+';
  float: right;
  color: #64748b;
  font-weight: 800;
}

.help-faq[open] summary::after {
  content: '-';
}

.help-faq p {
  margin: 0;
  padding: 0 2px 14px;
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
}

.help-footer {
  display: flex;
  gap: 10px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid rgba(226, 232, 240, 0.95);
}

.help-footer button,
.help-footer a {
  flex: 1;
  min-height: 40px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border: 1px solid rgba(13, 110, 253, 0.18);
  border-radius: 12px;
  color: var(--primary);
  background: rgba(13, 110, 253, 0.08);
  font-size: 13px;
  font-weight: 800;
  text-decoration: none;
}

.help-footer button:hover,
.help-footer a:hover {
  border-color: rgba(13, 110, 253, 0.34);
  background: rgba(13, 110, 253, 0.12);
}

@media (max-width: 720px) {
  .help-popover,
  .notification-popover {
    position: fixed;
    top: 72px;
    right: 16px;
    left: 16px;
    width: auto;
  }

  .notification-popover::before {
    display: none;
  }

  .help-action-grid {
    grid-template-columns: 1fr;
  }
}
</style>
