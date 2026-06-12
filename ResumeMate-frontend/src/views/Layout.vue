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
            <button class="icon-button"><Icon name="bell" :size="24" /></button>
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
import { computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import Icon from '../components/Icon.vue'
import { navItems } from '../data'

const router = useRouter()
const currentRoute = useRoute()

const go = (target) => {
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

const isNavActive = (itemRoute) => {
  const path = '/' + itemRoute
  return currentRoute.path === path
    || (currentRoute.path === '/preview' && path === '/generate')
    || (itemRoute === 'community' && currentRoute.path.startsWith('/community/'))
}
</script>
