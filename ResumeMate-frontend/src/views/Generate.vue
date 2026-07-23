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
        <TemplateCard v-for="template in templates" :key="template.title" :template="template" @select="selectTemplate" />
        <section class="glass-card progress-card">
          <div class="card-line"><span>当前可生成内容</span><b>{{ resumeCompleteness }}%</b></div>
          <div class="meter-track"><span :style="{ width: `${resumeCompleteness}%` }"></span></div>
          <button type="button" class="primary-button block" :disabled="exporting || !targetRole.trim()" @click="generate">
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
import { computed, onMounted, ref } from 'vue'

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
const activeTemplateTitle = computed(() => templates.value.find((template) => template.active)?.title || '')
const previewResume = computed(() => ({
  ...resumePreview.value,
  title: targetRole.value.trim() || resumePreview.value?.title || '',
}))
const generateButtonText = computed(() => {
  if (!targetRole.value.trim()) {
    return '请先填写投递职位'
  }
  return exporting.value ? '正在生成 PDF...' : '生成并下载 PDF'
})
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

const generate = async () => {
  try {
    exporting.value = true
    const activeTemplate = templates.value.find((template) => template.active)
    storeSelectedTemplate(activeTemplate?.title)
    const generatedResume = await api.generateResume({
      templateTitle: activeTemplate?.title,
      targetRole: targetRole.value.trim(),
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
