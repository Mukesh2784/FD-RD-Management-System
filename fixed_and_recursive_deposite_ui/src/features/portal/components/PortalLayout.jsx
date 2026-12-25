import { useState } from 'react'
import { Link as RouterLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useDispatch, useSelector } from 'react-redux'
import {
  AppBar, Avatar, Box, Chip, Divider, Drawer, IconButton, List, ListItemButton,
  ListItemIcon, ListItemText, Menu, MenuItem, Toolbar, Tooltip, Typography, useMediaQuery,
} from '@mui/material'
import AccountBalanceRoundedIcon from '@mui/icons-material/AccountBalanceRounded'
import AccountBalanceWalletOutlinedIcon from '@mui/icons-material/AccountBalanceWalletOutlined'
import AssessmentOutlinedIcon from '@mui/icons-material/AssessmentOutlined'
import ChevronLeftRoundedIcon from '@mui/icons-material/ChevronLeftRounded'
import GroupsOutlinedIcon from '@mui/icons-material/GroupsOutlined'
import MenuRoundedIcon from '@mui/icons-material/MenuRounded'
import PaymentsOutlinedIcon from '@mui/icons-material/PaymentsOutlined'
import PercentOutlinedIcon from '@mui/icons-material/PercentOutlined'
import SpaceDashboardOutlinedIcon from '@mui/icons-material/SpaceDashboardOutlined'
import StorefrontOutlinedIcon from '@mui/icons-material/StorefrontOutlined'
import { useTheme } from '@mui/material/styles'
import { useSnackbar } from 'notistack'
import LogoutDialog from '../../../components/auth/LogoutDialog'
import { logoutUser } from '../../auth/authThunks'
import { getDisplayName, getRoles, hasAnyRole } from '../portalUtils'

const drawerWidth = 256

const navigation = [
  { label: 'Dashboard', path: '/dashboard', icon: SpaceDashboardOutlinedIcon, roles: [] },
  { label: 'Customer Records', path: '/dashboard/customers', icon: GroupsOutlinedIcon, roles: [] },
  { label: 'Deposit Accounts', path: '/dashboard/accounts', icon: AccountBalanceWalletOutlinedIcon, roles: [] },
  { label: 'Deposit Products', path: '/dashboard/products', icon: StorefrontOutlinedIcon, roles: [] },
  { label: 'Rate Management', path: '/dashboard/rates', icon: PercentOutlinedIcon, roles: ['RATE_MAKER', 'RATE_CHECKER', 'AUDITOR'] },
  { label: 'Transactions', path: '/dashboard/transactions', icon: PaymentsOutlinedIcon, roles: ['PRODUCT_ADMIN'] },
  { label: 'Maturity', path: '/dashboard/maturity', icon: AssessmentOutlinedIcon, roles: ['PRODUCT_ADMIN'] },
]

export default function PortalLayout() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const location = useLocation()
  const theme = useTheme()
  const mobile = useMediaQuery(theme.breakpoints.down('md'))
  const { enqueueSnackbar } = useSnackbar()
  const { user, loading } = useSelector((state) => state.auth)
  const [mobileOpen, setMobileOpen] = useState(false)
  const [profileAnchor, setProfileAnchor] = useState(null)
  const [logoutOpen, setLogoutOpen] = useState(false)
  const roles = getRoles(user)
  const visibleNavigation = navigation.filter((entry) => !entry.roles.length || hasAnyRole(user, entry.roles))
  const currentPage = navigation.find((entry) => entry.path === location.pathname)?.label || 'Dashboard'

  const handleLogout = async () => {
    const result = await dispatch(logoutUser())
    if (logoutUser.rejected.match(result)) {
      enqueueSnackbar('Signed out locally. The server could not confirm session revocation.', { variant: 'warning' })
    }
    setLogoutOpen(false)
    navigate('/login', { replace: true })
  }

  const drawer = (
    <Box sx={{ height: '100%', display: 'flex', flexDirection: 'column', bgcolor: '#082D54', color: '#FFFFFF' }}>
      <Toolbar sx={{ gap: 1.5, minHeight: '72px !important', px: 2.5 }}>
        <Box sx={{ display: 'grid', placeItems: 'center', width: 38, height: 38, borderRadius: 2, bgcolor: 'rgba(255,255,255,0.12)' }}>
          <AccountBalanceRoundedIcon />
        </Box>
        <Box>
          <Typography sx={{ fontWeight: 800, lineHeight: 1.1 }}>FD & RD</Typography>
          <Typography variant="caption" sx={{ color: 'rgba(255,255,255,0.67)' }}>Management Portal</Typography>
        </Box>
        {mobile && <IconButton aria-label="Close navigation" onClick={() => setMobileOpen(false)} sx={{ color: 'white', ml: 'auto' }}><ChevronLeftRoundedIcon /></IconButton>}
      </Toolbar>
      <Divider sx={{ borderColor: 'rgba(255,255,255,0.12)' }} />
      <Typography variant="overline" sx={{ px: 2.5, pt: 2.5, pb: 1, color: 'rgba(255,255,255,0.56)', letterSpacing: 1.1 }}>
        WORKSPACE
      </Typography>
      <List sx={{ px: 1.25, py: 0 }}>
        {visibleNavigation.map((entry) => {
          const Icon = entry.icon
          const selected = entry.path === '/dashboard'
            ? location.pathname === entry.path
            : location.pathname.startsWith(entry.path)
          return (
            <ListItemButton
              key={entry.path}
              component={RouterLink}
              to={entry.path}
              selected={selected}
              onClick={() => setMobileOpen(false)}
              sx={{
                minHeight: 46,
                mb: 0.5,
                borderRadius: 2,
                color: selected ? '#FFFFFF' : 'rgba(255,255,255,0.73)',
                '&.Mui-selected': { bgcolor: 'rgba(255,255,255,0.14)' },
                '&.Mui-selected:hover, &:hover': { bgcolor: 'rgba(255,255,255,0.1)' },
              }}
            >
              <ListItemIcon sx={{ color: 'inherit', minWidth: 38 }}><Icon fontSize="small" /></ListItemIcon>
              <ListItemText primary={entry.label} slotProps={{ primary: { sx: { fontSize: 13.5, fontWeight: selected ? 700 : 500 } } }} />
            </ListItemButton>
          )
        })}
      </List>
      <Box sx={{ mt: 'auto', p: 2 }}>
        <Box sx={{ p: 1.5, borderRadius: 2, bgcolor: 'rgba(255,255,255,0.08)' }}>
          <Typography variant="caption" sx={{ display: 'block', color: 'rgba(255,255,255,0.62)', mb: 0.5 }}>SECURE SESSION</Typography>
          <Typography variant="caption" sx={{ color: '#FFFFFF' }}>Your access is protected by your account role.</Typography>
        </Box>
      </Box>
    </Box>
  )

  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default' }}>
      <AppBar
        position="fixed"
        color="inherit"
        elevation={0}
        sx={{
          width: { md: `calc(100% - ${drawerWidth}px)` },
          ml: { md: `${drawerWidth}px` },
          borderBottom: '1px solid #E7ECF3',
          bgcolor: 'rgba(255,255,255,0.96)',
          backdropFilter: 'blur(10px)',
        }}
      >
        <Toolbar sx={{ minHeight: '72px !important', gap: 1.5 }}>
          {mobile && <IconButton aria-label="Open navigation" onClick={() => setMobileOpen(true)}><MenuRoundedIcon /></IconButton>}
          <Box sx={{ flexGrow: 1 }}>
            <Typography variant="caption" color="text.secondary">Fixed & Recurring Deposits</Typography>
            <Typography color="text.primary" sx={{ fontWeight: 800, fontSize: 16 }}>{currentPage}</Typography>
          </Box>
          {!mobile && roles.map((role) => <Chip key={role} label={role.replaceAll('_', ' ')} size="small" variant="outlined" />)}
          <Tooltip title={getDisplayName(user)}>
            <IconButton onClick={(event) => setProfileAnchor(event.currentTarget)} aria-label="Open profile menu">
              <Avatar sx={{ width: 36, height: 36, bgcolor: 'primary.main', fontSize: 14 }}>
                {getDisplayName(user).slice(0, 1).toUpperCase()}
              </Avatar>
            </IconButton>
          </Tooltip>
          <Menu anchorEl={profileAnchor} open={Boolean(profileAnchor)} onClose={() => setProfileAnchor(null)}>
            <MenuItem disabled><Box><Typography sx={{ fontWeight: 700, fontSize: 14 }}>{getDisplayName(user)}</Typography><Typography variant="caption">{user?.email}</Typography></Box></MenuItem>
            <Divider />
            {roles.map((role) => <MenuItem key={role} disabled><Chip label={role.replaceAll('_', ' ')} size="small" /></MenuItem>)}
            <MenuItem onClick={() => { setProfileAnchor(null); setLogoutOpen(true) }}>Sign out</MenuItem>
          </Menu>
        </Toolbar>
      </AppBar>
      <Box component="nav" sx={{ width: { md: drawerWidth }, flexShrink: { md: 0 } }}>
        <Drawer
          variant={mobile ? 'temporary' : 'permanent'}
          open={mobile ? mobileOpen : true}
          onClose={() => setMobileOpen(false)}
          ModalProps={{ keepMounted: true }}
          sx={{
            '& .MuiDrawer-paper': {
              boxSizing: 'border-box',
              width: drawerWidth,
              border: 0,
            },
          }}
        >
          {drawer}
        </Drawer>
      </Box>
      <Box component="main" sx={{ ml: { md: `${drawerWidth}px` }, pt: '72px', minHeight: '100vh', '& .MuiButton-root': { whiteSpace: 'nowrap' } }}>
        <Box sx={{ p: { xs: 2, sm: 3, lg: 4 }, maxWidth: 1600, mx: 'auto' }}>
          <Outlet />
        </Box>
      </Box>
      <LogoutDialog open={logoutOpen} onClose={() => setLogoutOpen(false)} onConfirm={handleLogout} loading={loading} />
    </Box>
  )
}
