export function getRoles(user) {
  const roles = Array.isArray(user?.roles) ? user.roles : user?.role ? [user.role] : []
  return [...new Set(roles.map((role) => {
    const normalized = String(role).trim().toUpperCase().replace(/^ROLE_/, '')
    return normalized === 'PRODUCT_ADMINISTRATOR' ? 'PRODUCT_ADMIN' : normalized
  }))]
}

export function hasAnyRole(user, allowedRoles) {
  const userRoles = getRoles(user)
  return allowedRoles.some((role) => userRoles.includes(role))
}

export function getDisplayName(user) {
  return user?.fullName || user?.name || user?.email || 'Customer'
}

export function getErrorMessage(error) {
  return error?.response?.data?.message || error?.message || 'The request could not be completed.'
}

export function unwrapList(result) {
  const value = result?.data?.data ?? result?.data ?? result
  if (Array.isArray(value)) return value
  if (Array.isArray(value?.content)) return value.content
  if (Array.isArray(value?.items)) return value.items
  return []
}

export function formatMoney(value, currency = 'INR') {
  const amount = Number(value)
  if (!Number.isFinite(amount)) return '—'
  return new Intl.NumberFormat('en-IN', {
    ...(currency ? { style: 'currency', currency } : {}),
    maximumFractionDigits: 2,
  }).format(amount)
}
