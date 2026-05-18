<template>
  <article class="resume-document" :class="{ compact: compact, export: exportMode }">
    <header class="resume-doc-head">
      <h1>{{ resume.name }}</h1>
      <h2>{{ resume.title }}</h2>
      <div class="resume-contact-row">
        <span v-for="(item, index) in resume.contacts" :key="item">
          <Icon :name="icons[index] || 'info'" :size="16" />{{ item }}
        </span>
      </div>
    </header>
    <section class="resume-section">
      <h3><Icon :name="exportMode ? 'user' : 'document'" :size="24" />{{ exportMode ? '个人总结' : '个人评价' }}</h3>
      <p>{{ resume.summary }}</p>
    </section>
    <section v-if="resume.skills" class="resume-section">
      <h3><Icon :name="exportMode ? 'brain' : 'code'" :size="24" />专业技能</h3>
      <div class="resume-skill-tags">
        <span v-for="skill in resume.skills" :key="skill">{{ skill }}</span>
      </div>
    </section>
    <section v-if="hasWorkExperience" class="resume-section timeline-section">
      <h3><Icon name="work" :size="24" />工作经历</h3>
      <div v-for="item in resume.work" :key="item.company" class="timeline-item">
        <div class="resume-item-title">
          <strong>{{ item.company }}</strong>
          <span>{{ item.period }}</span>
        </div>
        <p class="resume-role">{{ item.role }}</p>
        <ul>
          <li v-for="bullet in item.bullets" :key="bullet">{{ bullet }}</li>
        </ul>
      </div>
    </section>
    <section v-else class="resume-section">
      <h3><Icon name="work" :size="24" />{{ projectSectionTitle }}</h3>
      <div v-for="item in resume.projects || []" :key="item.name" class="resume-project-item">
        <div class="resume-item-title">
          <strong>{{ item.name }}</strong>
          <span>{{ item.period }}</span>
        </div>
        <p class="resume-role">{{ item.role }}</p>
        <ul>
          <li v-for="bullet in item.bullets" :key="bullet">{{ bullet }}</li>
        </ul>
      </div>
    </section>
    <section class="resume-section">
      <h3><Icon name="school" :size="24" />教育背景</h3>
      <div class="resume-item-title">
        <strong>{{ resume.education.school }}</strong>
        <span>{{ resume.education.period }}</span>
      </div>
      <p>{{ resume.education.major }}</p>
    </section>
  </article>
</template>

<script setup>
import { computed } from 'vue'
import Icon from './Icon.vue'

const props = defineProps({
  resume: {
    type: Object,
    required: true,
  },
  compact: {
    type: Boolean,
    default: false,
  },
  exportMode: {
    type: Boolean,
    default: false,
  },
})

const contactIcons = ['phone', 'mail', 'location', 'link']
const exportContactIcons = ['mail', 'phone', 'location', 'link']

const icons = computed(() => (props.exportMode ? exportContactIcons : contactIcons))
const hasWorkExperience = computed(() => props.exportMode && Array.isArray(props.resume.work) && props.resume.work.length > 0)
const projectSectionTitle = computed(() => (props.exportMode ? '项目经历' : '核心项目经验'))
</script>
