<template>
  <section class="page-container dashboard-page">
    <header class="dashboard-heading">
      <div>
        <p class="dashboard-eyebrow">个人求职数据</p>
        <h1>数据看板</h1>
        <p>统计当前账号的简历资产、生成质量与社区反馈。</p>
      </div>
      <div class="dashboard-heading-actions">
        <span v-if="analytics?.updatedAt" class="dashboard-updated">更新于 {{ analytics.updatedAt }}</span>
        <button
          type="button"
          class="dashboard-refresh"
          :disabled="loading"
          title="刷新统计数据"
          @click="loadAnalytics"
        >
          <Icon name="sync" :size="18" :class="{ spinning: loading }" />
          <span>{{ loading ? '统计中' : '刷新' }}</span>
        </button>
      </div>
    </header>

    <section class="dashboard-filter-bar" aria-label="数据筛选条件">
      <div class="dashboard-period-switch" aria-label="快捷时间范围">
        <button
          v-for="preset in periodPresets"
          :key="preset.days"
          type="button"
          :class="{ active: activePreset === preset.days }"
          @click="applyPreset(preset.days)"
        >
          {{ preset.label }}
        </button>
      </div>

      <label class="dashboard-filter-field date-field">
        <span>开始日期</span>
        <input v-model="filters.from" type="date" :max="filters.to || todayValue" />
      </label>
      <label class="dashboard-filter-field date-field">
        <span>结束日期</span>
        <input v-model="filters.to" type="date" :min="filters.from" :max="todayValue" />
      </label>
      <label class="dashboard-filter-field">
        <span>生成状态</span>
        <select v-model="filters.status" @change="loadAnalytics">
          <option v-for="option in filterOptions.statuses" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </label>
      <label class="dashboard-filter-field">
        <span>岗位方向</span>
        <select v-model="filters.department" @change="loadAnalytics">
          <option v-for="option in filterOptions.departments" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </label>
      <label class="dashboard-filter-field">
        <span>简历来源</span>
        <select v-model="filters.source" @change="loadAnalytics">
          <option v-for="option in filterOptions.sources" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </label>
      <button type="button" class="dashboard-apply" :disabled="loading" @click="loadAnalytics">
        <Icon name="filter" :size="17" />
        应用筛选
      </button>
    </section>

    <div v-if="loadError" class="dashboard-error" role="alert">
      <Icon name="warning" :size="20" />
      <span>{{ loadError }}</span>
      <button type="button" @click="loadAnalytics">重试</button>
    </div>

    <section class="dashboard-metrics" aria-label="核心数据指标">
      <template v-if="analytics?.metrics?.length">
        <article
          v-for="metric in analytics.metrics"
          :key="metric.key"
          class="dashboard-metric"
          :class="`tone-${metric.tone}`"
        >
          <span class="dashboard-metric-icon">
            <Icon :name="metricIcon(metric.key)" :size="21" />
          </span>
          <div class="dashboard-metric-copy">
            <span>{{ metric.label }}</span>
            <strong>
              {{ metric.value }}
              <small v-if="metric.value !== '--'">{{ metric.unit }}</small>
            </strong>
            <p>{{ metric.description }}</p>
          </div>
        </article>
      </template>
      <template v-else>
        <article v-for="index in 4" :key="index" class="dashboard-metric skeleton-card" aria-hidden="true">
          <span class="skeleton-block skeleton-icon" />
          <span class="skeleton-block skeleton-copy" />
        </article>
      </template>
    </section>

    <section class="dashboard-chart-grid" aria-label="数据可视化">
      <article class="dashboard-panel trend-panel">
        <header class="dashboard-panel-head">
          <div>
            <h2>简历与生成趋势</h2>
            <p>{{ analytics?.period?.description || '正在读取统计周期' }}</p>
          </div>
          <span class="dashboard-panel-note">按{{ bucketLabel }}汇总</span>
        </header>
        <DashboardChart
          :option="trendOption"
          :loading="loading"
          :empty="trendTotal === 0"
          :height="330"
          aria-label="简历新增与生成任务趋势图"
        />
      </article>

      <article class="dashboard-panel status-panel">
        <header class="dashboard-panel-head">
          <div>
            <h2>生成任务状态</h2>
            <p>完整呈现排队、生成、完成与失败状态</p>
          </div>
        </header>
        <DashboardChart
          :option="statusOption"
          :loading="loading"
          :empty="statusTotal === 0"
          :height="250"
          aria-label="简历生成任务状态分布图"
        />
        <ul class="dashboard-breakdown-list compact">
          <li v-for="(item, index) in analytics?.taskStatuses || []" :key="item.key">
            <span><i :style="{ background: statusColors[index] }" />{{ item.label }}</span>
            <strong>{{ item.value }}</strong>
          </li>
        </ul>
      </article>

      <article class="dashboard-panel department-panel">
        <header class="dashboard-panel-head">
          <div>
            <h2>岗位方向分布</h2>
            <p>根据简历目标岗位归类，替代无关的组织部门口径</p>
          </div>
        </header>
        <DashboardChart
          :option="departmentOption"
          :loading="loading"
          :empty="departmentTotal === 0"
          :height="290"
          aria-label="简历岗位方向分布图"
        />
      </article>

      <article class="dashboard-panel score-panel">
        <header class="dashboard-panel-head">
          <div>
            <h2>简历评分分布</h2>
            <p>区分未评分与各质量区间，避免平均值掩盖问题</p>
          </div>
        </header>
        <DashboardChart
          :option="scoreOption"
          :loading="loading"
          :empty="scoreTotal === 0"
          :height="290"
          aria-label="简历评分区间分布图"
        />
      </article>

      <article class="dashboard-panel source-panel">
        <header class="dashboard-panel-head">
          <div>
            <h2>简历来源</h2>
            <p>系统生成与用户上传的真实占比</p>
          </div>
        </header>
        <DashboardChart
          :option="sourceOption"
          :loading="loading"
          :empty="sourceTotal === 0"
          :height="210"
          aria-label="简历来源占比图"
        />
        <ul class="dashboard-breakdown-list">
          <li v-for="(item, index) in analytics?.sources || []" :key="item.key">
            <span><i :style="{ background: sourceColors[index] }" />{{ item.label }}</span>
            <strong>{{ item.value }} 份</strong>
          </li>
        </ul>
      </article>
    </section>

    <section class="dashboard-panel activity-panel">
      <header class="dashboard-panel-head">
        <div>
          <h2>最近业务动态</h2>
          <p>当前筛选范围内最近更新的简历和生成任务</p>
        </div>
        <button type="button" class="dashboard-text-button" @click="go('history')">查看历史记录</button>
      </header>
      <div v-if="analytics?.activities?.length" class="dashboard-activity-table">
        <div class="dashboard-activity-head" aria-hidden="true">
          <span>业务对象</span>
          <span>说明</span>
          <span>状态</span>
          <span>更新时间</span>
        </div>
        <div v-for="activity in analytics.activities" :key="`${activity.type}-${activity.id}`" class="dashboard-activity-row">
          <div class="dashboard-activity-title">
            <span class="dashboard-activity-icon">
              <Icon :name="activity.type === 'TASK' ? 'sync' : 'document'" :size="18" />
            </span>
            <strong>{{ activity.title }}</strong>
          </div>
          <span class="dashboard-activity-description">{{ activity.description }}</span>
          <span class="dashboard-status" :class="activity.status.toLowerCase()">{{ activity.statusLabel }}</span>
          <time>{{ activity.occurredAt }}</time>
        </div>
      </div>
      <div v-else class="dashboard-table-empty">
        <Icon name="history" :size="25" />
        <strong>当前条件下暂无业务动态</strong>
        <span>可以调整筛选条件，或先生成、上传一份简历。</span>
      </div>
    </section>

    <section class="dashboard-shortcuts">
      <header class="dashboard-section-heading">
        <div>
          <h2>快捷入口</h2>
          <p>继续完善资料、分析岗位或管理简历。</p>
        </div>
        <span v-if="analysisMessage" class="dashboard-action-feedback">{{ analysisMessage }}</span>
      </header>
      <div class="dashboard-shortcut-grid">
        <button
          v-for="action in quickActions"
          :key="action.title"
          type="button"
          class="dashboard-shortcut"
          :class="{ featured: action.featured }"
          :disabled="analyzing && isAnalyzeAction(action)"
          @click="handleQuickAction(action)"
        >
          <span><Icon :name="action.icon" :size="19" /></span>
          <div>
            <strong>{{ analyzing && isAnalyzeAction(action) ? '正在分析...' : action.title }}</strong>
            <small>{{ action.desc }}</small>
          </div>
        </button>
      </div>
    </section>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import DashboardChart from '../components/DashboardChart.vue'
import Icon from '../components/Icon.vue'
import { quickActions as fallbackActions } from '../data'
import { storeOptimizeSuggestions, storeResume } from '../resumeWorkflow'

const DAY_MILLISECONDS = 24 * 60 * 60 * 1000
const statusColors = ['#f59e0b', '#0ea5e9', '#16a34a', '#dc2626']
const sourceColors = ['#0d6efd', '#14b8a6']
const periodPresets = [
  { days: 30, label: '近30天' },
  { days: 90, label: '近90天' },
  { days: 180, label: '近半年' },
  { days: 365, label: '近一年' },
]

const fallbackFilterOptions = {
  statuses: [
    { value: 'ALL', label: '全部状态' },
    { value: 'QUEUED', label: '排队中' },
    { value: 'PROCESSING', label: '生成中' },
    { value: 'COMPLETED', label: '已完成' },
    { value: 'FAILED', label: '失败' },
  ],
  departments: [
    { value: 'ALL', label: '全部岗位方向' },
    { value: 'TECH', label: '技术研发' },
    { value: 'PRODUCT', label: '产品与设计' },
    { value: 'OPERATIONS', label: '运营与市场' },
    { value: 'SUPPORT', label: '职能与管理' },
    { value: 'OTHER', label: '其他岗位' },
  ],
  sources: [
    { value: 'ALL', label: '全部来源' },
    { value: 'GENERATED', label: '系统生成' },
    { value: 'UPLOADED', label: '用户上传' },
  ],
}

const router = useRouter()
const todayValue = formatDate(new Date())
const filters = reactive({
  from: formatDate(addDays(new Date(), -179)),
  to: todayValue,
  status: 'ALL',
  department: 'ALL',
  source: 'ALL',
})
const analytics = ref(null)
const quickActions = ref(fallbackActions)
const loading = ref(false)
const loadError = ref('')
const analyzing = ref(false)
const analysisMessage = ref('')
let analyticsRequestSequence = 0

const filterOptions = computed(() => analytics.value?.filters || fallbackFilterOptions)
const activePreset = computed(() => {
  const from = parseDate(filters.from)
  const to = parseDate(filters.to)
  if (!from || !to) return 0
  const days = Math.round((to.getTime() - from.getTime()) / DAY_MILLISECONDS) + 1
  return periodPresets.find((item) => item.days === days)?.days || 0
})
const bucketLabel = computed(() => ({ DAY: '日', WEEK: '周', MONTH: '月' }[analytics.value?.period?.bucket] || '周期'))
const trendTotal = computed(() => (analytics.value?.trend || []).reduce(
  (sum, item) => sum + item.generated + item.uploaded + item.completed + item.failed,
  0,
))
const statusTotal = computed(() => sumValues(analytics.value?.taskStatuses))
const departmentTotal = computed(() => sumValues(analytics.value?.departments))
const sourceTotal = computed(() => sumValues(analytics.value?.sources))
const scoreTotal = computed(() => sumValues(analytics.value?.scoreBands))

const trendOption = computed(() => {
  const rows = analytics.value?.trend || []
  return {
    animationDuration: 450,
    color: ['#0d6efd', '#14b8a6', '#16a34a', '#dc2626'],
    tooltip: { trigger: 'axis', backgroundColor: '#0f172a', borderWidth: 0, textStyle: { color: '#fff' } },
    legend: { top: 8, right: 8, itemWidth: 12, itemHeight: 8, textStyle: { color: '#64748b' } },
    grid: { left: 12, right: 18, top: 58, bottom: 10, containLabel: true },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: rows.map((item) => item.label),
      axisLine: { lineStyle: { color: '#cbd5e1' } },
      axisTick: { show: false },
      axisLabel: { color: '#64748b', hideOverlap: true },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: '#64748b' },
      splitLine: { lineStyle: { color: '#eef2f7' } },
    },
    series: [
      { name: '系统生成', type: 'line', smooth: 0.25, symbolSize: 6, data: rows.map((item) => item.generated) },
      { name: '用户上传', type: 'line', smooth: 0.25, symbolSize: 6, data: rows.map((item) => item.uploaded) },
      { name: '任务完成', type: 'line', smooth: 0.25, symbolSize: 6, data: rows.map((item) => item.completed) },
      { name: '任务失败', type: 'line', smooth: 0.25, symbolSize: 6, data: rows.map((item) => item.failed) },
    ],
  }
})

const statusOption = computed(() => ({
  animationDuration: 450,
  color: statusColors,
  tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
  series: [{
    type: 'pie',
    radius: ['54%', '76%'],
    center: ['50%', '48%'],
    avoidLabelOverlap: true,
    label: { show: false },
    emphasis: { scaleSize: 5 },
    data: (analytics.value?.taskStatuses || []).map((item) => ({ name: item.label, value: item.value })),
  }],
}))

const departmentOption = computed(() => {
  const rows = analytics.value?.departments || []
  return {
    animationDuration: 450,
    color: ['#0d6efd'],
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 10, right: 28, top: 18, bottom: 10, containLabel: true },
    xAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: '#64748b' },
      splitLine: { lineStyle: { color: '#eef2f7' } },
    },
    yAxis: {
      type: 'category',
      data: rows.map((item) => item.label).reverse(),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#475569' },
    },
    series: [{
      type: 'bar',
      barMaxWidth: 22,
      data: rows.map((item) => item.value).reverse(),
      itemStyle: { borderRadius: [0, 3, 3, 0] },
      label: { show: true, position: 'right', color: '#475569' },
    }],
  }
})

const scoreOption = computed(() => {
  const rows = analytics.value?.scoreBands || []
  return {
    animationDuration: 450,
    color: ['#14b8a6'],
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 12, right: 12, top: 24, bottom: 14, containLabel: true },
    xAxis: {
      type: 'category',
      data: rows.map((item) => item.label),
      axisLine: { lineStyle: { color: '#cbd5e1' } },
      axisTick: { show: false },
      axisLabel: { color: '#64748b', interval: 0, rotate: rows.length > 5 ? 18 : 0 },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: '#64748b' },
      splitLine: { lineStyle: { color: '#eef2f7' } },
    },
    series: [{
      type: 'bar',
      barMaxWidth: 30,
      data: rows.map((item, index) => ({
        value: item.value,
        itemStyle: { color: index === 0 ? '#94a3b8' : '#14b8a6', borderRadius: [3, 3, 0, 0] },
      })),
    }],
  }
})

const sourceOption = computed(() => ({
  animationDuration: 450,
  color: sourceColors,
  tooltip: { trigger: 'item', formatter: '{b}: {c}份 ({d}%)' },
  series: [{
    type: 'pie',
    radius: ['52%', '75%'],
    center: ['50%', '50%'],
    label: { show: false },
    data: (analytics.value?.sources || []).map((item) => ({ name: item.label, value: item.value })),
  }],
}))

const metricIcon = (key) => ({
  RESUMES: 'file-copy',
  SCORE: 'chart',
  SUCCESS_RATE: 'check',
  ENGAGEMENT: 'group',
}[key] || 'chart')

const applyPreset = (days) => {
  const to = new Date()
  filters.to = formatDate(to)
  filters.from = formatDate(addDays(to, -(days - 1)))
  loadAnalytics()
}

const loadAnalytics = async () => {
  const requestSequence = ++analyticsRequestSequence
  loading.value = true
  loadError.value = ''
  try {
    const response = await api.getDashboardAnalytics({ ...filters })
    if (requestSequence === analyticsRequestSequence) {
      analytics.value = response
    }
  } catch (error) {
    console.warn('Failed to load dashboard analytics', error)
    if (requestSequence === analyticsRequestSequence) {
      loadError.value = error.message || '统计数据加载失败，请确认后端服务和数据库状态。'
    }
  } finally {
    if (requestSequence === analyticsRequestSequence) {
      loading.value = false
    }
  }
}

const loadDashboardConfig = async () => {
  try {
    const dashboard = await api.getDashboard()
    quickActions.value = normalizeQuickActions(dashboard?.quickActions || fallbackActions)
  } catch (error) {
    console.warn('Failed to load dashboard shortcuts', error)
    quickActions.value = normalizeQuickActions(fallbackActions)
  }
}

const go = (target) => router.push('/' + target)
const isAnalyzeAction = (action) => action.route === 'analyze-current'
const normalizeQuickActions = (actions = []) => actions.map((action) => {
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

const waitForGenerationTask = async (taskId) => {
  const deadline = Date.now() + 20 * 60 * 1000
  while (Date.now() < deadline) {
    const task = await api.getResumeGenerationTask(taskId)
    analysisMessage.value = task?.message || '后台正在生成简历，请稍候...'
    if (task?.status === 'COMPLETED') {
      if (!task.resumeId) throw new Error('后台任务已完成，但没有返回简历记录。')
      const archive = await api.getResumeDocument(task.resumeId)
      return archive?.resume
    }
    if (task?.status === 'FAILED') {
      throw new Error(task.error || task.message || '后台简历生成失败。')
    }
    await new Promise((resolve) => window.setTimeout(resolve, 1800))
  }
  throw new Error('后台任务等待超过 20 分钟，请到“我的简历”查看结果。')
}

const analyzeCurrentResume = async () => {
  if (analyzing.value) return
  analyzing.value = true
  analysisMessage.value = '正在读取当前填写内容并生成分析结果...'
  try {
    const currentResume = await api.getGeneratedResume()
    const targetRole = currentResume?.title || '通用岗位'
    const generationTask = await api.generateResume({ templateTitle: '简洁模板', targetRole })
    if (!generationTask?.id) throw new Error('后台生成任务创建失败。')
    const generatedResume = await waitForGenerationTask(generationTask.id)
    if (!generatedResume) throw new Error('后台任务完成，但没有读取到简历内容。')
    const suggestions = await api.optimizeResume({ targetRole: generatedResume?.title || targetRole })
    storeResume(generatedResume)
    storeOptimizeSuggestions(suggestions)
    analysisMessage.value = '分析完成，正在打开优化建议...'
    router.push('/optimize')
  } catch (error) {
    console.warn('Failed to analyze current resume', error)
    analysisMessage.value = error.message || '分析失败，请确认后端服务已启动后重试。'
  } finally {
    analyzing.value = false
  }
}

function addDays(date, amount) {
  const result = new Date(date)
  result.setDate(result.getDate() + amount)
  return result
}

function formatDate(date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function parseDate(value) {
  if (!value) return null
  const parts = value.split('-').map(Number)
  if (parts.length !== 3 || parts.some((part) => !Number.isFinite(part))) return null
  return new Date(parts[0], parts[1] - 1, parts[2])
}

function sumValues(values = []) {
  return values.reduce((sum, item) => sum + Number(item.value || 0), 0)
}

onMounted(() => {
  loadDashboardConfig()
  loadAnalytics()
})
</script>

<style scoped>
.dashboard-page {
  gap: 22px;
}

.dashboard-heading,
.dashboard-heading-actions,
.dashboard-panel-head,
.dashboard-section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}

.dashboard-heading h1 {
  margin: 2px 0 7px;
  color: #0f172a;
  font-size: 36px;
  line-height: 1.15;
  letter-spacing: 0;
}

.dashboard-heading p,
.dashboard-panel-head p,
.dashboard-section-heading p {
  margin: 0;
  color: #64748b;
  line-height: 1.55;
}

.dashboard-eyebrow {
  color: #0d6efd !important;
  font-size: 13px;
  font-weight: 800;
}

.dashboard-heading-actions {
  flex: 0 0 auto;
}

.dashboard-updated {
  color: #94a3b8;
  font-size: 13px;
}

.dashboard-refresh,
.dashboard-apply {
  min-height: 40px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 0 15px;
  border: 1px solid #cbd5e1;
  border-radius: 7px;
  color: #334155;
  background: #fff;
  font-weight: 750;
}

.dashboard-refresh:hover:not(:disabled) {
  border-color: #0d6efd;
  color: #0d6efd;
}

.dashboard-refresh:disabled,
.dashboard-apply:disabled {
  cursor: wait;
  opacity: 0.65;
}

.spinning {
  animation: dashboardSpin 0.9s linear infinite;
}

.dashboard-filter-bar {
  display: grid;
  grid-template-columns: auto repeat(5, minmax(126px, 1fr)) auto;
  gap: 12px;
  align-items: end;
  padding: 16px;
  border: 1px solid #dbe3ee;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.05);
}

.dashboard-period-switch {
  min-height: 40px;
  display: inline-grid;
  grid-template-columns: repeat(4, auto);
  gap: 2px;
  padding: 3px;
  border: 1px solid #dbe3ee;
  border-radius: 7px;
  background: #f8fafc;
}

.dashboard-period-switch button {
  min-width: 62px;
  padding: 0 10px;
  border-radius: 5px;
  color: #64748b;
  background: transparent;
  font-size: 13px;
  font-weight: 750;
}

.dashboard-period-switch button.active {
  color: #0f172a;
  background: #fff;
  box-shadow: 0 1px 4px rgba(15, 23, 42, 0.12);
}

.dashboard-filter-field {
  min-width: 0;
  display: grid;
  gap: 6px;
}

.dashboard-filter-field span {
  color: #64748b;
  font-size: 12px;
  font-weight: 750;
}

.dashboard-filter-field input,
.dashboard-filter-field select {
  width: 100%;
  min-width: 0;
  height: 40px;
  padding: 0 10px;
  border: 1px solid #cbd5e1;
  border-radius: 7px;
  outline: 0;
  color: #1e293b;
  background: #fff;
  font: inherit;
  font-size: 13px;
}

.dashboard-filter-field input:focus,
.dashboard-filter-field select:focus {
  border-color: #0d6efd;
  box-shadow: 0 0 0 3px rgba(13, 110, 253, 0.1);
}

.dashboard-apply {
  border-color: #0d6efd;
  color: #fff;
  background: #0d6efd;
}

.dashboard-apply:hover:not(:disabled) {
  background: #075fd8;
}

.dashboard-error {
  min-height: 48px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  border: 1px solid #fecaca;
  border-radius: 7px;
  color: #b91c1c;
  background: #fff7f7;
  font-size: 14px;
}

.dashboard-error span {
  flex: 1;
}

.dashboard-error button {
  color: #b91c1c;
  font-weight: 800;
  background: transparent;
}

.dashboard-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.dashboard-metric {
  min-width: 0;
  min-height: 126px;
  display: grid;
  grid-template-columns: 42px minmax(0, 1fr);
  gap: 14px;
  align-items: start;
  padding: 18px;
  border: 1px solid #dbe3ee;
  border-top: 3px solid var(--metric-color, #0d6efd);
  border-radius: 8px;
  background: #fff;
}

.dashboard-metric.tone-blue { --metric-color: #0d6efd; --metric-soft: #eaf2ff; }
.dashboard-metric.tone-cyan { --metric-color: #0891b2; --metric-soft: #e6f8fb; }
.dashboard-metric.tone-green { --metric-color: #16a34a; --metric-soft: #eaf8ef; }
.dashboard-metric.tone-orange { --metric-color: #d97706; --metric-soft: #fff5df; }

.dashboard-metric-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 7px;
  color: var(--metric-color, #0d6efd);
  background: var(--metric-soft, #eaf2ff);
}

.dashboard-metric-copy {
  min-width: 0;
}

.dashboard-metric-copy > span {
  color: #64748b;
  font-size: 13px;
  font-weight: 750;
}

.dashboard-metric-copy strong {
  display: block;
  margin-top: 4px;
  overflow-wrap: anywhere;
  color: #0f172a;
  font-size: 30px;
  line-height: 1.1;
}

.dashboard-metric-copy small {
  color: #64748b;
  font-size: 14px;
  font-weight: 650;
}

.dashboard-metric-copy p {
  margin: 7px 0 0;
  overflow-wrap: anywhere;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.45;
}

.skeleton-card {
  align-items: center;
}

.skeleton-block {
  display: block;
  border-radius: 6px;
  background: #e8edf3;
  animation: dashboardPulse 1.2s ease-in-out infinite;
}

.skeleton-icon {
  width: 42px;
  height: 42px;
}

.skeleton-copy {
  width: 80%;
  height: 56px;
}

.dashboard-chart-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 16px;
}

.dashboard-panel {
  min-width: 0;
  padding: 18px;
  border: 1px solid #dbe3ee;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.04);
}

.trend-panel { grid-column: span 8; }
.status-panel { grid-column: span 4; }
.department-panel { grid-column: span 5; }
.score-panel { grid-column: span 4; }
.source-panel { grid-column: span 3; }

.dashboard-panel-head {
  align-items: flex-start;
}

.dashboard-panel-head h2,
.dashboard-section-heading h2 {
  margin: 0 0 5px;
  color: #0f172a;
  font-size: 17px;
  line-height: 1.35;
  letter-spacing: 0;
}

.dashboard-panel-head p,
.dashboard-section-heading p {
  font-size: 13px;
}

.dashboard-panel-note {
  flex: 0 0 auto;
  padding: 5px 8px;
  border-radius: 5px;
  color: #475569;
  background: #f1f5f9;
  font-size: 12px;
  font-weight: 700;
}

.dashboard-breakdown-list {
  display: grid;
  gap: 9px;
  margin: 2px 0 0;
  padding: 0;
  list-style: none;
}

.dashboard-breakdown-list.compact {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.dashboard-breakdown-list li {
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  color: #64748b;
  font-size: 12px;
}

.dashboard-breakdown-list li span {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 7px;
}

.dashboard-breakdown-list i {
  width: 8px;
  height: 8px;
  flex: 0 0 auto;
  border-radius: 50%;
}

.dashboard-breakdown-list strong {
  color: #334155;
}

.activity-panel {
  padding: 0;
  overflow: hidden;
}

.activity-panel > .dashboard-panel-head {
  padding: 18px;
  border-bottom: 1px solid #e6ebf1;
}

.dashboard-text-button {
  color: #0d6efd;
  background: transparent;
  font-size: 13px;
  font-weight: 800;
}

.dashboard-activity-head,
.dashboard-activity-row {
  display: grid;
  grid-template-columns: minmax(190px, 1.15fr) minmax(220px, 1.5fr) 100px 145px;
  gap: 16px;
  align-items: center;
}

.dashboard-activity-head {
  min-height: 42px;
  padding: 0 18px;
  color: #94a3b8;
  background: #f8fafc;
  font-size: 12px;
  font-weight: 750;
}

.dashboard-activity-row {
  min-height: 64px;
  padding: 10px 18px;
  border-top: 1px solid #edf1f5;
}

.dashboard-activity-title {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10px;
}

.dashboard-activity-title strong {
  min-width: 0;
  overflow: hidden;
  color: #1e293b;
  font-size: 14px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dashboard-activity-icon {
  width: 34px;
  height: 34px;
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 6px;
  color: #0d6efd;
  background: #eaf2ff;
}

.dashboard-activity-description,
.dashboard-activity-row time {
  overflow: hidden;
  color: #64748b;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dashboard-status {
  width: fit-content;
  padding: 4px 8px;
  border: 1px solid #dbe3ee;
  border-radius: 5px;
  color: #475569;
  background: #f8fafc;
  font-size: 12px;
  font-weight: 750;
}

.dashboard-status.completed,
.dashboard-status.public {
  border-color: #bbf7d0;
  color: #15803d;
  background: #f0fdf4;
}

.dashboard-status.processing {
  border-color: #bae6fd;
  color: #0369a1;
  background: #f0f9ff;
}

.dashboard-status.queued {
  border-color: #fde68a;
  color: #a16207;
  background: #fffbeb;
}

.dashboard-status.failed {
  border-color: #fecaca;
  color: #b91c1c;
  background: #fff7f7;
}

.dashboard-table-empty {
  min-height: 150px;
  display: grid;
  place-content: center;
  justify-items: center;
  gap: 7px;
  color: #94a3b8;
  text-align: center;
}

.dashboard-table-empty strong {
  color: #475569;
}

.dashboard-table-empty span {
  font-size: 13px;
}

.dashboard-shortcuts {
  display: grid;
  gap: 14px;
}

.dashboard-action-feedback {
  max-width: 460px;
  overflow-wrap: anywhere;
  color: #0d6efd;
  font-size: 13px;
  font-weight: 700;
  text-align: right;
}

.dashboard-shortcut-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.dashboard-shortcut {
  min-width: 0;
  min-height: 82px;
  display: grid;
  grid-template-columns: 36px minmax(0, 1fr);
  gap: 11px;
  align-items: center;
  padding: 13px;
  border: 1px solid #dbe3ee;
  border-radius: 8px;
  color: #1e293b;
  text-align: left;
  background: #fff;
}

.dashboard-shortcut:hover:not(:disabled) {
  border-color: #8ebcff;
  box-shadow: 0 8px 18px rgba(15, 23, 42, 0.06);
}

.dashboard-shortcut.featured {
  border-color: #8ebcff;
  background: #f6f9ff;
}

.dashboard-shortcut > span {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 7px;
  color: #0d6efd;
  background: #eaf2ff;
}

.dashboard-shortcut strong,
.dashboard-shortcut small {
  display: block;
  overflow-wrap: anywhere;
}

.dashboard-shortcut strong {
  font-size: 14px;
}

.dashboard-shortcut small {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.4;
}

@keyframes dashboardSpin {
  to { transform: rotate(360deg); }
}

@keyframes dashboardPulse {
  50% { opacity: 0.55; }
}

@media (max-width: 1380px) {
  .dashboard-filter-bar {
    grid-template-columns: repeat(4, minmax(140px, 1fr));
  }

  .dashboard-period-switch {
    grid-column: span 2;
    width: fit-content;
  }

  .dashboard-apply {
    min-width: 120px;
  }
}

@media (max-width: 1120px) {
  .dashboard-metrics,
  .dashboard-shortcut-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .trend-panel,
  .department-panel,
  .score-panel {
    grid-column: span 8;
  }

  .status-panel,
  .source-panel {
    grid-column: span 4;
  }

  .dashboard-activity-head,
  .dashboard-activity-row {
    grid-template-columns: minmax(180px, 1fr) minmax(200px, 1.3fr) 100px;
  }

  .dashboard-activity-head span:last-child,
  .dashboard-activity-row time {
    display: none;
  }
}

@media (max-width: 760px) {
  .dashboard-heading,
  .dashboard-heading-actions,
  .dashboard-section-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .dashboard-heading h1 {
    font-size: 30px;
  }

  .dashboard-filter-bar {
    grid-template-columns: 1fr 1fr;
  }

  .dashboard-period-switch {
    grid-column: 1 / -1;
    width: 100%;
    grid-template-columns: repeat(4, 1fr);
  }

  .dashboard-period-switch button {
    min-width: 0;
    padding: 0 5px;
  }

  .dashboard-filter-field:not(.date-field) {
    grid-column: 1 / -1;
  }

  .dashboard-apply {
    grid-column: 1 / -1;
  }

  .dashboard-metrics,
  .dashboard-shortcut-grid {
    grid-template-columns: 1fr;
  }

  .trend-panel,
  .status-panel,
  .department-panel,
  .score-panel,
  .source-panel {
    grid-column: 1 / -1;
  }

  .dashboard-activity-head {
    display: none;
  }

  .dashboard-activity-row {
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 7px 12px;
  }

  .dashboard-activity-description {
    grid-column: 1 / -1;
    white-space: normal;
  }

  .dashboard-action-feedback {
    text-align: left;
  }
}
</style>
