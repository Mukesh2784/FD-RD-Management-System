import { useEffect, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useDispatch, useSelector } from 'react-redux'
import { Link as RouterLink } from 'react-router-dom'
import { Alert, Box, Card, CardContent, InputAdornment, Link, Stack, Typography } from '@mui/material'
import EmailOutlinedIcon from '@mui/icons-material/EmailOutlined'
import { useSnackbar } from 'notistack'
import AuthLayout from '../../../components/auth/AuthLayout'
import FormTextField from '../../../components/common/FormTextField'
import LoadingButton from '../../../components/common/LoadingButton'
import { forgotPasswordSchema } from '../schemas/forgotPasswordSchema'
import { forgotPassword } from '../authThunks'
import { clearAuthError } from '../authSlice'
import ResetPasswordPage from './ResetPasswordPage'

export default function ForgotPasswordPage() {
  const dispatch = useDispatch()
  const { enqueueSnackbar } = useSnackbar()
  const { loading, error } = useSelector((state) => state.auth)
  const [challenge, setChallenge] = useState(null)
  const { register, handleSubmit, formState: { errors } } = useForm({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: '' },
  })

  useEffect(() => () => dispatch(clearAuthError()), [dispatch])

  const onSubmit = async (values) => {
    const result = await dispatch(forgotPassword(values.email))
    if (result.ok) setChallenge(result.challenge)
    else enqueueSnackbar(result.error || 'Unable to request a reset code.', { variant: 'error' })
  }

  if (challenge) {
    return (
      <ResetPasswordPage
        challenge={challenge}
        onRestart={() => {
          dispatch(clearAuthError())
          setChallenge(null)
        }}
        onCompleted={() => setChallenge({ completed: true })}
      />
    )
  }

  return (
    <AuthLayout>
      <Card sx={{ width: '100%', maxWidth: 470 }}>
        <CardContent sx={{ p: { xs: 3, sm: 5 } }}>
          <Typography variant="h4" fontWeight={800} mb={1}>Forgot Password?</Typography>
          <Typography color="text.secondary" mb={4}>
            Enter your registered email address to request a local test OTP.
          </Typography>
          <Box component="form" noValidate onSubmit={handleSubmit(onSubmit)}>
            <Stack spacing={3}>
              <Alert severity="warning">Local OTP testing only. Use a disposable account.</Alert>
              {error && <Alert severity="error">{error}</Alert>}
              <FormTextField
                name="email"
                label="Email Address"
                register={register}
                error={errors.email}
                autoComplete="email"
                startAdornment={<InputAdornment position="start"><EmailOutlinedIcon color="action" /></InputAdornment>}
              />
              <LoadingButton type="submit" variant="contained" loading={loading} fullWidth>
                Request OTP
              </LoadingButton>
              <Link component={RouterLink} to="/login" underline="hover" align="center" fontWeight={700}>
                Back to Login
              </Link>
            </Stack>
          </Box>
        </CardContent>
      </Card>
    </AuthLayout>
  )
}

