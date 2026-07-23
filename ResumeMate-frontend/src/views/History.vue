<template>
  <section class="page-container history-page">
    <div class="history-head">
      <div class="page-heading compact-heading">
        <h1>历史记录</h1>
        <p>管理您过去生成的所有简历版本和岗位匹配分析报告。</p>
      </div>
      <div class="history-search">
        <Icon name="search" :size="24" />
        <input v-model="keyword" placeholder="搜索简历名称或目标岗位..." />
      </div>
    </div>
    <p v-if="notice" class="save-feedback left" aria-live="polite">{{ notice }}</p>
    <div class="history-table-head">
      <span>简历名称</span>
      <span>目标岗位</span>
      <span>匹配分数</span>
      <span>状态 & 时间</span>
      <span>操作</span>
    </div>
    <div class="history-list">
      <article v-for="record in pagedHistoryRecords" :key="record.id || record.name" class="history-row" :class="`tone-${record.tone}`">
        <div class="history-name">
          <span class="record-icon"><Icon :name="record.icon" :size="26" /></span>
          <div>
            <strong>{{ record.name }}</strong>
            <p>{{ record.version }}</p>
          </div>
        </div>
        <div class="history-target"><span><Icon name="work" :size="18" /></span>{{ record.target }}</div>
        <div><span class="score-pill" :class="{ low: record.score < 60 }">{{ record.score }}%</span></div>
        <div class="history-status">
          <span class="status-pill">{{ record.status }}</span>
          <p>{{ record.time }}</p>
        </div>
        <div class="row-actions">
          <button type="button" title="预览简历" aria-label="预览简历" @click="preview(record)"><Icon name="eye" :size="20" /></button>
          <button type="button" title="重新优化" aria-label="重新优化" @click="reoptimize(record)"><Icon name="sync" :size="20" /></button>
          <button type="button" title="下载 PDF" aria-label="下载 PDF" @click="download(record)"><Icon name="download" :size="20" /></button>
          <button type="button" title="删除记录" aria-label="删除记录" @click="remove(record)"><Icon name="trash" :size="20" /></button>
        </div>
      </article>
      <article v-if="filteredHistoryRecords.length === 0" class="glass-card empty-state">
        <h2>暂无历史记录</h2>
        <p>生成或保存真实简历后，历史版本会出现在这里。</p>
      </article>
    </div>
    <div v-if="pageCount > 1" class="pagination" aria-label="历史记录分页">
      <button type="button" :disabled="currentPage === 1" aria-label="上一页" @click="goToPage(currentPage - 1)">
        <Icon name="back" :size="18" />
      </button>
      <button
        v-for="page in pageCount"
        :key="page"
        type="button"
        :class="{ active: currentPage === page }"
        :aria-current="currentPage === page ? 'page' : undefined"
        @click="goToPage(page)"
      >
        {{ page }}
      </button>
      <button type="button" :disabled="currentPage === pageCount" aria-label="下一页" @click="goToPage(currentPage + 1)">
        <Icon name="back" :size="18" />
      </button>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api, saveBlob } from '../api'
import { storeResume } from '../resumeWorkflow'
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const historyRecords = ref([])
const keyword = ref('')
const notice = ref('')
const currentPage = ref(1)
const pageSize = 8

const filteredHistoryRecords = computed(() => {
  const value = keyword.value.trim().toLowerCase()
  if (!value) return historyRecords.value
  return historyRecords.value.filter((record) =>
    `${record.name} ${record.target} ${record.status}`.toLowerCase().includes(value)
  )
})

const pageCount = computed(() => Math.max(1, Math.ceil(filteredHistoryRecords.value.length / pageSize)))
const pagedHistoryRecords = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredHistoryRecords.value.slice(start, start + pageSize)
})

const goToPage = (page) => {
  currentPage.value = Math.max(1, Math.min(pageCount.value, page))
}

watch(keyword, () => {
  currentPage.value = 1
})

watch(pageCount, (value) => {
  if (currentPage.value > value) {
    currentPage.value = value
  }
})

const loadHistory = async () => {
  historyRecords.value = await api.getHistory()
  currentPage.value = 1
}

const resolveResume = async (record) => record.resume || api.getPreviewResume()

const preview = async (record) => {
  try {
    const resume = await resolveResume(record)
    storeResume(resume)
    router.push('/preview')
  } catch (error) {
    console.warn('Failed to preview history record', error)
    notice.value = error.message || '预览失败，请稍后重试。'
  }
}

const reoptimize = async (record) => {
  try {
    const resume = await resolveResume(record)
    storeResume(resume)
    router.push('/optimize')
  } catch (error) {
    console.warn('Failed to reopen history record', error)
    notice.value = error.message || '打开优化页面失败，请稍后重试。'
  }
}

const download = async (record) => {
  try {
    const resume = await resolveResume(record)
    const { blob, filename } = await api.exportResumePdf(resume)
    saveBlob(blob, filename)
  } catch (error) {
    console.warn('Failed to download history record', error)
    notice.value = error.message || '下载失败，请稍后重试。'
  }
}

const remove = async (record) => {
  if (!record.id || !window.confirm(`确认删除“${record.name || '历史记录'}”？`)) return
  try {
    await api.deleteHistory(record.id)
    historyRecords.value = historyRecords.value.filter((item) => item.id !== record.id)
    notice.value = '历史记录已删除。'
  } catch (error) {
    console.warn('Failed to delete history record', error)
    notice.value = error.message || '删除失败，请稍后重试。'
  }
}

onMounted(async () => {
  try {
    await loadHistory()
  } catch (error) {
    console.warn('Failed to load history records', error)
    notice.value = error.message || '历史记录加载失败，请确认后端服务已启动。'
  }
})
</script>
