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
          :disabled="analyzing && isAnalyzeAction(action)"
          @click="handleQuickAction(action)"
        >
          <span class="quick-icon"><Icon :name="action.icon" :size="26" /></span>
          <strong>{{ analyzing && isAnalyzeAction(action) ? '正在分析...' : action.title }}</strong>
          <p>{{ action.desc }}</p>
        </button>
      </div>
      <p v-if="analysisMessage" class="quick-feedback">{{ analysisMessage }}</p>
    </section>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { quickActions as fallbackActions } from '../data'
import { api } from '../api'
import { storeOptimizeSuggestions, storeResume } from '../resumeWorkflow'
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const dashboardStats = ref([])
const quickActions = ref(fallbackActions)
const analyzing = ref(false)
const analysisMessage = ref('')
const router = useRouter()
const go = (target) => {
  router.push('/' + target)
}

const isAnalyzeAction = (action) => action.route === 'analyze-current'

const normalizeQuickActions = (actions = []) =>
  actions.map((action) => {
    if (action.route === 'analyze-current' || (action.featured && action.route === 'generate')) {
      return {
        ...action,
        title: 'AI一键分析',
        desc: '分析当前填写内容并生成优化建议',
        route: 'analyze-current',
        featured: true,
      }
    }
    return action
  })

const handleQuickAction = async (action) => {
  if (!isAnalyzeAction(action)) {
    go(action.route)
    return
  }

  await analyzeCurrentResume()
}

const analyzeCurrentResume = async () => {
  if (analyzing.value) {
    return
  }

  analyzing.value = true
  analysisMessage.value = '正在读取当前填写内容并生成分析结果...'
  try {
    const currentResume = await api.getGeneratedResume()
    const targetRole = currentResume?.title || '通用岗位'
    const generatedResume = await api.generateResume({
      templateTitle: '简洁模板',
      targetRole,
    })
    const suggestions = await api.optimizeResume({
      targetRole: generatedResume?.title || targetRole,
    })
    storeResume(generatedResume)
    storeOptimizeSuggestions(suggestions)
    analysisMessage.value = '分析完成，正在打开优化建议...'
    router.push('/optimize')
  } catch (error) {
    console.warn('Failed to analyze current resume', error)
    analysisMessage.value = '分析失败，请确认后端服务已启动后重试。'
  } finally {
    analyzing.value = false
  }
}

onMounted(async () => {
  try {
    const dashboard = await api.getDashboard()
    dashboardStats.value = dashboard.stats
    quickActions.value = normalizeQuickActions(dashboard.quickActions)
  } catch (error) {
    console.warn('Failed to load dashboard data', error)
  }
})
</script>
