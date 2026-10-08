import { apiUrl, requestHttp } from './http.js'

const AI_TIMEOUT_MS = 660_000
const FILE_TIMEOUT_MS = 120_000

async function request(path, options = {}) {
  return readData(await requestHttp({
    ...options,
    url: path,
    responseType: 'json',
    headers: { 'Content-Type': 'application/json', ...options.headers },
  }))
}

function readData(response) {
  const payload = response.data
  if (!payload?.success) throw new Error(payload?.message || '请求处理失败。')
  return payload.data
}

const post = (path, body, options = {}) =>
  request(path, {
    ...options,
    method: 'POST',
    data: body,
  })

async function requestMultipart(path, formData) {
  return readData(await requestHttp({
    url: path,
    method: 'POST',
    data: formData,
    responseType: 'json',
    timeoutMs: FILE_TIMEOUT_MS,
  }))
}

async function requestBlob(path, body) {
  return readFile(await requestHttp({
    url: path,
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/pdf',
    },
    data: body,
    responseType: 'arraybuffer',
    timeoutMs: FILE_TIMEOUT_MS,
  }))
}

async function requestBlobGet(path) {
  return readFile(await requestHttp({
    url: path,
    headers: {
      Accept: 'application/pdf',
    },
    responseType: 'arraybuffer',
    timeoutMs: FILE_TIMEOUT_MS,
  }))
}

async function readFile(response) {
  const contentType = response.headers.get('Content-Type') || 'application/pdf'
  const blob = new Blob([response.data], { type: contentType })
  if (/\bapplication\/(?:[\w.-]+\+)?json\b/i.test(contentType)) {
    let payload
    try {
      payload = JSON.parse(await blob.text())
    } catch {
      // A JSON response from a file endpoint is not a downloadable document.
    }
    throw new Error(payload?.message || '服务未返回文件，请稍后重试。')
  }
  return {
    blob,
    filename: parseFilename(response.headers.get('Content-Disposition')) || 'resume.pdf',
  }
}

function parseFilename(contentDisposition) {
  if (!contentDisposition) {
    return ''
  }
  const utf8Match = contentDisposition.match(/filename\*=UTF-8''([^;]+)/i)
  if (utf8Match) {
    try {
      return decodeURIComponent(utf8Match[1])
    } catch {
      // A malformed optional filename must not prevent downloading valid file bytes.
    }
  }
  const asciiMatch = contentDisposition.match(/filename="?([^";]+)"?/i)
  return asciiMatch ? asciiMatch[1] : ''
}

export function saveBlob(blob, filename) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export const api = {
  login: (payload) => post('/api/auth/login', payload),
  register: (payload) => post('/api/auth/register', payload),
  logout: () => post('/api/auth/logout', {}),
  getDashboard: () => request('/api/dashboard'),
  getDashboardAnalytics: (filters = {}) => {
    const query = new URLSearchParams(
      Object.entries(filters).filter(([, value]) => value !== undefined && value !== null && value !== ''),
    )
    return request(`/api/dashboard/analytics?${query.toString()}`)
  },
  getPointSummary: () => request('/api/points'),
  getProjects: () => request('/api/projects'),
  saveProject: (payload) => post('/api/projects', payload),
  optimizeProject: (id) => post(`/api/projects/${encodeURIComponent(id)}/optimize`, {}, { timeoutMs: AI_TIMEOUT_MS }),
  deleteProject: (id) =>
    request(`/api/projects/${encodeURIComponent(id)}`, {
      method: 'DELETE',
    }),
  getSkills: () => request('/api/skills'),
  saveSkill: (payload) => post('/api/skills', payload),
  extractSkills: (payload) => post('/api/skills/extract', payload, { timeoutMs: AI_TIMEOUT_MS }),
  getTemplates: () => request('/api/resumes/templates'),
  getGeneratedResume: () => request('/api/resumes/generated'),
  getPreviewResume: () => request('/api/resumes/preview'),
  getResumeDocuments: () => request('/api/resume-documents'),
  createResumeDocument: (payload) => post('/api/resume-documents', payload),
  uploadResumeDocument: ({ file, name, position }) => {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('name', name || '')
    formData.append('position', position || '')
    return requestMultipart('/api/resume-documents/upload', formData)
  },
  getResumeDocument: (id) => request(`/api/resume-documents/${encodeURIComponent(id)}`),
  getResumeDocumentText: (id) => request(`/api/resume-documents/${encodeURIComponent(id)}/text`),
  getPublicResumeDocument: (id) => request(`/api/public/resume-documents/${encodeURIComponent(id)}`),
  getPublicResumeDocumentText: (id) => request(`/api/public/resume-documents/${encodeURIComponent(id)}/text`),
  getPublicResumeContactAccess: (id) => request(`/api/public/resume-documents/${encodeURIComponent(id)}/contact-access`),
  publicResumeDocumentThumbnailUrl: (id) =>
    apiUrl(`/api/public/resume-documents/${encodeURIComponent(id)}/thumbnail`),
  publicUserAvatarUrl: (userId) =>
    apiUrl(`/api/public/users/${encodeURIComponent(userId)}/avatar`),
  resumeDocumentFileUrl: (id, inline = false) =>
    apiUrl(`/api/resume-documents/${encodeURIComponent(id)}/download${inline ? '?inline=true' : ''}`),
  publicResumeDocumentFileUrl: (id, inline = false) =>
    apiUrl(`/api/public/resume-documents/${encodeURIComponent(id)}/download${inline ? '?inline=true' : ''}`),
  shareResumeDocument: (id) => post(`/api/resume-documents/${encodeURIComponent(id)}/share`, {}),
  requestResumeContactAccess: (id) => post(`/api/resume-documents/${encodeURIComponent(id)}/contact-access/request`, {}),
  approveResumeContactAccess: (id, notificationId) =>
    post(`/api/resume-documents/${encodeURIComponent(id)}/contact-access/approve`, { notificationId }),
  getCommunityResumes: () => request('/api/community/resumes'),
  getCommunityResume: (id) => request(`/api/community/resumes/${encodeURIComponent(id)}`),
  toggleCommunityLike: (id) => post(`/api/community/resumes/${encodeURIComponent(id)}/like`, {}),
  toggleCommunityFavorite: (id) => post(`/api/community/resumes/${encodeURIComponent(id)}/favorite`, {}),
  addCommunityComment: (id, payload) => post(`/api/community/resumes/${encodeURIComponent(id)}/comments`, payload),
  getNotifications: () => request('/api/notifications'),
  getNotificationUnreadCount: () => request('/api/notifications/unread-count'),
  markNotificationsRead: () => post('/api/notifications/read-all', {}),
  reviewResumeDocument: (id) => post(`/api/resume-documents/${encodeURIComponent(id)}/review`, {}, { timeoutMs: AI_TIMEOUT_MS }),
  getRelatedJobs: (id, page = 1, size = 20) =>
    request(`/api/resume-documents/${encodeURIComponent(id)}/related-jobs?page=${encodeURIComponent(page)}&size=${encodeURIComponent(size)}`, { timeoutMs: AI_TIMEOUT_MS }),
  updateResumeDocument: (id, payload) =>
    request(`/api/resume-documents/${encodeURIComponent(id)}`, {
      method: 'PUT',
      data: payload,
    }),
  deleteResumeDocument: (id) =>
    request(`/api/resume-documents/${encodeURIComponent(id)}`, {
      method: 'DELETE',
    }),
  downloadResumeDocument: (id) => requestBlobGet(`/api/resume-documents/${encodeURIComponent(id)}/download`),
  downloadPublicResumeDocument: (id) => requestBlobGet(`/api/public/resume-documents/${encodeURIComponent(id)}/download`),
  getHistory: () => request('/api/history'),
  saveHistory: (payload) => post('/api/history', payload),
  deleteHistory: (id) =>
    request(`/api/history/${encodeURIComponent(id)}`, {
      method: 'DELETE',
    }),
  getProfile: () => request('/api/profile'),
  getEducation: () => request('/api/profile/education'),
  uploadProfilePhoto: (file) => {
    const formData = new FormData()
    formData.append('file', file)
    return requestMultipart('/api/profile/photo', formData)
  },
  uploadProfileAvatar: (file) => {
    const formData = new FormData()
    formData.append('file', file)
    return requestMultipart('/api/profile/avatar', formData)
  },
  analyzeJd: (payload) => post('/api/jd/analyze', payload, { timeoutMs: AI_TIMEOUT_MS }),
  analyzeMatch: (payload) => post('/api/match/analyze', payload, { timeoutMs: AI_TIMEOUT_MS }),
  optimizeResume: (payload) => post('/api/optimize', payload, { timeoutMs: AI_TIMEOUT_MS }),
  diagnoseProfile: (payload) => post('/api/profile/diagnose', payload, { timeoutMs: AI_TIMEOUT_MS }),
  writeProfileIntroduction: (payload) => post('/api/profile/introduction', payload, { timeoutMs: AI_TIMEOUT_MS }),
  askHelpAssistant: (payload) => post('/api/help/assistant', payload, { timeoutMs: AI_TIMEOUT_MS }),
  guideResumeGeneration: (payload) => post('/api/resumes/generation-guidance', payload, { timeoutMs: AI_TIMEOUT_MS }),
  generateResume: (payload) => post('/api/resumes/generate', payload, { timeoutMs: 15000 }),
  getResumeGenerationTask: (id) => request(`/api/resumes/generation-tasks/${encodeURIComponent(id)}`),
  getResumeGenerationTasks: () => request('/api/resumes/generation-tasks'),
  exportResumePdf: (payload) => requestBlob('/api/resumes/export/pdf', payload),
  saveProfile: (payload) =>
    request('/api/profile', {
      method: 'PUT',
      data: payload,
    }),
  saveEducation: (payload) =>
    request('/api/profile/education', {
      method: 'PUT',
      data: payload,
    }),
}
