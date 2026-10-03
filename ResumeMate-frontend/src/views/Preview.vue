<template>
  <section class="preview-page">
    <p v-if="notice" class="inline-status no-print">{{ notice }}</p>
    <section class="resume-stage">
      <ResumeDocument :resume="exportResume" export-mode :template-title="templateTitle" />
    </section>
  </section>
</template>
<script setup>
import ResumeDocument from '../components/ResumeDocument.vue'
import { exportResume as fallbackExportResume } from '../data'
import { api, saveBlob } from '../api'
import { createWordBlob, getSelectedTemplate, getStoredResume, storeResume, wordFilename } from '../resumeWorkflow'
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const exportResume = ref(fallbackExportResume)
const exporting = ref(false)
const saving = ref(false)
const notice = ref('')
const templateTitle = ref('')

async function exportPdf() {
  try {
    exporting.value = true
    const { blob, filename } = await api.exportResumePdf({
      resume: exportResume.value,
      templateTitle: templateTitle.value,
    })
    saveBlob(blob, filename)
    notice.value = `PDF 已导出：${filename}`
  } catch (error) {
    notice.value = `PDF 导出失败：${error.message || '请稍后重试'}`
    console.warn('Failed to export PDF', error)
  } finally {
    exporting.value = false
  }
}

async function saveVersion() {
  try {
    saving.value = true
    const savedDocument = await api.createResumeDocument({
      name: exportResume.value?.name,
      position: exportResume.value?.title,
      templateTitle: templateTitle.value,
      resume: exportResume.value,
    })
    notice.value = `已保存到我的简历：${savedDocument.fileName}`
  } catch (error) {
    notice.value = '保存失败，请稍后重试'
    console.warn('Failed to save resume version', error)
  } finally {
    saving.value = false
  }
}

function exportWord() {
  const blob = createWordBlob(exportResume.value)
  saveBlob(blob, wordFilename(exportResume.value))
}

onMounted(async () => {
  templateTitle.value = getSelectedTemplate()
  const generatedResume = getStoredResume()
  if (generatedResume) {
    exportResume.value = generatedResume
  }

  try {
    if (!generatedResume) {
      exportResume.value = await api.getPreviewResume()
    }
  } catch (error) {
    console.warn('Failed to load preview resume', error)
  }

  if (route.query.export === 'pdf') {
    window.setTimeout(() => {
      exportPdf()
    }, 300)
  }

  storeResume(exportResume.value)
  window.addEventListener('resumemate:export-pdf', exportPdf)
  window.addEventListener('resumemate:export-word', exportWord)
  window.addEventListener('resumemate:save-version', saveVersion)
})

onBeforeUnmount(() => {
  window.removeEventListener('resumemate:export-pdf', exportPdf)
  window.removeEventListener('resumemate:export-word', exportWord)
  window.removeEventListener('resumemate:save-version', saveVersion)
})
</script>
