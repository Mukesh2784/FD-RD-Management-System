import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useSelector } from 'react-redux'
import { hasAnyRole } from '../../features/portal/portalUtils'

export function ProtectedRoute({ allowedRoles }) {
  const { isAuthenticated, user } = useSelector((state) => state.auth)
  const location = useLocation()
  if (!isAuthenticated) return <Navigate to="/login" replace state={{ from: location }} />
  if (allowedRoles?.length && !allowedRoles.includes(user?.role)) {
    return <Navigate to="/login" replace />
  }
  return <Outlet />
}

export function PublicRoute() {
  const { isAuthenticated } = useSelector((state) => state.auth)
  return isAuthenticated ? <Navigate to="/dashboard" replace /> : <Outlet />
}

export function RoleRoute({ allowedRoles }) {
  const { user } = useSelector((state) => state.auth)
  return hasAnyRole(user, allowedRoles) ? <Outlet /> : <Navigate to="/dashboard" replace />
}
