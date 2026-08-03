<template>
  <section class="page-container generation-page">
    <Teleport to="body">
      <Transition name="generation-guide">
        <div v-if="guideOpen" class="generation-guide-overlay" role="presentation" @click.self="closeGuidance">
      <section
        class="generation-guide-modal"
        :class="{ 'is-questioning': guideStatus === 'questions' }"
        role="dialog"
        aria-modal="true"
        aria-labelledby="generation-guide-title"
      >
        <header class="generation-guide-head">
          <div>
            <span class="generation-guide-eyebrow">生成前分析</span>
            <h2 id="generation-guide-title">先把已有经历说清楚</h2>
            <p>{{ guideMessage || '系统会先检查当前资料，再决定是否需要补充问题。' }}</p>
          </div>
          <div class="generation-guide-head-actions">
            <strong class="generation-guide-progress">{{ guideProgress }}%</strong>
            <button type="button" class="generation-guide-close" :disabled="guideBusy" title="关闭" aria-label="关闭生成前分析" @click="closeGuidance">
              <Icon name="close" :size="18" />
            </button>
          </div>
        </header>
        <div class="generation-guide-track" :class="{ 'is-busy': guideBusy }" aria-label="简历信息完整度">
          <span :style="{ width: `${guideProgress}%` }"></span>
        </div>

        <div v-if="guideBusy" class="generation-guide-loading">
          <span class="generation-guide-spinner"></span>
          <span>正在梳理你的教育经历、技能和项目证据，请稍候…</span>
        </div>

        <div v-else-if="guideStatus === 'questions'" class="generation-guide-questions">
          <div
            v-for="(question, index) in guideQuestions"
            :key="question.id"
            class="generation-guide-question"
            :style="{ '--question-index': index }"
          >
            <div class="generation-guide-question-title">
              <span>{{ question.category }}</span>
              <strong>{{ question.question }}</strong>
            </div>
            <textarea
              v-model="answerDrafts[question.id]"
              :placeholder="question.placeholder || '请根据真实经历填写，暂时想不到也可以先跳过。'"
              rows="4"
            ></textarea>
            <small>{{ question.hint }}</small>
          </div>
          <div class="generation-guide-actions">
            <span>回答越具体，生成的简历越能体现你的真实优势。</span>
            <button type="button" class="primary-button" :disabled="guideSubmitting" @click="continueGuidance">
              {{ guideSubmitting ? '继续分析中...' : '继续分析' }}
            </button>
          </div>
        </div>

        <div v-else-if="guideStatus === 'ready'" class="generation-guide-ready">
          <Icon name="check" :size="20" />
          <div>
            <strong>资料分析完成</strong>
            <span>点击“返回”关闭弹窗，再生成本次岗位简历。</span>
          </div>
          <button type="button" class="outline-button" @click="closeGuidance">返回</button>
        </div>

        <div v-else-if="guideStatus === 'error'" class="generation-guide-error">
          <Icon name="warning" :size="20" />
          <span>本次分析没有完成，可以重试；已有资料不会丢失。</span>
          <button type="button" class="outline-button" @click="requestGuidance(false)">重新分析</button>
        </div>
      </section>
        </div>
      </Transition>
    </Teleport>
    <div class="generation-layout">
      <aside class="template-panel">
        <div class="page-heading compact-heading">
          <h1>模板选择</h1>
          <p>选择最适合您目标岗位的简历风格</p>
        </div>
        <section class="glass-card target-role-card">
          <label class="field">
            <span>本次投递职位 <b>*</b></span>
            <input v-model="targetRole" placeholder="例如：Java 后端开发工程师" />
          </label>
        </section>
        <TemplateCard v-for="template in templates" :key="template.title" :template="template" @select="selectTemplate" />
        <section class="glass-card progress-card">
          <div class="card-line"><span>当前可生成内容</span><b>{{ resumeCompleteness }}%</b></div>
          <div class="meter-track"><span :style="{ width: `${resumeCompleteness}%` }"></span></div>
          <button type="button" class="primary-button block" :disabled="exporting || guideBusy || !targetRole.trim()" @click="handleGenerate">
            <Icon name="pdf" :size="20" />{{ generateButtonText }}
          </button>
        </section>
      </aside>
      <section class="generated-preview">
        <div class="preview-tip"><Icon name="eye" :size="18" />AI 生成结果实时预览</div>
        <ResumeDocument :resume="previewResume" compact :template-title="activeTemplateTitle" />
      </section>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import ResumeDocument from '../components/ResumeDocument.vue'
import TemplateCard from '../components/TemplateCard.vue'
import { templates as fallbackTemplates, resumePreview as fallbackResumePreview } from '../data'
import { api, saveBlob } from '../api'
import { buildHistoryRecord, getSelectedTemplate, storeResume, storeSelectedTemplate } from '../resumeWorkflow'
import { computed, onMounted, ref, watch } from 'vue'

const templateDefinitions = new Map(fallbackTemplates.map((template) => [template.title, template]))

const normalizeTemplates = (items) => {
  const incoming = Array.isArray(items) && items.length ? items : fallbackTemplates
  const storedTitle = getSelectedTemplate()
  const activeTitle = incoming.some((template) => template.title === storedTitle)
    ? storedTitle
    : incoming.find((template) => template.active)?.title || fallbackTemplates[0].title

  return incoming.map((template) => ({
    ...(templateDefinitions.get(template.title) || {}),
    ...template,
    desc: templateDefinitions.get(template.title)?.desc || template.desc || '',
    icon: templateDefinitions.get(template.title)?.icon || template.icon || 'document',
    active: template.title === activeTitle,
  }))
}

const templates = ref(normalizeTemplates(fallbackTemplates))
const resumePreview = ref(fallbackResumePreview)
const targetRole = ref('')
const exporting = ref(false)
const guideStatus = ref('idle')
const guideMessage = ref('')
const guideProgress = ref(0)
const guideQuestions = ref([])
const answerDrafts = ref({})
const guidanceAnswers = ref([])
const guideSubmitting = ref(false)
const guideOpen = ref(false)
const activeTemplateTitle = computed(() => templates.value.find((template) => template.active)?.title || '')
const previewResume = computed(() => ({
  ...resumePreview.value,
  title: targetRole.value.trim() || resumePreview.value?.title || '',
}))
const generateButtonText = computed(() => {
  if (!targetRole.value.trim()) {
    return '请先填写投递职位'
  }
  if (guideStatus.value === 'idle') {
    return guideMessage.value ? '重新分析已有资料' : '先分析已有资料'
  }
  if (guideStatus.value === 'questions') {
    return '继续补充信息'
  }
  if (guideStatus.value === 'error') {
    return '重新分析已有资料'
  }
  if (guideStatus.value === 'analyzing' || guideStatus.value === 'submitting') {
    return '正在分析已有资料...'
  }
  return exporting.value ? '正在生成 PDF...' : '生成并下载 PDF'
})
const guideBusy = computed(() => guideStatus.value === 'analyzing' || guideStatus.value === 'submitting')

const resetGuidance = () => {
  guideStatus.value = 'idle'
  guideMessage.value = ''
  guideProgress.value = 0
  guideQuestions.value = []
  answerDrafts.value = {}
  guidanceAnswers.value = []
  guideOpen.value = false
}
const resumeCompleteness = computed(() => {
  const checks = [
    resumePreview.value?.name,
    targetRole.value.trim(),
    resumePreview.value?.summary,
    resumePreview.value?.education?.school,
    resumePreview.value?.skills?.length,
    resumePreview.value?.projects?.length || resumePreview.value?.work?.length,
  ]
  return Math.round((checks.filter(Boolean).length / checks.length) * 100)
})

const selectTemplate = (selectedTemplate) => {
  templates.value = templates.value.map((template) => ({
    ...template,
    active: template.title === selectedTemplate.title,
  }))
  storeSelectedTemplate(selectedTemplate.title)
}

const syncGuidanceAnswers = () => {
  const answers = new Map(guidanceAnswers.value.map((answer) => [answer.questionId, answer]))
  guideQuestions.value.forEach((question) => {
    const answer = String(answerDrafts.value[question.id] || '').trim()
    if (answer) {
      answers.set(question.id, {
        questionId: question.id,
        question: question.question,
        answer,
      })
    }
  })
  guidanceAnswers.value = Array.from(answers.values())
}

const requestGuidance = async (submittingAnswers = false) => {
  syncGuidanceAnswers()
  guideOpen.value = true
  guideSubmitting.value = submittingAnswers
  guideStatus.value = submittingAnswers ? 'submitting' : 'analyzing'
  guideMessage.value = submittingAnswers ? '正在根据你的回答继续分析…' : '正在分析已有资料…'
  try {
    const result = await api.guideResumeGeneration({
      templateTitle: activeTemplateTitle.value,
      targetRole: targetRole.value.trim(),
      answers: guidanceAnswers.value,
    })
    guideStatus.value = result.status === 'READY' ? 'ready' : 'questions'
    guideMessage.value = result.message || ''
    guideProgress.value = Number(result.progress || 0)
    guideQuestions.value = Array.isArray(result.questions) ? result.questions : []
    const nextDrafts = { ...answerDrafts.value }
    guideQuestions.value.forEach((question) => {
      if (!(question.id in nextDrafts)) {
        nextDrafts[question.id] = ''
      }
    })
    answerDrafts.value = nextDrafts
  } catch (error) {
    guideStatus.value = 'error'
    guideMessage.value = error.message || '资料分析失败，请稍后重试。'
    console.warn('Failed to guide resume generation', error)
  } finally {
    guideSubmitting.value = false
  }
}

const closeGuidance = () => {
  if (!guideBusy.value) {
    guideOpen.value = false
  }
}

const continueGuidance = async () => {
  syncGuidanceAnswers()
  if (!guidanceAnswers.value.length) {
    guideMessage.value = '请至少回答一个问题，再继续分析。'
    return
  }
  await requestGuidance(true)
}

const handleGenerate = async () => {
  if (!targetRole.value.trim()) {
    return
  }
  if (guideStatus.value === 'questions' || guideStatus.value === 'error') {
    guideOpen.value = true
    return
  }
  if (guideStatus.value !== 'ready') {
    await requestGuidance(false)
    return
  }
  await generate()
}

const generate = async () => {
  try {
    exporting.value = true
    const activeTemplate = templates.value.find((template) => template.active)
    storeSelectedTemplate(activeTemplate?.title)
    const generatedResume = await api.generateResume({
      templateTitle: activeTemplate?.title,
      targetRole: targetRole.value.trim(),
      answers: guidanceAnswers.value,
    })
    resumePreview.value = generatedResume
    targetRole.value = generatedResume.title || targetRole.value
    storeResume(generatedResume)
    const { blob, filename } = await api.exportResumePdf({
      resume: generatedResume,
      templateTitle: activeTemplate?.title,
    })
    saveBlob(blob, filename)
    await api.saveHistory(buildHistoryRecord(generatedResume, {
      status: '已导出',
      version: 'V1.0 • AI生成版',
    }))
  } catch (error) {
    console.warn('Failed to generate resume', error)
  } finally {
    exporting.value = false
  }
}

watch(targetRole, (nextRole, previousRole) => {
  if (nextRole !== previousRole && (guideStatus.value !== 'idle' || guideMessage.value)) {
    resetGuidance()
  }
})

onMounted(async () => {
  try {
    const [templateData, resumeData] = await Promise.all([api.getTemplates(), api.getGeneratedResume()])
    templates.value = normalizeTemplates(templateData)
    resumePreview.value = resumeData
    targetRole.value = resumeData?.title || ''
    storeSelectedTemplate(activeTemplateTitle.value)
  } catch (error) {
    console.warn('Failed to load generation data', error)
  }
})
</script>

<style scoped>
.generation-guide-enter-active,
.generation-guide-leave-active {
  transition: opacity 0.22s ease;
}

.generation-guide-enter-from,
.generation-guide-leave-to {
  opacity: 0;
}

.generation-guide-enter-active .generation-guide-modal,
.generation-guide-leave-active .generation-guide-modal {
  transition: transform 0.24s ease, opacity 0.24s ease;
}

.generation-guide-enter-from .generation-guide-modal,
.generation-guide-leave-to .generation-guide-modal {
  opacity: 0;
  transform: translateY(14px) scale(0.98);
}

.generation-guide-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgba(15, 23, 42, 0.38);
  backdrop-filter: blur(3px);
}

.generation-guide-modal {
  display: flex;
  flex-direction: column;
  justify-content: center;
  width: min(100%, 560px);
  min-height: 210px;
  max-height: 86vh;
  overflow: hidden;
  padding: 28px 32px;
  border: 1px solid #d8e3f4;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 24px 70px rgba(15, 23, 42, 0.24);
}

.generation-guide-modal.is-questioning {
  justify-content: initial;
  width: min(100%, 680px);
  min-height: 0;
}

.generation-guide-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.generation-guide-head-actions {
  display: flex;
  align-items: center;
  flex: 0 0 auto;
  gap: 12px;
}

.generation-guide-close {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  padding: 0;
  border: 1px solid #d8e1ee;
  border-radius: 8px;
  color: #52627a;
  background: #f7f9fc;
}

.generation-guide-close:hover {
  border-color: #9bbdf2;
  color: #0758d8;
  background: #eef5ff;
}

.generation-guide-close:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.generation-guide-eyebrow {
  color: #0758d8;
  font-size: 12px;
  font-weight: 700;
}

.generation-guide-head h2 {
  margin: 6px 0 6px;
  color: #17233a;
  font-size: 18px;
  line-height: 1.35;
}

.generation-guide-head p {
  margin: 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
}

.generation-guide-progress {
  flex: 0 0 auto;
  color: #0758d8;
  font-size: 18px;
}

.generation-guide-track {
  position: relative;
  height: 6px;
  overflow: hidden;
  margin: 16px 0 20px;
  border-radius: 999px;
  background: #e7ebf1;
}

.generation-guide-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: #0758d8;
  transition: width 0.3s ease;
}

.generation-guide-track.is-busy::after {
  position: absolute;
  top: 0;
  left: -35%;
  width: 35%;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, transparent, rgba(7, 88, 216, 0.6), transparent);
  content: '';
  animation: generationGuideSweep 1.35s ease-in-out infinite;
}

.generation-guide-loading,
.generation-guide-ready,
.generation-guide-error {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #536176;
  font-size: 13px;
  line-height: 1.6;
}

.generation-guide-loading {
  min-height: 48px;
  padding: 12px 14px;
  border: 1px solid #e3ecfb;
  border-radius: 10px;
  background: #f7faff;
  animation: generationGuidePulse 1.8s ease-in-out infinite;
}

.generation-guide-spinner {
  width: 16px;
  height: 16px;
  flex: 0 0 16px;
  border: 2px solid #d7e2f6;
  border-top-color: #0758d8;
  border-radius: 50%;
  animation: generationGuideSpin 0.8s linear infinite;
}

.generation-guide-ready {
  align-items: flex-start;
  color: #047857;
}

.generation-guide-ready > div {
  display: grid;
  flex: 1;
  gap: 4px;
}

.generation-guide-ready > div span {
  color: #536176;
}

.generation-guide-error {
  align-items: flex-start;
  color: #b45309;
}

.generation-guide-error > span {
  flex: 1;
  color: #536176;
}

.generation-guide-questions {
  max-height: calc(86vh - 190px);
  overflow-y: auto;
  display: grid;
  gap: 18px;
  padding-right: 4px;
}

.generation-guide-question {
  display: grid;
  gap: 8px;
  padding-top: 16px;
  border-top: 1px solid #e5eaf1;
  animation: generationGuideQuestionIn 0.32s ease both;
  animation-delay: calc(var(--question-index, 0) * 80ms);
}

.generation-guide-question-title {
  display: grid;
  gap: 5px;
}

.generation-guide-question-title > span {
  color: #0758d8;
  font-size: 12px;
  font-weight: 700;
}

.generation-guide-question-title strong {
  color: #25334a;
  font-size: 13px;
  font-weight: 600;
  line-height: 1.6;
}

.generation-guide-question textarea {
  min-height: 96px;
  padding: 12px 14px;
  border-radius: 8px;
  background: #fbfcfe;
  font-size: 13px;
  line-height: 1.65;
}

.generation-guide-question small {
  color: #7c899b;
  font-size: 12px;
  line-height: 1.5;
}

.generation-guide-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 2px;
}

.generation-guide-actions > span {
  color: #7c899b;
  font-size: 12px;
  line-height: 1.5;
}

.generation-guide-actions .primary-button,
.generation-guide-actions .outline-button,
.generation-guide-ready .outline-button,
.generation-guide-error .outline-button {
  min-height: 40px;
  flex: 0 0 auto;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 13px;
}

@keyframes generationGuideSpin {
  to { transform: rotate(360deg); }
}

@keyframes generationGuideSweep {
  0% { transform: translateX(0); }
  100% { transform: translateX(385%); }
}

@keyframes generationGuidePulse {
  0%, 100% { box-shadow: 0 0 0 rgba(7, 88, 216, 0); }
  50% { box-shadow: 0 8px 22px rgba(7, 88, 216, 0.08); }
}

@keyframes generationGuideQuestionIn {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (prefers-reduced-motion: reduce) {
  .generation-guide-enter-active,
  .generation-guide-leave-active,
  .generation-guide-enter-active .generation-guide-modal,
  .generation-guide-leave-active .generation-guide-modal {
    transition: none;
  }

  .generation-guide-track.is-busy::after,
  .generation-guide-loading,
  .generation-guide-question,
  .generation-guide-spinner {
    animation: none;
  }
}

@media (max-width: 700px) {
  .generation-guide-overlay {
    align-items: end;
    padding: 12px;
  }

  .generation-guide-modal {
    width: 100%;
    min-height: 0;
    max-height: 90vh;
    padding: 20px 16px;
    border-radius: 12px;
  }

  .generation-guide-modal.is-questioning {
    width: 100%;
  }

  .generation-guide-head h2 {
    font-size: 17px;
  }

  .generation-guide-questions {
    max-height: calc(90vh - 170px);
  }

  .generation-guide-actions {
    align-items: stretch;
    flex-direction: column;
  }

  .generation-guide-actions .primary-button,
  .generation-guide-actions .outline-button {
    width: 100%;
  }

  .generation-guide-ready,
  .generation-guide-error {
    flex-wrap: wrap;
  }

  .generation-guide-ready > button,
  .generation-guide-error > button {
    width: calc(100% - 30px);
    margin-left: 30px;
  }
}
</style>
