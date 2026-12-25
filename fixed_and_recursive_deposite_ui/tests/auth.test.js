import { after, before, beforeEach, test } from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'vite'
import { AxiosError } from 'axios'
import { configureStore } from '@reduxjs/toolkit'
import { mkdtemp, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

let server
let client
let auth
let slice
let registerSchema
let authApi
let operationsApi
let portalSchemas
let portalUtils
let cacheDir

before(async () => {
  cacheDir = await mkdtemp(join(tmpdir(), 'fd-auth-test-'))
  server = await createServer({ cacheDir, server: { middlewareMode: true }, appType: 'custom' })
  client = await server.ssrLoadModule('/src/services/apiClient.js')
  auth = await server.ssrLoadModule('/src/features/auth/authThunks.js')
  const apiModule = await server.ssrLoadModule('/src/services/authApi.js')
  authApi = apiModule.authApi
  const operationsModule = await server.ssrLoadModule('/src/services/operationsApi.js')
  operationsApi = operationsModule.operationsApi
  portalSchemas = await server.ssrLoadModule('/src/features/portal/portalSchemas.js')
  portalUtils = await server.ssrLoadModule('/src/features/portal/portalUtils.js')
  slice = await server.ssrLoadModule('/src/features/auth/authSlice.js')
  const schemaModule = await server.ssrLoadModule('/src/features/auth/schemas/registerSchema.js')
  registerSchema = schemaModule.registerSchema
})

beforeEach(() => {
  client.clearSession()
  client.setUnauthorizedHandler(null)
})

after(async () => {
  if (server) await server.close()
  if (cacheDir) await rm(cacheDir, { recursive: true, force: true, maxRetries: 5, retryDelay: 100 })
})

function reply(config, data) {
  return { data, status: 200, statusText: 'OK', headers: {}, config }
}

function unauthorized(config) {
  return new AxiosError('Unauthorized', 'ERR_BAD_REQUEST', config, null, {
    status: 401, data: {}, headers: {}, config,
  })
}

test('login and logout send the required credentials and do not dispatch passwords', async () => {
  const calls = []
  client.default.defaults.adapter = async (config) => {
    calls.push(config)
    if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-value' })
    if (config.url === '/auth/login') {
      return reply(config, { accessToken: 'access-value', user: { role: 'CUSTOMER' } })
    }
    if (config.url === '/auth/logout') return reply(config, {})
    throw new Error(`Unexpected request: ${config.url}`)
  }
  const actions = []
  const store = configureStore({
    reducer: { auth: slice.default },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(() => (next) => (action) => {
      actions.push(action)
      return next(action)
    }),
  })
  const password = 'example-password'
  const result = await store.dispatch(auth.loginUser({ email: 'customer@example.com', password }))
  assert.ok(auth.loginFulfilled.match(result))
  assert.equal(store.getState().auth.isAuthenticated, true)
  await store.dispatch(auth.logoutUser())
  assert.deepEqual(calls.map((call) => call.url), ['/auth/csrf', '/auth/login', '/auth/logout'])
  assert.ok(calls.every((call) => call.withCredentials))
  assert.ok(calls.every((call) => call.baseURL === 'http://localhost:8080/api/v1'))
  assert.equal(calls[1].headers.get('X-XSRF-TOKEN'), 'csrf-value')
  assert.deepEqual(JSON.parse(calls[1].data), { email: 'customer@example.com', password })
  assert.equal(calls[2].headers.get('Authorization'), 'Bearer access-value')
  assert.equal(calls[2].headers.get('X-XSRF-TOKEN'), 'csrf-value')
  assert.equal(store.getState().auth.isAuthenticated, false)
  assert.ok(!JSON.stringify(actions).includes(password))
})

test('concurrent and delayed 401 responses share one refresh and retry with the new token', async () => {
  let refreshes = 0
  let oldRequests = 0
  client.setAccessToken('old-access')
  client.default.defaults.adapter = async (config) => {
    if (config.url === '/auth/csrf') return reply(config, { data: { token: 'csrf-value' } })
    if (config.url === '/auth/refresh') {
      refreshes += 1
      assert.equal(config.headers.get('X-XSRF-TOKEN'), 'csrf-value')
      await new Promise((resolve) => setTimeout(resolve, 20))
      return reply(config, { data: { accessToken: 'new-access' } })
    }
    if (config.url === '/auth/me') {
      if (config.headers.get('Authorization') === 'Bearer old-access') {
        oldRequests += 1
        if (oldRequests === 3) await new Promise((resolve) => setTimeout(resolve, 60))
        throw unauthorized(config)
      }
      assert.equal(config.headers.get('Authorization'), 'Bearer new-access')
      return reply(config, { id: 1 })
    }
    throw new Error(`Unexpected request: ${config.url}`)
  }
  const responses = await Promise.all(Array.from({ length: 3 }, () =>
    client.default.get('/auth/me', { requiresAuth: true })))
  assert.equal(responses.length, 3)
  assert.equal(refreshes, 1)
})

test('OTP reset secrets are sent to the API but not Redux actions', async () => {
  const actions = []
  let body
  client.default.defaults.adapter = async (config) => {
    if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-value' })
    assert.equal(config.url, '/auth/reset-password')
    body = JSON.parse(config.data)
    return reply(config, {})
  }
  const store = configureStore({
    reducer: { auth: slice.default },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(() => (next) => (action) => {
      actions.push(action)
      return next(action)
    }),
  })
  const result = await store.dispatch(auth.resetPassword({ challengeId: 'challenge-secret', otp: 'otp-secret', newPassword: 'new-secret' }))
  assert.ok(auth.resetFulfilled.match(result))
  assert.deepEqual(body, { challengeId: 'challenge-secret', otp: 'otp-secret', newPassword: 'new-secret' })
  assert.ok(!JSON.stringify(actions).includes('secret'))
})

test('failed refresh clears the session and surfaces the error', async () => {
  let expired = 0
  client.setUnauthorizedHandler(() => { expired += 1 })
  client.setAccessToken('expired')
  client.default.defaults.adapter = async (config) => {
    if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-value' })
    throw unauthorized(config)
  }
  await assert.rejects(client.default.get('/auth/me', { requiresAuth: true }), { status: 401 })
  assert.equal(expired, 1)
})

test('login and registration do not submit when the CSRF request fails', async () => {
  const calls = []
  client.default.defaults.adapter = async (config) => {
    calls.push(config.url)
    throw new AxiosError('Forbidden', 'ERR_BAD_REQUEST', config, null, {
      status: 403, data: { message: 'CSRF request rejected.' }, headers: {}, config,
    })
  }
  const store = configureStore({ reducer: { auth: slice.default } })
  const login = await store.dispatch(auth.loginUser({ email: 'customer@example.com', password: 'Password1!' }))
  const registration = await store.dispatch(auth.registerUser({
    fullName: 'Customer', email: 'customer@example.com', password: 'Password1!',
  }))
  assert.ok(auth.loginRejected.match(login))
  assert.ok(auth.registerRejected.match(registration))
  assert.deepEqual(calls, ['/auth/csrf', '/auth/csrf'])
  assert.equal(store.getState().auth.error, 'CSRF request rejected.')
})

test('password recovery uses one CSRF token for both local OTP requests without a bearer header', async () => {
  const calls = []
  client.setAccessToken('existing-access-token')
  client.default.defaults.adapter = async (config) => {
    calls.push(config)
    if (config.url === '/auth/csrf') return reply(config, { data: { token: 'csrf-value' } })
    return reply(config, {})
  }
  await authApi.forgotPassword('customer@example.com')
  await authApi.resetPassword({ challengeId: 'challenge-id', otp: '123456', newPassword: 'Password1!' })
  assert.deepEqual(calls.map((call) => [call.method, call.url]), [
    ['get', '/auth/csrf'],
    ['post', '/auth/forgot-password'],
    ['post', '/auth/reset-password'],
  ])
  assert.deepEqual(JSON.parse(calls[1].data), { email: 'customer@example.com' })
  assert.deepEqual(JSON.parse(calls[2].data), { challengeId: 'challenge-id', otp: '123456', newPassword: 'Password1!' })
  for (const call of calls.slice(1)) {
    assert.equal(call.headers.get('Authorization'), undefined)
    assert.equal(call.headers.get('X-XSRF-TOKEN'), 'csrf-value')
    assert.equal(call.withCredentials, true)
  }
})

test('forgot password keeps OTP and challenge out of Redux actions and state', async () => {
  const actions = []
  client.default.defaults.adapter = async (config) => {
    if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-value' })
    return reply(config, { data: { challengeId: 'challenge-secret', otp: 'otp-secret', expiresAt: '2027-01-01T00:00:00Z' } })
  }
  const store = configureStore({
    reducer: { auth: slice.default },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(() => (next) => (action) => {
      actions.push(action)
      return next(action)
    }),
  })
  const result = await store.dispatch(auth.forgotPassword('customer@example.com'))
  assert.equal(result.ok, true)
  assert.equal(result.challenge.otp, 'otp-secret')
  assert.ok(!JSON.stringify(actions).includes('secret'))
  assert.ok(!JSON.stringify(store.getState()).includes('secret'))
})

test('password recovery uses the relocated auth service and stops if CSRF fails', async () => {
  const calls = []
  client.default.defaults.adapter = async (config) => {
    calls.push(config)
    throw new AxiosError('Forbidden', 'ERR_BAD_REQUEST', config, null, {
      status: 403, data: { message: 'CSRF request rejected.' }, headers: {}, config,
    })
  }
  await assert.rejects(authApi.forgotPassword('customer@example.com'), /CSRF request rejected/)
  await assert.rejects(authApi.resetPassword({ challengeId: 'x', otp: '1', newPassword: 'Password1!' }), /CSRF request rejected/)
  assert.deepEqual(calls.map((call) => call.url), ['/auth/csrf', '/auth/csrf'])
  assert.ok(calls.every((call) => call.baseURL === 'http://localhost:8080/api/v1'))
})

test('network errors on the old Vite origin explain the local CORS fix', async () => {
  const previousWindow = globalThis.window
  globalThis.window = { location: { origin: 'http://localhost:5173' } }
  try {
    client.default.defaults.adapter = async (config) => {
      throw new AxiosError('Network Error', 'ERR_NETWORK', config)
    }
    await assert.rejects(client.default.get('/auth/csrf'), /localhost:3000/)
  } finally {
    if (previousWindow === undefined) delete globalThis.window
    else globalThis.window = previousWindow
  }
})

test('registration sends the CSRF token and required fields without dispatching the password', async () => {
  const calls = []
  let csrfRequests = 0
  client.default.defaults.adapter = async (config) => {
    calls.push(config)
    if (config.url === '/auth/csrf') {
      csrfRequests += 1
      return reply(config, { data: { token: `csrf-value-${csrfRequests}` } })
    }
    if (config.url === '/auth/register') return { ...reply(config, {}), status: 201 }
    throw new Error(`Unexpected request: ${config.url}`)
  }
  const actions = []
  const store = configureStore({
    reducer: { auth: slice.default },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(() => (next) => (action) => {
      actions.push(action)
      return next(action)
    }),
  })
  const details = { fullName: 'Demo Customer', email: 'customer@example.com', password: 'StrongPass1!' }
  await client.getCsrfToken()
  client.setAccessToken('existing-access-token')
  const result = await store.dispatch(auth.registerUser(details))
  assert.ok(auth.registerFulfilled.match(result))
  assert.deepEqual(calls.map((call) => call.url), ['/auth/csrf', '/auth/csrf', '/auth/register'])
  assert.ok(calls.every((call) => call.withCredentials))
  assert.equal(calls[2].headers.get('X-XSRF-TOKEN'), 'csrf-value-2')
  assert.equal(calls[2].headers.get('Authorization'), undefined)
  assert.equal(calls[2].headers.get('Content-Type'), 'application/json')
  assert.deepEqual(JSON.parse(calls[2].data), details)
  assert.ok(!JSON.stringify(actions).includes(details.password))
  assert.equal(store.getState().auth.isAuthenticated, false)
})

test('registration failures surface the backend error without authenticating', async () => {
  client.default.defaults.adapter = async (config) => {
    if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-value' })
    throw new AxiosError('Conflict', 'ERR_BAD_REQUEST', config, null, {
      status: 409, data: { message: 'Email is already registered.' }, headers: {}, config,
    })
  }
  const store = configureStore({ reducer: { auth: slice.default } })
  const result = await store.dispatch(auth.registerUser({
    fullName: 'Demo Customer', email: 'customer@example.com', password: 'StrongPass1!',
  }))
  assert.ok(auth.registerRejected.match(result))
  assert.equal(store.getState().auth.error, 'Email is already registered.')
  assert.equal(store.getState().auth.isAuthenticated, false)
  assert.equal(store.getState().auth.loading, false)
})

test('local registration sends selected role arrays with CSRF and without storing credentials or authenticating', async () => {
  const roleSelections = [
    ['CUSTOMER'], ['ADMIN'], ['DEPOSIT_STAFF'], ['DEPOSIT_CHECKER'], ['PRODUCT_ADMINISTRATOR'],
    ['RATE_ADMIN'], ['RATE_MAKER'], ['RATE_CHECKER'], ['AUDITOR'],
    ['PRODUCT_ADMINISTRATOR', 'RATE_MAKER', 'RATE_CHECKER', 'AUDITOR'],
  ]
  const actions = []
  const calls = []
  const store = configureStore({
    reducer: { auth: slice.default },
    middleware: (getDefaultMiddleware) => getDefaultMiddleware().concat(() => (next) => (action) => {
      actions.push(action)
      return next(action)
    }),
  })
  client.default.defaults.adapter = async (config) => {
    calls.push(config)
    if (config.url === '/auth/csrf') return reply(config, { token: 'role-csrf-token' })
    assert.equal(config.url, '/auth/register')
    assert.equal(config.headers.get('X-XSRF-TOKEN'), 'role-csrf-token')
    assert.equal(config.headers.get('Authorization'), undefined)
    assert.equal(config.withCredentials, true)
    return { ...reply(config, {}), status: 201 }
  }
  client.setAccessToken('existing-access-token')
  for (const roles of roleSelections) {
    const details = { fullName: 'Test User', email: 'test@example.com', password: 'LocalTest1!', roles }
    const result = await store.dispatch(auth.registerUser(details))
    assert.ok(auth.registerFulfilled.match(result))
    assert.deepEqual(JSON.parse(calls.at(-1).data), details)
    assert.equal(store.getState().auth.isAuthenticated, false)
  }
  assert.ok(!JSON.stringify(actions).includes('LocalTest1!'))
  assert.ok(!JSON.stringify(store.getState()).includes('LocalTest1!'))
})

test('production registration omits all role and confirmation fields even if a caller supplies them', async () => {
  const productionServer = await createServer({
    cacheDir: join(cacheDir, 'production'),
    define: { 'import.meta.env.DEV': false },
    server: { middlewareMode: true, hmr: false },
    appType: 'custom',
  })
  try {
    const productionClient = await productionServer.ssrLoadModule('/src/services/apiClient.js')
    const productionApi = await productionServer.ssrLoadModule('/src/services/authApi.js')
    let submitted
    productionClient.default.defaults.adapter = async (config) => {
      if (config.url === '/auth/csrf') return reply(config, { token: 'production-csrf-token' })
      assert.equal(config.url, '/auth/register')
      assert.equal(config.headers.get('X-XSRF-TOKEN'), 'production-csrf-token')
      submitted = JSON.parse(config.data)
      return { ...reply(config, {}), status: 201 }
    }
    await productionApi.authApi.register({
      fullName: 'Test User', email: 'test@example.com', password: 'LocalTest1!',
      role: 'ADMIN', confirmPassword: 'LocalTest1!', roles: ['PRODUCT_ADMINISTRATOR', 'RATE_MAKER', 'ADMIN'],
    })
    assert.deepEqual(submitted, { fullName: 'Test User', email: 'test@example.com', password: 'LocalTest1!' })
  } finally {
    await productionServer.close()
  }
})

test('registration accepts multiple test-account roles and rejects empty, scalar and unknown selections', () => {
  const valid = { fullName: 'Test User', email: 'test@example.com', password: 'LocalTest1!', confirmPassword: 'LocalTest1!' }
  assert.deepEqual(registerSchema.safeParse(valid).data.roles, ['CUSTOMER'])
  for (const role of ['CUSTOMER', 'ADMIN', 'DEPOSIT_STAFF', 'DEPOSIT_CHECKER', 'PRODUCT_ADMINISTRATOR', 'RATE_ADMIN', 'RATE_MAKER', 'RATE_CHECKER', 'AUDITOR']) {
    assert.deepEqual(registerSchema.safeParse({ ...valid, roles: [role] }).data.roles, [role])
  }
  const roles = ['PRODUCT_ADMINISTRATOR', 'RATE_ADMIN', 'DEPOSIT_STAFF', 'DEPOSIT_CHECKER']
  assert.deepEqual(registerSchema.safeParse({ ...valid, roles }).data.roles, roles)
  for (const invalid of [[], 'PRODUCT_ADMINISTRATOR', ['PRODUCT_ADMINISTRATOR', 'ALL_ROLES'], ['PRODUCT_ADMIN']]) {
    assert.equal(registerSchema.safeParse({ ...valid, roles: invalid }).success, false)
  }
})

test('registration validates name, email, password policy and matching confirmation', () => {
  const valid = { fullName: ' Customer ', email: 'customer@example.com', password: 'StrongPass1!', confirmPassword: 'StrongPass1!' }
  assert.equal(registerSchema.safeParse(valid).data.fullName, 'Customer')
  for (const invalid of [
    { fullName: ' ' },
    { email: 'invalid' },
    { password: 'Aa1!', confirmPassword: 'Aa1!' },
    { password: 'lowercase1!', confirmPassword: 'lowercase1!' },
    { password: 'UPPERCASE1!', confirmPassword: 'UPPERCASE1!' },
    { password: 'NoNumbers!', confirmPassword: 'NoNumbers!' },
    { password: 'NoSpecial1', confirmPassword: 'NoSpecial1' },
    { confirmPassword: 'Different1!' },
  ]) {
    assert.equal(registerSchema.safeParse({ ...valid, ...invalid }).success, false)
  }
})

test('product administrator aliases enable admin controls without granting them to unrelated roles', () => {
  for (const role of ['PRODUCT_ADMIN', 'ROLE_PRODUCT_ADMIN', 'PRODUCT_ADMINISTRATOR', 'ROLE_PRODUCT_ADMINISTRATOR', ' role_product_administrator ']) {
    for (const user of [{ role }, { roles: [role, 'ROLE_RATE_MAKER'] }]) {
      assert.equal(portalUtils.hasAnyRole(user, ['PRODUCT_ADMIN']), true)
    }
  }
  assert.deepEqual(portalUtils.getRoles({ roles: ['ROLE_PRODUCT_ADMINISTRATOR', 'PRODUCT_ADMIN'] }), ['PRODUCT_ADMIN'])
  for (const user of [null, {}, { roles: ['CUSTOMER'] }, { roles: ['RATE_MAKER', 'RATE_CHECKER'] }, { roles: ['AUDITOR'] }, { roles: ['PRODUCT_ADMINISTRATOR_READ_ONLY'] }]) {
    assert.equal(portalUtils.hasAnyRole(user, ['PRODUCT_ADMIN']), false)
  }
})

test('all portal API requests use their service ports and in-memory bearer token without cookies', async () => {
  const calls = []
  client.setAccessToken('portal-access-token')
  client.default.defaults.adapter = async (config) => {
    calls.push(config)
    return reply(config, { data: [] })
  }
  await Promise.all([
    operationsApi.listCustomers(),
    operationsApi.getCustomer('C-100'),
    operationsApi.createCustomer({ customerCode: 'C-100' }),
    operationsApi.updateCustomer('C-100', { customerCode: 'C-100' }),
    operationsApi.customerAction('C-100', 'verify-kyc'),
    operationsApi.getEligibility('C-100'),
    operationsApi.listProducts(),
    operationsApi.getProduct('FD-01'),
    operationsApi.createProduct({ productCode: 'FD-01' }),
    operationsApi.updateProduct('FD-01', { productCode: 'FD-01' }),
    operationsApi.productAction('FD-01', 'activate'),
    operationsApi.listRatesByStatus('DRAFT'),
    operationsApi.listRatesByProduct(1),
    operationsApi.getRate(1),
    operationsApi.getApplicableRate({ productCode: 'FD-01' }),
    operationsApi.createRate({ productCode: 'FD-01' }),
    operationsApi.rateAction(1, 'submit'),
    operationsApi.listAccounts('C-100'),
    operationsApi.getAccount(1),
    operationsApi.openAccount({ customerId: 'C-100' }),
    operationsApi.closeAccount(1),
    operationsApi.recordTransaction({ accountId: 1 }),
    operationsApi.getTransaction(1),
    operationsApi.listAccountTransactions(1),
    operationsApi.calculateMaturity(1),
    operationsApi.listMaturityHistory(1),
  ])
  assert.equal(calls.length, 26)
  const expectedServices = {
    customers: 'http://localhost:8083/api/v1',
    'deposit-products': 'http://localhost:8081/api/v1',
    'rate-versions': 'http://localhost:8081/api/v1',
    'deposit-accounts': 'http://localhost:8082/api/v1',
    transactions: 'http://127.0.0.1:8085/api/v1',
    maturity: 'http://localhost:8084/api/v1',
  }
  for (const call of calls) {
    assert.equal(call.baseURL, expectedServices[call.url.split('/')[1]])
    assert.equal(call.withCredentials, false)
    assert.equal(call.headers.get('X-XSRF-TOKEN'), undefined)
    if (['get', 'patch'].includes(call.method) || call.url.startsWith('/maturity/')) assert.equal(call.data, undefined)
  }
  assert.deepEqual(calls.find((call) => call.url === '/deposit-accounts' && call.method === 'get').params, { customerId: 'C-100' })
  assert.ok(calls.every((call) => call.headers.get('Authorization') === 'Bearer portal-access-token'))
  assert.deepEqual(calls.map((call) => `${call.method.toUpperCase()} ${call.url}`), [
    'GET /customers',
    'GET /customers/C-100',
    'POST /customers',
    'PUT /customers/C-100',
    'PATCH /customers/C-100/verify-kyc',
    'GET /customers/C-100/eligibility',
    'GET /deposit-products',
    'GET /deposit-products/FD-01',
    'POST /deposit-products',
    'PUT /deposit-products/FD-01',
    'PATCH /deposit-products/FD-01/activate',
    'GET /rate-versions/status/DRAFT',
    'GET /rate-versions/product/1',
    'GET /rate-versions/1',
    'GET /rate-versions/applicable',
    'POST /rate-versions',
    'PATCH /rate-versions/1/submit',
    'GET /deposit-accounts',
    'GET /deposit-accounts/1',
    'POST /deposit-accounts',
    'PATCH /deposit-accounts/1/close',
    'POST /transactions',
    'GET /transactions/1',
    'GET /transactions/account/1',
    'POST /maturity/calculate/1',
    'GET /maturity/history/1',
  ])
})

test('a business API 401 refreshes on auth port 8080 and retries on the original service', async () => {
  const calls = []
  client.setAccessToken('expired')
  client.default.defaults.adapter = async (config) => {
    calls.push([config.baseURL, config.url])
    if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-token' })
    if (config.url === '/auth/refresh') {
      assert.equal(config.withCredentials, true)
      return reply(config, { accessToken: 'renewed' })
    }
    if (config.headers.get('Authorization') === 'Bearer expired') throw unauthorized(config)
    assert.equal(config.headers.get('Authorization'), 'Bearer renewed')
    return reply(config, [])
  }
  await operationsApi.listAccountTransactions(123)
  assert.deepEqual(calls, [
    ['http://127.0.0.1:8085/api/v1', '/transactions/account/123'],
    ['http://localhost:8080/api/v1', '/auth/csrf'],
    ['http://localhost:8080/api/v1', '/auth/refresh'],
    ['http://127.0.0.1:8085/api/v1', '/transactions/account/123'],
  ])
})

test('a service rejecting both login and refreshed tokens does not undo a successful wrapped login', async () => {
  const calls = []
  const productTokens = []
  const store = configureStore({ reducer: { auth: slice.default } })
  let signOuts = 0
  client.setUnauthorizedHandler(() => {
    signOuts += 1
    store.dispatch(slice.clearLocalAuth())
  })
  client.default.defaults.adapter = async (config) => {
    calls.push(config.url)
    if (config.url === '/auth/csrf') return reply(config, { data: { token: 'csrf-token' } })
    if (config.url === '/auth/login') {
      return reply(config, { success: true, data: { accessToken: 'login-token', user: { role: 'CUSTOMER' } } })
    }
    if (config.url === '/auth/refresh') return reply(config, { data: { accessToken: 'refreshed-token' } })
    if (config.url === '/deposit-products') {
      productTokens.push(config.headers.get('Authorization'))
      throw unauthorized(config)
    }
    throw new Error(`Unexpected request: ${config.url}`)
  }
  await store.dispatch(auth.loginUser({ email: 'customer@example.com', password: 'Password1!' }))
  await assert.rejects(operationsApi.listProducts(), (error) => {
    assert.equal(error.status, 401)
    assert.match(error.message, /localhost:8081/)
    assert.match(error.message, /JWT configuration/)
    assert.ok(!error.message.includes('refreshed-token'))
    return true
  })
  assert.deepEqual(calls, ['/auth/csrf', '/auth/login', '/deposit-products', '/auth/refresh', '/deposit-products'])
  assert.deepEqual(productTokens, ['Bearer login-token', 'Bearer refreshed-token'])
  assert.equal(signOuts, 0)
  assert.equal(store.getState().auth.isAuthenticated, true)
  assert.equal(client.getAccessToken(), 'refreshed-token')
})

test('permission, server and network failures on a business retry do not clear a refreshed session', async () => {
  let signOuts = 0
  client.setUnauthorizedHandler(() => { signOuts += 1 })
  for (const status of [403, 500, undefined]) {
    client.clearSession()
    client.setAccessToken('old-token')
    let attempts = 0
    client.default.defaults.adapter = async (config) => {
      if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-token' })
      if (config.url === '/auth/refresh') return reply(config, { accessToken: 'refreshed-token' })
      attempts += 1
      if (attempts === 1) throw unauthorized(config)
      throw new AxiosError('Request failed', status ? 'ERR_BAD_RESPONSE' : 'ERR_NETWORK', config, null,
        status ? { status, data: { message: `Service error ${status}` }, headers: {}, config } : undefined)
    }
    await assert.rejects(operationsApi.listProducts(), (error) => {
      assert.equal(error.status, status)
      if (status) assert.equal(error.message, `Service error ${status}`)
      else assert.match(error.message, /Unable to reach/)
      return true
    })
    assert.equal(attempts, 2)
    assert.equal(signOuts, 0)
    assert.equal(client.getAccessToken(), 'refreshed-token')
  }
})

test('the auth service rejecting a refreshed token still signs out exactly once', async () => {
  client.setAccessToken('old-token')
  let signOuts = 0
  client.setUnauthorizedHandler(() => { signOuts += 1 })
  client.default.defaults.adapter = async (config) => {
    if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-token' })
    if (config.url === '/auth/refresh') return reply(config, { accessToken: 'refreshed-token' })
    throw unauthorized(config)
  }
  await assert.rejects(authApi.getCurrentUser(), { status: 401 })
  assert.equal(signOuts, 1)
  assert.equal(client.getAccessToken(), null)
})

test('failed refresh during a business request still clears the session without retrying the business API', async () => {
  client.setAccessToken('old-token')
  let signOuts = 0
  let attempts = 0
  client.setUnauthorizedHandler(() => { signOuts += 1 })
  client.default.defaults.adapter = async (config) => {
    if (config.url === '/auth/csrf') return reply(config, { token: 'csrf-token' })
    if (config.url === '/deposit-products') attempts += 1
    throw unauthorized(config)
  }
  await assert.rejects(operationsApi.listProducts(), { status: 401 })
  assert.equal(attempts, 1)
  assert.equal(signOuts, 1)
  assert.equal(client.getAccessToken(), null)
})

test('business validation, permission, missing-record and conflict errors preserve the service message', async () => {
  for (const status of [400, 403, 404, 409]) {
    let requests = 0
    client.default.defaults.adapter = async (config) => {
      requests += 1
      throw new AxiosError('Request failed', 'ERR_BAD_REQUEST', config, null, {
        status, data: { timestamp: '2026-12-24T11:30:00', status, error: 'Error', message: `Service error ${status}`, path: config.url },
        headers: {}, config,
      })
    }
    await assert.rejects(operationsApi.getTransaction(1), { status, message: `Service error ${status}` })
    assert.equal(requests, 1)
  }
})

test('portal customer and product forms enforce request constraints', () => {
  const customer = { customerCode: 'C001', fullName: 'Demo Customer', email: 'demo@example.com', mobileNumber: '9876543210', dateOfBirth: '1995-01-15' }
  assert.equal(portalSchemas.customerSchema.safeParse(customer).success, true)
  assert.equal(portalSchemas.customerSchema.safeParse({ ...customer, mobileNumber: '123' }).success, false)
  assert.equal(portalSchemas.customerSchema.safeParse({ ...customer, dateOfBirth: '2999-01-01' }).success, false)
  const product = { productCode: 'FD001', productName: 'Regular FD', productType: 'FD', minDepositAmount: '1000', maxDepositAmount: '1000', minTenureMonths: '3', maxTenureMonths: '12' }
  assert.equal(portalSchemas.productSchema.safeParse(product).success, true)
  assert.equal(portalSchemas.productSchema.safeParse({ ...product, maxDepositAmount: '999' }).success, false)
  assert.equal(portalSchemas.productSchema.safeParse({ ...product, maxTenureMonths: '2' }).success, false)
  assert.equal(portalSchemas.productSchema.safeParse({ ...product, minTenureMonths: '1.5' }).success, false)
})

test('rate forms validate currency, ranges and effective dates', () => {
  const rate = { productCode: 'FD001', customerSegment: 'RETAIL', currency: 'usd', minTenureMonths: '12', maxTenureMonths: '24', minAmount: '1000', maxAmount: '100000', annualInterestRate: '5.25', effectiveFrom: '2027-01-01', effectiveTo: '' }
  assert.equal(portalSchemas.rateSchema.safeParse(rate).data.currency, 'USD')
  for (const invalid of [{ currency: 'US' }, { maxAmount: '999' }, { maxTenureMonths: '11' }, { effectiveTo: '2026-12-31' }]) {
    assert.equal(portalSchemas.rateSchema.safeParse({ ...rate, ...invalid }).success, false)
  }
})

test('deposit account forms require customer/product codes and valid amounts, currency and tenure', () => {
  const account = { customerId: 'C001', productCode: 'FD001', customerSegment: 'GENERAL', currency: 'inr', amount: '50000', tenureMonths: '12', openingDate: '2026-12-20' }
  const result = portalSchemas.accountSchema.safeParse(account)
  assert.equal(result.data.currency, 'INR')
  assert.equal(result.data.amount, 50000)
  for (const invalid of [{ customerId: ' ' }, { productCode: '' }, { amount: '0' }, { tenureMonths: '1.5' }, { currency: 'RUPEES' }]) {
    assert.equal(portalSchemas.accountSchema.safeParse({ ...account, ...invalid }).success, false)
  }
})

test('transaction forms require RD installments and exclude installments from FD funding', () => {
  const transaction = { accountId: '123', referenceCode: 'PAY-2026-001', type: 'FD_FUNDING', amount: '50000', installmentNumber: '' }
  assert.equal(portalSchemas.transactionSchema.safeParse(transaction).data.amount, 50000)
  assert.equal(portalSchemas.transactionSchema.safeParse({ ...transaction, installmentNumber: '1' }).success, false)
  assert.equal(portalSchemas.transactionSchema.safeParse({ ...transaction, type: 'RD_INSTALLMENT' }).success, false)
  assert.equal(portalSchemas.transactionSchema.safeParse({ ...transaction, type: 'RD_INSTALLMENT', installmentNumber: '1' }).success, true)
  assert.equal(portalSchemas.transactionSchema.safeParse({ ...transaction, type: 'RD_INSTALLMENT', installmentNumber: '1.5' }).success, false)
})
