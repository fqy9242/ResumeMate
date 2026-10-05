import { getAuthSession } from './auth.js'

export const GENERATED_RESUME_KEY = 'resumemate.generatedResume'
export const OPTIMIZE_SUGGESTIONS_KEY = 'resumemate.optimizeSuggestions'
export const SELECTED_TEMPLATE_KEY = 'resumemate.selectedTemplate'
export const JD_TEXT_KEY = 'resumemate.jdText'

function scopedKey(key) {
  const userId = getAuthSession()?.userId
  return userId ? `${key}.${userId}` : null
}

function readDraft(key) {
  const userKey = scopedKey(key)
  try {
    return userKey ? sessionStorage.getItem(userKey) : null
  } catch {
    return null
  }
}

function writeDraft(key, value) {
  const userKey = scopedKey(key)
  if (!userKey) return
  try {
    sessionStorage.setItem(userKey, value)
  } catch {
    console.warn('Resume draft could not be cached; saved server data is unaffected')
  }
}

function removeDraft(key) {
  const userKey = scopedKey(key)
  if (!userKey) return
  try {
    sessionStorage.removeItem(userKey)
  } catch {
    console.warn('Outdated optimization suggestions could not be cleared')
  }
}

export function getStoredResume() {
  const value = readDraft(GENERATED_RESUME_KEY)
  if (!value) {
    return null
  }

  try {
    return JSON.parse(value)
  } catch {
    return null
  }
}

export function storeResume(resume) {
  const value = JSON.stringify(resume)
  if (readDraft(GENERATED_RESUME_KEY) !== value) removeDraft(OPTIMIZE_SUGGESTIONS_KEY)
  writeDraft(GENERATED_RESUME_KEY, value)
}

export function getSelectedTemplate() {
  return readDraft(SELECTED_TEMPLATE_KEY) || ''
}

export function storeSelectedTemplate(templateTitle) {
  writeDraft(SELECTED_TEMPLATE_KEY, templateTitle || '')
}

export function getStoredJdText() {
  return readDraft(JD_TEXT_KEY) || ''
}

export function storeJdText(value) {
  if (getStoredJdText() !== (value || '')) removeDraft(OPTIMIZE_SUGGESTIONS_KEY)
  writeDraft(JD_TEXT_KEY, value || '')
}

export function getStoredOptimizeSuggestions() {
  const value = readDraft(OPTIMIZE_SUGGESTIONS_KEY)
  if (!value) {
    return null
  }

  try {
    return JSON.parse(value)
  } catch {
    return null
  }
}

export function storeOptimizeSuggestions(suggestions) {
  writeDraft(OPTIMIZE_SUGGESTIONS_KEY, JSON.stringify(suggestions || []))
}

export function buildHistoryRecord(resume, overrides = {}) {
  const time = formatTime(new Date())
  const compactTime = time.replace(/[-: ]/g, '')
  const safeTarget = resume?.title || '通用岗位'
  const safeFilenameTarget = safeTarget.replace(/[\\/:*?"<>|]/g, '_')
  return {
    id: `history-${Date.now()}`,
    name: `${safeFilenameTarget}_${compactTime}.pdf`,
    version: 'V1.0 • 当前保存',
    target: safeTarget,
    score: 0,
    status: '已保存',
    time,
    icon: 'document',
    tone: 'blue',
    resume,
    ...overrides,
  }
}

export function applyOptimizationSuggestion(resume, suggestion) {
  const normalize = (value) => String(value || '').trim().replace(/\s+/g, ' ')
  const original = normalize(suggestion?.original)
  const optimized = String(suggestion?.optimized || '').trim()
  if (!resume || suggestion?.autoApplicable === false || !original || !optimized || original === normalize(optimized)) return resume

  const locations = []
  if (normalize(resume.summary) === original) locations.push({ section: 'summary' })
  ;(resume.skills || []).forEach((skill, index) => {
    if (normalize(skill) === original) locations.push({ section: 'skills', index })
  })
  for (const section of ['projects', 'work']) {
    ;(resume[section] || []).forEach((item, index) => {
      ;(item.bullets || []).forEach((bullet, bulletIndex) => {
        if (normalize(bullet) === original) locations.push({ section, index, bulletIndex })
      })
    })
  }
  // Reject missing or ambiguous originals instead of writing into another experience.
  if (locations.length !== 1) return resume
  const { section, index, bulletIndex } = locations[0]
  if (section === 'summary') return { ...resume, summary: optimized }
  if (section === 'skills') return { ...resume, skills: resume.skills.map((skill, i) => i === index ? optimized : skill) }
  return {
    ...resume,
    [section]: resume[section].map((item, i) => i === index ? {
      ...item,
      bullets: item.bullets.map((bullet, j) => j === bulletIndex ? optimized : bullet),
    } : item),
  }
}

export function applyOptimizationSuggestions(resume, suggestions) {
  return (suggestions || []).reduce((current, suggestion) => applyOptimizationSuggestion(current, suggestion), resume)
}

export function createWordBlob(resume) {
  const html = `
    <!doctype html>
    <html>
      <head>
        <meta charset="utf-8">
        <style>
          body { font-family: "Microsoft YaHei", Arial, sans-serif; color: #111827; line-height: 1.65; }
          h1 { color: #0758d8; margin-bottom: 0; }
          h2 { margin-top: 4px; color: #374151; }
          h3 { margin-top: 24px; border-bottom: 1px solid #d1d5db; padding-bottom: 6px; }
          li { margin-bottom: 6px; }
          .contacts span { margin-right: 16px; }
          .resume-photo { float: right; width: 96px; height: 126px; margin: 0 0 18px 24px; border: 1px solid #d1d5db; object-fit: cover; }
        </style>
      </head>
      <body>${renderResumeHtml(resume)}</body>
    </html>
  `
  return new Blob(['\ufeff', html], { type: 'application/msword;charset=utf-8' })
}

export function wordFilename(resume) {
  return `${resume?.name || 'resume'}.doc`
}

function renderResumeHtml(resume) {
  if (!resume) {
    return ''
  }

  const workItems = Array.isArray(resume.work) ? resume.work : []
  const projectItems = Array.isArray(resume.projects) ? resume.projects : []
  const educationItems = educationListOf(resume)
  return `
    ${resume.photoUrl ? `<img class="resume-photo" src="${escapeAttribute(resume.photoUrl)}" alt="个人照片" />` : ''}
    <h1>${escapeHtml(resume.name)}</h1>
    <h2>${escapeHtml(resume.title)}</h2>
    <p class="contacts">${(resume.contacts || []).map((item) => `<span>${escapeHtml(item)}</span>`).join('')}</p>
    <h3>个人总结</h3>
    <p>${escapeHtml(resume.summary)}</p>
    <h3>专业技能</h3>
    <p>${(resume.skills || []).map(escapeHtml).join('、')}</p>
    ${workItems.length ? `<h3>工作经历</h3>${workItems.map(renderExperienceHtml).join('')}` : ''}
    ${projectItems.length ? `<h3>项目经历</h3>${projectItems.map(renderExperienceHtml).join('')}` : ''}
    <h3>教育背景</h3>
    ${educationItems.map(renderEducationHtml).join('')}
  `
}

function educationListOf(resume) {
  const values = Array.isArray(resume.educations) && resume.educations.length
    ? resume.educations
    : resume.education
      ? [resume.education]
      : []
  return values.filter((item) => item && [item.school, item.major, item.period].some(Boolean))
}

function renderEducationHtml(item) {
  return `
    <p><strong>${escapeHtml(item.school)}</strong> ${escapeHtml(item.period)}</p>
    <p>${escapeHtml(item.major)}</p>
  `
}

function renderExperienceHtml(item) {
  return `
    <p><strong>${escapeHtml(item.company || item.name)}</strong> ${escapeHtml(item.period)}</p>
    <p>${escapeHtml(item.role)}</p>
    <ul>${(item.bullets || []).map((bullet) => `<li>${escapeHtml(bullet)}</li>`).join('')}</ul>
  `
}

function formatTime(date) {
  const pad = (value) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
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
