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
            <h2><Icon name="filter" :size="24" />结构化字段</h2>
            <span class="soft-chip">可自动提取</span>
          </div>
          <label class="field"><span>岗位名称</span><input v-model="title" placeholder="例如：高级前端工程师" /></label>
          <label class="field"><span>公司</span><input v-model="company" placeholder="例如：某互联网大厂" /></label>
          <label class="field"><span>职责</span><textarea placeholder="提炼的核心职责..."></textarea></label>
          <label class="field"><span>要求</span><textarea placeholder="提炼的核心要求..."></textarea></label>
        </section>
        <button class="primary-button block analyze-button" @click="analyze"><Icon name="sync" :size="22" />开始分析</button>
      </aside>
    </div>
    <section class="analysis-section">
      <h2 class="section-title with-icon"><Icon name="magic" :size="24" />分析结果</h2>
      <article class="summary-card">
        <h3>岗位总结卡片 <Icon name="sparkle" :size="18" /></h3>
        <p>{{ analysis.summary }}</p>
      </article>
      <div class="jd-result-grid">
        <article class="glass-card">
          <h3><Icon name="key" :size="20" />岗位关键词</h3>
          <div class="chip-row"><span v-for="word in analysis.keywords" :key="word" class="gray-chip">{{ word }}</span></div>
        </article>
        <article class="glass-card">
          <h3><Icon name="medal" :size="20" />核心技能要求</h3>
          <div v-for="skill in analysis.skills" :key="skill.label" class="jd-skill-row">
            <div class="card-line"><span>{{ skill.label }}</span><b>{{ skill.priority }}</b></div>
            <div class="meter-track"><span :style="progressStyle(skill.percent)"></span></div>
          </div>
        </article>
        <article class="glass-card">
          <h3><Icon name="work" :size="20" />经验要求</h3>
          <ul class="check-list">
            <li v-for="item in analysis.experienceRequirements" :key="item"><Icon name="check" :size="18" />{{ item }}</li>
          </ul>
        </article>
        <article class="glass-card">
          <h3><Icon name="star" :size="20" />加分项</h3>
          <div class="bonus-grid">
            <span v-for="item in analysis.bonus" :key="item"><Icon name="check" :size="18" />{{ item }}</span>
          </div>
        </article>
      </div>
    </section>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { storeJdText } from '../resumeWorkflow'
import { ref } from 'vue'

const rawDescription = ref('')
const title = ref('')
const company = ref('')
const analysis = ref({
  summary: '',
  keywords: [],
  skills: [],
  experienceRequirements: [],
  bonus: [],
})

const progressStyle = (value) => ({ width: `${value}%` })

const analyze = async () => {
  try {
    analysis.value = await api.analyzeJd({
      rawDescription: rawDescription.value,
      title: title.value,
      company: company.value,
    })
    storeJdText(rawDescription.value)
  } catch (error) {
    console.warn('Failed to analyze JD', error)
  }
}

</script>
