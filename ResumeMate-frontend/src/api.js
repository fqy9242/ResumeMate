import { expireAuthSession, getAuthToken } from './auth'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? ''

const apiUrl = (path) => `${API_BASE_URL}${path}`

async function request(path, options = {}) {
  const token = getAuthToken()
  const { headers = {}, ...fetchOptions } = options
  const response = await fetch(apiUrl(path), {
    ...fetchOptions,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
  })

  if (!response.ok) {
    if (response.status === 401) {
      expireAuthSession()
    }
    throw new Error(await readErrorMessage(response))
  }

  const payload = await response.json()
  if (!payload.success) {
    throw new Error(payload.message || 'Request failed')
  }
  return payload.data
}

const post = (path, body) =>
  request(path, {
    method: 'POST',
    body: JSON.stringify(body),
  })

async function readErrorMessage(response) {
  try {
    const payload = await response.clone().json()
    return payload.message || `Request failed: ${response.status}`
  } catch {
    const message = await response.text()
    return message || `Request failed: ${response.status}`
  }
}

async function requestMultipart(path, formData) {
  const token = getAuthToken()
  const response = await fetch(apiUrl(path), {
    method: 'POST',
    headers: {
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: formData,
  })

  if (!response.ok) {
    if (response.status === 401) {
      expireAuthSession()
    }
    throw new Error(await readErrorMessage(response))
  }

  const payload = await response.json()
  if (!payload.success) {
    throw new Error(payload.message || 'Request failed')
  }
  return payload.data
}

async function requestBlob(path, body) {
  const token = getAuthToken()
  const response = await fetch(apiUrl(path), {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/pdf',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify(body),
  })

  if (!response.ok) {
    if (response.status === 401) {
      expireAuthSession()
    }
    const message = await response.text()
    throw new Error(message || `Request failed: ${response.status}`)
  }

  return {
    blob: await response.blob(),
    filename: parseFilename(response.headers.get('Content-Disposition')) || 'resume.pdf',
  }
}

async function requestBlobGet(path) {
  const token = getAuthToken()
  const response = await fetch(apiUrl(path), {
    headers: {
      Accept: 'application/pdf',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
  })

  if (!response.ok) {
    if (response.status === 401) {
      expireAuthSession()
    }
    const message = await response.text()
    throw new Error(message || `Request failed: ${response.status}`)
  }

  return {
    blob: await response.blob(),
    filename: parseFilename(response.headers.get('Content-Disposition')) || 'resume.pdf',
  }
}

function parseFilename(contentDisposition) {
  if (!contentDisposition) {
    return ''
  }
  const utf8Match = contentDisposition.match(/filename\*=UTF-8''([^;]+)/i)
  if (utf8Match) {
    return decodeURIComponent(utf8Match[1])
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
  URL.revokeObjectURL(url)
}

export const api = {
  login: (payload) => post('/api/auth/login', payload),
  register: (payload) => post('/api/auth/register', payload),
  logout: () => post('/api/auth/logout', {}),
  getDashboard: () => request('/api/dashboard'),
  getProjects: () => request('/api/projects'),
  saveProject: (payload) => post('/api/projects', payload),
  optimizeProject: (id) => post(`/api/projects/${encodeURIComponent(id)}/optimize`, {}),
  deleteProject: (id) =>
    request(`/api/projects/${encodeURIComponent(id)}`, {
      method: 'DELETE',
    }),
  getSkills: () => request('/api/skills'),
  saveSkill: (payload) => post('/api/skills', payload),
  extractSkills: (payload) => post('/api/skills/extract', payload),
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
  reviewResumeDocument: (id) => post(`/api/resume-documents/${encodeURIComponent(id)}/review`, {}),
  getRelatedJobs: (id, page = 1, size = 20) =>
    request(`/api/resume-documents/${encodeURIComponent(id)}/related-jobs?page=${encodeURIComponent(page)}&size=${encodeURIComponent(size)}`),
  updateResumeDocument: (id, payload) =>
    request(`/api/resume-documents/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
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
  getJdSample: () => request('/api/jd/sample'),
  getMatchReport: () => request('/api/match/report'),
  getOptimizeSuggestions: () => request('/api/optimize/suggestions'),
  analyzeJd: (payload) => post('/api/jd/analyze', payload),
  analyzeMatch: (payload) => post('/api/match/analyze', payload),
  optimizeResume: (payload) => post('/api/optimize', payload),
  diagnoseProfile: (payload) => post('/api/profile/diagnose', payload),
  writeProfileIntroduction: (payload) => post('/api/profile/introduction', payload),
  askHelpAssistant: (payload) => post('/api/help/assistant', payload),
  guideResumeGeneration: (payload) => post('/api/resumes/generation-guidance', payload),
  generateResume: (payload) => post('/api/resumes/generate', payload),
  exportResumePdf: (payload) => requestBlob('/api/resumes/export/pdf', payload),
  saveProfile: (payload) =>
    request('/api/profile', {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  saveEducation: (payload) =>
    request('/api/profile/education', {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
}
