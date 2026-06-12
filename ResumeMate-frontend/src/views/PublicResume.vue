<template>
  <section class="public-resume-page">
    <div class="public-resume-shell">
      <header class="public-resume-head">
        <div>
          <h1>{{ archive?.name || '在线简历' }}</h1>
          <p>{{ archive?.position || '简历预览' }}</p>
        </div>
        <div class="public-resume-actions">
          <span class="status-pill">公开预览</span>
          <button v-if="archive && !isUploadedArchive" class="primary-button compact" type="button" @click="downloadArchive">
            <Icon name="download" :size="18" />下载简历
          </button>
        </div>
      </header>

      <div v-if="loading" class="glass-card empty-state">
        <h2>正在加载简历</h2>
        <p>请稍候。</p>
      </div>
      <div v-else-if="errorMessage" class="glass-card empty-state">
        <h2>无法查看该简历</h2>
        <p>{{ errorMessage }}</p>
      </div>
      <section v-else-if="archive && isUploadedArchive" class="glass-card uploaded-preview-card">
        <div class="uploaded-preview-head">
          <div>
            <span class="community-owner">用户上传</span>
            <h2>{{ archive.fileName || archive.name || '上传简历' }}</h2>
            <p>{{ uploadTypeLabel }}</p>
          </div>
          <span class="privacy-pill">隐私信息已打码</span>
        </div>

        <div class="privacy-notice">
          <Icon name="lock" :size="18" />
          <span>这是用户上传的原始简历，公开分享时会自动隐藏手机号、邮箱、证件号等隐私信息；原文件仅作者本人可在“我的简历”中下载。</span>
        </div>

        <div class="uploaded-text-preview">
          <div v-if="textLoading" class="community-inline-loading" role="status" aria-live="polite">
            <span class="loading-spinner" aria-hidden="true"></span>
            <span>正在生成脱敏预览</span>
          </div>
          <pre v-else-if="previewText">{{ previewText }}</pre>
          <p v-else class="muted-text">
            暂未提取到可预览文本。为保护隐私，公开分享页不提供用户上传原文件下载。
          </p>
        </div>
      </section>
      <ResumeDocument
        v-else-if="archive?.resume"
        :resume="archive.resume"
        export-mode
        :template-title="archive.templateTitle"
      />
      <div v-else class="glass-card empty-state">
        <h2>无法预览该简历</h2>
        <p>没有可用的简历内容。</p>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import ResumeDocument from '../components/ResumeDocument.vue'
import Icon from '../components/Icon.vue'
import { api, saveBlob } from '../api'

const route = useRoute()
const archive = ref(null)
const loading = ref(true)
const textLoading = ref(false)
const errorMessage = ref('')
const previewText = ref('')

const archiveId = computed(() => route.params.id)
const isUploadedArchive = computed(() => archive.value?.sourceType === 'uploaded' || !archive.value?.resume)
const contentType = computed(() => (archive.value?.contentType || '').toLowerCase())
const fileName = computed(() => (archive.value?.fileName || '').toLowerCase())
const isPdfArchive = computed(() => contentType.value.includes('pdf') || fileName.value.endsWith('.pdf'))
const uploadTypeLabel = computed(() => {
  if (isPdfArchive.value) return 'PDF 文本脱敏预览'
  if (fileName.value.endsWith('.docx') || contentType.value.includes('wordprocessingml')) return 'Word 文档文本预览'
  if (fileName.value.endsWith('.md') || contentType.value.includes('markdown')) return 'Markdown 文本预览'
  return '文本预览'
})

onMounted(async () => {
  try {
    archive.value = await api.getPublicResumeDocument(archiveId.value)
    if (isUploadedArchive.value) {
      await loadTextPreview()
    }
  } catch (error) {
    console.warn('Failed to load public resume', error)
    errorMessage.value = '该简历不存在，或尚未设置为公开。'
  } finally {
    loading.value = false
  }
})

const loadTextPreview = async () => {
  if (!archive.value?.id) return
  textLoading.value = true
  try {
    previewText.value = await api.getPublicResumeDocumentText(archive.value.id)
  } catch (error) {
    console.warn('Failed to load uploaded resume text preview', error)
    previewText.value = ''
  } finally {
    textLoading.value = false
  }
}

const downloadArchive = async () => {
  if (!archive.value?.id) return
  const { blob, filename } = await api.downloadPublicResumeDocument(archive.value.id)
  saveBlob(blob, filename || archive.value.fileName || 'resume')
}
</script>

<style scoped>
.public-resume-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.uploaded-preview-card {
  padding: 26px;
}

.uploaded-preview-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 20px;
  padding-bottom: 18px;
  border-bottom: 1px solid #d8dee9;
}

.uploaded-preview-head h2 {
  margin: 6px 0 8px;
  color: #111827;
  font-size: 24px;
}

.uploaded-preview-head p {
  margin: 0;
  color: #64748b;
}

.privacy-pill {
  display: inline-flex;
  align-items: center;
  min-height: 34px;
  padding: 0 12px;
  border-radius: 999px;
  color: #075985;
  background: #e0f2fe;
  font-size: 13px;
  font-weight: 900;
  white-space: nowrap;
}

.community-owner {
  color: #0758d8;
  font-size: 13px;
  font-weight: 900;
}

.privacy-notice {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 16px;
  padding: 12px 14px;
  border: 1px solid #bae6fd;
  border-radius: 8px;
  color: #075985;
  background: #f0f9ff;
  font-size: 14px;
  line-height: 1.6;
}

.uploaded-text-preview {
  min-height: 520px;
  padding: 22px;
  background: #f8fafc;
  border: 1px solid #d8dee9;
  border-radius: 8px;
}

.uploaded-text-preview pre {
  margin: 0;
  color: #1f2937;
  font-family: "Microsoft YaHei", "PingFang SC", sans-serif;
  font-size: 15px;
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
}

.community-inline-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 180px;
  color: #64748b;
  font-weight: 800;
}

.muted-text {
  margin: 0;
  color: #64748b;
  line-height: 1.7;
}

@media (max-width: 720px) {
  .public-resume-head,
  .uploaded-preview-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .public-resume-actions {
    justify-content: flex-start;
  }
}
</style>
