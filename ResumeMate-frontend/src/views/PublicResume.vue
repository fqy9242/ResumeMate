<template>
  <section class="public-resume-page">
    <div class="public-resume-shell">
      <header class="public-resume-head">
        <div>
          <h1>{{ archive?.name || '在线简历' }}</h1>
          <p>{{ archive?.position || '简历预览' }}</p>
        </div>
        <span class="status-pill">公开预览</span>
      </header>

      <div v-if="loading" class="glass-card empty-state">
        <h2>正在加载简历</h2>
        <p>请稍候。</p>
      </div>
      <div v-else-if="errorMessage" class="glass-card empty-state">
        <h2>无法查看该简历</h2>
        <p>{{ errorMessage }}</p>
      </div>
      <div v-else-if="!archive.resume" class="glass-card empty-state">
        <h2>上传简历</h2>
        <p>这是一份用户上传的原始简历文件，暂不提供结构化在线预览。</p>
      </div>
      <ResumeDocument
        v-else
        :resume="archive.resume"
        export-mode
        :template-title="archive.templateTitle"
      />
    </div>
  </section>
</template>

<script setup>
import ResumeDocument from '../components/ResumeDocument.vue'
import { api } from '../api'
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const archive = ref(null)
const loading = ref(true)
const errorMessage = ref('')

onMounted(async () => {
  try {
    archive.value = await api.getPublicResumeDocument(route.params.id)
  } catch (error) {
    console.warn('Failed to load public resume', error)
    errorMessage.value = '该简历不存在，或尚未设置为公开。'
  } finally {
    loading.value = false
  }
})
</script>
