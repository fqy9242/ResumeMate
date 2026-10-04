<template>
  <section class="page-container generation-page">
    <Teleport to="body">
      <Transition name="generation-guide">
        <div v-if="guideOpen" class="generation-guide-overlay" role="presentation">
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
    <Teleport to="body">
      <Transition name="generation-progress">
        <div v-if="generationOpen" class="generation-progress-overlay" role="presentation">
          <section
            class="generation-progress-modal"
            role="dialog"
            aria-modal="true"
            :aria-busy="exporting"
            aria-labelledby="generation-progress-title"
          >
            <header class="generation-progress-head">
              <div class="generation-progress-title-wrap">
                <div
                  class="generation-progress-icon"
                  :class="{
                    'is-complete': generationStatus === 'success',
                    'is-error': generationStatus === 'error',
                  }"
                >
                  <Icon :name="generationStatus === 'success' ? 'check' : generationStatus === 'error' ? 'warning' : 'pdf'" :size="21" />
                </div>
                <div>
                  <span class="generation-progress-eyebrow">简历生成</span>
                  <h2 id="generation-progress-title">{{ generationTitle }}</h2>
                  <p>{{ generationMessage }}</p>
                </div>
              </div>
              <button
                v-if="!exporting || generationTaskId"
                type="button"
                class="generation-guide-close"
                title="关闭"
                aria-label="关闭简历生成状态"
                @click="closeGenerationProgress"
              >
                <Icon name="close" :size="18" />
              </button>
            </header>

            <ol class="generation-progress-steps">
              <li
                v-for="step in generationSteps"
                :key="step.key"
                class="generation-progress-step"
                :class="`is-${generationStepState(step.key)}`"
              >
                <span class="generation-progress-step-dot">
                  <Icon v-if="generationStepState(step.key) === 'done'" name="check" :size="13" />
                  <span v-else></span>
                </span>
                <span>{{ step.label }}</span>
              </li>
            </ol>

            <div class="generation-progress-meter" :class="{ 'is-running': generationStatus === 'running' }" aria-label="简历生成进度">
              <span :style="{ width: `${generationProgress}%` }"></span>
            </div>

            <p v-if="generationStatus === 'running'" class="generation-progress-hint" :class="{ 'is-warning': generationElapsedSeconds >= 45 }" aria-live="polite">
              {{ generationWaitHint }}
            </p>
            <p v-else-if="generationStatus === 'error'" class="generation-progress-error" aria-live="assertive">
              {{ generationError || '生成失败，请稍后重试。' }}
            </p>
            <p v-else-if="generationStatus === 'pending'" class="generation-progress-hint" aria-live="polite">{{ generationError }}</p>
            <div v-else-if="generationStatus === 'success'" class="generation-progress-result" aria-live="polite">
              <p v-if="generationError" class="generation-progress-hint">{{ generationError }}</p>
              <p class="generation-progress-success">
                {{ isGenerationScoreLow ? 'PDF 已生成，但 AI 评定显示仍有提升空间。' : 'PDF 已生成。若浏览器没有自动下载，请点击下方“下载 PDF”。' }}
              </p>
              <div v-if="generationReview" class="generation-review-summary" :class="{ 'is-low': isGenerationScoreLow }">
                <strong>{{ generationReview.score }}<small>分</small></strong>
                <div>
                  <span>{{ isGenerationScoreLow ? '建议继续完善' : (generationReview.source === 'AI模型返回' ? 'AI 评定' : '规则评定') }}</span>
                  <p>{{ generationReview.headline }}</p>
                </div>
              </div>
              <ul v-if="isGenerationScoreLow && generationReview?.suggestions?.length" class="generation-review-suggestions">
                <li v-for="suggestion in generationReview.suggestions.slice(0, 2)" :key="suggestion">{{ suggestion }}</li>
              </ul>
            </div>

            <div v-if="generationStatus === 'error'" class="generation-progress-actions">
              <button type="button" class="outline-button" @click="closeGenerationProgress">关闭</button>
              <button v-if="generatedPdfBlob" type="button" class="outline-button" @click="downloadGeneratedPdf">
                <Icon name="download" :size="16" />下载已生成 PDF
              </button>
              <button type="button" class="primary-button" @click="retryGenerate">
                <Icon name="sync" :size="16" />重试生成
              </button>
            </div>
            <div v-else-if="generationStatus === 'success'" class="generation-progress-actions">
              <button type="button" class="outline-button" @click="closeGenerationProgress">完成</button>
              <button v-if="isGenerationScoreLow" type="button" class="outline-button" @click="continueGenerationGuidance">
                <Icon name="sparkle" :size="16" />继续挖掘生成
              </button>
              <button type="button" class="primary-button" @click="downloadGeneratedPdf">
                <Icon name="download" :size="16" />下载 PDF
              </button>
            </div>
            <div v-else-if="generationStatus === 'pending'" class="generation-progress-actions">
              <button type="button" class="outline-button" @click="closeGenerationProgress">关闭</button>
              <button type="button" class="primary-button" @click="goToResumeDocuments"><Icon name="eye" :size="16" />查看后台任务</button>
            </div>
          </section>
        </div>
      </Transition>
    </Teleport>
    <section v-if="generationTaskId && !generationOpen && generationStatus === 'running'" class="generation-background-task glass-card" aria-live="polite">
      <span class="generation-background-task-spinner" aria-hidden="true"></span>
      <div>
        <strong>简历正在后台生成</strong>
        <p>{{ generationTaskMessage || 'AI 正在完善简历内容' }} · {{ generationProgress }}%</p>
      </div>
      <div class="generation-background-task-actions">
        <button type="button" class="outline-button compact" @click="generationOpen = true">查看进度</button>
        <button type="button" class="ghost-button compact" @click="goToResumeDocuments">我的简历</button>
      </div>
    </section>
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
import { GenerationPendingError, pollGenerationTask } from '../generationTasks.js'
import { getSelectedTemplate, storeResume, storeSelectedTemplate } from '../resumeWorkflow'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

const templateDefinitions = new Map(fallbackTemplates.map((template) => [template.title, template]))
const router = useRouter()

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
const generationOpen = ref(false)
const generationStatus = ref('idle')
const generationStage = ref('content')
const generationError = ref('')
const generationElapsedSeconds = ref(0)
const generationTaskId = ref('')
const generationTaskProgress = ref(0)
const generationTaskMessage = ref('')
const generationArchiveId = ref('')
const generatedPdfBlob = ref(null)
const generatedPdfFilename = ref('resume.pdf')
const generationReview = ref(null)
const lowGenerationScoreThreshold = 70
const generationSteps = [
  { key: 'content', label: '完善简历内容' },
  { key: 'pdf', label: '排版并生成 PDF' },
  { key: 'save', label: '保存生成记录' },
  { key: 'review', label: 'AI 评定简历' },
]
const generationStageOrder = generationSteps.map((step) => step.key)
let generationTimer = null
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
const generationProgress = computed(() => {
  if (generationStatus.value === 'success') {
    return 100
  }
  if (generationTaskId.value && generationStatus.value === 'running') {
    return Math.max(3, Math.min(99, Number(generationTaskProgress.value || 0)))
  }
  if (generationStage.value === 'save') {
    return 78
  }
  if (generationStage.value === 'review') {
    return 92
  }
  if (generationStage.value === 'pdf') {
    return 66
  }
  return 24
})
const generationTitle = computed(() => {
  if (generationStatus.value === 'pending') return '任务已提交，请继续查看后台进度'
  if (generationStatus.value === 'success') {
    return isGenerationScoreLow.value ? '简历已生成，建议继续优化' : '简历生成完成'
  }
  if (generationStatus.value === 'error') {
    return '简历生成失败'
  }
  if (generationStage.value === 'pdf') {
    return '正在生成 PDF'
  }
  if (generationStage.value === 'save') {
    return '正在保存简历'
  }
  if (generationStage.value === 'review') {
    return '正在评定简历'
  }
  return '正在完善简历内容'
})
const generationMessage = computed(() => {
  if (generationStatus.value === 'pending') return '暂时无法读取进度，后台任务不会因此取消，也不需要重复提交。'
  if (generationStatus.value === 'success') {
    if (isGenerationScoreLow.value) {
      return `本次 AI 评分为 ${generationReview.value.score} 分，你可以继续补充经历后重新生成。`
    }
    return '文件已经准备好，正在交给浏览器下载。'
  }
  if (generationStatus.value === 'error') {
    return '本次生成没有完成，请查看下方原因后重试。'
  }
  if (generationTaskMessage.value) {
    return generationTaskMessage.value
  }
  if (generationStage.value === 'pdf') {
    return `正在使用“${activeTemplateTitle.value || '当前模板'}”排版并生成 PDF。`
  }
  if (generationStage.value === 'save') {
    return '正在保存本次生成的简历和历史记录。'
  }
  if (generationStage.value === 'review') {
    return '正在根据目标岗位分析简历匹配度，并整理优化建议。'
  }
  return '正在根据你的回答优化内容，AI 处理可能需要一点时间。'
})
const generationWaitHint = computed(() => {
  const seconds = generationElapsedSeconds.value
  if (generationTaskId.value) {
    return `后台任务已运行 ${seconds} 秒，AI 复杂简历分析可能需要较长时间；你可以关闭此窗口，完成后到“我的简历”查看。`
  }
  if (generationStage.value === 'content' && seconds >= 90) {
    return `已等待 ${seconds} 秒，AI 请求可能响应异常；请查看后端控制台中的 AI request 日志。`
  }
  if (generationStage.value === 'content' && seconds >= 45) {
    return `已等待 ${seconds} 秒，AI 正在处理较长内容；如果继续无响应，请检查模型服务和网络。`
  }
  return `已等待 ${seconds} 秒，请保持页面打开，完成后会自动下载 PDF。`
})
const isGenerationScoreLow = computed(() => Number(generationReview.value?.score) < lowGenerationScoreThreshold)

const goToResumeDocuments = () => {
  router.push('/resumes')
}

const stopGenerationTimer = () => {
  if (generationTimer) {
    window.clearInterval(generationTimer)
    generationTimer = null
  }
}

const startGenerationTimer = () => {
  stopGenerationTimer()
  const startedAt = Date.now()
  generationElapsedSeconds.value = 0
  generationTimer = window.setInterval(() => {
    generationElapsedSeconds.value = Math.floor((Date.now() - startedAt) / 1000)
  }, 1000)
}

const resetGuidance = () => {
  guideStatus.value = 'idle'
  guideMessage.value = ''
  guideProgress.value = 0
  guideQuestions.value = []
  answerDrafts.value = {}
  guidanceAnswers.value = []
  generationReview.value = null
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
    } else {
      answers.delete(question.id)
    }
  })
  guidanceAnswers.value = Array.from(answers.values())
}

const requestGuidance = async (submittingAnswers = false, currentResume = null, deepen = false) => {
  syncGuidanceAnswers()
  guideOpen.value = true
  guideSubmitting.value = submittingAnswers
  guideStatus.value = submittingAnswers ? 'submitting' : 'analyzing'
  guideMessage.value = submittingAnswers ? '正在根据你的回答继续分析…' : '正在分析已有资料…'
  try {
    const payload = {
      templateTitle: activeTemplateTitle.value,
      targetRole: targetRole.value.trim(),
      answers: guidanceAnswers.value,
    }
    if (currentResume) {
      payload.currentResume = currentResume
    }
    if (deepen) {
      payload.deepen = true
    }
    const result = await api.guideResumeGeneration(payload)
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

const closeGenerationProgress = () => {
  generationOpen.value = false
}

const downloadGeneratedPdf = async () => {
  try {
    if (!generatedPdfBlob.value && generationArchiveId.value) {
      const file = await api.downloadResumeDocument(generationArchiveId.value)
      generatedPdfBlob.value = file.blob
      generatedPdfFilename.value = file.filename || 'resume.pdf'
    }
    if (!generatedPdfBlob.value) return
    saveBlob(generatedPdfBlob.value, generatedPdfFilename.value)
    generationError.value = ''
  } catch (error) {
    generationError.value = `简历已保存，但下载未完成：${error.message || '请到“我的简历”重试下载。'}`
  }
}

let disposed = false

const waitForGenerationTask = async (taskId) => {
  const task = await pollGenerationTask(taskId, {
    getTask: api.getResumeGenerationTask,
    shouldContinue: () => !disposed,
    onUpdate: (current) => {
      generationTaskProgress.value = Number(current?.progress || 0)
      generationTaskMessage.value = current?.message || ''
      generationStage.value = ['content', 'pdf', 'save', 'review'].includes(current?.stage) ? current.stage : 'content'
    },
    onTransientError: () => {
      generationTaskMessage.value = '进度读取暂时中断，正在自动重连。后台任务会继续处理。'
    },
  })
  generationArchiveId.value = task.resumeId
  const archive = await api.getResumeDocument(task.resumeId)
  if (disposed) throw new GenerationPendingError(taskId)
  const generatedResume = archive?.resume
  if (!generatedResume) throw new Error('简历已生成，但读取保存记录失败。')
  generationReview.value = archive.review || null
  resumePreview.value = generatedResume
  targetRole.value = generatedResume.title || targetRole.value
  storeResume(generatedResume)
  const file = await api.downloadResumeDocument(task.resumeId)
  if (disposed) throw new GenerationPendingError(taskId)
  generatedPdfBlob.value = file.blob
  generatedPdfFilename.value = file.filename || 'resume.pdf'
  saveBlob(file.blob, generatedPdfFilename.value)
  return task
}

const generationStepState = (stepKey) => {
  if (generationStatus.value === 'success') {
    return 'done'
  }
  const currentIndex = generationStageOrder.indexOf(generationStage.value)
  const stepIndex = generationStageOrder.indexOf(stepKey)
  if (stepIndex < currentIndex) {
    return 'done'
  }
  if (stepIndex === currentIndex) {
    return generationStatus.value === 'error' ? 'error' : 'active'
  }
  return 'pending'
}

const continueGuidance = async () => {
  syncGuidanceAnswers()
  if (!guidanceAnswers.value.length) {
    guideMessage.value = '请至少回答一个问题，再继续分析。'
    return
  }
  const isDeepening = isGenerationScoreLow.value
  await requestGuidance(true, isDeepening ? resumePreview.value : null, isDeepening)
}

const continueGenerationGuidance = async () => {
  if (!isGenerationScoreLow.value || !resumePreview.value) {
    return
  }
  generationOpen.value = false
  generationStatus.value = 'idle'
  await requestGuidance(false, resumePreview.value, true)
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
  if (exporting.value) {
    return
  }
  try {
    exporting.value = true
    generationOpen.value = true
    generationStatus.value = 'running'
    generationStage.value = 'content'
    generationError.value = ''
    generationTaskId.value = ''
    generationTaskProgress.value = 0
    generationTaskMessage.value = ''
    generationArchiveId.value = ''
    startGenerationTimer()
    generatedPdfBlob.value = null
    generatedPdfFilename.value = 'resume.pdf'
    generationReview.value = null
    const activeTemplate = templates.value.find((template) => template.active)
    storeSelectedTemplate(activeTemplate?.title)
    const generationTask = await api.generateResume({
      templateTitle: activeTemplate?.title,
      targetRole: targetRole.value.trim(),
      answers: guidanceAnswers.value,
    })
    if (!generationTask?.id) {
      throw new Error('后台生成任务创建失败。')
    }
    generationTaskId.value = generationTask.id
    generationTaskProgress.value = Number(generationTask.progress || 0)
    generationTaskMessage.value = generationTask.message || '任务已提交，等待后台处理。'
    await waitForGenerationTask(generationTask.id)
    generationStatus.value = 'success'
  } catch (error) {
    generationStatus.value = generationArchiveId.value ? 'success' : error instanceof GenerationPendingError ? 'pending' : 'error'
    generationError.value = generationArchiveId.value
      ? `简历已生成并保存，但读取或下载暂时失败：${error.message}。可以重试下载或到“我的简历”查看。`
      : error.message || '生成失败，请稍后重试。'
    console.warn('Failed to generate resume', error)
  } finally {
    stopGenerationTimer()
    exporting.value = false
  }
}

const retryGenerate = async () => {
  if (!exporting.value) {
    await generate()
  }
}

watch(targetRole, (nextRole, previousRole) => {
  if (!exporting.value && nextRole !== previousRole && (guideStatus.value !== 'idle' || guideMessage.value)) {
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

onUnmounted(() => {
  disposed = true
  stopGenerationTimer()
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

.generation-progress-enter-active,
.generation-progress-leave-active {
  transition: opacity 0.22s ease;
}

.generation-progress-enter-from,
.generation-progress-leave-to {
  opacity: 0;
}

.generation-progress-enter-active .generation-progress-modal,
.generation-progress-leave-active .generation-progress-modal {
  transition: transform 0.24s ease, opacity 0.24s ease;
}

.generation-progress-enter-from .generation-progress-modal,
.generation-progress-leave-to .generation-progress-modal {
  opacity: 0;
  transform: translateY(14px) scale(0.98);
}

.generation-progress-overlay {
  position: fixed;
  inset: 0;
  z-index: 2100;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgba(15, 23, 42, 0.42);
  backdrop-filter: blur(4px);
}

.generation-progress-modal {
  width: min(100%, 560px);
  padding: 28px 30px 26px;
  border: 1px solid #d8e3f4;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 26px 72px rgba(15, 23, 42, 0.25);
}

.generation-progress-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.generation-progress-title-wrap {
  display: flex;
  align-items: flex-start;
  min-width: 0;
  gap: 14px;
}

.generation-progress-icon {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  flex: 0 0 42px;
  border-radius: 12px;
  color: #0758d8;
  background: #eaf2ff;
  animation: generationProgressIconPulse 1.8s ease-in-out infinite;
}

.generation-progress-icon.is-complete {
  color: #047857;
  background: #e9f8f1;
  animation: none;
}

.generation-progress-icon.is-error {
  color: #b45309;
  background: #fff6e8;
  animation: none;
}

.generation-progress-eyebrow {
  color: #0758d8;
  font-size: 12px;
  font-weight: 700;
}

.generation-progress-head h2 {
  margin: 5px 0 5px;
  color: #17233a;
  font-size: 19px;
  line-height: 1.35;
}

.generation-progress-head p {
  margin: 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
}

.generation-progress-steps {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin: 26px 0 18px;
  padding: 0;
  list-style: none;
}

.generation-progress-step {
  display: grid;
  gap: 8px;
  color: #98a4b5;
  font-size: 12px;
  line-height: 1.4;
}

.generation-progress-step-dot {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border: 1px solid #d9e1ec;
  border-radius: 50%;
  color: #fff;
  background: #fff;
}

.generation-progress-step-dot > span {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #cbd5e1;
}

.generation-progress-step.is-active,
.generation-progress-step.is-error {
  color: #0758d8;
}

.generation-progress-step.is-active .generation-progress-step-dot {
  border-color: #8db8f7;
  background: #0758d8;
  box-shadow: 0 0 0 5px rgba(7, 88, 216, 0.1);
}

.generation-progress-step.is-active .generation-progress-step-dot > span {
  background: #fff;
  animation: generationProgressDotPulse 1s ease-in-out infinite;
}

.generation-progress-step.is-error {
  color: #b45309;
}

.generation-progress-step.is-error .generation-progress-step-dot {
  border-color: #f2c27d;
  background: #b45309;
}

.generation-progress-step.is-done {
  color: #047857;
}

.generation-progress-step.is-done .generation-progress-step-dot {
  border-color: #65c79d;
  background: #047857;
}

.generation-progress-meter {
  position: relative;
  height: 8px;
  overflow: hidden;
  border-radius: 999px;
  background: #e7ebf1;
}

.generation-progress-meter span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #0758d8, #08a9d9);
  transition: width 0.35s ease;
}

.generation-progress-meter.is-running::after {
  position: absolute;
  top: 0;
  left: -28%;
  width: 28%;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.75), transparent);
  content: '';
  animation: generationProgressSweep 1.25s ease-in-out infinite;
}

.generation-progress-hint,
.generation-progress-error,
.generation-progress-success {
  margin: 14px 0 0;
  font-size: 12px;
  line-height: 1.6;
}

.generation-progress-hint {
  color: #7c899b;
}

.generation-progress-hint.is-warning {
  color: #b45309;
}

.generation-progress-error {
  overflow-wrap: anywhere;
  color: #b45309;
}

.generation-progress-success {
  color: #047857;
}

.generation-progress-result {
  display: grid;
  gap: 10px;
}

.generation-review-summary {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid #cdebdc;
  border-radius: 10px;
  background: #f4fcf7;
}

.generation-review-summary.is-low {
  border-color: #f2d29d;
  background: #fffaf1;
}

.generation-review-summary > strong {
  color: #047857;
  font-size: 25px;
  line-height: 1;
}

.generation-review-summary.is-low > strong {
  color: #b45309;
}

.generation-review-summary small {
  margin-left: 2px;
  font-size: 12px;
  font-weight: 700;
}

.generation-review-summary div {
  min-width: 0;
}

.generation-review-summary span {
  color: #64748b;
  font-size: 12px;
  font-weight: 700;
}

.generation-review-summary p {
  margin: 3px 0 0;
  overflow-wrap: anywhere;
  color: #334155;
  font-size: 12px;
  line-height: 1.5;
}

.generation-review-suggestions {
  display: grid;
  gap: 4px;
  margin: 0;
  padding: 0 0 0 18px;
  color: #7c5a26;
  font-size: 12px;
  line-height: 1.55;
}

.generation-progress-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
}

.generation-progress-actions .primary-button,
.generation-progress-actions .outline-button {
  min-height: 40px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 13px;
}

.generation-progress-actions.is-single {
  justify-content: flex-end;
}

@keyframes generationProgressIconPulse {
  0%, 100% { box-shadow: 0 0 0 rgba(7, 88, 216, 0); }
  50% { box-shadow: 0 8px 24px rgba(7, 88, 216, 0.16); }
}

@keyframes generationProgressDotPulse {
  0%, 100% { transform: scale(0.7); }
  50% { transform: scale(1); }
}

@keyframes generationProgressSweep {
  0% { transform: translateX(0); }
  100% { transform: translateX(460%); }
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
  .generation-guide-leave-active .generation-guide-modal,
  .generation-progress-enter-active,
  .generation-progress-leave-active,
  .generation-progress-enter-active .generation-progress-modal,
  .generation-progress-leave-active .generation-progress-modal {
    transition: none;
  }

  .generation-guide-track.is-busy::after,
  .generation-guide-loading,
  .generation-guide-question,
  .generation-guide-spinner,
  .generation-progress-icon,
  .generation-progress-step.is-active .generation-progress-step-dot > span {
    animation: none;
  }

  .generation-progress-meter.is-running::after {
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

  .generation-progress-overlay {
    align-items: end;
    padding: 12px;
  }

  .generation-progress-modal {
    width: 100%;
    padding: 22px 18px 20px;
    border-radius: 12px;
  }

  .generation-progress-steps {
    gap: 8px;
  }

  .generation-progress-step {
    font-size: 11px;
  }

  .generation-progress-actions {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .generation-progress-actions.is-single {
    grid-template-columns: 1fr;
  }

  .generation-progress-actions .primary-button,
  .generation-progress-actions .outline-button {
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
