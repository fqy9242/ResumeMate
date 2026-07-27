<template>
  <section class="public-resume-page">
    <div class="public-resume-shell">
      <header class="public-resume-head">
        <div>
          <span class="eyebrow">公开简历</span>
          <h1>{{ archive?.name || '在线简历' }}</h1>
          <p>{{ archive?.position || '简历预览' }}</p>
        </div>
        <div class="public-resume-actions">
          <span class="status-pill"><Icon name="lock" :size="16" />隐私保护预览</span>
          <button
            v-if="archive && canRequestContact"
            class="outline-button compact"
            type="button"
            :disabled="requestingAccess || contactAccess?.requested"
            @click="requestContactAccess"
          >
            <Icon name="key" :size="17" />
            {{ requestingAccess ? '发送中...' : contactAccess?.requested ? '等待作者同意' : contactAccess?.authenticated ? '请求查看联系方式' : '登录后请求查看' }}
          </button>
          <button v-if="archive && isPdfArchive" class="primary-button compact" type="button" @click="downloadArchive">
            <Icon name="download" :size="18" />下载简历
          </button>
        </div>
      </header>

      <div v-if="loading" class="glass-card empty-state">
        <span class="loading-spinner" aria-hidden="true"></span>
        <h2>正在加载简历</h2>
        <p>正在准备原版布局的隐私保护预览。</p>
      </div>
      <div v-else-if="errorMessage" class="glass-card empty-state">
        <h2>无法查看该简历</h2>
        <p>{{ errorMessage }}</p>
      </div>
      <section v-else-if="archive" class="public-preview-card">
        <div class="preview-notice">
          <Icon name="lock" :size="19" />
          <div>
            <strong>{{ contactAccess?.granted ? '已获得联系方式查看权限' : '公开预览已保护隐私信息' }}</strong>
            <p>{{ contactAccess?.message || '姓名、手机号、邮箱、证件号等信息会在预览中打码，简历版式和图片保持原样。' }}</p>
          </div>
        </div>

        <div v-if="isPdfArchive && pdfPreviewUrl" class="pdf-preview-frame">
          <iframe :src="pdfPreviewUrl" title="简历 PDF 预览"></iframe>
        </div>
        <div v-else-if="isPdfArchive" class="pdf-loading-state">
          <span class="loading-spinner" aria-hidden="true"></span>
          <span>正在生成隐私保护预览...</span>
        </div>
        <div v-else class="text-preview-frame">
          <div v-if="textLoading" class="pdf-loading-state">
            <span class="loading-spinner" aria-hidden="true"></span>
            <span>正在生成脱敏预览...</span>
          </div>
          <pre v-else-if="previewText">{{ previewText }}</pre>
          <p v-else class="muted-text">该文件暂不支持在线版式预览，请下载后查看。</p>
        </div>
      </section>
      <div v-else class="glass-card empty-state">
        <h2>无法预览该简历</h2>
        <p>没有可用的简历内容。</p>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Icon from '../components/Icon.vue'
import { api, saveBlob } from '../api'
import { isAuthenticated } from '../auth'

const route = useRoute()
const router = useRouter()
const archive = ref(null)
const contactAccess = ref(null)
const loading = ref(true)
const textLoading = ref(false)
const pdfLoading = ref(false)
const requestingAccess = ref(false)
const errorMessage = ref('')
const previewText = ref('')
const pdfPreviewUrl = ref('')

const archiveId = computed(() => String(route.params.id || ''))
const contentType = computed(() => (archive.value?.contentType || '').toLowerCase())
const fileName = computed(() => (archive.value?.fileName || '').toLowerCase())
const isPdfArchive = computed(() => contentType.value.includes('pdf') || fileName.value.endsWith('.pdf'))
const canRequestContact = computed(() => Boolean(contactAccess.value && !contactAccess.value.granted))

onMounted(loadPage)

onBeforeUnmount(() => {
  revokePdfPreview()
})

async function loadPage() {
  try {
    archive.value = await api.getPublicResumeDocument(archiveId.value)
    try {
      contactAccess.value = await api.getPublicResumeContactAccess(archiveId.value)
    } catch (error) {
      console.warn('Failed to load contact access status', error)
    }
    if (isPdfArchive.value) {
      await loadPdfPreview()
    } else {
      await loadTextPreview()
    }
  } catch (error) {
    console.warn('Failed to load public resume', error)
    errorMessage.value = error.message || '该简历不存在，或尚未设置为公开。'
  } finally {
    loading.value = false
  }
}

async function loadPdfPreview() {
  if (!archive.value?.id) return
  pdfLoading.value = true
  try {
    const { blob } = await api.downloadPublicResumeDocument(archive.value.id)
    revokePdfPreview()
    pdfPreviewUrl.value = URL.createObjectURL(blob)
  } catch (error) {
    console.warn('Failed to load public PDF preview', error)
    errorMessage.value = error.message || '简历 PDF 预览加载失败。'
  } finally {
    pdfLoading.value = false
  }
}

async function loadTextPreview() {
  if (!archive.value?.id) return
  textLoading.value = true
  try {
    previewText.value = await api.getPublicResumeDocumentText(archive.value.id)
  } catch (error) {
    console.warn('Failed to load public text preview', error)
    previewText.value = ''
  } finally {
    textLoading.value = false
  }
}

async function requestContactAccess() {
  if (!isAuthenticated()) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (!archive.value?.id || requestingAccess.value || contactAccess.value?.requested) return
  requestingAccess.value = true
  try {
    contactAccess.value = await api.requestResumeContactAccess(archive.value.id)
  } catch (error) {
    errorMessage.value = error.message || '联系方式查看请求发送失败。'
  } finally {
    requestingAccess.value = false
  }
}

async function downloadArchive() {
  if (!archive.value?.id) return
  const { blob, filename } = await api.downloadPublicResumeDocument(archive.value.id)
  saveBlob(blob, filename || archive.value.fileName || 'resume.pdf')
}

function revokePdfPreview() {
  if (pdfPreviewUrl.value) {
    URL.revokeObjectURL(pdfPreviewUrl.value)
    pdfPreviewUrl.value = ''
  }
}
</script>

<style scoped>
.public-resume-page {
  min-height: 100vh;
  padding: 42px 24px 64px;
  background: #f5f8fc;
}

.public-resume-shell {
  width: min(1120px, 100%);
  margin: 0 auto;
}

.public-resume-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 24px;
}

.eyebrow {
  color: #0d6efd;
  font-size: 13px;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.public-resume-head h1 {
  margin: 6px 0 4px;
  color: #101828;
  font-size: clamp(28px, 4vw, 42px);
  line-height: 1.15;
}

.public-resume-head p {
  margin: 0;
  color: #667085;
  font-size: 16px;
}

.public-resume-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  flex-wrap: wrap;
}

.status-pill,
.outline-button.compact,
.primary-button.compact {
  min-height: 38px;
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 0 12px;
  border: 1px solid #bae6fd;
  border-radius: 999px;
  color: #075985;
  background: #f0f9ff;
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
}

.public-preview-card {
  padding: 18px;
  border: 1px solid #dce6f2;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 18px 44px rgba(31, 61, 93, 0.08);
}

.preview-notice {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 16px;
  padding: 12px 14px;
  border: 1px solid #bae6fd;
  border-radius: 10px;
  color: #075985;
  background: #f0f9ff;
}

.preview-notice strong {
  display: block;
  margin-bottom: 3px;
  color: #0c4a6e;
  font-size: 14px;
}

.preview-notice p {
  margin: 0;
  color: #075985;
  font-size: 13px;
  line-height: 1.55;
}

.pdf-preview-frame {
  height: min(1050px, calc(100vh - 220px));
  min-height: 680px;
  overflow: hidden;
  border: 1px solid #d7dee8;
  border-radius: 8px;
  background: #e8edf3;
}

.pdf-preview-frame iframe {
  width: 100%;
  height: 100%;
  display: block;
  border: 0;
  background: #fff;
}

.text-preview-frame {
  min-height: 520px;
  padding: 22px;
  overflow: auto;
  border: 1px solid #d7dee8;
  border-radius: 8px;
  background: #f8fafc;
}

.text-preview-frame pre {
  margin: 0;
  color: #1f2937;
  font-family: "Microsoft YaHei", "PingFang SC", sans-serif;
  font-size: 15px;
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
}

.pdf-loading-state {
  min-height: 240px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: #64748b;
  font-weight: 700;
}

.muted-text {
  margin: 0;
  color: #64748b;
  line-height: 1.7;
}

@media (max-width: 720px) {
  .public-resume-page {
    padding: 24px 12px 40px;
  }

  .public-resume-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .public-resume-actions {
    justify-content: flex-start;
  }

  .pdf-preview-frame {
    min-height: 540px;
    height: calc(100vh - 280px);
  }
}
</style>
