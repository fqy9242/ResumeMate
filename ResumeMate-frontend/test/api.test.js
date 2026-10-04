import assert from 'node:assert/strict'
import { afterEach, beforeEach, test } from 'node:test'

const storage = new Map()
globalThis.sessionStorage = {
  getItem: (key) => storage.get(key) ?? null,
  setItem: (key, value) => storage.set(key, value),
  removeItem: (key) => storage.delete(key),
}
globalThis.window = new EventTarget()
let delays = []
const resetTimers = () => {
  window.setTimeout = (callback, delay) => { delays.push(delay); return setTimeout(callback, delay).unref() }
  window.clearTimeout = clearTimeout
}
resetTimers()
const { setAuthSession, clearAuthSession, getAuthToken } = await import('../src/auth.js')
const { api } = await import('../src/api.js')
const originalFetch = globalThis.fetch

beforeEach(() => {
  resetTimers()
  delays = []
  setAuthSession({ userId: 'user-1', token: 'test-token', expiresAt: new Date(Date.now() + 60_000).toISOString() })
})
afterEach(() => { clearAuthSession(); globalThis.fetch = originalFetch })

test('Authenticated PDF preview carries the token and survives a malformed filename', async () => {
  globalThis.fetch = async (url, options) => {
    assert.equal(options.headers.Authorization, 'Bearer test-token')
    assert.equal(options.signal instanceof AbortSignal, true)
    return new Response('%PDF-test', { headers: { 'Content-Disposition': 'attachment; filename="resume.pdf"; filename*=UTF-8\'\'%ZZ' } })
  }
  const file = await api.downloadResumeDocument('resume-1')
  assert.equal(file.filename, 'resume.pdf')
  assert.equal(await file.blob.text(), '%PDF-test')
})

test('File API errors are readable and expire unauthorized sessions', async () => {
  globalThis.fetch = async () => new Response(JSON.stringify({ success: false, message: 'Login expired' }), { status: 401 })
  await assert.rejects(api.downloadResumeDocument('resume-1'), (error) => error.status === 401 && error.message === 'Login expired')
  assert.equal(getAuthToken(), '')
})

test('Upload lets the browser set the multipart boundary', async () => {
  globalThis.fetch = async (url, options) => {
    assert.equal(options.headers['Content-Type'], undefined)
    assert.equal(options.body instanceof FormData, true)
    return Response.json({ success: true, data: { id: 'resume-1' } })
  }
  assert.equal((await api.uploadResumeDocument({ file: new Blob(['resume']), name: 'Resume', position: 'Java' })).id, 'resume-1')
})

test('AI requests allow long analysis while status requests have a finite short timeout', async () => {
  globalThis.fetch = async () => Response.json({ success: true, data: {} })
  await api.analyzeJd({ rawDescription: 'Java' })
  assert.equal(delays.at(-1), 660_000)
  await api.getResumeGenerationTask('task-1')
  assert.equal(delays.at(-1), 30_000)
})

test('Stalled requests end with a retryable timeout rather than waiting forever', async () => {
  window.setTimeout = (callback) => { queueMicrotask(callback); return 1 }
  window.clearTimeout = () => {}
  globalThis.fetch = async (url, { signal }) => new Promise((resolve, reject) => {
    signal.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')), { once: true })
  })
  await assert.rejects(api.getResumeGenerationTask('task-1'), (error) => error.code === 'REQUEST_TIMEOUT')
})
