import axios from 'axios'

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1',
  timeout: 15000,
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
})

let accessToken = null
let csrfToken = null
let csrfPromise = null
let refreshPromise = null
let sessionVersion = 0
let unauthorizedHandler = null

const responseData = (response) => response.data?.data ?? response.data
export const getAccessToken = () => accessToken

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

export function clearSession() {
  sessionVersion += 1
  accessToken = null
  csrfToken = null
}

export function setAccessToken(token) {
  if (typeof token !== 'string' || !token) {
    throw new Error('The authentication service did not return an access token.')
  }
  accessToken = token
}

export function getCsrfToken({ force = false } = {}) {
  if (csrfPromise) return csrfPromise
  if (csrfToken && !force) return Promise.resolve(csrfToken)
  if (!csrfPromise) {
    const version = sessionVersion
    csrfPromise = apiClient.get('/auth/csrf').then((response) => {
      const token = responseData(response)?.token
      if (typeof token !== 'string' || !token) {
        throw new Error('The authentication service did not return a CSRF token.')
      }
      if (version !== sessionVersion) throw new Error('The session has changed. Please try again.')
      csrfToken = token
      return token
    }).finally(() => {
      csrfPromise = null
    })
  }
  return csrfPromise
}

export function refreshAccessToken() {
  if (!refreshPromise) {
    const version = sessionVersion
    refreshPromise = getCsrfToken()
      .then((token) => apiClient.post('/auth/refresh', null, { headers: { 'X-XSRF-TOKEN': token } }))
      .then((response) => {
        if (version !== sessionVersion) throw new Error('The session has changed. Please sign in again.')
        const token = responseData(response)?.accessToken
        setAccessToken(token)
        return token
      })
      .finally(() => {
        refreshPromise = null
      })
  }
  return refreshPromise
}

apiClient.interceptors.request.use(async (config) => {
  if (config.requiresAuth && refreshPromise) await refreshPromise
  if (config.requiresAuth && config._sessionVersion === undefined) config._sessionVersion = sessionVersion
  if (config.requiresAuth && accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`
  }
  if (config.requiresCsrf) {
    config.headers['X-XSRF-TOKEN'] = await getCsrfToken()
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const config = error.config
    if (error.response?.status === 401 && config?.requiresAuth && !config._retried &&
        config._sessionVersion === sessionVersion) {
      config._retried = true
      try {
        if (!accessToken || config.headers.Authorization === `Bearer ${accessToken}`) {
          await refreshAccessToken()
        }
      } catch (refreshError) {
        if (config._sessionVersion === sessionVersion) {
          clearSession()
          unauthorizedHandler?.()
        }
        return Promise.reject(refreshError)
      }
      return apiClient(config)
    }
    if (error.response?.status === 401 && config?.requiresAuth && config._retried &&
        config._sessionVersion === sessionVersion && !config.isBusinessRequest) {
      clearSession()
      unauthorizedHandler?.()
    }

    if (error.isAuthClientError) return Promise.reject(error)
    let message
    if (error.code === 'ECONNABORTED') {
      message = 'The server took too long to respond. Please try again.'
    } else if (!error.response) {
      message = import.meta.env.DEV && typeof window !== 'undefined' && window.location.origin === 'http://localhost:5173'
        ? 'Unable to reach the banking service. Restart Vite and open http://localhost:3000, or configure the backend to allow http://localhost:5173.'
        : 'Unable to reach the banking service. Check your connection and the backend CORS configuration.'
    } else if (error.response.status === 401 && config?.isBusinessRequest && config._retried) {
      message = `The banking service at ${config.baseURL} rejected the access token after refresh. Check that its JWT configuration trusts the authentication service.`
      if (error.response.data?.message) message += ` ${error.response.data.message}`
    } else {
      message = error.response.data?.message ||
        (error.response.status === 401 ? 'Your session has expired or your credentials are invalid.' :
          error.response.status === 403 ? 'You do not have permission to perform this action.' :
            'The request could not be completed.')
    }
    const normalized = new Error(message)
    normalized.status = error.response?.status
    normalized.isAuthClientError = true
    return Promise.reject(normalized)
  },
)

export default apiClient
