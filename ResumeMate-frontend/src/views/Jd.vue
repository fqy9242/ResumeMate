<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>岗位 JD 分析</h1>
      <p>粘贴目标岗位的描述，AI 将为您提取核心要求并进行深度解析。</p>
    </div>
    <div class="jd-input-layout">
      <section class="glass-card jd-textarea-card">
        <h2><Icon name="clipboard-search" :size="24" />原始职位描述 (JD)</h2>
        <textarea v-model="rawDescription" placeholder="在此处粘贴完整的岗位职责和要求内容..."></textarea>
      </section>
      <aside class="jd-form-panel">
        <section class="glass-card">
          <div class="card-line structured-title">
            <h2><Icon name="filter" :size="24" />分析参数</h2>
            <span class="soft-chip">可选</span>
          </div>
          <label class="field"><span>岗位名称</span><input v-model="title" placeholder="例如：高级前端工程师" /></label>
          <label class="field"><span>公司</span><input v-model="company" placeholder="例如：某互联网大厂" /></label>
          <p class="jd-panel-note">职责、要求、技能和加分项会由 AI 根据左侧 JD 自动提取。</p>
        </section>
        <button type="button" class="primary-button block analyze-button" :disabled="!rawDescription.trim() || analyzing" @click="analyze">
          <span v-if="analyzing" class="mini-spinner analyze-spinner" aria-hidden="true"></span>
          <Icon v-else name="sync" :size="22" />{{ analyzing ? 'AI 分析中...' : '开始 AI 分析' }}
        </button>
        <div v-if="analyzing" class="jd-progress-panel" aria-live="polite">
          <div class="jd-progress-heading">
            <span class="jd-progress-eyebrow">LIVE ANALYSIS</span>
            <strong>{{ analysisProgress }}%</strong>
          </div>
          <div class="jd-progress-track" role="progressbar" :aria-valuenow="analysisProgress" aria-valuemin="0" aria-valuemax="100">
            <span :style="{ width: `${analysisProgress}%` }"></span>
          </div>
          <div class="jd-progress-status">
            <span class="jd-status-pulse"></span>
            <span>{{ currentAnalysisStage.label }}</span>
          </div>
        </div>
        <p v-else-if="noticeMessage" class="jd-feedback" :class="{ warning: isFallbackResult }">{{ noticeMessage }}</p>
      </aside>
    </div>
    <section class="analysis-section">
      <div class="jd-section-head">
        <h2 class="section-title with-icon"><Icon name="magic" :size="24" />分析结果</h2>
        <span v-if="analysis.source && !analyzing" class="soft-chip jd-source-chip">{{ analysis.source }}</span>
      </div>
      <article v-if="analyzing" class="glass-card empty-state jd-analysis-loading" aria-live="polite">
        <div class="jd-loader-visual" aria-hidden="true">
          <span class="jd-loader-ring jd-loader-ring-outer"></span>
          <span class="jd-loader-ring jd-loader-ring-inner"></span>
          <span class="jd-loader-scan"></span>
          <Icon name="magic" :size="28" />
        </div>
        <div class="jd-loading-copy">
          <div class="jd-loading-title">
            <h2>正在生成岗位画像</h2>
            <strong>{{ analysisProgress }}%</strong>
          </div>
          <p>{{ currentAnalysisStage.description }}</p>
        </div>
        <div class="jd-loading-progress-track">
          <span :style="{ width: `${analysisProgress}%` }"></span>
        </div>
        <div class="jd-analysis-stages">
          <span v-for="(stage, index) in analysisStages" :key="stage.label" :class="{ active: index === currentAnalysisStageIndex, complete: index < currentAnalysisStageIndex }">
            <i></i>{{ stage.shortLabel }}
          </span>
        </div>
        <div class="jd-loading-footnote"><span class="jd-footnote-shimmer"></span>AI 正在结合岗位上下文整理结果，请稍候</div>
      </article>
      <article v-else-if="!hasAnalysis" class="glass-card empty-state">
        <h2>暂无分析结果</h2>
        <p>粘贴岗位 JD 后点击“开始 AI 分析”，系统会拆解明确条件、岗位默认能力和相关技术生态。</p>
      </article>
      <article v-else class="summary-card">
        <h3>岗位总结卡片 <Icon name="sparkle" :size="18" /></h3>
        <p>{{ analysis.summary }}</p>
      </article>
      <div
        v-if="hasAnalysis && !analyzing && (analysis.hardRequirements.length || analysis.technologyClusters.length)"
        class="jd-deep-analysis-grid"
      >
        <article class="glass-card jd-deep-card jd-hard-requirements-card">
          <div class="jd-deep-card-heading">
            <div>
              <span class="jd-card-eyebrow">REQUIREMENT LOGIC</span>
              <h3><Icon name="lock" :size="20" />硬性条件与岗位推断</h3>
            </div>
            <span class="soft-chip">可验证</span>
          </div>
          <p class="jd-deep-card-note">明确要求、岗位默认能力和技术生态推断分开标注，避免把“通常需要”误认为招聘方明示要求。</p>
          <div class="jd-requirement-list">
            <div v-for="item in analysis.hardRequirements" :key="`${item.requirement}-${item.type}`" class="jd-requirement-item">
              <div class="jd-requirement-head">
                <strong>{{ item.requirement }}</strong>
                <span class="jd-requirement-type">{{ item.type }}</span>
              </div>
              <p>{{ item.evidence }}</p>
              <span class="jd-confidence">置信度 {{ item.confidence }}</span>
            </div>
            <p v-if="!analysis.hardRequirements.length" class="muted-text">暂未形成可验证的条件。</p>
          </div>
        </article>
        <article class="glass-card jd-deep-card jd-technology-cluster-card">
          <div class="jd-deep-card-heading">
            <div>
              <span class="jd-card-eyebrow">STACK MAPPING</span>
              <h3><Icon name="code" :size="20" />技术栈关系映射</h3>
            </div>
            <span class="soft-chip">场景化</span>
          </div>
          <p class="jd-deep-card-note">从语言、职责和业务场景映射出需要进一步核验的生态技术，而不是机械追加技术名词。</p>
          <div class="jd-cluster-list">
            <div v-for="cluster in analysis.technologyClusters" :key="`${cluster.category}-${cluster.core}`" class="jd-cluster-item">
              <div class="jd-cluster-heading">
                <span>{{ cluster.category }}</span>
                <strong>{{ cluster.core }}</strong>
              </div>
              <div class="chip-row">
                <span v-for="stack in cluster.relatedStack" :key="stack" class="gray-chip">{{ stack }}</span>
              </div>
              <p>{{ cluster.reasoning }}</p>
            </div>
            <p v-if="!analysis.technologyClusters.length" class="muted-text">暂未形成技术栈映射。</p>
          </div>
        </article>
        <article v-if="analysis.hiddenRequirements.length" class="glass-card jd-deep-card">
          <div class="jd-deep-card-heading">
            <div>
              <span class="jd-card-eyebrow">HIDDEN SIGNALS</span>
              <h3><Icon name="radar" :size="20" />容易被忽略的默认考察点</h3>
            </div>
          </div>
          <ul class="jd-insight-list">
            <li v-for="item in analysis.hiddenRequirements" :key="item"><Icon name="check" :size="17" />{{ item }}</li>
          </ul>
        </article>
        <article v-if="analysis.verificationQuestions.length" class="glass-card jd-deep-card">
          <div class="jd-deep-card-heading">
            <div>
              <span class="jd-card-eyebrow">EVIDENCE CHECK</span>
              <h3><Icon name="comment" :size="20" />建议核验的问题</h3>
            </div>
          </div>
          <ol class="jd-question-list">
            <li v-for="item in analysis.verificationQuestions" :key="item">{{ item }}</li>
          </ol>
        </article>
      </div>
      <div v-if="hasAnalysis && !analyzing" class="jd-result-grid">
        <article class="glass-card">
          <h3><Icon name="key" :size="20" />岗位关键词</h3>
          <div v-if="analysis.keywords.length" class="chip-row">
            <span v-for="word in analysis.keywords" :key="word" class="gray-chip">{{ word }}</span>
          </div>
          <p v-else class="muted-text">未提取到明确关键词。</p>
        </article>
        <article class="glass-card">
          <h3><Icon name="medal" :size="20" />核心技能要求</h3>
          <div v-for="skill in analysis.skills" :key="skill.label" class="jd-skill-row">
            <div class="card-line"><span>{{ skill.label }}</span><b>{{ skill.priority }}</b></div>
            <div class="meter-track"><span :style="progressStyle(skill.percent)"></span></div>
          </div>
          <p v-if="!analysis.skills.length" class="muted-text">未提取到明确技能要求。</p>
        </article>
        <article class="glass-card">
          <h3><Icon name="work" :size="20" />经验要求</h3>
          <ul class="check-list">
            <li v-for="item in analysis.experienceRequirements" :key="item"><Icon name="check" :size="18" />{{ item }}</li>
          </ul>
          <p v-if="!analysis.experienceRequirements.length" class="muted-text">JD 未明确说明经验要求。</p>
        </article>
        <article class="glass-card">
          <h3><Icon name="star" :size="20" />加分项</h3>
          <div class="bonus-grid">
            <span v-for="item in analysis.bonus" :key="item"><Icon name="check" :size="18" />{{ item }}</span>
          </div>
          <p v-if="!analysis.bonus.length" class="muted-text">JD 未明确说明加分项。</p>
        </article>
      </div>
    </section>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { storeJdText } from '../resumeWorkflow'
import { computed, onBeforeUnmount, ref } from 'vue'

const rawDescription = ref('')
const title = ref('')
const company = ref('')
const analyzing = ref(false)
const analysisProgress = ref(0)
const noticeMessage = ref('')
let analysisProgressTimer = null
const analysis = ref({
  source: '',
  summary: '',
  keywords: [],
  skills: [],
  experienceRequirements: [],
  bonus: [],
  hardRequirements: [],
  technologyClusters: [],
  hiddenRequirements: [],
  verificationQuestions: [],
})

const analysisStages = Object.freeze([
  { at: 0, shortLabel: '读取 JD', label: '正在读取岗位描述', description: '正在识别岗位职责、任职要求和上下文信息。' },
  { at: 24, shortLabel: '提取职责', label: '正在提取核心职责', description: '正在整理岗位要解决的问题和日常工作重点。' },
  { at: 49, shortLabel: '拆解技能', label: '正在拆解技能要求', description: '正在区分必备技能、经验要求和技能优先级。' },
  { at: 72, shortLabel: '识别加分项', label: '正在识别加分项', description: '正在寻找岗位描述中的隐藏要求和加分条件。' },
  { at: 90, shortLabel: '生成结论', label: '正在生成分析结论', description: '正在组织结构化结果，很快就能看到完整分析。' },
])

const currentAnalysisStageIndex = computed(() => {
  let currentIndex = 0
  analysisStages.forEach((stage, index) => {
    if (analysisProgress.value >= stage.at) {
      currentIndex = index
    }
  })
  return currentIndex
})

const currentAnalysisStage = computed(() => analysisStages[currentAnalysisStageIndex.value])

const hasAnalysis = computed(() => {
  const current = analysis.value
  return Boolean(
    current.summary ||
      current.keywords.length ||
      current.skills.length ||
      current.experienceRequirements.length ||
      current.bonus.length ||
      current.hardRequirements.length ||
      current.technologyClusters.length ||
      current.hiddenRequirements.length ||
      current.verificationQuestions.length,
  )
})

const isFallbackResult = computed(() => {
  const source = analysis.value.source || ''
  return source.includes('AI调用失败') || source.includes('未配置')
})

const progressStyle = (value = 0) => {
  const percent = Math.max(0, Math.min(100, Number(value) || 0))
  return { width: `${percent}%` }
}

const stopAnalysisProgress = () => {
  if (analysisProgressTimer) {
    clearInterval(analysisProgressTimer)
    analysisProgressTimer = null
  }
}

const startAnalysisProgress = () => {
  stopAnalysisProgress()
  analysisProgress.value = 8
  analysisProgressTimer = setInterval(() => {
    const current = analysisProgress.value
    const increment = current < 24 ? 3 : current < 72 ? 2 : 1
    analysisProgress.value = Math.min(94, current + increment)
  }, 650)
}

const analyze = async () => {
  if (!rawDescription.value.trim()) {
    noticeMessage.value = '请先粘贴岗位 JD。'
    return
  }
  analyzing.value = true
  startAnalysisProgress()
  noticeMessage.value = 'AI 正在分析 JD，请稍候...'
  try {
    const result = await api.analyzeJd({
      rawDescription: rawDescription.value,
      title: title.value,
      company: company.value,
    })
    analysis.value = {
      source: result?.source || '',
      summary: result?.summary || '',
      keywords: Array.isArray(result?.keywords) ? result.keywords : [],
      skills: Array.isArray(result?.skills) ? result.skills : [],
      experienceRequirements: Array.isArray(result?.experienceRequirements) ? result.experienceRequirements : [],
      bonus: Array.isArray(result?.bonus) ? result.bonus : [],
      hardRequirements: Array.isArray(result?.hardRequirements) ? result.hardRequirements : [],
      technologyClusters: Array.isArray(result?.technologyClusters) ? result.technologyClusters : [],
      hiddenRequirements: Array.isArray(result?.hiddenRequirements) ? result.hiddenRequirements : [],
      verificationQuestions: Array.isArray(result?.verificationQuestions) ? result.verificationQuestions : [],
    }
    noticeMessage.value = isFallbackResult.value ? analysis.value.source : '已调用 AI 完成 JD 分析。'
    storeJdText(rawDescription.value)
  } catch (error) {
    console.warn('Failed to analyze JD', error)
    noticeMessage.value = 'JD 分析失败，请检查后端服务或 AI 配置后重试。'
  } finally {
    stopAnalysisProgress()
    analysisProgress.value = 100
    analyzing.value = false
  }
}

onBeforeUnmount(stopAnalysisProgress)

</script>

<style scoped>
.jd-panel-note,
.jd-feedback,
.muted-text {
  margin: 16px 0 0;
  color: #64748b;
  line-height: 1.7;
}

.jd-feedback {
  font-size: 14px;
  font-weight: 700;
  text-align: center;
}

.jd-feedback.loading {
  color: #0f5ad8;
}

.jd-feedback.warning {
  color: #a33200;
}

.analyze-spinner {
  border-color: rgba(255, 255, 255, 0.38);
  border-top-color: #fff;
}

.jd-progress-panel {
  padding: 16px 18px;
  border: 1px solid rgba(0, 102, 255, 0.18);
  border-radius: 16px;
  background: linear-gradient(145deg, rgba(239, 247, 255, 0.94), rgba(245, 252, 255, 0.78));
  box-shadow: 0 12px 26px rgba(0, 102, 255, 0.08);
}

.jd-progress-heading,
.jd-progress-status,
.jd-loading-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.jd-progress-eyebrow {
  color: #2770d8;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 1.4px;
}

.jd-progress-heading strong,
.jd-loading-title strong {
  color: #095ed6;
  font-size: 18px;
}

.jd-progress-track,
.jd-loading-progress-track {
  position: relative;
  overflow: hidden;
  height: 8px;
  margin-top: 13px;
  border-radius: 999px;
  background: rgba(31, 73, 125, 0.13);
}

.jd-progress-track span,
.jd-loading-progress-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #0b61d8, #10b9db);
  box-shadow: 0 0 14px rgba(16, 185, 219, 0.45);
  transition: width 0.55s ease;
}

.jd-progress-track span::after,
.jd-loading-progress-track span::after {
  display: block;
  width: 42px;
  height: 100%;
  margin-left: auto;
  background: rgba(255, 255, 255, 0.55);
  content: '';
  filter: blur(4px);
  animation: jdProgressGlint 1.1s ease-in-out infinite;
}

.jd-progress-status {
  justify-content: flex-start;
  margin-top: 12px;
  color: #31547c;
  font-size: 13px;
  font-weight: 700;
}

.jd-status-pulse {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #12a9d3;
  box-shadow: 0 0 0 0 rgba(18, 169, 211, 0.42);
  animation: jdStatusPulse 1.5s infinite;
}

.jd-analysis-loading {
  display: flex;
  min-height: 360px;
  align-items: center;
  justify-content: center;
  gap: 18px;
  flex-direction: column;
  padding: 38px 32px;
  border: 1px solid rgba(0, 102, 255, 0.16);
  background: radial-gradient(circle at 50% 16%, rgba(198, 236, 255, 0.46), rgba(255, 255, 255, 0.88) 48%);
}

.jd-loader-visual {
  position: relative;
  display: grid;
  width: 102px;
  height: 102px;
  place-items: center;
  color: #0b61d8;
}

.jd-loader-ring,
.jd-loader-scan {
  position: absolute;
  border-radius: 50%;
}

.jd-loader-ring-outer {
  inset: 0;
  border: 1px solid rgba(0, 102, 255, 0.22);
  border-top-color: #0b61d8;
  animation: spin 2.2s linear infinite;
}

.jd-loader-ring-inner {
  inset: 14px;
  border: 1px dashed rgba(16, 185, 219, 0.48);
  border-right-color: #10b9db;
  animation: spin 1.5s linear infinite reverse;
}

.jd-loader-scan {
  inset: 24px;
  background: rgba(16, 185, 219, 0.1);
  box-shadow: 0 0 24px rgba(16, 185, 219, 0.25);
  animation: jdLoaderBreath 1.8s ease-in-out infinite;
}

.jd-loading-copy {
  width: min(560px, 100%);
  text-align: center;
}

.jd-loading-title {
  justify-content: center;
}

.jd-loading-title h2 {
  margin: 2px 0 0;
}

.jd-loading-copy p {
  margin: 10px 0 0;
  color: #60718a;
  line-height: 1.7;
}

.jd-loading-progress-track {
  width: min(560px, 100%);
  height: 10px;
  margin-top: 0;
}

.jd-analysis-stages {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  width: min(660px, 100%);
  gap: 10px;
}

.jd-analysis-stages span {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-width: 0;
  color: #9aa9bc;
  font-size: 12px;
  white-space: nowrap;
}

.jd-analysis-stages i {
  width: 7px;
  height: 7px;
  flex: 0 0 auto;
  border: 1px solid #b8c6d6;
  border-radius: 50%;
}

.jd-analysis-stages span.active {
  color: #0b61d8;
  font-weight: 800;
}

.jd-analysis-stages span.active i {
  border-color: #0b61d8;
  background: #0b61d8;
  box-shadow: 0 0 0 4px rgba(11, 97, 216, 0.12);
}

.jd-analysis-stages span.complete {
  color: #4385cf;
}

.jd-analysis-stages span.complete i {
  border-color: #10a9c8;
  background: #10a9c8;
}

.jd-loading-footnote {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #8493a7;
  font-size: 12px;
}

.jd-footnote-shimmer {
  width: 22px;
  height: 6px;
  border-radius: 999px;
  background: #b9d9f4;
  animation: jdFootnoteShimmer 1.2s ease-in-out infinite;
}

.jd-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.jd-source-chip {
  max-width: 520px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.jd-deep-analysis-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
  margin-top: 18px;
}

.jd-deep-card {
  min-width: 0;
  padding: 24px;
}

.jd-deep-card-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
}

.jd-deep-card-heading h3 {
  display: flex;
  align-items: center;
  gap: 9px;
  margin: 5px 0 0;
  color: #1f2e43;
}

.jd-card-eyebrow {
  color: #2770d8;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 1.2px;
}

.jd-deep-card-note {
  margin: 14px 0 0;
  color: #667891;
  font-size: 13px;
  line-height: 1.7;
}

.jd-requirement-list,
.jd-cluster-list {
  display: grid;
  gap: 12px;
  margin-top: 18px;
}

.jd-requirement-item,
.jd-cluster-item {
  padding: 14px 15px;
  border: 1px solid rgba(55, 111, 180, 0.14);
  border-radius: 12px;
  background: rgba(247, 251, 255, 0.76);
}

.jd-requirement-head,
.jd-cluster-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.jd-requirement-head strong,
.jd-cluster-heading strong {
  color: #273a54;
  font-size: 14px;
  line-height: 1.55;
}

.jd-requirement-type {
  flex: 0 0 auto;
  padding: 3px 8px;
  border: 1px solid rgba(11, 97, 216, 0.22);
  border-radius: 999px;
  color: #0b61d8;
  background: rgba(222, 238, 255, 0.72);
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
}

.jd-requirement-item p,
.jd-cluster-item p {
  margin: 8px 0 0;
  color: #718198;
  font-size: 12px;
  line-height: 1.65;
}

.jd-confidence {
  display: inline-block;
  margin-top: 9px;
  color: #4d8a76;
  font-size: 11px;
  font-weight: 800;
}

.jd-cluster-heading {
  align-items: center;
}

.jd-cluster-heading span {
  color: #6f829d;
  font-size: 11px;
  font-weight: 800;
}

.jd-cluster-heading strong {
  color: #0b61d8;
}

.jd-cluster-item .chip-row {
  margin-top: 11px;
}

.jd-insight-list,
.jd-question-list {
  display: grid;
  gap: 11px;
  margin: 18px 0 0;
  padding: 0;
  color: #40546f;
  font-size: 13px;
  line-height: 1.7;
}

.jd-insight-list {
  list-style: none;
}

.jd-insight-list li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
}

.jd-insight-list .svg-icon {
  flex: 0 0 auto;
  margin-top: 3px;
  color: #14a3a0;
}

.jd-question-list {
  padding-left: 21px;
}

.jd-question-list li::marker {
  color: #0b61d8;
  font-weight: 800;
}

@keyframes jdProgressGlint {
  from {
    translate: -16px 0;
    opacity: 0;
  }
  45% {
    opacity: 1;
  }
  to {
    translate: 16px 0;
    opacity: 0;
  }
}

@keyframes jdStatusPulse {
  0%, 100% {
    box-shadow: 0 0 0 0 rgba(18, 169, 211, 0.42);
  }
  50% {
    box-shadow: 0 0 0 6px rgba(18, 169, 211, 0);
  }
}

@keyframes jdLoaderBreath {
  0%, 100% {
    scale: 0.84;
    opacity: 0.55;
  }
  50% {
    scale: 1.08;
    opacity: 1;
  }
}

@keyframes jdFootnoteShimmer {
  0%, 100% {
    opacity: 0.4;
    scale: 0.82;
  }
  50% {
    opacity: 1;
    scale: 1;
  }
}

.muted-text {
  color: #64748b;
}

@media (max-width: 840px) {
  .jd-deep-analysis-grid {
    grid-template-columns: 1fr;
  }

  .jd-analysis-stages {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .jd-analysis-stages span:nth-child(4),
  .jd-analysis-stages span:nth-child(5) {
    display: none;
  }

  .jd-section-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .jd-source-chip {
    max-width: 100%;
    white-space: normal;
  }
}
</style>
