<template>
  <section class="page-container">
    <div class="page-heading horizontal">
      <div>
        <h1>技能与特长</h1>
        <p>管理并评估您的专业技能，AI将据此为您匹配最合适的岗位机会。</p>
      </div>
      <button type="button" class="outline-button" :disabled="extractingSkills" @click="extractSkills">
        <span v-if="extractingSkills" class="mini-spinner" aria-hidden="true"></span>
        <Icon v-else name="sparkle" :size="18" />{{ extractingSkills ? '正在提取...' : 'AI 技能提取' }}
      </button>
    </div>
    <div class="skills-layout">
      <aside class="skill-editor">
        <section class="glass-card add-skill-card">
          <h2><Icon name="plus" :size="26" />添加新技能</h2>
          <label class="field">
            <span>技能名称</span>
            <input v-model="skillForm.name" placeholder="例如：React, Python, 数据分析" />
          </label>
          <label class="field">
            <span>分类</span>
            <select v-model="skillForm.category">
              <option>选择分类</option>
              <option>前端开发</option>
              <option>后端开发</option>
              <option>数据库</option>
              <option>DevOps / 部署</option>
              <option>UI/UX 设计</option>
              <option>项目管理</option>
              <option>其他</option>
            </select>
          </label>
          <div class="skill-slider">
            <div class="card-line"><span>熟练度评估</span><b>{{ skillLevel }} ({{ skillForm.percent }}%)</b></div>
            <input v-model.number="skillForm.percent" type="range" min="0" max="100" />
            <div class="slider-labels"><span>了解</span><span>熟悉</span><span>掌握</span><span>精通</span></div>
          </div>
          <button type="button" class="primary-button block" @click="saveSkill"><Icon name="save" :size="22" />保存技能</button>
        </section>
        <section class="ai-suggestion">
          <h3><Icon name="lightbulb" :size="22" />AI 建议</h3>
          <p>根据您的目标岗位，建议补充以下热门技能：</p>
          <div class="chip-row">
            <button v-for="skill in extractedSkills" :key="skill.name" type="button" class="pill-button" @click="applyExtractedSkill(skill)">
              <Icon name="plus" :size="16" />{{ skill.name }}
            </button>
          </div>
          <p v-if="extractedSkills.length === 0" class="empty-note">暂无可提取技能，请先补充真实岗位或简历内容。</p>
        </section>
      </aside>
      <section class="skill-groups">
        <article v-for="group in skillGroups" :key="group.title" class="glass-card skill-group-card">
          <div class="skill-group-head">
            <h2><Icon :name="group.icon" :size="28" />{{ group.title }}</h2>
            <span>{{ group.count }}</span>
          </div>
          <div v-for="skill in group.skills" :key="skill.name" class="skill-row">
            <div class="card-line">
              <strong>{{ skill.name }}</strong>
              <span>{{ skill.level }}</span>
            </div>
            <div class="meter-track"><span :style="progressStyle(skill.percent)"></span></div>
          </div>
        </article>
        <article v-if="skillGroups.length === 0" class="glass-card empty-state">
          <h2>暂无技能信息</h2>
          <p>保存真实技能后，会同步用于简历生成和岗位匹配。</p>
        </article>
      </section>
    </div>
    <p v-if="skillMessage" class="save-feedback left">{{ skillMessage }}</p>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { computed, onMounted, ref } from 'vue'

const skillGroups = ref([])
const extractedSkills = ref([])
const extractingSkills = ref(false)
const skillMessage = ref('')
const skillForm = ref({
  category: '选择分类',
  name: '',
  level: '精通',
  percent: 85,
})

const progressStyle = (value) => ({ width: `${value}%` })
const skillLevel = computed(() => {
  if (skillForm.value.percent >= 85) return '精通'
  if (skillForm.value.percent >= 70) return '熟练'
  if (skillForm.value.percent >= 50) return '掌握'
  return '熟悉'
})

const skillCategoryOf = (name) => {
  const value = String(name || '').toLowerCase()
  if (['vue', 'react', 'javascript', 'typescript', 'html', 'css', '前端'].some((item) => value.includes(item))) return '前端开发'
  if (['mysql', 'postgresql', 'mongodb', 'redis', 'sql', '数据库'].some((item) => value.includes(item))) return '数据库'
  if (['docker', 'kubernetes', 'linux', 'devops', '部署', '运维'].some((item) => value.includes(item))) return 'DevOps / 部署'
  if (['python', 'java', 'spring', 'go', 'c++', 'node', '后端', '微服务'].some((item) => value.includes(item))) return '后端开发'
  return '其他'
}

const loadSkills = async () => {
  skillGroups.value = await api.getSkills()
}

const saveSkill = async () => {
  if (!skillForm.value.name.trim()) {
    skillMessage.value = '请先填写技能名称。'
    return
  }
  try {
    skillGroups.value = await api.saveSkill({
      ...skillForm.value,
      category: skillForm.value.category === '选择分类' ? skillCategoryOf(skillForm.value.name) : skillForm.value.category,
      level: skillLevel.value,
    })
    skillForm.value.name = ''
    skillMessage.value = '技能已保存。'
  } catch (error) {
    console.warn('Failed to save skill', error)
    skillMessage.value = '技能保存失败，请稍后重试。'
  }
}

const extractSkills = async () => {
  if (extractingSkills.value) return
  extractingSkills.value = true
  skillMessage.value = '正在读取当前简历内容...'
  try {
    extractedSkills.value = await api.extractSkills({ targetRole: '' })
    skillMessage.value = extractedSkills.value.length ? '已提取真实简历中的技能，可点击添加。' : '当前简历中暂未发现可提取的技能。'
  } catch (error) {
    console.warn('Failed to extract skills', error)
    skillMessage.value = '技能提取失败，请确认后端服务已启动后重试。'
  } finally {
    extractingSkills.value = false
  }
}

const applyExtractedSkill = async (skill) => {
  try {
    skillGroups.value = await api.saveSkill({
      category: skillCategoryOf(skill.name),
      name: skill.name,
      level: skill.level,
      percent: skill.percent,
    })
    skillMessage.value = `${skill.name} 已添加到技能列表。`
  } catch (error) {
    console.warn('Failed to apply extracted skill', error)
    skillMessage.value = '技能添加失败，请稍后重试。'
  }
}

onMounted(async () => {
  try {
    await loadSkills()
  } catch (error) {
    console.warn('Failed to load skills', error)
  }
})
</script>
