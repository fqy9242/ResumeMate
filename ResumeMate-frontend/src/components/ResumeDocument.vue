<template>
  <article v-if="isLapisTemplate" class="resume-document lapis-markdown-document" :class="{ compact: compact, export: exportMode }">
    <iframe class="lapis-preview-frame" title="LapisCV 简历预览" :srcdoc="lapisPreviewHtml"></iframe>
  </article>

  <article v-else class="resume-document" :class="{ compact: compact, export: exportMode }">
    <header class="resume-doc-head" :class="{ 'with-photo': hasPhoto }">
      <div class="resume-doc-head-main">
        <h1>{{ resume.name }}</h1>
        <h2>{{ resume.title }}</h2>
        <div class="resume-contact-row">
          <span v-for="(item, index) in resume.contacts" :key="item">
            <Icon :name="icons[index] || 'info'" :size="16" />{{ item }}
          </span>
        </div>
      </div>
      <img v-if="hasPhoto" class="resume-doc-photo" :src="resume.photoUrl" alt="个人照片" />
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
      <div v-for="item in educationItems" :key="`${item.school}-${item.period}`" class="resume-education-item">
        <div class="resume-item-title">
          <strong>{{ item.school }}</strong>
          <span>{{ item.period }}</span>
        </div>
        <p>{{ item.major }}</p>
      </div>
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
  templateTitle: {
    type: String,
    default: '',
  },
})

const contactIcons = ['phone', 'mail', 'location', 'link']
const exportContactIcons = ['mail', 'phone', 'location', 'link']

const icons = computed(() => (props.exportMode ? exportContactIcons : contactIcons))
const isLapisTemplate = computed(() => props.templateTitle === '技术岗模板')
const hasPhoto = computed(() => Boolean(props.resume?.photoUrl))
const hasWorkExperience = computed(() => props.exportMode && Array.isArray(props.resume.work) && props.resume.work.length > 0)
const projectSectionTitle = computed(() => (props.exportMode ? '项目经历' : '核心项目经验'))
const contactGlyphs = ['&#xe60f;', '&#xe7ca;', '&#xe8ae;', '&#xe600;']
const contactItems = computed(() => props.resume.contacts || [])
const workItems = computed(() => (Array.isArray(props.resume.work) ? props.resume.work : []))
const projectItems = computed(() => (Array.isArray(props.resume.projects) ? props.resume.projects : []))
const educationItems = computed(() => {
  const values = Array.isArray(props.resume.educations) && props.resume.educations.length
    ? props.resume.educations
    : props.resume.education
      ? [props.resume.education]
      : []
  return values.filter((item) => item && [item.school, item.major, item.period].some(Boolean))
})

function isLinkContact(item) {
  return /^https?:\/\//.test(item) || item.includes('.com/') || item.startsWith('github.com/')
}

function contactHref(item) {
  return /^https?:\/\//.test(item) ? item : `https://${item}`
}

const lapisPreviewHtml = computed(() => `
<!doctype html>
<html>
<head>
  <meta charset="utf-8">
  <link rel="stylesheet" href="/lapiscv/styles/main.css">
  <link rel="stylesheet" href="/lapiscv/styles/lapis-cv-serif.css">
  <style>
    html { width: 100%; min-height: 100%; margin: 0; background: #fff; }
    body { width: 100%; min-height: 100%; margin: 0; background: #fff; }
    @media screen {
      body {
        box-sizing: border-box;
        width: 100%;
        min-height: 100vh;
        margin: 0;
        padding: 13mm 15mm;
        box-shadow: none;
        --background-primary: #fff;
        --text-normal: #353a42 !important;
        --text-strong: #121418 !important;
      }
    }
    .resume-profile {
      margin: 0 1mm 6mm;
    }
    .resume-profile.with-photo {
      display: grid;
      min-height: 36mm;
      grid-template-columns: minmax(0, 1fr) 28mm;
      gap: 8mm;
      align-items: start;
    }
    .resume-profile h1 {
      margin: 3mm 0 0;
      padding: 1mm 0 0;
    }
    .resume-profile blockquote {
      margin: 0;
    }
    .resume-profile blockquote p {
      text-align: left;
    }
    .resume-photo {
      width: 28mm;
      height: 36mm;
      margin: 0;
      border: 1px solid #d5dbe7;
      overflow: hidden;
      background: #fff;
    }
    .resume-photo img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      display: block;
    }
  </style>
</head>
<body>
  ${renderLapisHtml(props.resume)}
</body>
</html>
`)

function renderLapisHtml(resume) {
  return [
    renderProfileHeaderHtml(resume),
    `<h2>&#xe80c; 教育经历</h2>`,
    renderEducationHtml(educationItems.value),
    renderWorkHtml(workItems.value),
    renderProjectsHtml(projectItems.value),
    `<h2>&#xecfa; 专业技能</h2>`,
    renderListHtml(resume.skills || []),
  ].filter(Boolean).join('\n')
}

function renderProfileHeaderHtml(resume) {
  const photo = renderPhotoHtml(resume.photoUrl)
  return `
<section class="resume-profile${photo ? ' with-photo' : ''}">
  <div class="resume-profile-main">
    <h1>${escapeHtml(resume.name)}</h1>
    ${renderContactsHtml(contactItems.value)}
  </div>
  ${photo}
</section>`
}

function renderPhotoHtml(photoUrl) {
  return photoUrl ? `<div class="resume-photo"><img src="${escapeAttribute(photoUrl)}" alt="个人照片"></div>` : ''
}

function renderContactsHtml(contacts) {
  if (!contacts.length) {
    return ''
  }
  const items = contacts.map((item, index) => {
    const icon = contactGlyphs[index] || contactGlyphs[contactGlyphs.length - 1]
    const value = isLinkContact(item)
      ? `<a href="${escapeAttribute(contactHref(item))}">${escapeHtml(item)}</a>`
      : `<code>${escapeHtml(item)}</code>`
    return `<span class="icon">${icon}</span> ${value}&emsp;&emsp;`
  })
  return `<blockquote><p>${items.join('')}</p></blockquote>`
}

function renderEducationHtml(items) {
  if (!items.length) {
    return ''
  }
  return items.map((education) => `
<div class="entry-title">
  <h3>${escapeHtml([education.school, education.major].filter(Boolean).join(' - '))}</h3>
  <p>${escapeHtml(education.period)}</p>
</div>`).join('\n')
}

function renderWorkHtml(items) {
  if (!items.length) {
    return ''
  }
  return [
    '<h2>&#xe618; 工作经验</h2>',
    ...items.map((item) => `
<div class="entry-title">
  <h3>${escapeHtml(item.role)} - ${escapeHtml(item.company)}</h3>
  <p>${escapeHtml(item.period)}</p>
</div>
${renderListHtml(item.bullets || [])}`),
  ].join('\n')
}

function renderProjectsHtml(items) {
  if (!items.length) {
    return ''
  }
  return [
    '<h2>&#xe635; 项目经历</h2>',
    ...items.map((item) => `
<div class="entry-title">
  <h3>${escapeHtml(item.name)}</h3>
  <p>${escapeHtml(item.period)}</p>
</div>
${item.role ? `<p>${escapeHtml(item.role)}</p>` : ''}
${renderListHtml(item.bullets || [])}`),
  ].join('\n')
}

function renderListHtml(items) {
  return `<ul>${items.map((item) => `<li>${escapeHtml(item)}</li>`).join('')}</ul>`
}

function escapeHtml(value = '') {
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function escapeAttribute(value = '') {
  return escapeHtml(value).replace(/`/g, '&#96;')
}
</script>
