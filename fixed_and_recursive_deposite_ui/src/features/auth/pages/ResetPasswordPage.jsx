import { useEffect, useMemo, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useDispatch, useSelector } from 'react-redux'
import { Link as RouterLink } from 'react-router-dom'
import { Alert, Box, Card, CardContent, LinearProgress, Link, Stack, Typography } from '@mui/material'
import CheckCircleOutlineRoundedIcon from '@mui/icons-material/CheckCircleOutlineRounded'
import { useSnackbar } from 'notistack'
import AuthLayout from '../../../components/auth/AuthLayout'
import PasswordField from '../../../components/common/PasswordField'
import FormTextField from '../../../components/common/FormTextField'
import LoadingButton from '../../../components/common/LoadingButton'
import { resetPasswordSchema } from '../schemas/resetPasswordSchema'
import { resetFulfilled, resetPassword } from '../authThunks'

function passwordStrength(password = '') {
  let score = 0
  if (password.length >= 8) score += 1
  if (/[A-Z]/.test(password) && /[a-z]/.test(password)) score += 1
  if (/[0-9]/.test(password)) score += 1
  if (/[^A-Za-z0-9]/.test(password)) score += 1
  return score
}

export default function ResetPasswordPage({ challenge, onRestart, onCompleted }) {
  const dispatch = useDispatch()
  const { enqueueSnackbar } = useSnackbar()
  const { loading, error } = useSelector((state) => state.auth)
  const [success, setSuccess] = useState(false)
  const { register, handleSubmit, control, formState: { errors } } = useForm({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { otp: '', newPassword: '', confirmPassword: '' },
  })
  const newPassword = useWatch({ control, name: 'newPassword' }) || ''
  const strength = useMemo(() => passwordStrength(newPassword), [newPassword])

  useEffect(() => {
    if (window.location.hash) {
      window.history.replaceState(window.history.state, '', window.location.pathname + window.location.search)
    }
  }, [])

  const onSubmit = async ({ otp, newPassword: password }) => {
    if (!challenge?.challengeId) {
      enqueueSnackbar('Request an OTP before resetting your password.', { variant: 'warning' })
      return
    }
    const result = await dispatch(resetPassword({ challengeId: challenge.challengeId, otp, newPassword: password }))
    if (resetFulfilled.match(result)) {
      setSuccess(true)
      onCompleted?.()
    }
    else enqueueSnackbar(result.payload || 'Unable to reset password.', { variant: 'error' })
  }

  return (
    <AuthLayout>
      <Card sx={{ width: '100%', maxWidth: 470 }}>
        <CardContent sx={{ p: { xs: 3, sm: 5 } }}>
          {success ? (
            <Box sx={{ textAlign: 'center', py: 2 }}>
              <CheckCircleOutlineRoundedIcon sx={{ fontSize: 58, color: 'secondary.main', mb: 2 }} />
              <Typography variant="h5" fontWeight={800} mb={1}>Password reset successful</Typography>
              <Typography color="text.secondary" mb={3}>You can now sign in with your new password.</Typography>
              <Link component={RouterLink} to="/login" underline="hover" fontWeight={700}>Go to Login</Link>
            </Box>
          ) : (
            <>
              <Typography variant="h4" fontWeight={800} mb={1}>Reset Password</Typography>
              <Typography color="text.secondary" mb={3}>Enter the local test OTP and choose a new password.</Typography>
              {challenge?.challengeId ? (
                <Alert severity="warning" sx={{ mb: 2 }}>
                  Local testing only. Your OTP is <strong>{challenge.otp}</strong>.
                  {' '}Expires at {String(challenge.expiresAt)}. Use only disposable accounts.
                </Alert>
              ) : (
                <Alert severity="warning" sx={{ mb: 2 }}>
                  No active OTP challenge. <Link component={RouterLink} to="/forgot-password">Request an OTP</Link>.
                </Alert>
              )}
              {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
              <Box component="form" noValidate onSubmit={handleSubmit(onSubmit)}>
                <Stack spacing={2.5}>
                  <FormTextField name="otp" label="OTP" register={register} error={errors.otp} autoComplete="one-time-code" />
                  <PasswordField name="newPassword" label="New Password" register={register} error={errors.newPassword} autoComplete="new-password" />
                  <Box>
                    <LinearProgress
                      variant="determinate"
                      value={(strength / 4) * 100}
                      color={strength < 2 ? 'error' : strength < 4 ? 'warning' : 'success'}
                      sx={{ height: 6, borderRadius: 3 }}
                    />
                    <Typography variant="caption" color="text.secondary" sx={{ mt: 0.75, display: 'block' }}>
                      Password strength: {['Not set', 'Weak', 'Fair', 'Good', 'Strong'][strength]}
                    </Typography>
                  </Box>
                  <PasswordField name="confirmPassword" label="Confirm Password" register={register} error={errors.confirmPassword} autoComplete="new-password" />
                  <LoadingButton type="submit" variant="contained" loading={loading} disabled={!challenge?.challengeId} fullWidth>
                    Reset Password
                  </LoadingButton>
                  {onRestart && (
                    <Link component="button" type="button" onClick={onRestart} underline="hover" align="center" fontWeight={700}>
                      Request another OTP
                    </Link>
                  )}
                  <Link component={RouterLink} to="/login" underline="hover" align="center" fontWeight={700}>Back to Login</Link>
                </Stack>
              </Box>
            </>
          )}
        </CardContent>
      </Card>
    </AuthLayout>
  )
}

