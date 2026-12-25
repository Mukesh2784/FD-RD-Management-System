import { useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { useNavigate } from 'react-router-dom'
import { AppBar, Box, Button, Container, Toolbar, Typography } from '@mui/material'
import AccountBalanceRoundedIcon from '@mui/icons-material/AccountBalanceRounded'
import LogoutDialog from '../auth/LogoutDialog'
import { logoutUser } from '../../features/auth/authThunks'
import { useSnackbar } from 'notistack'

export default function DashboardPlaceholder() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const { enqueueSnackbar } = useSnackbar()
  const { loading, user } = useSelector((state) => state.auth)
  const [open, setOpen] = useState(false)

  const handleLogout = async () => {
    const result = await dispatch(logoutUser())
    if (logoutUser.rejected.match(result)) {
      enqueueSnackbar('Signed out locally. Server logout could not be confirmed.', { variant: 'warning' })
    }
    setOpen(false)
    navigate('/login', { replace: true })
  }

  return (
    <Box minHeight="100vh" bgcolor="background.default">
      <AppBar position="static" elevation={0}>
        <Toolbar>
          <AccountBalanceRoundedIcon sx={{ mr: 1.25 }} />
          <Typography sx={{ flexGrow: 1, fontWeight: 800 }}>FD & RD Portal</Typography>
          <Button color="inherit" onClick={() => setOpen(true)}>Logout</Button>
        </Toolbar>
      </AppBar>
      <Container sx={{ py: 6 }}>
        <Typography variant="h4" fontWeight={800} mb={1}>Welcome{user?.name ? `, ${user.name}` : ''}</Typography>
        <Typography color="text.secondary">
          Your secure deposit management dashboard is ready for integration.
        </Typography>
      </Container>
      <LogoutDialog open={open} onClose={() => setOpen(false)} onConfirm={handleLogout} loading={loading} />
    </Box>
  )
}

