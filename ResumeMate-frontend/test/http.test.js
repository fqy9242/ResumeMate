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

const { clearAuthSession, setAuthSession } = await import('../src/auth.js')
const { api } = await import('../src/api.js')
const { httpClient, requestHttp } = await import('../src/http.js')
const originalFetch = globalThis.fetch
const fixture = createHttpFixture()

before(async () => {
  httpClient.defaults.baseURL = await fixture.listen()
  httpClient.defaults.proxy = false
  globalThis.fetch = () => { throw new Error('The application must not use native fetch') }
})
beforeEach(() => fixture.reset())
afterEach(() => clearAuthSession())
after(async () => {
  globalThis.fetch = originalFetch
  await fixture.close()
})

test('API requests use Axios over HTTP without falling back to native fetch', async () => {
  fixture.respondWith((_request, response) => fixture.sendJson(response, { success: true, data: { resumes: 3 } }))
  setAuthSession({ userId: 'user-1', token: 'test-token', expiresAt: new Date(Date.now() + 60_000).toISOString() })

  assert.deepEqual(await api.getDashboard(), { resumes: 3 })
  assert.equal(fixture.requests[0].url, '/api/dashboard')
  assert.equal(fixture.requests[0].headers.authorization, 'Bearer test-token')
})

test('The authorization interceptor reads the current session for each request', async () => {
  setAuthSession({ userId: 'user-1', token: 'first-token', expiresAt: new Date(Date.now() + 60_000).toISOString() })
  await api.getProfile()
  setAuthSession({ userId: 'user-2', token: 'second-token', expiresAt: new Date(Date.now() + 60_000).toISOString() })
  await api.getProfile()
  clearAuthSession()
  await api.getPublicResumeDocument('public-1')
  assert.deepEqual(fixture.requests.map((request) => request.headers.authorization), [
    'Bearer first-token', 'Bearer second-token', undefined,
  ])
})

test('A total request deadline also bounds a continuously streaming response', async () => {
  fixture.respondWith((_request, response) => {
    response.writeHead(200, { 'Content-Type': 'application/json' })
    response.write('{"data":"')
    const interval = setInterval(() => response.write('.'), 10)
    response.on('close', () => clearInterval(interval))
  })
  const started = Date.now()
  await assert.rejects(requestHttp({ url: '/stream', responseType: 'json', timeoutMs: 120 }),
    (error) => error.code === 'REQUEST_TIMEOUT')
  assert.ok(Date.now() - started < 1500)
})

test('An explicit caller cancellation is not mislabeled as a timeout', async () => {
  fixture.respondWith(() => {})
  const controller = new AbortController()
  const pending = requestHttp({ url: '/cancel', responseType: 'json', signal: controller.signal })
  controller.abort()
  await assert.rejects(pending, (error) => error.code === 'REQUEST_CANCELLED')
})

test('Malformed JSON is reported as an invalid response rather than successful data', async () => {
  fixture.respondWith((_request, response) => {
    response.writeHead(200, { 'Content-Type': 'application/json' })
    response.end('{"success":true,"data":')
  })
  await assert.rejects(api.getProfile(), (error) => error.code === 'INVALID_RESPONSE')
})

test('Connection errors have a readable message without clearing the session', async () => {
  const unavailable = createHttpFixture()
  const baseURL = await unavailable.listen()
  await unavailable.close()
  setAuthSession({ userId: 'user-1', token: 'test-token', expiresAt: new Date(Date.now() + 60_000).toISOString() })
  await assert.rejects(requestHttp({ baseURL, url: '/offline' }), (error) =>
    error.code === 'NETWORK_ERROR' && error.message.includes('无法连接服务'))
  assert.ok(sessionStorage.getItem('resumemate.authSession'))
})

test('Invalid timeouts are rejected instead of creating requests with no deadline', async () => {
  for (const timeoutMs of [0, -1, Infinity, NaN]) {
    await assert.rejects(requestHttp({ url: '/profile', timeoutMs }), TypeError)
  }
  assert.equal(fixture.requests.length, 0)
})
