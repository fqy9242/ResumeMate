import assert from 'node:assert/strict'
import { after, afterEach, before, beforeEach, test } from 'node:test'
import { createHttpFixture } from './helpers/http-server.js'

const storage = new Map()
globalThis.sessionStorage = {
  getItem: (key) => storage.get(key) ?? null,
  setItem: (key, value) => storage.set(key, value),
  removeItem: (key) => storage.delete(key),
}
globalThis.window = new EventTarget()
window.setTimeout = setTimeout
window.clearTimeout = clearTimeout

const { AUTH_EXPIRED_EVENT, setAuthSession, clearAuthSession, getAuthToken } = await import('../src/auth.js')
const { api } = await import('../src/api.js')
const { httpClient, requestHttp } = await import('../src/http.js')
const fixture = createHttpFixture()
const configs = []
let observer

before(async () => {
  httpClient.defaults.baseURL = await fixture.listen()
  httpClient.defaults.proxy = false
  observer = httpClient.interceptors.request.use((config) => { configs.push(config); return config })
})
beforeEach(() => {
  fixture.reset()
  configs.length = 0
  setAuthSession({ userId: 'user-1', token: 'test-token', expiresAt: new Date(Date.now() + 60_000).toISOString() })
})
afterEach(() => clearAuthSession())
after(async () => {
  httpClient.interceptors.request.eject(observer)
  await fixture.close()
})

test('Authenticated PDF preview preserves binary bytes and survives a malformed filename', async () => {
  const pdf = Buffer.from([0x25, 0x50, 0x44, 0x46, 0x2d, 0x00, 0x80, 0xff])
  fixture.respondWith((_request, response) => {
    response.writeHead(200, {
      'Content-Type': 'application/pdf',
      'Content-Disposition': 'attachment; filename="resume.pdf"; filename*=UTF-8\'\'%ZZ',
    })
    response.end(pdf)
  })
  const file = await api.downloadResumeDocument('resume-1')
  assert.equal(fixture.requests[0].headers.authorization, 'Bearer test-token')
  assert.equal(fixture.requests[0].headers.accept, 'application/pdf')
  assert.equal(configs[0].signal instanceof AbortSignal, true)
  assert.equal(file.filename, 'resume.pdf')
  assert.equal(file.blob.type, 'application/pdf')
  assert.deepEqual(Buffer.from(await file.blob.arrayBuffer()), pdf)
})

test('File API errors are readable and immediately expire unauthorized sessions', async () => {
  fixture.respondWith((_request, response) => fixture.sendJson(response, { success: false, message: '登录已过期' }, 401))
  let notified = false
  window.addEventListener(AUTH_EXPIRED_EVENT, () => { notified = true }, { once: true })
  await assert.rejects(api.downloadResumeDocument('resume-1'), (error) => error.status === 401 && error.message === '登录已过期')
  assert.equal(getAuthToken(), '')
  assert.equal(notified, true)
})

test('Upload sends FormData with a generated multipart boundary and intact file content', async () => {
  fixture.respondWith((_request, response) => fixture.sendJson(response, { success: true, data: { id: 'resume-1' } }))
  const result = await api.uploadResumeDocument({
    file: new File(['resume-content'], 'original.pdf', { type: 'application/pdf' }), name: 'Resume', position: 'Java',
  })
  const request = fixture.requests[0]
  assert.equal(result.id, 'resume-1')
  assert.match(request.headers['content-type'], /^multipart\/form-data; boundary=/)
  const boundary = request.headers['content-type'].split('boundary=')[1]
  assert.ok(request.body.includes(`--${boundary}`))
  assert.ok(request.body.includes('filename="original.pdf"'))
  assert.ok(request.body.includes('resume-content'))
  assert.ok(request.body.includes('name="position"\r\n\r\nJava'))
  assert.equal(request.headers.authorization, 'Bearer test-token')
})

test('AI, status, generation submission and file calls retain their separate timeouts', async () => {
  await api.analyzeJd({ rawDescription: 'Java' })
  assert.equal(configs.at(-1).timeout, 660_000)
  await api.getRelatedJobs('resume-1', 2)
  assert.equal(configs.at(-1).timeout, 660_000)
  assert.equal(fixture.requests.at(-1).url, '/api/resume-documents/resume-1/related-jobs?page=2&size=20')
  await api.getResumeGenerationTask('task-1')
  assert.equal(configs.at(-1).timeout, 30_000)
  await api.generateResume({ targetRole: 'Java' })
  assert.equal(configs.at(-1).timeout, 15_000)
  await api.uploadProfileAvatar(new Blob(['avatar'], { type: 'image/png' }))
  assert.equal(configs.at(-1).timeout, 120_000)
})

test('Stalled requests end with a retryable timeout rather than waiting forever', async () => {
  fixture.respondWith(() => {})
  await assert.rejects(requestHttp({ url: '/stalled', responseType: 'json', timeoutMs: 60 }),
    (error) => error.code === 'REQUEST_TIMEOUT')
  assert.equal(getAuthToken(), 'test-token')
})

test('JSON POST and PUT requests preserve the backend payload and HTTP methods', async () => {
  const profile = { name: '演示用户', introduction: '熟悉 Java' }
  await api.login({ username: 'demo', password: 'test-only-password' })
  await api.saveProfile(profile)
  await api.saveEducation([{ school: '测试学校', major: '软件工程' }])
  await api.updateResumeDocument('resume/1', { isPublic: true })
  await api.deleteProject('project/1')
  const [login, saved, education, resume, removed] = fixture.requests
  assert.equal(login.method, 'POST')
  assert.deepEqual(JSON.parse(login.body), { username: 'demo', password: 'test-only-password' })
  assert.equal(saved.method, 'PUT')
  assert.match(saved.headers['content-type'], /application\/json/)
  assert.deepEqual(JSON.parse(saved.body), profile)
  assert.deepEqual(JSON.parse(education.body), [{ school: '测试学校', major: '软件工程' }])
  assert.equal(resume.method, 'PUT')
  assert.equal(resume.url, '/api/resume-documents/resume%2F1')
  assert.deepEqual(JSON.parse(resume.body), { isPublic: true })
  assert.equal(removed.method, 'DELETE')
  assert.equal(removed.url, '/api/projects/project%2F1')
})

test('Business failures returned with HTTP 200 are not treated as successful results', async () => {
  fixture.respondWith((_request, response) => fixture.sendJson(response, { success: false, data: null, message: '积分不足' }))
  await assert.rejects(api.optimizeResume({ targetRole: 'Java' }), { message: '积分不足' })
  assert.equal(getAuthToken(), 'test-token')
})

test('JSON authorization failures preserve their status and clear the session', async () => {
  fixture.respondWith((_request, response) => fixture.sendJson(response, { success: false, message: '未登录' }, 401))
  await assert.rejects(api.getProfile(), (error) => error.status === 401 && error.message === '未登录')
  assert.equal(getAuthToken(), '')
})

test('Server errors preserve status for background polling retries', async () => {
  fixture.respondWith((_request, response) => fixture.sendJson(response, { success: false, message: '服务暂时不可用' }, 503))
  await assert.rejects(api.getResumeGenerationTask('task-1'), (error) => error.status === 503 && error.message === '服务暂时不可用')
  assert.equal(getAuthToken(), 'test-token')
})

test('File exports serialize JSON and decode UTF-8 attachment filenames', async () => {
  const filename = '测试简历.pdf'
  fixture.respondWith((_request, response) => {
    response.writeHead(200, {
      'Content-Type': 'application/pdf', 'Content-Disposition': `attachment; filename*=UTF-8''${encodeURIComponent(filename)}`,
    })
    response.end('%PDF-export')
  })
  const payload = { templateTitle: '技术岗模板', resume: { name: '测试用户' } }
  const file = await api.exportResumePdf(payload)
  assert.equal(fixture.requests[0].method, 'POST')
  assert.deepEqual(JSON.parse(fixture.requests[0].body), payload)
  assert.equal(configs[0].timeout, 120_000)
  assert.equal(file.filename, filename)
  assert.equal(await file.blob.text(), '%PDF-export')
})

test('Public file downloads work without a token and preserve a fallback filename', async () => {
  clearAuthSession()
  fixture.respondWith((_request, response) => {
    response.writeHead(200, { 'Content-Type': 'application/pdf' })
    response.end('%PDF-public')
  })
  const file = await api.downloadPublicResumeDocument('public-1')
  assert.equal(fixture.requests[0].headers.authorization, undefined)
  assert.equal(file.filename, 'resume.pdf')
  assert.equal(await file.blob.text(), '%PDF-public')
})

test('Avatar and ID photo uploads retain separate endpoints', async () => {
  await api.uploadProfileAvatar(new Blob(['avatar'], { type: 'image/png' }))
  await api.uploadProfilePhoto(new Blob(['id-photo'], { type: 'image/png' }))
  assert.deepEqual(fixture.requests.map((request) => request.url), ['/api/profile/avatar', '/api/profile/photo'])
})

test('Dashboard filters exclude empty values and preserve encoded query text', async () => {
  await api.getDashboardAnalytics({ department: 'Java 后端', status: 'COMPLETED', empty: '', missing: null, unused: undefined })
  const query = new URL(`http://localhost${fixture.requests[0].url}`).searchParams
  assert.equal(query.get('department'), 'Java 后端')
  assert.equal(query.get('status'), 'COMPLETED')
  assert.equal(query.has('empty'), false)
  assert.equal(query.has('missing'), false)
  assert.equal(query.has('unused'), false)
})

test('JSON file failures returned with HTTP 200 are not downloaded as a fake PDF', async () => {
  fixture.respondWith((_request, response) => fixture.sendJson(response, { success: false, message: '文件生成失败' }))
  await assert.rejects(api.downloadResumeDocument('resume-1'), { message: '文件生成失败' })
})

test('Unauthorized HTML responses still expire sessions without exposing markup', async () => {
  fixture.respondWith((_request, response) => {
    response.writeHead(401, { 'Content-Type': 'text/html' })
    response.end('<html><body>Unauthorized</body></html>')
  })
  await assert.rejects(api.getProfile(), (error) => error.status === 401 && !error.message.includes('<html>'))
  assert.equal(getAuthToken(), '')
})
