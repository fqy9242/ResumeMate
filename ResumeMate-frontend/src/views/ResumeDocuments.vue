<template>
  <section class="page-container history-page resume-documents-page">
    <div class="history-head">
      <div class="page-heading compact-heading">
        <h1>我的简历</h1>
        <p>查看、下载和管理每次生成后保存到服务器的简历。每份简历都对应一个投递职位。</p>
      </div>
      <div class="history-search">
        <Icon name="search" :size="24" />
        <input v-model="keyword" placeholder="搜索简历名称或职位..." />
        <button type="button" @click="goGenerate"><Icon name="plus" :size="18" />生成</button>
      </div>
    </div>

    <article class="glass-card form-card upload-resume-panel">
      <div class="section-inline-title">
        <div>
          <h2>上传已有简历</h2>
          <p>支持 PDF、DOCX、TXT 或 Markdown 文件，上传后会按对应职位异步评分，完成后自动更新结果。</p>
        </div>
        <button type="button" class="outline-button compact" :disabled="uploading" @click="selectUploadFile">
          <Icon name="upload" :size="18" />选择文件
        </button>
      </div>
      <input ref="uploadInput" type="file" class="hidden-file-input" accept=".pdf,.docx,.txt,.md,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,text/plain,text/markdown" @change="handleUploadFile" />
      <div class="form-grid">
        <label class="field">
          <span>简历名称</span>
          <input v-model="uploadForm.name" placeholder="不填则使用文件名" />
        </label>
        <label class="field">
          <span>对应职位 <em>*</em></span>
          <input v-model="uploadForm.position" required placeholder="例如：Java 后端开发工程师" />
        </label>
        <label class="field full">
          <span>已选择文件</span>
          <input :value="uploadFile?.name || '尚未选择文件'" readonly />
        </label>
      </div>
      <div class="form-actions">
        <button type="button" class="ghost-button" @click="resetUpload">清空</button>
        <button type="button" class="primary-button" :disabled="uploading || !uploadFile || !uploadForm.position.trim()" @click="uploadResume">
          {{ uploading ? '上传中...' : '上传简历' }}
        </button>
      </div>
      <p v-if="uploadMessage" class="save-feedback left">{{ uploadMessage }}</p>
    </article>

    <p v-if="documentMessage" class="save-feedback left" aria-live="polite">{{ documentMessage }}</p>

    <article v-if="generationTasks.length" class="glass-card form-card resume-generation-task-panel">
      <div class="section-inline-title">
        <div>
          <h2>简历生成任务</h2>
          <p>生成窗口关闭后，任务仍会在后台继续。完成后可直接查看或下载。</p>
        </div>
        <button type="button" class="ghost-button compact" @click="loadGenerationTasks">刷新状态</button>
      </div>
      <div class="resume-generation-task-list">
        <article v-for="task in generationTasks" :key="task.id" class="resume-generation-task-item">
          <div class="resume-generation-task-head">
            <div>
              <strong>{{ task.targetRole || '未填写职位' }}</strong>
              <span>{{ task.templateTitle || '默认模板' }} · {{ task.createdAt || '刚刚提交' }}</span>
            </div>
            <span class="resume-generation-task-status" :class="`is-${String(task.status || '').toLowerCase()}`">
              {{ generationTaskStatusLabel(task.status) }}
            </span>
          </div>
          <div class="resume-generation-task-meta">
            <span>{{ generationTaskStageLabel(task.stage) }}</span>
            <strong>{{ Math.max(0, Math.min(100, Number(task.progress || 0))) }}%</strong>
          </div>
          <div class="resume-generation-task-progress" role="progressbar" :aria-valuenow="task.progress || 0" aria-valuemin="0" aria-valuemax="100" aria-label="简历生成任务进度">
            <span :style="{ width: `${Math.max(0, Math.min(100, Number(task.progress || 0)))}%` }"></span>
          </div>
          <p class="resume-generation-task-message" :class="{ 'is-error': task.status === 'FAILED' }">
            {{ task.status === 'FAILED' ? (task.error || task.message || '任务执行失败，请重新生成。') : (task.message || '任务正在排队。') }}
          </p>
          <div v-if="task.status === 'COMPLETED' && task.resumeId" class="resume-generation-task-actions">
            <button type="button" class="outline-button compact" @click="openGenerationTask(task)">
              <Icon name="eye" :size="16" />查看简历
            </button>
          </div>
        </article>
      </div>
    </article>

    <div class="resume-doc-table-head">
      <span>简历名称</span>
      <span>对应职位</span>
      <span>公开 / 数据</span>
      <span>评分</span>
      <span>更新时间</span>
      <span>操作</span>
    </div>

    <div class="history-list">
      <article v-for="document in filteredDocuments" :key="document.id" class="history-row resume-doc-row">
        <div class="history-name">
          <span class="record-icon"><Icon name="document" :size="26" /></span>
          <div>
            <strong>{{ document.name || '未命名简历' }}</strong>
            <p>{{ document.fileName }}</p>
          </div>
        </div>
        <div class="history-target"><span><Icon name="work" :size="18" /></span>{{ document.position || '未填写职位' }}</div>
        <div>
          <span class="status-pill">{{ document.templateTitle || '默认模板' }}</span>
          <span class="status-pill public-pill" :class="{ active: document.publicVisible }">
            {{ document.publicVisible ? '公开' : '私有' }}
          </span>
          <div class="resume-social-metrics">
            <span title="浏览量" data-tooltip="浏览量"><Icon name="eye" :size="15" />{{ document.viewCount || 0 }}</span>
            <span title="点赞数" data-tooltip="点赞数"><Icon name="heart" :size="15" />{{ document.likeCount || 0 }}</span>
            <span title="收藏数" data-tooltip="收藏数"><Icon name="bookmark" :size="15" />{{ document.favoriteCount || 0 }}</span>
            <span title="评论数" data-tooltip="评论数"><Icon name="comment" :size="15" />{{ document.commentCount || 0 }}</span>
          </div>
          <p class="storage-label">{{ sourceLabel(document) }} · {{ document.storageType || 'local' }}</p>
        </div>
        <div class="resume-score-cell">
          <strong v-if="document.review && !isReviewPending(document)">{{ document.review.score }}分</strong>
          <span v-else-if="isReviewPending(document)" class="review-pending-text">评分中...</span>
          <span v-else>未评分</span>
        </div>
        <div class="history-status">
          <span class="status-pill">已保存</span>
          <p>{{ document.updatedAt || document.createdAt }}</p>
        </div>
        <div class="row-actions">
          <button type="button" :disabled="previewingId === document.id" :title="previewingId === document.id ? '正在打开预览' : '预览简历'" :aria-label="previewingId === document.id ? '正在打开预览' : '预览简历'" :data-tooltip="previewingId === document.id ? '正在打开预览' : '预览简历'" @click="preview(document)">
            <span v-if="previewingId === document.id" class="mini-spinner" aria-hidden="true"></span>
            <Icon v-else name="eye" :size="20" />
          </button>
          <button type="button" :disabled="sharingId === document.id" :title="sharingId === document.id ? '正在生成分享链接' : '分享简历'" :aria-label="sharingId === document.id ? '正在生成分享链接' : '分享简历'" :data-tooltip="sharingId === document.id ? '正在生成分享链接' : '分享简历'" @click="share(document)"><Icon name="link" :size="20" /></button>
           <button type="button" :disabled="reviewingId === document.id || isReviewPending(document)" :title="reviewActionLabel(document)" :aria-label="reviewActionLabel(document)" :data-tooltip="reviewActionLabel(document)" @click="review(document)"><Icon name="star" :size="20" /></button>
          <button type="button" :class="{ 'job-loading-button': loadingJobsId === document.id }" :disabled="loadingJobsId === document.id" :title="loadingJobsId === document.id ? '正在搜索相关岗位' : '查看相关岗位'" :aria-label="loadingJobsId === document.id ? '正在搜索相关岗位' : '查看相关岗位'" :data-tooltip="loadingJobsId === document.id ? '正在搜索相关岗位' : '查看相关岗位'" @click="loadRelatedJobs(document)">
            <span v-if="loadingJobsId === document.id" class="mini-spinner" aria-hidden="true"></span>
            <Icon v-else name="file-search" :size="20" />
          </button>
          <button type="button" title="编辑简历信息" aria-label="编辑简历信息" data-tooltip="编辑简历信息" @click="startEdit(document)"><Icon name="edit" :size="20" /></button>
          <button type="button" title="下载简历" aria-label="下载简历" data-tooltip="下载简历" @click="download(document)"><Icon name="download" :size="20" /></button>
          <button type="button" title="删除简历" aria-label="删除简历" data-tooltip="删除简历" @click="remove(document)"><Icon name="trash" :size="20" /></button>
        </div>
      </article>

      <article v-if="filteredDocuments.length === 0" class="glass-card empty-state">
        <h2>暂无已保存简历</h2>
        <p>在“简历生成”中生成一次后，系统会自动把 PDF 和结构化简历保存到服务器。</p>
      </article>
    </div>

    <article v-if="reviewResult" class="glass-card form-card resume-review-panel">
      <div class="section-inline-title">
        <div>
          <h2>简历评分</h2>
          <p>{{ reviewDocument?.name || '当前简历' }} · {{ reviewResult.headline }}</p>
        </div>
        <div class="review-panel-actions">
          <div class="score-ring">{{ reviewResult.score }}</div>
          <button v-if="reviewDocument && hasCompletedReview(reviewDocument)" type="button" class="outline-button compact" :disabled="Boolean(reviewingId)" @click="review(reviewDocument, { force: true })">
            {{ reviewingId === reviewDocument.id ? '评分中...' : '重新评分' }}
          </button>
        </div>
      </div>
      <div class="review-grid">
        <section>
          <h3><Icon name="check" :size="18" />优势</h3>
          <ul>
            <li v-for="item in reviewResult.strengths" :key="item">{{ item }}</li>
          </ul>
          <p v-if="!reviewResult.strengths?.length" class="empty-note">暂无明显优势项。</p>
        </section>
        <section>
          <h3><Icon name="lightbulb" :size="18" />建议</h3>
          <ul>
            <li v-for="item in reviewResult.suggestions" :key="item">{{ item }}</li>
          </ul>
        </section>
        <section>
          <h3><Icon name="warning" :size="18" />风险</h3>
          <ul>
            <li v-for="item in reviewResult.risks" :key="item">{{ item }}</li>
          </ul>
        </section>
      </div>
      <p class="save-feedback left">{{ reviewResult.source }}</p>
    </article>

    <article v-if="loadingJobsId" class="glass-card form-card related-jobs-panel related-jobs-loading-panel">
      <div class="section-inline-title">
        <div>
          <h2>相关岗位</h2>
          <p>{{ relatedJobsStage }}</p>
        </div>
        <span class="loading-spinner" aria-hidden="true"></span>
      </div>
      <div class="related-jobs-progress" role="progressbar" :aria-valuenow="relatedJobsProgress" aria-valuemin="0" aria-valuemax="100" aria-label="相关岗位搜索进度">
        <div class="related-jobs-progress-track">
          <span :style="{ width: `${relatedJobsProgress}%` }"></span>
        </div>
        <div class="related-jobs-progress-meta">
          <strong>{{ relatedJobsProgress }}%</strong>
          <span>搜索可能需要几秒钟，请保持页面开启</span>
        </div>
      </div>
      <div class="related-job-skeleton-list" aria-hidden="true">
        <span></span>
        <span></span>
        <span></span>
      </div>
    </article>

    <article v-else-if="relatedJobsResult" class="glass-card form-card related-jobs-panel">
      <div class="section-inline-title">
        <div>
          <h2>相关岗位</h2>
          <p>{{ relatedJobsResult.keyword }} · {{ relatedJobsResult.source }}</p>
        </div>
        <a v-if="!relatedJobsResult.jobs?.length && relatedJobsResult.searchUrl" class="outline-button compact" :href="relatedJobsResult.searchUrl" target="_blank" rel="noreferrer">
          <Icon name="search" :size="18" />打开搜索
        </a>
      </div>
      <p class="save-feedback left">{{ relatedJobsResult.message }}</p>
      <div v-if="relatedJobsResult.jobs?.length" class="related-job-list">
        <article v-for="(job, index) in relatedJobsResult.jobs" :key="`${job.url || job.title || 'job'}-${index}`" class="related-job-item">
          <div class="related-job-main">
            <strong>{{ job.title || '未命名岗位' }}</strong>
            <p>{{ jobMeta(job) || '岗位信息待完善' }}</p>
            <div class="job-tag-row">
              <span v-if="job.salary" class="salary-pill">{{ job.salary }}</span>
              <span v-for="tag in job.tags || []" :key="tag">{{ tag }}</span>
            </div>
          </div>
          <a class="primary-button compact" :href="job.url" target="_blank" rel="noreferrer">{{ jobActionText(job) }}</a>
        </article>
      </div>
      <div v-if="relatedJobsResult.jobs?.length || relatedJobsPage > 1" class="related-job-pagination">
        <button type="button" class="outline-button compact" :disabled="Boolean(loadingJobsId) || relatedJobsPage <= 1" @click="loadRelatedJobs(relatedJobsDocument, relatedJobsPage - 1)">
          上一页
        </button>
        <span>第 {{ relatedJobsPage }} 页 · 每页 {{ relatedJobPageSize }} 条</span>
        <button type="button" class="outline-button compact" :disabled="Boolean(loadingJobsId) || !canLoadNextJobs" @click="loadRelatedJobs(relatedJobsDocument, relatedJobsPage + 1)">
          下一页
        </button>
      </div>
      <div v-else class="related-job-empty">
        <Icon name="info" :size="22" />
        <span>未拿到可展示岗位列表，请稍后重试或打开搜索入口查看。招聘平台如果返回安全校验或登录页，系统不会绕过风控。</span>
      </div>
    </article>

    <article v-if="uploadedPreview" id="uploaded-preview-panel" class="glass-card form-card uploaded-preview-panel">
      <div class="section-inline-title">
        <div>
          <h2>上传简历在线预览</h2>
          <p>{{ uploadedPreview.fileName }}</p>
        </div>
        <div class="preview-panel-actions">
          <button type="button" class="outline-button compact" @click="download(uploadedPreview.document)">
            <Icon name="download" :size="18" />下载
          </button>
          <button type="button" class="ghost-button compact" @click="uploadedPreview = null">关闭</button>
        </div>
      </div>
      <pre class="uploaded-preview-text">{{ uploadedPreview.text }}</pre>
    </article>

    <article v-if="editingDocument" class="glass-card form-card resume-doc-edit">
      <div class="section-inline-title">
        <h2>编辑简历信息</h2>
        <p>这里修改的是简历名称、对应职位和模板，并会重新生成服务器上的 PDF 文件。</p>
      </div>
      <div class="form-grid">
        <label class="field">
          <span>简历名称</span>
          <input v-model="editForm.name" placeholder="请输入简历名称" />
        </label>
        <label class="field">
          <span>对应职位</span>
          <input v-model="editForm.position" placeholder="例如：Java 后端开发工程师" />
        </label>
        <label class="field">
          <span>模板</span>
          <select v-model="editForm.templateTitle">
            <option>简洁模板</option>
            <option>技术岗模板</option>
            <option>应届生模板</option>
          </select>
        </label>
        <label class="checkbox-row resume-public-toggle">
          <input v-model="editForm.publicVisible" type="checkbox" />
          <span>是否公开</span>
        </label>
      </div>
      <div class="form-actions">
        <button type="button" class="ghost-button" @click="cancelEdit">取消</button>
        <button type="button" class="primary-button" :disabled="saving" @click="saveEdit">
          {{ saving ? '保存中...' : '保存修改' }}
        </button>
      </div>
    </article>

    <Teleport to="body">
      <div v-if="shareResult" class="share-dialog-backdrop" @click.self="closeShareDialog">
        <section class="share-dialog" role="dialog" aria-modal="true" aria-labelledby="share-dialog-title">
          <div class="share-dialog-head">
            <div>
              <span class="share-dialog-kicker">分享成功</span>
              <h2 id="share-dialog-title">分享简历</h2>
              <p>链接和二维码已生成，其他人可以在线预览这份公开简历。</p>
            </div>
            <button type="button" class="dialog-close-button" title="关闭分享对话框" aria-label="关闭分享对话框" @click="closeShareDialog">
              <Icon name="close" :size="20" />
            </button>
          </div>
          <div class="share-dialog-content">
            <div class="share-link-box">
              <label class="field">
                <span>分享链接</span>
                <input :value="shareResult.url" readonly @focus="$event.target.select()" />
              </label>
              <div class="share-actions">
                <button type="button" class="outline-button" @click="copyShareLink">复制链接</button>
                <a class="primary-button" :href="shareResult.url" target="_blank" rel="noreferrer">打开预览</a>
              </div>
              <p v-if="shareMessage" class="save-feedback left" aria-live="polite">{{ shareMessage }}</p>
            </div>
            <div class="share-qr-wrap">
              <img class="share-qr-image" :src="shareResult.qrCodeImage" alt="简历分享二维码" />
              <span>扫码在线预览</span>
            </div>
          </div>
        </section>
      </div>
    </Teleport>
  </section>
</template>

<script setup>
import Icon from '../components/Icon.vue'
import { api, saveBlob } from '../api'
import { storeResume, storeSelectedTemplate } from '../resumeWorkflow'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const relatedJobPageSize = 20
const documents = ref([])
const keyword = ref('')
const documentMessage = ref('')
const editingDocument = ref(null)
const saving = ref(false)
const sharingId = ref('')
const reviewingId = ref('')
const previewingId = ref('')
const loadingJobsId = ref('')
const relatedJobsProgress = ref(0)
const relatedJobsStage = ref('正在准备岗位搜索...')
const shareResult = ref(null)
const shareMessage = ref('')
const reviewResult = ref(null)
const reviewDocument = ref(null)
const relatedJobsResult = ref(null)
const relatedJobsDocument = ref(null)
const relatedJobsPage = ref(1)
const uploadInput = ref(null)
const uploadFile = ref(null)
const uploading = ref(false)
const uploadMessage = ref('')
const uploadedPreview = ref(null)
const generationTasks = ref([])
const maxUploadBytes = 20 * 1024 * 1024
let reviewPollTimer = null
let relatedJobsProgressTimer = null
let generationTaskTimer = null
const uploadForm = ref({
  name: '',
  position: '',
})
const editForm = ref({
  name: '',
  position: '',
  templateTitle: '简洁模板',
  publicVisible: false,
})

const filteredDocuments = computed(() => {
  const value = keyword.value.trim().toLowerCase()
  if (!value) return documents.value
  return documents.value.filter((document) =>
    `${document.name} ${document.position} ${document.fileName}`.toLowerCase().includes(value)
  )
})

const isReviewPending = (document) => ['评分排队中', '评分处理中'].includes(document?.review?.source)

const hasCompletedReview = (document) => Boolean(
  document?.review && !isReviewPending(document) && document.review.source !== '异步评分失败'
)

const reviewActionLabel = (document) => {
  if (isReviewPending(document)) return '正在自动评分'
  if (reviewingId.value === document?.id) return '正在进行 AI 评分'
  return hasCompletedReview(document) ? '查看已有评分' : 'AI 评分与建议'
}

const canLoadNextJobs = computed(() => (relatedJobsResult.value?.jobs?.length || 0) >= relatedJobPageSize)

const relatedJobProgressStages = [
  { progress: 12, label: '正在读取简历和目标职位...' },
  { progress: 34, label: '正在分析适合的岗位关键词...' },
  { progress: 62, label: '正在搜索招聘平台和公开岗位...' },
  { progress: 82, label: '正在整理岗位详情和匹配信息...' },
]

const startRelatedJobsProgress = () => {
  if (relatedJobsProgressTimer) {
    window.clearInterval(relatedJobsProgressTimer)
  }
  relatedJobsProgress.value = 8
  relatedJobsStage.value = relatedJobProgressStages[0].label
  let stageIndex = 0
  relatedJobsProgressTimer = window.setInterval(() => {
    const nextStage = relatedJobProgressStages[stageIndex]
    if (relatedJobsProgress.value < nextStage.progress) {
      relatedJobsProgress.value = Math.min(nextStage.progress, relatedJobsProgress.value + 3)
      relatedJobsStage.value = nextStage.label
      return
    }
    if (stageIndex < relatedJobProgressStages.length - 1) {
      stageIndex += 1
    } else if (relatedJobsProgress.value < 92) {
      relatedJobsProgress.value += 1
    }
  }, 420)
}

const finishRelatedJobsProgress = async () => {
  if (relatedJobsProgressTimer) {
    window.clearInterval(relatedJobsProgressTimer)
    relatedJobsProgressTimer = null
  }
  relatedJobsProgress.value = 100
  relatedJobsStage.value = '岗位结果已整理完成。'
  await new Promise((resolve) => window.setTimeout(resolve, 220))
}

const loadDocuments = async () => {
  documents.value = await api.getResumeDocuments()
}

const generationTaskStatusLabel = (status) => {
  switch (String(status || '').toUpperCase()) {
    case 'QUEUED':
      return '排队中'
    case 'PROCESSING':
      return '生成中'
    case 'COMPLETED':
      return '已完成'
    case 'FAILED':
      return '生成失败'
    default:
      return '处理中'
  }
}

const generationTaskStageLabel = (stage) => {
  switch (String(stage || '').toLowerCase()) {
    case 'content':
      return '正在完善简历内容'
    case 'pdf':
      return '正在排版并生成 PDF'
    case 'save':
      return '正在保存简历'
    case 'review':
      return '正在进行 AI 评定'
    default:
      return '正在处理任务'
  }
}

let generationTasksRequest = null
const loadGenerationTasks = () => {
  if (generationTasksRequest) return generationTasksRequest
  generationTasksRequest = api.getResumeGenerationTasks().then((tasks) => {
    const pending = tasks.filter((task) => ['QUEUED', 'PROCESSING'].includes(task.status))
    const finished = tasks.filter((task) => !['QUEUED', 'PROCESSING'].includes(task.status)).slice(0, 6)
    generationTasks.value = [...pending, ...finished]
  }).finally(() => { generationTasksRequest = null })
  return generationTasksRequest
}

const refreshGenerationTasks = async () => {
  try {
    const previous = new Map(generationTasks.value.map((task) => [task.id, task.status]))
    await loadGenerationTasks()
    const completedTask = generationTasks.value.some((task) =>
      task.status === 'COMPLETED' && ['QUEUED', 'PROCESSING'].includes(previous.get(task.id))
    )
    if (completedTask) {
      await loadDocuments()
      documentMessage.value = '后台简历生成已完成，列表已更新。'
    }
  } catch (error) {
    console.warn('Failed to refresh resume generation tasks', error)
  }
}

const openGenerationTask = async (task) => {
  if (!task?.resumeId) return
  let document = documents.value.find((item) => item.id === task.resumeId)
  if (!document) {
    try {
      await loadDocuments()
      document = documents.value.find((item) => item.id === task.resumeId)
    } catch (error) {
      documentMessage.value = error.message || '简历列表加载失败，请稍后重试。'
      return
    }
  }
  if (document) {
    await preview(document)
  } else {
    documentMessage.value = '任务已完成，但暂未找到对应简历记录，请刷新页面后重试。'
  }
}

let reviewRefreshPending = false
const refreshPendingReviews = async () => {
  const pendingIds = new Set(documents.value.filter(isReviewPending).map((document) => document.id))
  if (!pendingIds.size || reviewRefreshPending) return
  reviewRefreshPending = true
  try {
    const latestDocuments = await api.getResumeDocuments()
    documents.value = latestDocuments
    const completed = latestDocuments.some((document) => pendingIds.has(document.id) && !isReviewPending(document))
    if (completed) {
      documentMessage.value = '简历自动评分已完成，列表中的分数和建议已更新。'
    }
  } catch (error) {
    console.warn('Failed to refresh pending resume reviews', error)
  } finally {
    reviewRefreshPending = false
  }
}

const goGenerate = () => {
  router.push('/generate')
}

const preview = async (document) => {
  if (!document.resume) {
    await previewUploadedDocument(document)
    return
  }
  storeResume(document.resume)
  storeSelectedTemplate(document.templateTitle)
  router.push('/preview')
}

const sourceLabel = (document) => (document.sourceType === 'uploaded' ? '用户上传' : '系统生成')

const isPdfDocument = (document) => {
  const contentType = (document.contentType || '').toLowerCase()
  const fileName = (document.fileName || '').toLowerCase()
  return contentType.includes('pdf') || fileName.endsWith('.pdf')
}

const previewUploadedDocument = async (document) => {
  if (!document || previewingId.value) return
  previewingId.value = document.id
  uploadedPreview.value = null
  let previewWindow = null
  try {
    if (isPdfDocument(document)) {
      // A new tab does not inherit the Authorization header. Fetch the file first, then open an authenticated Blob URL.
      previewWindow = window.open('', '_blank')
      const { blob } = await api.downloadResumeDocument(document.id)
      const previewUrl = URL.createObjectURL(blob)
      if (previewWindow) {
        previewWindow.location.href = previewUrl
      } else {
        window.location.href = previewUrl
      }
      window.setTimeout(() => URL.revokeObjectURL(previewUrl), 5 * 60 * 1000)
      return
    }
    const text = await api.getResumeDocumentText(document.id)
    uploadedPreview.value = {
      document,
      fileName: document.fileName || document.name || '上传简历',
      text: text || '未能提取到可预览文本，请使用下载按钮查看原文件。',
    }
    setTimeout(() => {
      globalThis.document?.getElementById('uploaded-preview-panel')?.scrollIntoView({
        behavior: 'smooth',
        block: 'start',
      })
    }, 0)
  } catch (error) {
    previewWindow?.close()
    console.warn('Failed to preview uploaded resume document', error)
    uploadedPreview.value = {
      document,
      fileName: document.fileName || document.name || '上传简历',
      text: `在线预览失败：${error.message || '请稍后重试'}。你仍然可以点击下载查看原文件。`,
    }
  } finally {
    previewingId.value = ''
  }
}

const selectUploadFile = () => {
  uploadInput.value?.click()
}

const handleUploadFile = (event) => {
  const selectedFile = event.target.files?.[0] || null
  if (selectedFile && selectedFile.size > maxUploadBytes) {
    uploadFile.value = null
    uploadMessage.value = '文件超过 20MB，无法上传，请压缩文件后重试。'
    if (uploadInput.value) {
      uploadInput.value.value = ''
    }
    return
  }
  uploadFile.value = selectedFile
  uploadMessage.value = ''
  if (uploadFile.value && !uploadForm.value.name) {
    uploadForm.value.name = uploadFile.value.name.replace(/\.[^.]+$/, '')
  }
}

const resetUpload = () => {
  uploadFile.value = null
  uploadForm.value = { name: '', position: '' }
  uploadMessage.value = ''
  if (uploadInput.value) {
    uploadInput.value.value = ''
  }
}

const uploadResume = async () => {
  if (!uploadFile.value || uploading.value) return
  if (!uploadForm.value.position.trim()) {
    uploadMessage.value = '请先填写这份简历对应的目标职位。'
    return
  }
  uploading.value = true
  uploadMessage.value = '正在上传简历...'
  try {
    await api.uploadResumeDocument({
      file: uploadFile.value,
      name: uploadForm.value.name,
      position: uploadForm.value.position,
    })
    await loadDocuments()
    reviewResult.value = null
    reviewDocument.value = null
    resetUpload()
    uploadMessage.value = '上传成功，已保存到我的简历。'
  } catch (error) {
    console.warn('Failed to upload resume document', error)
    uploadMessage.value = error.message || '上传失败，请确认文件格式后重试。'
  } finally {
    uploading.value = false
  }
}

const startEdit = (document) => {
  editingDocument.value = document
  editForm.value = {
    name: document.name || '',
    position: document.position || '',
    templateTitle: document.templateTitle || '简洁模板',
    publicVisible: Boolean(document.publicVisible),
  }
}

const cancelEdit = () => {
  editingDocument.value = null
}

const saveEdit = async () => {
  if (!editingDocument.value || saving.value) return
  saving.value = true
  documentMessage.value = '正在保存简历设置...'
  try {
    await api.updateResumeDocument(editingDocument.value.id, {
      ...editingDocument.value,
      ...editForm.value,
    })
    await loadDocuments()
    cancelEdit()
    documentMessage.value = '简历设置已保存。'
  } catch (error) {
    console.warn('Failed to update resume document', error)
    documentMessage.value = error.message || '保存失败，请稍后重试。'
  } finally {
    saving.value = false
  }
}

const share = async (document) => {
  if (sharingId.value) return
  sharingId.value = document.id
  shareResult.value = null
  shareMessage.value = ''
  try {
    shareResult.value = await api.shareResumeDocument(document.id)
    await loadDocuments()
    shareMessage.value = '分享链接已生成。'
  } catch (error) {
    console.warn('Failed to share resume document', error)
    documentMessage.value = error.message || '分享失败，请稍后重试。'
  } finally {
    sharingId.value = ''
  }
}

const review = async (document, { force = false } = {}) => {
  if (!document || reviewingId.value || isReviewPending(document)) return
  if (!force && hasCompletedReview(document)) {
    reviewDocument.value = document
    reviewResult.value = document.review
    documentMessage.value = '已显示已有评分结果，未重新调用 AI。'
    setTimeout(() => {
      globalThis.document?.querySelector('.resume-review-panel')?.scrollIntoView({
        behavior: 'smooth',
        block: 'start',
      })
    }, 0)
    return
  }
  reviewingId.value = document.id
  try {
    reviewResult.value = await api.reviewResumeDocument(document.id)
    reviewDocument.value = document
    documents.value = documents.value.map((item) =>
      item.id === document.id ? { ...item, review: reviewResult.value } : item
    )
    documentMessage.value = '简历评分已更新。'
  } catch (error) {
    console.warn('Failed to review resume document', error)
    documentMessage.value = error.message || '评分失败，请稍后重试。'
  } finally {
    reviewingId.value = ''
  }
}

const loadRelatedJobs = async (document, page = 1) => {
  if (!document || loadingJobsId.value) return
  const resolvedPage = Math.max(1, page)
  loadingJobsId.value = document.id
  startRelatedJobsProgress()
  relatedJobsDocument.value = document
  relatedJobsPage.value = resolvedPage
  relatedJobsResult.value = null
  try {
    relatedJobsResult.value = await api.getRelatedJobs(document.id, resolvedPage, relatedJobPageSize)
  } catch (error) {
    console.warn('Failed to load related jobs', error)
    const fallbackKeyword = document.position || document.name || '相关岗位'
    relatedJobsResult.value = {
      source: 'Boss直聘',
      keyword: fallbackKeyword,
      searchUrl: bossSearchUrl(fallbackKeyword),
      message: `相关岗位查询接口失败：${error.message || '请稍后重试'}。已提供 Boss 直聘搜索入口。当前显示第 ${resolvedPage} 页，每页 ${relatedJobPageSize} 条。`,
      jobs: [],
    }
  } finally {
    await finishRelatedJobsProgress()
    loadingJobsId.value = ''
  }
}

const jobMeta = (job) =>
  [job.company, job.location, job.experience, job.education].filter(Boolean).join(' · ')

const isJobSearchEntry = (job) =>
  job?.source === '岗位搜索入口' || (job?.tags || []).includes('搜索入口')

const jobActionText = (job) => (isJobSearchEntry(job) ? '打开岗位搜索' : '查看岗位详情')

const bossSearchUrl = (keyword) =>
  `https://www.zhipin.com/web/geek/job?query=${encodeURIComponent(keyword || '相关岗位')}&city=100010000`

const closeShareDialog = () => {
  shareResult.value = null
  shareMessage.value = ''
}

const handleShareKeydown = (event) => {
  if (event.key === 'Escape' && shareResult.value) {
    closeShareDialog()
  }
}

const copyShareLink = async () => {
  if (!shareResult.value?.url) return
  try {
    await navigator.clipboard.writeText(shareResult.value.url)
    shareMessage.value = '分享链接已复制。'
  } catch {
    shareMessage.value = '复制失败，请手动复制链接。'
  }
}

const download = async (document) => {
  try {
    const { blob, filename } = await api.downloadResumeDocument(document.id)
    saveBlob(blob, filename)
  } catch (error) {
    console.warn('Failed to download resume document', error)
    documentMessage.value = error.message || '下载失败，请稍后重试。'
  }
}

const remove = async (document) => {
  if (!window.confirm(`确认删除“${document.name || document.fileName}”？`)) {
    return
  }
  try {
    await api.deleteResumeDocument(document.id)
    documents.value = documents.value.filter((item) => item.id !== document.id)
    documentMessage.value = '简历已删除。'
  } catch (error) {
    console.warn('Failed to delete resume document', error)
    documentMessage.value = error.message || '删除失败，请稍后重试。'
    return
  }
  if (editingDocument.value?.id === document.id) {
    cancelEdit()
  }
  if (relatedJobsDocument.value?.id === document.id) {
    relatedJobsDocument.value = null
    relatedJobsResult.value = null
    relatedJobsPage.value = 1
  }
  if (uploadedPreview.value?.document?.id === document.id) {
    uploadedPreview.value = null
  }
  if (reviewDocument.value?.id === document.id) {
    reviewDocument.value = null
    reviewResult.value = null
  }
}

onMounted(async () => {
  window.addEventListener('keydown', handleShareKeydown)
  reviewPollTimer = window.setInterval(refreshPendingReviews, 4000)
  generationTaskTimer = window.setInterval(refreshGenerationTasks, 4000)
  const results = await Promise.allSettled([loadDocuments(), loadGenerationTasks()])
  const documentResult = results[0]
  const taskResult = results[1]
  if (documentResult.status === 'rejected') {
    console.warn('Failed to load resume documents', documentResult.reason)
    documentMessage.value = documentResult.reason?.message || '简历列表加载失败，请确认后端服务已启动。'
  } else if (taskResult.status === 'rejected') {
    console.warn('Failed to load resume generation tasks', taskResult.reason)
    documentMessage.value = '简历列表已加载，后台生成任务状态暂时无法获取，请稍后刷新。'
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleShareKeydown)
  if (reviewPollTimer) {
    window.clearInterval(reviewPollTimer)
  }
  if (relatedJobsProgressTimer) {
    window.clearInterval(relatedJobsProgressTimer)
  }
  if (generationTaskTimer) {
    window.clearInterval(generationTaskTimer)
  }
})
</script>
