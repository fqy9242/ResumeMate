const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? ''

async function request(path, options = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers ?? {}),
    },
    ...options,
  })

  if (!response.ok) {
    throw new Error(`Request failed: ${response.status}`)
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

async function requestBlob(path, body) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/pdf',
    },
    body: JSON.stringify(body),
  })

  if (!response.ok) {
    throw new Error(`Request failed: ${response.status}`)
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
  const utf8Match = contentDisposition.match(/filename\\*=UTF-8''([^;]+)/i)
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
  getHistory: () => request('/api/history'),
  saveHistory: (payload) => post('/api/history', payload),
  deleteHistory: (id) =>
    request(`/api/history/${encodeURIComponent(id)}`, {
      method: 'DELETE',
    }),
  getProfile: () => request('/api/profile'),
  getJdSample: () => request('/api/jd/sample'),
  getMatchReport: () => request('/api/match/report'),
  getOptimizeSuggestions: () => request('/api/optimize/suggestions'),
  analyzeJd: (payload) => post('/api/jd/analyze', payload),
  analyzeMatch: (payload) => post('/api/match/analyze', payload),
  optimizeResume: (payload) => post('/api/optimize', payload),
  generateResume: (payload) => post('/api/resumes/generate', payload),
  exportResumePdf: (payload) => requestBlob('/api/resumes/export/pdf', payload),
  saveProfile: (payload) =>
    request('/api/profile', {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
}
