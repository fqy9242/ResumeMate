const AUTH_SESSION_KEY = 'resumemate.authSession'
export const AUTH_EXPIRED_EVENT = 'resumemate:auth-expired'
let authExpiryTimer = null

function readStoredSession() {
  try {
    const value = sessionStorage.getItem(AUTH_SESSION_KEY)
    if (!value) return null
    return JSON.parse(value)
  } catch {
    return null
  }
}

function scheduleAuthExpiry(session) {
  if (typeof window === 'undefined') return
  if (authExpiryTimer) {
    window.clearTimeout(authExpiryTimer)
    authExpiryTimer = null
  }
  const expiresAt = new Date(session?.expiresAt || '').getTime()
  const delay = expiresAt - Date.now()
  if (!Number.isFinite(delay) || delay <= 0) return

  authExpiryTimer = window.setTimeout(() => {
    const current = readStoredSession()
    if (current?.token === session.token && current?.expiresAt === session.expiresAt) {
      if (expiresAt <= Date.now()) {
        expireAuthSession()
      } else {
        scheduleAuthExpiry(current)
      }
      return
    }
    if (current) {
      scheduleAuthExpiry(current)
    }
  }, Math.min(delay, 2_147_483_647))
}

export function getAuthSession() {
  const session = readStoredSession()
  if (!session) {
    return null
  }
  const expiresAt = new Date(session.expiresAt || '').getTime()
  if (!session.token || !session.userId || !Number.isFinite(expiresAt) || expiresAt <= Date.now()) {
    expireAuthSession()
    return null
  }
  return session
}

export function setAuthSession(session) {
  sessionStorage.setItem(AUTH_SESSION_KEY, JSON.stringify(session))
  scheduleAuthExpiry(session)
}

export function clearAuthSession() {
  sessionStorage.removeItem(AUTH_SESSION_KEY)
  if (authExpiryTimer && typeof window !== 'undefined') {
    window.clearTimeout(authExpiryTimer)
  }
  authExpiryTimer = null
}

export function expireAuthSession() {
  clearAuthSession()
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent(AUTH_EXPIRED_EVENT))
  }
}

export function getAuthToken() {
  return getAuthSession()?.token || ''
}

export function isAuthenticated() {
  return Boolean(getAuthToken())
}

const REMEMBERED_LOGIN_KEY = 'resumemate.rememberedLogin'

export function getRememberedLogin() {
  try {
    const value = localStorage.getItem(REMEMBERED_LOGIN_KEY)
    return value ? JSON.parse(value) : null
  } catch {
    return null
  }
}

export function setRememberedLogin(username) {
  try {
    localStorage.setItem(REMEMBERED_LOGIN_KEY, JSON.stringify({ username }))
  } catch {
    /* ignore storage failures */
  }
}

export function clearRememberedLogin() {
  localStorage.removeItem(REMEMBERED_LOGIN_KEY)
}

const initialSession = readStoredSession()
if (initialSession) {
  scheduleAuthExpiry(initialSession)
}
