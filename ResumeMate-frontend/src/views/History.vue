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
        <button><Icon name="filter" :size="18" />筛选</button>
      </div>
    </div>
    <div class="history-table-head">
      <span>简历名称</span>
      <span>目标岗位</span>
      <span>匹配分数</span>
      <span>状态 & 时间</span>
      <span>操作</span>
    </div>
    <div class="history-list">
      <article v-for="record in filteredHistoryRecords" :key="record.id || record.name" class="history-row" :class="`tone-${record.tone}`">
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
          <button @click="preview(record)"><Icon name="eye" :size="20" /></button>
          <button @click="reoptimize(record)"><Icon name="sync" :size="20" /></button>
          <button @click="download(record)"><Icon name="download" :size="20" /></button>
          <button @click="remove(record)"><Icon name="trash" :size="20" /></button>
        </div>
      </article>
      <article v-if="filteredHistoryRecords.length === 0" class="glass-card empty-state">
        <h2>暂无历史记录</h2>
        <p>生成或保存真实简历后，历史版本会出现在这里。</p>
      </article>
    </div>
    <div v-if="historyRecords.length > 0" class="pagination">
      <button><Icon name="back" :size="18" /></button>
      <button class="active">1</button>
      <button>2</button>
      <button>3</button>
      <span>...</span>
      <button><Icon name="back" :size="18" /></button>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api, saveBlob } from '../api'
import { storeResume } from '../resumeWorkflow'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const historyRecords = ref([])
const keyword = ref('')

const filteredHistoryRecords = computed(() => {
  const value = keyword.value.trim().toLowerCase()
  if (!value) return historyRecords.value
  return historyRecords.value.filter((record) =>
    `${record.name} ${record.target} ${record.status}`.toLowerCase().includes(value)
  )
})

const loadHistory = async () => {
  historyRecords.value = await api.getHistory()
}

const resolveResume = async (record) => record.resume || api.getPreviewResume()

const preview = async (record) => {
  const resume = await resolveResume(record)
  storeResume(resume)
  router.push('/preview')
}

const reoptimize = async (record) => {
  const resume = await resolveResume(record)
  storeResume(resume)
  router.push('/optimize')
}

const download = async (record) => {
  const resume = await resolveResume(record)
  const { blob, filename } = await api.exportResumePdf(resume)
  saveBlob(blob, filename)
}

const remove = async (record) => {
  if (!record.id) return
  await api.deleteHistory(record.id)
  historyRecords.value = historyRecords.value.filter((item) => item.id !== record.id)
}

onMounted(async () => {
  try {
    await loadHistory()
  } catch (error) {
    console.warn('Failed to load history records', error)
  }
})
</script>
