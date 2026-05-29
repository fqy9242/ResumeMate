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

    <div class="resume-doc-table-head">
      <span>简历名称</span>
      <span>对应职位</span>
      <span>模板 / 存储</span>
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
          <p class="storage-label">{{ document.storageType || 'local' }}</p>
        </div>
        <div class="history-status">
          <span class="status-pill">已保存</span>
          <p>{{ document.updatedAt || document.createdAt }}</p>
        </div>
        <div class="row-actions">
          <button type="button" @click="preview(document)"><Icon name="eye" :size="20" /></button>
          <button type="button" :disabled="sharingId === document.id" @click="share(document)"><Icon name="link" :size="20" /></button>
          <button type="button" @click="startEdit(document)"><Icon name="edit" :size="20" /></button>
          <button type="button" @click="download(document)"><Icon name="download" :size="20" /></button>
          <button type="button" @click="remove(document)"><Icon name="trash" :size="20" /></button>
        </div>
      </article>

      <article v-if="filteredDocuments.length === 0" class="glass-card empty-state">
        <h2>暂无已保存简历</h2>
        <p>在“简历生成”中生成一次后，系统会自动把 PDF 和结构化简历保存到服务器。</p>
      </article>
    </div>

    <article v-if="shareResult" class="glass-card form-card share-panel">
      <div class="section-inline-title">
        <h2>分享简历</h2>
        <p>链接和二维码已生成，访问后可在线预览这份公开简历。</p>
      </div>
      <div class="share-content">
        <div class="share-link-box">
          <input :value="shareResult.url" readonly />
          <div class="share-actions">
            <button type="button" class="outline-button" @click="copyShareLink">复制链接</button>
            <a class="primary-button" :href="shareResult.url" target="_blank" rel="noreferrer">打开预览</a>
          </div>
          <p v-if="shareMessage" class="save-feedback left">{{ shareMessage }}</p>
        </div>
        <img class="share-qr-image" :src="shareResult.qrCodeImage" alt="简历分享二维码" />
      </div>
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
  </section>
</template>

<script setup>
import Icon from '../components/Icon.vue'
import { api, saveBlob } from '../api'
import { storeResume, storeSelectedTemplate } from '../resumeWorkflow'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const documents = ref([])
const keyword = ref('')
const editingDocument = ref(null)
const saving = ref(false)
const sharingId = ref('')
const shareResult = ref(null)
const shareMessage = ref('')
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

const loadDocuments = async () => {
  documents.value = await api.getResumeDocuments()
}

const goGenerate = () => {
  router.push('/generate')
}

const preview = (document) => {
  storeResume(document.resume)
  storeSelectedTemplate(document.templateTitle)
  router.push('/preview')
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
  try {
    await api.updateResumeDocument(editingDocument.value.id, {
      ...editingDocument.value,
      ...editForm.value,
    })
    await loadDocuments()
    cancelEdit()
  } catch (error) {
    console.warn('Failed to update resume document', error)
  } finally {
    saving.value = false
  }
}

const share = async (document) => {
  if (sharingId.value) return
  sharingId.value = document.id
  shareMessage.value = ''
  try {
    shareResult.value = await api.shareResumeDocument(document.id)
    await loadDocuments()
  } catch (error) {
    console.warn('Failed to share resume document', error)
    shareMessage.value = '分享失败，请稍后重试。'
  } finally {
    sharingId.value = ''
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
  const { blob, filename } = await api.downloadResumeDocument(document.id)
  saveBlob(blob, filename)
}

const remove = async (document) => {
  if (!window.confirm(`确认删除“${document.name || document.fileName}”？`)) {
    return
  }
  await api.deleteResumeDocument(document.id)
  documents.value = documents.value.filter((item) => item.id !== document.id)
  if (editingDocument.value?.id === document.id) {
    cancelEdit()
  }
}

onMounted(async () => {
  try {
    await loadDocuments()
  } catch (error) {
    console.warn('Failed to load resume documents', error)
  }
})
</script>
