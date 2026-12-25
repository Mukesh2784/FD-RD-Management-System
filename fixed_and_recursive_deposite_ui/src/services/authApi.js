import apiClient, { getCsrfToken, refreshAccessToken } from './apiClient'

export const authApi = {
  getCsrf: getCsrfToken,
  login: (credentials) => apiClient.post('/auth/login', credentials, { requiresCsrf: true }),
  register: async (details) => {
    const payload = {
      fullName: details.fullName,
      email: details.email,
      password: details.password,
      ...(import.meta.env.DEV && details.roles ? { roles: details.roles } : {}),
    }
    const token = await getCsrfToken({ force: true })
    return apiClient.post('/auth/register', payload, { headers: { 'X-XSRF-TOKEN': token } })
  },
  refresh: refreshAccessToken,
  logout: () => apiClient.post('/auth/logout', null, { requiresAuth: true, requiresCsrf: true }),
  forgotPassword: (email) => apiClient.post('/auth/forgot-password', { email }, { requiresCsrf: true }),
  resetPassword: (payload) => apiClient.post('/auth/reset-password', payload, { requiresCsrf: true }),
  getCurrentUser: () => apiClient.get('/auth/me', { requiresAuth: true }),
}
