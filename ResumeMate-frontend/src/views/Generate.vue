<template>
  <section class="page-container generation-page">
    <div class="generation-layout">
      <aside class="template-panel">
        <div class="page-heading compact-heading">
          <h1>模板选择</h1>
          <p>选择最适合您目标岗位的简历风格</p>
        </div>
        <button
          v-for="template in templates"
          :key="template.title"
          class="template-card"
          :class="{ active: template.active }"
          @click="selectTemplate(template)"
        >
          <span class="quick-icon"><Icon :name="template.icon" :size="24" /></span>
          <span>
            <strong>{{ template.title }}</strong>
            <small>{{ template.desc }}</small>
          </span>
          <Icon v-if="template.active" name="check" :size="22" />
        </button>
        <section class="glass-card progress-card">
          <div class="card-line"><span>当前解析进度</span><b>100%</b></div>
          <div class="meter-track"><span style="width: 100%"></span></div>
          <button class="primary-button block" :disabled="exporting" @click="generate">
            <Icon name="pdf" :size="20" />{{ exporting ? '正在生成 PDF...' : '生成并下载 PDF' }}
          </button>
        </section>
      </aside>
      <section class="generated-preview">
        <div class="preview-tip"><Icon name="eye" :size="18" />AI 生成结果实时预览</div>
        <ResumeDocument :resume="resumePreview" compact />
      </section>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import ResumeDocument from '../components/ResumeDocument.vue'
import { templates as fallbackTemplates, resumePreview as fallbackResumePreview } from '../data'
import { api, saveBlob } from '../api'
import { buildHistoryRecord, storeResume } from '../resumeWorkflow'
import { onMounted, ref } from 'vue'

const templates = ref(fallbackTemplates)
const resumePreview = ref(fallbackResumePreview)
const exporting = ref(false)

const selectTemplate = (selectedTemplate) => {
  templates.value = templates.value.map((template) => ({
    ...template,
    active: template.title === selectedTemplate.title,
  }))
}

const generate = async () => {
  try {
    exporting.value = true
    const activeTemplate = templates.value.find((template) => template.active)
    const generatedResume = await api.generateResume({
      templateTitle: activeTemplate?.title,
      targetRole: resumePreview.value.title,
    })
    resumePreview.value = generatedResume
    storeResume(generatedResume)
    const { blob, filename } = await api.exportResumePdf(generatedResume)
    saveBlob(blob, filename)
    await api.saveHistory(buildHistoryRecord(generatedResume, {
      status: '已导出',
      version: 'V1.0 • AI生成版',
      score: 90,
    }))
  } catch (error) {
    console.warn('Failed to generate resume', error)
  } finally {
    exporting.value = false
  }
}

onMounted(async () => {
  try {
    const [templateData, resumeData] = await Promise.all([api.getTemplates(), api.getGeneratedResume()])
    templates.value = templateData
    resumePreview.value = resumeData
  } catch (error) {
    console.warn('Failed to load generation data', error)
  }
})
</script>
