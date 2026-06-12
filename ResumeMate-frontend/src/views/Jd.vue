<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>岗位 JD 分析</h1>
      <p>粘贴目标岗位的描述，AI 将为您提取核心要求并进行深度解析。</p>
    </div>
    <div class="jd-input-layout">
      <section class="glass-card jd-textarea-card">
        <h2><Icon name="clipboard-search" :size="24" />原始职位描述 (JD)</h2>
        <textarea v-model="rawDescription" placeholder="在此处粘贴完整的岗位职责和要求内容..."></textarea>
      </section>
      <aside class="jd-form-panel">
        <section class="glass-card">
          <div class="card-line structured-title">
            <h2><Icon name="filter" :size="24" />分析参数</h2>
            <span class="soft-chip">可选</span>
          </div>
          <label class="field"><span>岗位名称</span><input v-model="title" placeholder="例如：高级前端工程师" /></label>
          <label class="field"><span>公司</span><input v-model="company" placeholder="例如：某互联网大厂" /></label>
          <p class="jd-panel-note">职责、要求、技能和加分项会由 AI 根据左侧 JD 自动提取。</p>
        </section>
        <button class="primary-button block analyze-button" :disabled="!rawDescription.trim() || analyzing" @click="analyze">
          <span v-if="analyzing" class="mini-spinner analyze-spinner" aria-hidden="true"></span>
          <Icon v-else name="sync" :size="22" />{{ analyzing ? 'AI 分析中...' : '开始 AI 分析' }}
        </button>
        <p v-if="noticeMessage" class="jd-feedback" :class="{ warning: isFallbackResult, loading: analyzing }">{{ noticeMessage }}</p>
      </aside>
    </div>
    <section class="analysis-section">
      <div class="jd-section-head">
        <h2 class="section-title with-icon"><Icon name="magic" :size="24" />分析结果</h2>
        <span v-if="analysis.source && !analyzing" class="soft-chip jd-source-chip">{{ analysis.source }}</span>
      </div>
      <article v-if="analyzing" class="glass-card empty-state jd-analysis-loading" aria-live="polite">
        <span class="loading-spinner" aria-hidden="true"></span>
        <h2>正在分析 JD</h2>
        <p>AI 正在提取岗位关键词、技能优先级、经验要求和加分项。</p>
      </article>
      <article v-else-if="!hasAnalysis" class="glass-card empty-state">
        <h2>暂无分析结果</h2>
        <p>粘贴岗位 JD 后点击“开始 AI 分析”，系统会提取关键词、技能优先级、经验要求和加分项。</p>
      </article>
      <article v-else class="summary-card">
        <h3>岗位总结卡片 <Icon name="sparkle" :size="18" /></h3>
        <p>{{ analysis.summary }}</p>
      </article>
      <div v-if="hasAnalysis && !analyzing" class="jd-result-grid">
        <article class="glass-card">
          <h3><Icon name="key" :size="20" />岗位关键词</h3>
          <div v-if="analysis.keywords.length" class="chip-row">
            <span v-for="word in analysis.keywords" :key="word" class="gray-chip">{{ word }}</span>
          </div>
          <p v-else class="muted-text">未提取到明确关键词。</p>
        </article>
        <article class="glass-card">
          <h3><Icon name="medal" :size="20" />核心技能要求</h3>
          <div v-for="skill in analysis.skills" :key="skill.label" class="jd-skill-row">
            <div class="card-line"><span>{{ skill.label }}</span><b>{{ skill.priority }}</b></div>
            <div class="meter-track"><span :style="progressStyle(skill.percent)"></span></div>
          </div>
          <p v-if="!analysis.skills.length" class="muted-text">未提取到明确技能要求。</p>
        </article>
        <article class="glass-card">
          <h3><Icon name="work" :size="20" />经验要求</h3>
          <ul class="check-list">
            <li v-for="item in analysis.experienceRequirements" :key="item"><Icon name="check" :size="18" />{{ item }}</li>
          </ul>
          <p v-if="!analysis.experienceRequirements.length" class="muted-text">JD 未明确说明经验要求。</p>
        </article>
        <article class="glass-card">
          <h3><Icon name="star" :size="20" />加分项</h3>
          <div class="bonus-grid">
            <span v-for="item in analysis.bonus" :key="item"><Icon name="check" :size="18" />{{ item }}</span>
          </div>
          <p v-if="!analysis.bonus.length" class="muted-text">JD 未明确说明加分项。</p>
        </article>
      </div>
    </section>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { storeJdText } from '../resumeWorkflow'
import { computed, ref } from 'vue'

const rawDescription = ref('')
const title = ref('')
const company = ref('')
const analyzing = ref(false)
const noticeMessage = ref('')
const analysis = ref({
  source: '',
  summary: '',
  keywords: [],
  skills: [],
  experienceRequirements: [],
  bonus: [],
})

const hasAnalysis = computed(() => {
  const current = analysis.value
  return Boolean(
    current.summary ||
      current.keywords.length ||
      current.skills.length ||
      current.experienceRequirements.length ||
      current.bonus.length,
  )
})

const isFallbackResult = computed(() => {
  const source = analysis.value.source || ''
  return source.includes('AI调用失败') || source.includes('未配置')
})

const progressStyle = (value = 0) => {
  const percent = Math.max(0, Math.min(100, Number(value) || 0))
  return { width: `${percent}%` }
}

const analyze = async () => {
  if (!rawDescription.value.trim()) {
    noticeMessage.value = '请先粘贴岗位 JD。'
    return
  }
  analyzing.value = true
  noticeMessage.value = 'AI 正在分析 JD，请稍候...'
  try {
    const result = await api.analyzeJd({
      rawDescription: rawDescription.value,
      title: title.value,
      company: company.value,
    })
    analysis.value = {
      source: result?.source || '',
      summary: result?.summary || '',
      keywords: Array.isArray(result?.keywords) ? result.keywords : [],
      skills: Array.isArray(result?.skills) ? result.skills : [],
      experienceRequirements: Array.isArray(result?.experienceRequirements) ? result.experienceRequirements : [],
      bonus: Array.isArray(result?.bonus) ? result.bonus : [],
    }
    noticeMessage.value = isFallbackResult.value ? analysis.value.source : '已调用 AI 完成 JD 分析。'
    storeJdText(rawDescription.value)
  } catch (error) {
    console.warn('Failed to analyze JD', error)
    noticeMessage.value = 'JD 分析失败，请检查后端服务或 AI 配置后重试。'
  } finally {
    analyzing.value = false
  }
}

</script>

<style scoped>
.jd-panel-note,
.jd-feedback,
.muted-text {
  margin: 16px 0 0;
  color: #64748b;
  line-height: 1.7;
}

.jd-feedback {
  font-size: 14px;
  font-weight: 700;
  text-align: center;
}

.jd-feedback.loading {
  color: #0f5ad8;
}

.jd-feedback.warning {
  color: #a33200;
}

.analyze-spinner {
  border-color: rgba(255, 255, 255, 0.38);
  border-top-color: #fff;
}

.jd-analysis-loading {
  display: flex;
  min-height: 220px;
  align-items: center;
  justify-content: center;
  gap: 14px;
  flex-direction: column;
}

.jd-analysis-loading h2 {
  margin-top: 2px;
}

.jd-analysis-loading::after {
  width: min(360px, 100%);
  height: 6px;
  border-radius: 999px;
  background: linear-gradient(90deg, rgba(0, 102, 255, 0.12), rgba(0, 180, 216, 0.58), rgba(0, 102, 255, 0.12));
  background-size: 180% 100%;
  content: '';
  animation: loadingSweep 1.2s ease-in-out infinite;
}

.jd-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.jd-source-chip {
  max-width: 520px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.muted-text {
  color: #64748b;
}

@media (max-width: 840px) {
  .jd-section-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .jd-source-chip {
    max-width: 100%;
    white-space: normal;
  }
}
</style>
