const AUTH_SESSION_KEY = 'resumemate.authSession'

export function getAuthSession() {
  const value = sessionStorage.getItem(AUTH_SESSION_KEY)
  if (!value) {
    return null
  }

  try {
    const session = JSON.parse(value)
    if (session.expiresAt && new Date(session.expiresAt).getTime() <= Date.now()) {
      clearAuthSession()
      return null
    }
    return session
  } catch {
    clearAuthSession()
    return null
  }
}

export function setAuthSession(session) {
  sessionStorage.setItem(AUTH_SESSION_KEY, JSON.stringify(session))
}

export function clearAuthSession() {
  sessionStorage.removeItem(AUTH_SESSION_KEY)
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

export function setRememberedLogin(username, password) {
  try {
    localStorage.setItem(REMEMBERED_LOGIN_KEY, JSON.stringify({ username, password }))
  } catch {
    /* ignore storage failures */
  }
}

export function clearRememberedLogin() {
  localStorage.removeItem(REMEMBERED_LOGIN_KEY)
}
