<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>欢迎回来，开启你的智能求职之旅</h1>
      <p>系统已准备就绪，今天想优化哪份简历？</p>
    </div>

    <div class="stat-grid">
      <article v-for="stat in dashboardStats" :key="stat.label" class="stat-card">
        <div class="tone-badge" :class="`tone-${stat.tone}`">
          <Icon :name="stat.icon" :size="28" />
        </div>
        <div>
          <p>{{ stat.label }}</p>
          <strong>{{ stat.value }} <span>{{ stat.unit }}</span></strong>
        </div>
      </article>
    </div>

    <section>
      <h2 class="section-title">快捷功能区</h2>
      <div class="quick-grid">
        <button
          v-for="action in quickActions"
          :key="action.title"
          type="button"
          class="quick-card"
          :class="{ featured: action.featured }"
          @click="go(`${action.route}`)"
        >
          <span class="quick-icon"><Icon :name="action.icon" :size="26" /></span>
          <strong>{{ action.title }}</strong>
          <p>{{ action.desc }}</p>
        </button>
      </div>
    </section>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { dashboardStats, quickActions } from '../data'
import { useRouter } from 'vue-router'

const router = useRouter()
const go = (target) => {
  router.push('/' + target)
}
</script>
