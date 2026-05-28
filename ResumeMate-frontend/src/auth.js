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
