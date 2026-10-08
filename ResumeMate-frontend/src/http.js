import axios from 'axios'
import { expireAuthSession, getAuthToken } from './auth.js'

const API_BASE_URL = (import.meta.env?.VITE_API_BASE_URL ?? '').replace(/\/+$/, '')
const DEFAULT_TIMEOUT_MS = 30_000

export const apiUrl = (path) => `${API_BASE_URL}${path}`

export const httpClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: DEFAULT_TIMEOUT_MS,
  adapter: ['xhr', 'http'],
  transitional: { silentJSONParsing: false },
})

httpClient.interceptors.request.use((config) => {
  const token = getAuthToken()
  if (token && !config.headers.has('Authorization')) {
    config.headers.set('Authorization', `Bearer ${token}`)
  }
  return config
})

httpClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const status = error.response?.status ?? error.status
    if (status === 401) expireAuthSession()

    let message
    let code
    if (error.code === 'ERR_BAD_RESPONSE' && (!status || (status >= 200 && status < 300))) {
      message = '服务返回的数据格式不正确，请稍后重试。'
      code = 'INVALID_RESPONSE'
    } else if (error.response) {
      message = await readErrorMessage(error.response)
      code = 'HTTP_ERROR'
    } else if (['ECONNABORTED', 'ETIMEDOUT'].includes(error.code)) {
      message = '请求超时，请稍后重试。'
      code = 'REQUEST_TIMEOUT'
    } else if (axios.isCancel(error)) {
      message = '请求已取消。'
      code = 'REQUEST_CANCELLED'
    } else {
      message = '无法连接服务，请检查网络或服务是否已启动。'
      code = 'NETWORK_ERROR'
    }
    const failure = new Error(message)
    failure.code = code
    if (status) failure.status = status
    throw failure
  },
)

async function readErrorMessage(response) {
  let payload = response.data
  if (payload instanceof Blob) {
    payload = await payload.text()
  } else if (payload instanceof ArrayBuffer || ArrayBuffer.isView(payload)) {
    payload = new TextDecoder().decode(payload)
  }
  if (typeof payload === 'string') {
    const text = payload.trim()
    try {
      payload = JSON.parse(text)
    } catch {
      return text && !text.startsWith('<')
        ? text
        : `服务返回异常响应（HTTP ${response.status}），请稍后重试。`
    }
  }
  return typeof payload?.message === 'string' && payload.message
    ? payload.message
    : `请求失败（HTTP ${response.status}），请稍后重试。`
}

export async function requestHttp(config) {
  const { timeoutMs = DEFAULT_TIMEOUT_MS, signal, ...options } = config
  if (!Number.isFinite(timeoutMs) || timeoutMs <= 0) {
    throw new TypeError('Request timeout must be a positive finite number')
  }
  const controller = new AbortController()
  const cancel = () => controller.abort(signal.reason)
  if (signal?.aborted) cancel()
  else signal?.addEventListener('abort', cancel, { once: true })

  // Keep a total deadline even when a response keeps streaming small chunks.
  let timedOut = false
  const timeoutId = setTimeout(() => {
    timedOut = true
    controller.abort()
  }, timeoutMs)
  try {
    return await httpClient.request({ ...options, timeout: timeoutMs, signal: controller.signal })
  } catch (error) {
    if (timedOut || error.code === 'REQUEST_TIMEOUT') {
      const timeout = new Error(`请求超过 ${Math.round(timeoutMs / 1000)} 秒仍未完成，请检查服务连接后重试。`)
      timeout.code = 'REQUEST_TIMEOUT'
      throw timeout
    }
    throw error
  } finally {
    clearTimeout(timeoutId)
    signal?.removeEventListener('abort', cancel)
  }
}
