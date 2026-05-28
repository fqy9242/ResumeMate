<template>
  <section class="page-container optimize-page">
    <div class="page-heading optimize-heading">
      <h1><Icon name="sparkle" :size="34" />AI 优化建议</h1>
      <p>基于您提供的目标岗位（JD）深度分析，AI 扫描出以下可优化的简历节点。采纳这些建议预计能提升简历的专业度与匹配度。</p>
    </div>
    <div class="suggestion-list">
      <article v-for="item in optimizeSuggestions" :key="item.tag" class="suggestion-card">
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
              <h3><Icon name="sparkle" :size="18" />优化后内容</h3>
              <p>{{ item.optimized }}</p>
            </div>
          </div>
        </div>
        <div class="suggestion-action">
          <button class="primary-button" :disabled="isApplied(item)" @click="applySuggestion(item)">
            <Icon name="check" :size="24" />{{ isApplied(item) ? '已应用' : '一键应用' }}
          </button>
        </div>
      </article>
      <article v-if="optimizeSuggestions.length === 0" class="glass-card empty-state">
        <h2>暂无优化建议</h2>
        <p>当前没有可展示的真实建议。请先补充个人信息、项目经历、技能和目标 JD。</p>
      </article>
    </div>
    <div v-if="optimizeSuggestions.length > 0" class="floating-footer">
      <button class="outline-button" @click="applyAllAndPreview"><Icon name="check" :size="20" />全部应用并预览</button>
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
  storeResume,
} from '../resumeWorkflow'
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

const optimizeSuggestions = ref([])
const appliedSuggestionTags = ref(new Set())
const router = useRouter()

const isApplied = (item) => appliedSuggestionTags.value.has(item.tag)

const markApplied = (item) => {
  appliedSuggestionTags.value = new Set([...appliedSuggestionTags.value, item.tag])
}

const loadWorkingResume = async () => getStoredResume() || api.getGeneratedResume()

const applySuggestion = async (item) => {
  const updatedResume = applyOptimizationSuggestion(await loadWorkingResume(), item)
  storeResume(updatedResume)
  markApplied(item)
}

const applyAllAndPreview = async () => {
  const updatedResume = applyOptimizationSuggestions(await loadWorkingResume(), optimizeSuggestions.value)
  storeResume(updatedResume)
  appliedSuggestionTags.value = new Set(optimizeSuggestions.value.map((item) => item.tag))
  router.push('/preview')
}

onMounted(async () => {
  try {
    const storedSuggestions = getStoredOptimizeSuggestions()
    if (storedSuggestions?.length) {
      optimizeSuggestions.value = storedSuggestions
      return
    }

    optimizeSuggestions.value = await api.optimizeResume({
      targetRole: (await loadWorkingResume())?.title,
    })
  } catch (error) {
    console.warn('Failed to load optimization suggestions', error)
  }
})
</script>
