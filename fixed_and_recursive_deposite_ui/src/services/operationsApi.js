import apiClient from './apiClient'

const serviceBaseURLs = {
  customers: import.meta.env.VITE_CUSTOMER_API_URL || 'http://localhost:8083/api/v1',
  'deposit-products': import.meta.env.VITE_PRODUCT_RATE_API_URL || 'http://localhost:8081/api/v1',
  'rate-versions': import.meta.env.VITE_PRODUCT_RATE_API_URL || 'http://localhost:8081/api/v1',
  'deposit-accounts': import.meta.env.VITE_DEPOSIT_API_URL || 'http://localhost:8082/api/v1',
  transactions: import.meta.env.VITE_TRANSACTION_API_URL || 'http://127.0.0.1:8085/api/v1',
  maturity: import.meta.env.VITE_MATURITY_API_URL || 'http://localhost:8084/api/v1',
}

function request(method, url, data, config = {}) {
  const baseURL = serviceBaseURLs[url.split('/')[1]]
  if (!baseURL) throw new Error(`No service configured for ${url}.`)
  return apiClient.request({
    method,
    url,
    data,
    ...config,
    baseURL,
    withCredentials: false,
    requiresAuth: true,
    isBusinessRequest: true,
  }).then((response) => response.data?.data ?? response.data)
}

export const operationsApi = {
  listCustomers: () => request('get', '/customers'),
  getCustomer: (code) => request('get', `/customers/${encodeURIComponent(code)}`),
  createCustomer: (payload) => request('post', '/customers', payload),
  updateCustomer: (code, payload) => request('put', `/customers/${encodeURIComponent(code)}`, payload),
  customerAction: (code, action) => request('patch', `/customers/${encodeURIComponent(code)}/${action}`),
  getEligibility: (code) => request('get', `/customers/${encodeURIComponent(code)}/eligibility`),

  listProducts: () => request('get', '/deposit-products'),
  getProduct: (code) => request('get', `/deposit-products/${encodeURIComponent(code)}`),
  createProduct: (payload) => request('post', '/deposit-products', payload),
  updateProduct: (code, payload) => request('put', `/deposit-products/${encodeURIComponent(code)}`, payload),
  productAction: (code, action) => request('patch', `/deposit-products/${encodeURIComponent(code)}/${action}`),

  listRatesByStatus: (status) => request('get', `/rate-versions/status/${encodeURIComponent(status)}`),
  listRatesByProduct: (productId) => request('get', `/rate-versions/product/${encodeURIComponent(productId)}`),
  getRate: (id) => request('get', `/rate-versions/${encodeURIComponent(id)}`),
  getApplicableRate: (params) => request('get', '/rate-versions/applicable', undefined, { params }),
  createRate: (payload) => request('post', '/rate-versions', payload),
  rateAction: (id, action) => request('patch', `/rate-versions/${encodeURIComponent(id)}/${action}`),

  listAccounts: (customerId) => request('get', '/deposit-accounts', undefined, { params: { customerId } }),
  getAccount: (id) => request('get', `/deposit-accounts/${encodeURIComponent(id)}`),
  openAccount: (payload) => request('post', '/deposit-accounts', payload),
  closeAccount: (id) => request('patch', `/deposit-accounts/${encodeURIComponent(id)}/close`),

  recordTransaction: (payload) => request('post', '/transactions', payload),
  getTransaction: (id) => request('get', `/transactions/${encodeURIComponent(id)}`),
  listAccountTransactions: (accountId) => request('get', `/transactions/account/${encodeURIComponent(accountId)}`),

  calculateMaturity: (accountId) => request('post', `/maturity/calculate/${encodeURIComponent(accountId)}`),
  listMaturityHistory: (accountId) => request('get', `/maturity/history/${encodeURIComponent(accountId)}`),
}
