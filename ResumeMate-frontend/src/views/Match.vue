<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>高级匹配度解析</h1>
      <p>针对「资深前端开发工程师」岗位的深度AI分析报告</p>
    </div>
    <div class="match-top-grid">
      <article class="glass-card score-card">
        <h2>总匹配分数</h2>
        <div class="score-ring"><div><strong>{{ matchReport.totalScore }}</strong><span>分</span></div></div>
        <span class="score-chip"><Icon name="chart" :size="16" />{{ matchReport.percentile }}</span>
      </article>
      <article class="glass-card radar-card">
        <div class="card-line">
          <h2>能力维度对比评估</h2>
          <button class="small-link">查看详细雷达图 <Icon name="back" :size="16" /></button>
        </div>
        <div class="radar-visual">
          <div class="radar-grid-shape"></div>
          <div class="radar-shape current"></div>
          <div class="radar-shape target"></div>
          <div class="radar-legend">
            <span><i class="legend-current"></i>当前能力</span>
            <span><i class="legend-target"></i>岗位基准</span>
          </div>
        </div>
      </article>
    </div>
    <div class="metric-grid">
      <article v-for="metric in matchReport.metrics" :key="metric.label" class="metric-card">
        <div class="tone-badge" :class="`tone-${metric.tone}`"><Icon :name="metric.icon" :size="24" /></div>
        <div class="metric-main">
          <div class="card-line">
            <span>{{ metric.label }}</span>
            <strong>{{ metric.value }}%</strong>
          </div>
          <div class="meter-track"><span :style="progressStyle(metric.value)"></span></div>
        </div>
      </article>
    </div>
    <div class="split-grid match-bottom">
      <article class="glass-card missing-card">
        <h2><Icon name="warning" :size="28" />缺失技能清单</h2>
        <div class="chip-row">
          <span
            v-for="(skill, index) in matchReport.missingSkills"
            :key="skill"
            :class="index < 2 ? 'danger-chip' : 'gray-chip'"
          >
            <Icon :name="index < 2 ? 'close' : 'info'" :size="16" />{{ skill }}
          </span>
        </div>
        <p class="diagnosis"><strong>AI 诊断：</strong>{{ matchReport.diagnosis }}</p>
      </article>
      <article class="glass-card advice-card">
        <h2><Icon name="lightbulb" :size="28" />优化方向建议</h2>
        <div v-for="(step, index) in matchReport.adviceSteps" :key="step.title" class="advice-step">
          <b>{{ index + 1 }}</b>
          <div>
            <strong>{{ step.title }}</strong>
            <p>{{ step.detail }}</p>
          </div>
        </div>
        <button class="primary-button pale" :disabled="applying" @click="applyAdvice">
          <Icon name="sparkle" :size="20" />{{ applying ? '正在应用...' : '一键应用建议到简历' }}
        </button>
      </article>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { matchMetrics as fallbackMatchMetrics } from '../data'
import { api } from '../api'
import { applyOptimizationSuggestions, getStoredResume, storeResume } from '../resumeWorkflow'
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const matchReport = ref({
  totalScore: 82,
  percentile: '超过 76% 候选人',
  metrics: fallbackMatchMetrics,
  missingSkills: ['WebGL 性能优化', 'Rust 跨端开发', '微前端架构 (部分符合)'],
  diagnosis: '核心前端框架能力扎实，但在高性能图形渲染（WebGL）方向缺乏实战项目支撑，这可能在筛选环节成为短板。',
  adviceSteps: [
    {
      title: '强化架构设计描述',
      detail: '在「电商重构项目」中，补充关于微前端架构的具体落地细节，强调组件复用率和加载性能的提升数据。',
    },
    {
      title: '补充技术广度关键词',
      detail: 'JD中多次提到工程化体系建设，建议在技能列表中显式添加 Webpack/Vite 插件开发相关经历。',
    },
  ],
})
const applying = ref(false)

const progressStyle = (value) => ({ width: `${value}%` })

const applyAdvice = async () => {
  try {
    applying.value = true
    const [resume, suggestions] = await Promise.all([
      getStoredResume() ? Promise.resolve(getStoredResume()) : api.getGeneratedResume(),
      api.getOptimizeSuggestions(),
    ])
    storeResume(applyOptimizationSuggestions(resume, suggestions))
    router.push('/preview')
  } catch (error) {
    console.warn('Failed to apply match advice', error)
  } finally {
    applying.value = false
  }
}

onMounted(async () => {
  try {
    matchReport.value = await api.analyzeMatch({
      targetRole: getStoredResume()?.title || '高级前端开发工程师',
    })
  } catch (error) {
    console.warn('Failed to load match report', error)
  }
})
</script>
