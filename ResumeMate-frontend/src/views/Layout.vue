<template>
  <section class="app-shell">
    <aside class="sidebar">
      <div class="brand" @click="go('dashboard')">
        <div class="brand-icon">
          <img src="@/assets/logo.png" class="logo-img" alt="logo" draggable="false">
        </div>
        <div>
          <h1>ResumeMate</h1>
          <p>您的简历伴侣</p>
        </div>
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

      <button class="generate-button" :class="{ active: currentRoute.path === '/generate' }" @click="go('generate')">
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
            <button class="soft-button" @click="go('generate')"><Icon name="style" :size="20" />切换模板</button>
            <button class="soft-button" @click="saveVersion"><Icon name="save" :size="20" />保存当前版本</button>
            <span class="toolbar-divider"></span>
            <button class="outline-button" @click="exportWord"><Icon name="word" :size="20" />导出 Word</button>
            <button class="primary-button compact" @click="exportPdf"><Icon name="pdf" :size="20" />导出 PDF</button>
          </div>
        </template>
        <template v-else>
          <h2 class="system-title"></h2>
          <div class="topbar-actions">
            <div v-if="showSearch" class="top-search">
              <Icon name="search" :size="20" />
              <input placeholder="搜索..." />
            </div>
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
                  <button
                    v-for="item in notifications"
                    :key="item.id"
                    type="button"
                    class="notification-item"
                    :class="{ unread: !item.read }"
                    @click="openNotification(item)"
                  >
                    <span class="notification-icon" :class="notificationTypeClass(item.type)">
                      <Icon :name="notificationIcon(item.type)" :size="17" />
                    </span>
                    <span class="notification-body">
                      <span class="notification-title">{{ item.title }}</span>
                      <span class="notification-content">{{ item.content }}</span>
                      <span class="notification-time">{{ item.createdAt }}</span>
                    </span>
                  </button>
                </div>
              </section>
            </div>
            <button class="icon-button" @click="go('settings')"><Icon name="settings" :size="24" /></button>
            <button class="icon-button"><Icon name="help" :size="24" /></button>
            <div class="avatar clickable" @click="go('personal')"><Icon name="user" :size="20" /></div>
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
const notificationOpen = ref(false)
const notificationLoading = ref(false)
const notificationError = ref('')
const notificationUnreadCount = ref(0)
const notifications = ref([])
let notificationTimer = null

const go = (target) => {
  notificationOpen.value = false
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
const showSearch = computed(() => ['/skills', '/generate'].includes(currentRoute.path))
const notificationUnreadLabel = computed(() => (notificationUnreadCount.value > 99 ? '99+' : String(notificationUnreadCount.value)))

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
  notificationOpen.value = false
  if (item?.resumeId) {
    router.push(`/community/${encodeURIComponent(item.resumeId)}`)
  }
}

const notificationIcon = (type) => {
  if (type === 'LIKE') return 'heart'
  if (type === 'FAVORITE') return 'bookmark'
  if (type === 'COMMENT') return 'comment'
  return 'bell'
}

const notificationTypeClass = (type) => {
  if (type === 'LIKE') return 'like'
  if (type === 'FAVORITE') return 'favorite'
  if (type === 'COMMENT') return 'comment'
  return 'default'
}

const closeNotificationsOnOutsideClick = (event) => {
  if (!notificationOpen.value || notificationMenu.value?.contains(event.target)) {
    return
  }
  notificationOpen.value = false
}

onMounted(() => {
  loadNotificationCount()
  notificationTimer = window.setInterval(loadNotificationCount, 30000)
  document.addEventListener('click', closeNotificationsOnOutsideClick)
})

onBeforeUnmount(() => {
  if (notificationTimer) {
    window.clearInterval(notificationTimer)
  }
  document.removeEventListener('click', closeNotificationsOnOutsideClick)
})

watch(
  () => currentRoute.fullPath,
  () => {
    notificationOpen.value = false
    loadNotificationCount()
  }
)
</script>

<style scoped>
.notification-menu {
  position: relative;
}

.notification-button {
  position: relative;
}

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
  border-radius: 14px;
  color: inherit;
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

.notification-state {
  padding: 42px 18px;
  color: #64748b;
  text-align: center;
  font-size: 14px;
}

.notification-state.error {
  color: #dc2626;
}

@media (max-width: 720px) {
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
}
</style>
