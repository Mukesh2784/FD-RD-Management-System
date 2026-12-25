import { Navigate } from 'react-router-dom'
import LoginPage from '../features/auth/pages/LoginPage'
import ForgotPasswordPage from '../features/auth/pages/ForgotPasswordPage'
import ResetPasswordPage from '../features/auth/pages/ResetPasswordPage'
import RegisterPage from '../features/auth/pages/RegisterPage'
import { ProtectedRoute, PublicRoute, RoleRoute } from '../components/auth/RouteGuards'
import PortalLayout from '../features/portal/components/PortalLayout'
import OverviewPage from '../features/portal/pages/OverviewPage'
import CustomersPage from '../features/portal/pages/CustomersPage'
import AccountsPage from '../features/portal/pages/AccountsPage'
import ProductsPage from '../features/portal/pages/ProductsPage'
import RatesPage from '../features/portal/pages/RatesPage'
import TransactionsPage from '../features/portal/pages/TransactionsPage'
import MaturityPage from '../features/portal/pages/MaturityPage'

export const routes = [
  {
    element: <PublicRoute />,
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/register', element: <RegisterPage /> },
      { path: '/forgot-password', element: <ForgotPasswordPage /> },
      { path: '/reset-password', element: <ResetPasswordPage /> },
    ],
  },
  {
    element: <ProtectedRoute />,
    children: [{
      path: '/dashboard',
      element: <PortalLayout />,
      children: [
        { index: true, element: <OverviewPage /> },
        { path: 'customers', element: <CustomersPage /> },
        { path: 'accounts', element: <AccountsPage /> },
        { path: 'products', element: <ProductsPage /> },
        { element: <RoleRoute allowedRoles={['RATE_MAKER', 'RATE_CHECKER', 'AUDITOR']} />, children: [{ path: 'rates', element: <RatesPage /> }] },
        { element: <RoleRoute allowedRoles={['PRODUCT_ADMIN']} />, children: [
          { path: 'transactions', element: <TransactionsPage /> },
          { path: 'maturity', element: <MaturityPage /> },
        ] },
      ],
    }],
  },
  { path: '/', element: <Navigate to="/login" replace /> },
  { path: '*', element: <Navigate to="/login" replace /> },
]

