<template>
  <section class="page-container optimize-page">
    <div class="page-heading optimize-heading">
      <h1><Icon name="sparkle" :size="34" />AI 优化建议</h1>
      <p>基于您提供的目标岗位（JD）深度分析，AI 扫描出以下可优化的简历节点。采纳这些建议预计能提升简历的专业度与匹配度。</p>
    </div>
    <div v-if="loading" class="community-inline-loading" role="status" aria-live="polite">
      <span class="loading-spinner" aria-hidden="true"></span>
      <span>正在分析简历并整理优化建议</span>
    </div>
    <div v-else class="suggestion-list">
      <article v-for="item in optimizeSuggestions" :key="suggestionKey(item)" class="suggestion-card">
        <div class="suggestion-main">
          <div class="suggestion-tag" :class="`tone-${item.tone}`">
            <Icon :name="item.icon" :size="18" />{{ item.tag }}
          </div>
          <p>{{ item.desc }}</p>
          <div class="compare-grid">
            <div class="compare-box original">
              <h3><Icon name="history" :size="18" />原内容</h3>
              <p>{{ item.original }}</p>
            </div>
            <div class="compare-box optimized">
              <h3><Icon name="sparkle" :size="18" />{{ item.autoApplicable === false ? '完善方向' : '优化后内容' }}</h3>
              <p>{{ item.optimized }}</p>
            </div>
          </div>
        </div>
        <div class="suggestion-action">
          <button type="button" class="primary-button" :disabled="isApplied(item) || item.autoApplicable === false" @click="applySuggestion(item)">
            <Icon name="check" :size="24" />{{ item.autoApplicable === false ? '需补充' : isApplied(item) ? '已应用' : '一键应用' }}
          </button>
        </div>
      </article>
      <article v-if="optimizeSuggestions.length === 0" class="glass-card empty-state">
        <h2>暂无优化建议</h2>
        <p>当前没有可展示的真实建议。请先补充个人信息、项目经历、技能和目标 JD。</p>
      </article>
    </div>
    <p v-if="notice" class="save-feedback left">{{ notice }}</p>
    <div v-if="optimizeSuggestions.length > 0" class="floating-footer">
      <button type="button" class="outline-button" @click="applyAllAndPreview"><Icon name="check" :size="20" />应用可用建议并预览</button>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import {
  applyOptimizationSuggestion,
  applyOptimizationSuggestions,
  getStoredOptimizeSuggestions,
  getStoredResume,
  getStoredJdText,
  storeResume,
} from '../resumeWorkflow'
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const optimizeSuggestions = ref([])
const appliedSuggestionTags = ref(new Set())
const loading = ref(false)
const notice = ref('')
const router = useRouter()

const suggestionKey = (item) => JSON.stringify([item.tag, item.original, item.optimized])
const isApplied = (item) => appliedSuggestionTags.value.has(suggestionKey(item))

const markApplied = (item) => {
  appliedSuggestionTags.value = new Set([...appliedSuggestionTags.value, suggestionKey(item)])
}

const loadWorkingResume = async () => getStoredResume() || api.getGeneratedResume()

const applySuggestion = async (item) => {
  try {
    const original = await loadWorkingResume()
    const updatedResume = applyOptimizationSuggestion(original, item)
    if (updatedResume === original) {
      notice.value = '该建议需要补充真实信息或确认原文，未自动修改简历。'
      return
    }
    storeResume(updatedResume)
    markApplied(item)
    notice.value = '已应用到对应的简历内容。'
  } catch (error) {
    notice.value = error.message || '应用建议失败，原简历未被修改。'
  }
}

const applyAllAndPreview = async () => {
  try {
    const original = await loadWorkingResume()
    const updatedResume = applyOptimizationSuggestions(original, optimizeSuggestions.value)
    if (updatedResume === original) {
      notice.value = '当前建议需要补充真实信息或手动确认，未自动修改简历。'
      return
    }
    storeResume(updatedResume)
    router.push('/preview')
  } catch (error) {
    notice.value = error.message || '应用建议失败，原简历未被修改。'
  }
}

onMounted(async () => {
  loading.value = true
  try {
    const storedSuggestions = getStoredOptimizeSuggestions()
    if (storedSuggestions?.length) {
      optimizeSuggestions.value = storedSuggestions
      return
    }

    const currentResume = await loadWorkingResume()
    optimizeSuggestions.value = await api.optimizeResume({
      targetRole: currentResume?.title,
      currentResume,
      jdText: getStoredJdText(),
    })
    notice.value = optimizeSuggestions.value.length ? '已根据当前简历生成优化建议。' : '当前没有可展示的优化建议。'
  } catch (error) {
    console.warn('Failed to load optimization suggestions', error)
    notice.value = '优化建议加载失败，请确认后端服务已启动后重试。'
  } finally {
    loading.value = false
  }
})
</script>
