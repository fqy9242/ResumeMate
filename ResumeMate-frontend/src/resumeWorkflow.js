export const GENERATED_RESUME_KEY = 'resumemate.generatedResume'

export function getStoredResume() {
  const value = sessionStorage.getItem(GENERATED_RESUME_KEY)
  if (!value) {
    return null
  }

  try {
    return JSON.parse(value)
  } catch {
    sessionStorage.removeItem(GENERATED_RESUME_KEY)
    return null
  }
}

export function storeResume(resume) {
  sessionStorage.setItem(GENERATED_RESUME_KEY, JSON.stringify(resume))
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
    score: 88,
    status: '已保存',
    time,
    icon: 'document',
    tone: 'blue',
    resume,
    ...overrides,
  }
}

export function applyOptimizationSuggestion(resume, suggestion) {
  if (!resume || !suggestion?.optimized) {
    return resume
  }

  if ((suggestion.tag || '').includes('逻辑')) {
    return {
      ...resume,
      skills: prependUnique(resume.skills || [], suggestion.optimized),
    }
  }

  const projects = Array.isArray(resume.projects) ? [...resume.projects] : []
  if (projects.length === 0) {
    return {
      ...resume,
      summary: prependSentence(resume.summary, suggestion.optimized),
    }
  }

  const firstProject = projects[0]
  projects[0] = {
    ...firstProject,
    bullets: prependUnique(firstProject.bullets || [], suggestion.optimized),
  }
  return {
    ...resume,
    projects,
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

  const workItems = Array.isArray(resume.work) && resume.work.length > 0 ? resume.work : resume.projects || []
  return `
    <h1>${escapeHtml(resume.name)}</h1>
    <h2>${escapeHtml(resume.title)}</h2>
    <p class="contacts">${(resume.contacts || []).map((item) => `<span>${escapeHtml(item)}</span>`).join('')}</p>
    <h3>个人总结</h3>
    <p>${escapeHtml(resume.summary)}</p>
    <h3>专业技能</h3>
    <p>${(resume.skills || []).map(escapeHtml).join('、')}</p>
    <h3>${Array.isArray(resume.work) && resume.work.length > 0 ? '工作经历' : '项目经历'}</h3>
    ${workItems.map(renderExperienceHtml).join('')}
    <h3>教育背景</h3>
    <p><strong>${escapeHtml(resume.education?.school)}</strong> ${escapeHtml(resume.education?.period)}</p>
    <p>${escapeHtml(resume.education?.major)}</p>
  `
}

function renderExperienceHtml(item) {
  return `
    <p><strong>${escapeHtml(item.company || item.name)}</strong> ${escapeHtml(item.period)}</p>
    <p>${escapeHtml(item.role)}</p>
    <ul>${(item.bullets || []).map((bullet) => `<li>${escapeHtml(bullet)}</li>`).join('')}</ul>
  `
}

function prependUnique(items, value) {
  return [value, ...items.filter((item) => item !== value)].slice(0, 8)
}

function prependSentence(summary = '', sentence) {
  return summary.includes(sentence) ? summary : `${sentence}${summary ? ` ${summary}` : ''}`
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
