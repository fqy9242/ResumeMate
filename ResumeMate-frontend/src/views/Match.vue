<template>
  <section class="page-container match-page">
    <div class="page-heading">
      <h1>岗位匹配分析</h1>
      <p>请选择一份已保存简历，并粘贴目标岗位 JD，系统会基于这份简历计算匹配结果。</p>
    </div>

    <section class="glass-card match-control-card">
      <div class="match-control-head">
        <div>
          <h2><Icon name="radar" :size="24" />分析对象</h2>
          <p>分析结果会绑定当前选择的简历，不再使用临时缓存或未保存内容。</p>
        </div>
        <button class="outline-button compact" type="button" @click="router.push('/resumes')">
          <Icon name="document" :size="18" />管理简历
        </button>
      </div>

      <div class="match-form-grid">
        <label class="field">
          <span>选择简历 <b>*</b></span>
          <select v-model="selectedResumeId" :disabled="analyzing || applying">
            <option value="">请选择要分析的简历</option>
            <option v-for="resume in resumeDocuments" :key="resume.id" :value="resume.id">
              {{ resume.name || '未命名简历' }} - {{ resume.position || resume.resume?.title || '未填写岗位' }}
            </option>
          </select>
        </label>
        <label class="field">
          <span>目标岗位</span>
          <input v-model.trim="targetRole" :disabled="analyzing || applying" placeholder="例如：Java 后端开发工程师" />
        </label>
        <label class="field full">
          <span>目标岗位 JD <b>*</b></span>
          <textarea v-model="jdText" :disabled="analyzing || applying" placeholder="粘贴岗位职责、任职要求、加分项等完整 JD 内容..."></textarea>
        </label>
      </div>

      <div v-if="selectedResume" class="selected-resume-card">
        <span class="settings-icon"><Icon name="document" :size="22" /></span>
        <div>
          <strong>{{ selectedResume.name || '未命名简历' }}</strong>
          <p>{{ selectedResume.position || selectedResume.resume?.title || '未填写岗位' }} · {{ selectedResume.templateTitle || '未选择模板' }}</p>
        </div>
      </div>

      <div class="match-actions">
        <p v-if="feedbackMessage" class="match-feedback" :class="{ error: feedbackError }">{{ feedbackMessage }}</p>
        <button class="primary-button" type="button" :disabled="!canAnalyze" @click="analyze">
          <Icon name="sparkle" :size="20" />{{ analyzing ? '正在分析...' : '开始岗位匹配分析' }}
        </button>
      </div>
    </section>

    <article v-if="!hasAnalyzed" class="glass-card empty-state match-empty">
      <h2>{{ resumeDocuments.length ? '请选择简历并开始分析' : '还没有可分析的简历' }}</h2>
      <p>
        {{
          resumeDocuments.length
            ? '分析前必须先选择一份已保存简历，并提供目标岗位 JD。'
            : '请先到“简历生成”生成并保存至少一份简历，再回到这里进行岗位匹配分析。'
        }}
      </p>
      <button v-if="!resumeDocuments.length" class="primary-button" type="button" @click="router.push('/generate')">
        <Icon name="sparkle" :size="20" />去生成简历
      </button>
    </article>

    <template v-else>
      <div class="match-top-grid">
        <article class="glass-card score-card">
          <h2>总匹配分数</h2>
          <div class="score-ring" :style="scoreRingStyle"><div><strong>{{ matchReport.totalScore }}</strong><span>分</span></div></div>
          <span class="score-chip"><Icon name="chart" :size="16" />{{ matchReport.percentile }}</span>
        </article>
        <article class="glass-card radar-card">
          <div class="card-line">
            <h2>能力维度对比评估</h2>
          </div>
          <DashboardChart
            :option="radarOption"
            :height="260"
            aria-label="当前简历与岗位基准能力雷达图"
          />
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
          <div v-if="matchReport.missingSkills.length" class="chip-row">
            <span
              v-for="(skill, index) in matchReport.missingSkills"
              :key="skill"
              :class="index < 2 ? 'danger-chip' : 'gray-chip'"
            >
              <Icon :name="index < 2 ? 'close' : 'info'" :size="16" />{{ skill }}
            </span>
          </div>
          <p v-else class="muted-text">当前未发现系统关键词层面的明显缺口。</p>
          <p class="diagnosis"><strong>诊断：</strong>{{ matchReport.diagnosis }}</p>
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
          <button type="button" class="primary-button pale" :disabled="analyzing || applying || !selectedResume?.resume" @click="applyAdvice">
            <Icon name="sparkle" :size="20" />{{ applying ? '正在应用...' : '一键应用建议到简历' }}
          </button>
        </article>
      </div>
    </template>
  </section>
</template>

<script setup>
import DashboardChart from '../components/DashboardChart.vue'
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { applyOptimizationSuggestions, getStoredJdText, storeJdText, storeResume } from '../resumeWorkflow'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const router = useRouter()
const route = useRoute()
const resumeDocuments = ref([])
const selectedResumeId = ref('')
const targetRole = ref('')
const jdText = ref(getStoredJdText())
const analyzing = ref(false)
const applying = ref(false)
const hasAnalyzed = ref(false)
const feedbackMessage = ref('')
const feedbackError = ref(false)
const matchReport = ref(emptyReport())

const selectedResume = computed(() => resumeDocuments.value.find((resume) => resume.id === selectedResumeId.value) || null)
const canAnalyze = computed(() => Boolean(selectedResumeId.value && jdText.value.trim() && !analyzing.value && !applying.value))
const scoreRingStyle = computed(() => {
  const score = Math.max(0, Math.min(100, Number(matchReport.value.totalScore) || 0))
  return { background: `conic-gradient(#0758d8 0 ${score}%, #edf1f5 ${score}% 100%)` }
})
const radarOption = computed(() => {
  const metrics = matchReport.value.metrics.slice(0, 6)
  return {
    color: ['#0758d8', '#00a6c7'],
    tooltip: { trigger: 'item' },
    legend: {
      bottom: 0,
      itemWidth: 12,
      itemHeight: 8,
      textStyle: { color: '#475569' },
      data: ['当前简历', '岗位基准'],
    },
    radar: {
      center: ['50%', '45%'],
      radius: '62%',
      splitNumber: 4,
      indicator: metrics.map((metric) => ({ name: metric.label, max: 100 })),
      axisName: { color: '#475569', fontSize: 12 },
      axisLine: { lineStyle: { color: '#cbd5e1' } },
      splitLine: { lineStyle: { color: '#dbe4ef' } },
      splitArea: { areaStyle: { color: ['#ffffff', '#f8fafc'] } },
    },
    series: [{
      type: 'radar',
      symbolSize: 5,
      data: [
        {
          name: '当前简历',
          value: metrics.map((metric) => Math.max(0, Math.min(100, Number(metric.value) || 0))),
          areaStyle: { color: 'rgba(7, 88, 216, 0.18)' },
        },
        {
          name: '岗位基准',
          value: metrics.map(() => 100),
          lineStyle: { type: 'dashed' },
          areaStyle: { color: 'rgba(0, 166, 199, 0.06)' },
        },
      ],
    }],
  }
})

watch(selectedResume, (resume) => {
  if (!resume) {
    return
  }
  targetRole.value = resume.position || resume.resume?.title || ''
})

watch([selectedResumeId, targetRole, jdText], () => {
  hasAnalyzed.value = false
  matchReport.value = emptyReport()
})

const progressStyle = (value = 0) => {
  const percent = Math.max(0, Math.min(100, Number(value) || 0))
  return { width: `${percent}%` }
}

const analyze = async () => {
  if (!selectedResumeId.value) {
    setFeedback('请先选择一份要分析的简历。', true)
    return
  }
  if (!jdText.value.trim()) {
    setFeedback('请先粘贴目标岗位 JD。', true)
    return
  }
  try {
    analyzing.value = true
    setFeedback('', false)
    storeJdText(jdText.value)
    matchReport.value = normalizeReport(await api.analyzeMatch({
      resumeDocumentId: selectedResumeId.value,
      targetRole: targetRole.value,
      jdText: jdText.value,
    }))
    hasAnalyzed.value = true
    setFeedback('岗位匹配分析已完成。', false)
  } catch (error) {
    console.warn('Failed to analyze match', error)
    hasAnalyzed.value = false
    setFeedback(error.message || '岗位匹配分析失败，请稍后重试。', true)
  } finally {
    analyzing.value = false
  }
}

const applyAdvice = async () => {
  if (!selectedResume.value?.resume) {
    setFeedback('当前选择的是上传文件，暂不支持直接写回结构化简历。', true)
    return
  }
  try {
    applying.value = true
    setFeedback('正在根据当前 JD 生成并保存定向优化建议...', false)
    const archive = selectedResume.value
    const role = targetRole.value || archive.position
    const suggestions = await api.optimizeResume({ targetRole: role, resumeDocumentId: archive.id, jdText: jdText.value })
    const updatedResume = applyOptimizationSuggestions(archive.resume, suggestions)
    if (updatedResume === archive.resume) {
      setFeedback('当前建议需要补充真实信息或手动确认，未自动修改简历。', false)
      return
    }
    await api.updateResumeDocument(archive.id, {
      ...archive,
      resume: updatedResume,
      position: role,
    })
    storeResume(updatedResume)
    setFeedback('已将定向优化内容保存到所选简历，正在打开预览。', false)
    router.push('/preview')
  } catch (error) {
    console.warn('Failed to apply match advice', error)
    setFeedback(error.message || '应用建议失败，原简历未被修改，请稍后重试。', true)
  } finally {
    applying.value = false
  }
}

const loadResumeDocuments = async () => {
  try {
    const documents = await api.getResumeDocuments()
    resumeDocuments.value = Array.isArray(documents) ? documents : []
    const requestedId = route.query.resumeId ? String(route.query.resumeId) : ''
    if (requestedId && resumeDocuments.value.some((resume) => resume.id === requestedId)) {
      selectedResumeId.value = requestedId
    }
  } catch (error) {
    console.warn('Failed to load resume documents', error)
    setFeedback('简历列表加载失败，请稍后重试。', true)
  }
}

const setFeedback = (message, isError) => {
  feedbackMessage.value = message
  feedbackError.value = isError
}

function emptyReport() {
  return {
    totalScore: 0,
    percentile: '未分析',
    metrics: [],
    missingSkills: [],
    diagnosis: '请选择简历并粘贴目标岗位JD后开始分析。',
    adviceSteps: [],
  }
}

function normalizeReport(report) {
  return {
    totalScore: Number(report?.totalScore) || 0,
    percentile: report?.percentile || '已完成分析',
    metrics: Array.isArray(report?.metrics) ? report.metrics : [],
    missingSkills: Array.isArray(report?.missingSkills) ? report.missingSkills : [],
    diagnosis: report?.diagnosis || '已完成岗位匹配分析。',
    adviceSteps: Array.isArray(report?.adviceSteps) ? report.adviceSteps : [],
  }
}

onMounted(loadResumeDocuments)
</script>

<style scoped>
.match-page {
  width: min(100%, 1180px);
}

.match-control-card {
  margin-bottom: 28px;
  padding: 28px;
}

.match-control-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 24px;
  padding-bottom: 18px;
  border-bottom: 1px solid #e2e8f0;
}

.match-control-head h2 {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0;
  color: #111827;
  font-size: 22px;
}

.match-control-head p {
  margin: 8px 0 0;
  color: #64748b;
  line-height: 1.6;
}

.match-form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}

.match-form-grid textarea {
  min-height: 190px;
}

.selected-resume-card {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 18px;
  padding: 16px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
}

.selected-resume-card strong,
.selected-resume-card p {
  display: block;
}

.selected-resume-card p {
  margin: 6px 0 0;
  color: #64748b;
}

.settings-icon {
  width: 46px;
  height: 46px;
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  color: #0758d8;
  background: #dbe8ff;
  border-radius: 10px;
}

.match-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 18px;
  margin-top: 22px;
}

.match-feedback {
  margin: 0;
  color: #0758d8;
  font-weight: 700;
}

.match-feedback.error {
  color: #ba1a1a;
}

.match-empty {
  margin-top: 20px;
}

.match-empty .primary-button {
  margin-top: 20px;
}

.muted-text {
  margin: 0;
  color: #64748b;
  line-height: 1.7;
}

@media (max-width: 840px) {
  .match-control-head,
  .match-actions {
    align-items: stretch;
    flex-direction: column;
  }

  .match-form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
