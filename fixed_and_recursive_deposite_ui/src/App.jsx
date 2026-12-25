import { useEffect, useRef, useState } from 'react'
import { useDispatch } from 'react-redux'
import { useNavigate, useRoutes } from 'react-router-dom'
import { Box, CircularProgress } from '@mui/material'
import { useSnackbar } from 'notistack'
import { routes } from './app/router'
import { clearLocalAuth } from './features/auth/authSlice'
import { getCurrentUser } from './features/auth/authThunks'
import { setUnauthorizedHandler } from './services/apiClient'

function App() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const { enqueueSnackbar } = useSnackbar()
  const routing = useRoutes(routes)
  const [restoring, setRestoring] = useState(() => window.location.pathname.startsWith('/dashboard'))
  const restoreStarted = useRef(false)

  useEffect(() => {
    setUnauthorizedHandler(() => {
      dispatch(clearLocalAuth())
      navigate('/login', { replace: true })
    })
    return () => setUnauthorizedHandler(null)
  }, [dispatch, navigate])

  useEffect(() => {
    if (!restoring || restoreStarted.current) return
    restoreStarted.current = true
    dispatch(getCurrentUser()).then((result) => {
      if (getCurrentUser.rejected.match(result) && result.payload?.status !== 401) {
        enqueueSnackbar(result.payload?.message || 'Unable to restore your session.', { variant: 'error' })
      }
      setRestoring(false)
    })
  }, [dispatch, enqueueSnackbar, restoring])

  if (restoring) {
    return <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}><CircularProgress aria-label="Restoring session" /></Box>
  }
  return routing
}

export default App
