import assert from 'node:assert/strict'
import { afterEach, beforeEach, test } from 'node:test'

class MemoryStorage {
  values = new Map()
  getItem(key) { return this.values.get(key) ?? null }
  setItem(key, value) { this.values.set(key, String(value)) }
  removeItem(key) { this.values.delete(key) }
  clear() { this.values.clear() }
}

globalThis.sessionStorage = new MemoryStorage()
globalThis.localStorage = new MemoryStorage()
globalThis.window = new EventTarget()
window.setTimeout = (callback, delay) => setTimeout(callback, delay).unref()
window.clearTimeout = clearTimeout

const auth = await import('../src/auth.js')
const workflow = await import('../src/resumeWorkflow.js')
const session = (userId) => ({ userId, token: `${userId}-token`, expiresAt: new Date(Date.now() + 60_000).toISOString() })

beforeEach(() => {
  auth.clearAuthSession()
  sessionStorage.clear()
})
afterEach(() => auth.clearAuthSession())

test('Resume, JD, template and suggestions are isolated between accounts', () => {
  auth.setAuthSession(session('alice'))
  workflow.storeResume({ name: 'Alice' })
  workflow.storeJdText('Private JD')
  workflow.storeSelectedTemplate('Template')
  workflow.storeOptimizeSuggestions([{ optimized: 'Private suggestion' }])
  auth.setAuthSession(session('bob'))

  assert.equal(workflow.getStoredResume(), null)
  assert.equal(workflow.getStoredJdText(), '')
  assert.equal(workflow.getSelectedTemplate(), '')
  assert.equal(workflow.getStoredOptimizeSuggestions(), null)

  auth.setAuthSession(session('alice'))
  assert.equal(workflow.getStoredResume().name, 'Alice')
})

test('Logged-out viewers cannot read an earlier resume draft', () => {
  auth.setAuthSession(session('alice'))
  workflow.storeResume({ name: 'Alice' })
  auth.clearAuthSession()

  assert.equal(workflow.getStoredResume(), null)
})

test('Legacy unscoped drafts are not reused by a new account', () => {
  sessionStorage.setItem(workflow.GENERATED_RESUME_KEY, JSON.stringify({ name: 'Another user' }))
  auth.setAuthSession(session('bob'))

  assert.equal(workflow.getStoredResume(), null)
})

test('Reading an expired session immediately notifies the application', () => {
  let notified = 0
  const listener = () => notified++
  window.addEventListener(auth.AUTH_EXPIRED_EVENT, listener)
  try {
    auth.setAuthSession({ ...session('alice'), expiresAt: new Date(Date.now() - 1_000).toISOString() })
    assert.equal(auth.getAuthToken(), '')
    assert.equal(notified, 1)
    auth.getAuthToken()
    assert.equal(notified, 1)
  } finally {
    window.removeEventListener(auth.AUTH_EXPIRED_EVENT, listener)
  }
})

test('Malformed expiry values cannot create an unlimited login session', () => {
  auth.setAuthSession({ ...session('alice'), expiresAt: 'invalid-date' })
  assert.equal(auth.isAuthenticated(), false)
})

test('Changing the resume or JD invalidates stale optimization suggestions', () => {
  auth.setAuthSession(session('alice'))
  workflow.storeResume({ name: 'Alice', summary: 'Original resume' })
  workflow.storeOptimizeSuggestions([{ optimized: 'Old advice' }])
  workflow.storeResume({ name: 'Alice', summary: 'Changed resume' })
  assert.equal(workflow.getStoredOptimizeSuggestions(), null)

  workflow.storeOptimizeSuggestions([{ optimized: 'Advice for the current JD' }])
  workflow.storeJdText('A different JD')
  assert.equal(workflow.getStoredOptimizeSuggestions(), null)
})
