<template>
  <section class="page-container generation-page">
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
        <section v-if="guideStatus !== 'idle' || guideMessage" class="glass-card generation-guide-card">
          <div class="generation-guide-head">
            <div>
              <span class="generation-guide-eyebrow">生成前分析</span>
              <h2>先把已有经历说清楚</h2>
              <p>{{ guideMessage || '系统会先检查当前资料，再决定是否需要补充问题。' }}</p>
            </div>
            <strong class="generation-guide-progress">{{ guideProgress }}%</strong>
          </div>
          <div class="generation-guide-track" aria-label="简历信息完整度">
            <span :style="{ width: `${guideProgress}%` }"></span>
          </div>

          <div v-if="guideBusy" class="generation-guide-loading">
            <span class="generation-guide-spinner"></span>
            <span>正在梳理你的教育经历、技能和项目证据，请稍候…</span>
          </div>

          <div v-else-if="guideStatus === 'questions'" class="generation-guide-questions">
            <div v-for="question in guideQuestions" :key="question.id" class="generation-guide-question">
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
              <button type="button" class="outline-button" :disabled="guideSubmitting" @click="continueGuidance">
                {{ guideSubmitting ? '继续分析中...' : '继续分析' }}
              </button>
            </div>
          </div>

          <div v-else-if="guideStatus === 'ready'" class="generation-guide-ready">
            <Icon name="check" :size="20" />
            <span>资料分析完成，点击下方按钮即可生成本次岗位简历。</span>
          </div>
        </section>
        <TemplateCard v-for="template in templates" :key="template.title" :template="template" @select="selectTemplate" />
        <section class="glass-card progress-card">
          <div class="card-line"><span>当前可生成内容</span><b>{{ resumeCompleteness }}%</b></div>
          <div class="meter-track"><span :style="{ width: `${resumeCompleteness}%` }"></span></div>
          <button type="button" class="primary-button block" :disabled="exporting || guideBusy || guideStatus === 'questions' || !targetRole.trim()" @click="handleGenerate">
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
    return '请先完成信息补充'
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
    guideStatus.value = 'idle'
    guideMessage.value = error.message || '资料分析失败，请稍后重试。'
    console.warn('Failed to guide resume generation', error)
  } finally {
    guideSubmitting.value = false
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
.generation-guide-card {
  margin-bottom: 18px;
  padding: 20px;
  border-left: 3px solid #0758d8;
}

.generation-guide-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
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

.generation-guide-loading,
.generation-guide-ready {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #536176;
  font-size: 13px;
  line-height: 1.6;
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
  color: #047857;
}

.generation-guide-questions {
  display: grid;
  gap: 18px;
}

.generation-guide-question {
  display: grid;
  gap: 8px;
  padding-top: 16px;
  border-top: 1px solid #e5eaf1;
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

.generation-guide-actions .outline-button {
  min-height: 40px;
  flex: 0 0 auto;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 13px;
}

@keyframes generationGuideSpin {
  to { transform: rotate(360deg); }
}

@media (max-width: 700px) {
  .generation-guide-actions {
    align-items: stretch;
    flex-direction: column;
  }

  .generation-guide-actions .outline-button {
    width: 100%;
  }
}
</style>
