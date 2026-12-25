import { useEffect } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useDispatch, useSelector } from 'react-redux'
import { Link as RouterLink, useNavigate } from 'react-router-dom'
import { Alert, Box, Card, CardContent, Checkbox, FormControlLabel, InputAdornment, Link, Stack, Typography } from '@mui/material'
import EmailOutlinedIcon from '@mui/icons-material/EmailOutlined'
import { useSnackbar } from 'notistack'
import AuthLayout from '../../../components/auth/AuthLayout'
import FormTextField from '../../../components/common/FormTextField'
import PasswordField from '../../../components/common/PasswordField'
import LoadingButton from '../../../components/common/LoadingButton'
import { loginSchema } from '../schemas/loginSchema'
import { loginFulfilled, loginUser } from '../authThunks'
import { clearAuthError } from '../authSlice'

export default function LoginPage() {
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const { enqueueSnackbar } = useSnackbar()
  const { loading, error } = useSelector((state) => state.auth)
  const { register, handleSubmit, formState: { errors } } = useForm({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: '', password: '', rememberMe: false },
  })

  useEffect(() => () => dispatch(clearAuthError()), [dispatch])

  useEffect(() => {
    if (error) enqueueSnackbar(error, { variant: 'error' })
  }, [error, enqueueSnackbar])

  const onSubmit = async (values) => {
    const result = await dispatch(loginUser({ email: values.email, password: values.password }))
    if (loginFulfilled.match(result)) navigate('/dashboard', { replace: true })
  }

  return (
    <AuthLayout>
      <Card sx={{ width: '100%', maxWidth: 470, border: '1px solid rgba(7,59,112,0.07)' }}>
        <CardContent sx={{ p: { xs: 3, sm: 5 } }}>
          <Typography variant="h4" sx={{ fontWeight: 800, mb: 0.75 }}>Welcome Back</Typography>
          <Typography color="text.secondary" sx={{ mb: 4 }}>Sign in to your account</Typography>

          <Box component="form" noValidate onSubmit={handleSubmit(onSubmit)}>
            <Stack spacing={2.25}>
              {error && <Alert severity="error">{error}</Alert>}
              <FormTextField
                name="email"
                label="Email Address"
                register={register}
                error={errors.email}
                autoComplete="email"
                startAdornment={<InputAdornment position="start"><EmailOutlinedIcon color="action" /></InputAdornment>}
              />
              <PasswordField name="password" label="Password" register={register} error={errors.password} />

              <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', mt: '-4px' }}>
                <FormControlLabel control={<Checkbox size="small" {...register('rememberMe')} />} label={<Typography fontSize={14}>Remember me</Typography>} />
                <Link component={RouterLink} to="/forgot-password" underline="hover" fontSize={14} fontWeight={700}>
                  Forgot password?
                </Link>
              </Box>

              <LoadingButton type="submit" variant="contained" loading={loading} fullWidth size="large">
                Sign In
              </LoadingButton>

              <Typography align="center" color="text.secondary" fontSize={14}>
                New to the portal?{' '}
                <Link component={RouterLink} to="/register" underline="hover" fontWeight={700} color="secondary.main">
                  Create account
                </Link>
              </Typography>
            </Stack>
          </Box>
        </CardContent>
      </Card>
    </AuthLayout>
  )
}

