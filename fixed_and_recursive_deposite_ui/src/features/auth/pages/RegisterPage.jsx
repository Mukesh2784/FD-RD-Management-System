import { useEffect, useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useDispatch, useSelector } from 'react-redux'
import { Link as RouterLink } from 'react-router-dom'
import { Alert, Box, Card, CardContent, Checkbox, Chip, InputAdornment, Link, ListItemText, MenuItem, Stack, TextField, Typography } from '@mui/material'
import AccountCircleOutlinedIcon from '@mui/icons-material/AccountCircleOutlined'
import CheckCircleOutlineRoundedIcon from '@mui/icons-material/CheckCircleOutlineRounded'
import EmailOutlinedIcon from '@mui/icons-material/EmailOutlined'
import { useSnackbar } from 'notistack'
import AuthLayout from '../../../components/auth/AuthLayout'
import FormTextField from '../../../components/common/FormTextField'
import PasswordField from '../../../components/common/PasswordField'
import LoadingButton from '../../../components/common/LoadingButton'
import { clearAuthError } from '../authSlice'
import { registerFulfilled, registerUser } from '../authThunks'
import { registerSchema, registrationRoles } from '../schemas/registerSchema'

export default function RegisterPage() {
  const dispatch = useDispatch()
  const { enqueueSnackbar } = useSnackbar()
  const { loading, error } = useSelector((state) => state.auth)
  const [success, setSuccess] = useState(false)
  const [requestedRoles, setRequestedRoles] = useState(['CUSTOMER'])
  const { register, control, handleSubmit, reset, formState: { errors } } = useForm({
    resolver: zodResolver(registerSchema),
    defaultValues: { fullName: '', email: '', password: '', confirmPassword: '', roles: ['CUSTOMER'] },
  })

  useEffect(() => () => dispatch(clearAuthError()), [dispatch])

  const onSubmit = async ({ fullName, email, password, roles }) => {
    const result = await dispatch(registerUser({
      fullName,
      email,
      password,
      ...(import.meta.env.DEV ? { roles } : {}),
    }))
    if (registerFulfilled.match(result)) {
      setRequestedRoles(roles)
      reset()
      setSuccess(true)
    } else {
      enqueueSnackbar(result.payload || 'Unable to create your account.', { variant: 'error' })
    }
  }

  return (
    <AuthLayout>
      <Card sx={{ width: '100%', maxWidth: 470, border: '1px solid rgba(7,59,112,0.07)' }}>
        <CardContent sx={{ p: { xs: 3, sm: 5 } }}>
          {success ? (
            <Box sx={{ textAlign: 'center', py: 2 }}>
              <CheckCircleOutlineRoundedIcon sx={{ fontSize: 58, color: 'secondary.main', mb: 2 }} />
              <Typography variant="h5" sx={{ fontWeight: 800, mb: 1 }}>Account created</Typography>
              <Typography color="text.secondary" sx={{ mb: 3 }}>Your account has been created. You can now sign in.</Typography>
              {import.meta.env.DEV && requestedRoles.some((role) => role !== 'CUSTOMER') && (
                <Alert severity="warning" sx={{ mb: 3, textAlign: 'left' }}>
                  Requested roles: {registrationRoles.filter((role) => requestedRoles.includes(role.value)).map((role) => role.label).join(', ')}.
                  {' '}The backend determines the assigned roles. If you still see only Customer after signing in, the auth service must be updated to support multiple roles.
                </Alert>
              )}
              <Link component={RouterLink} to="/login" underline="hover" fontWeight={700}>Go to Login</Link>
            </Box>
          ) : (
            <>
              <Typography variant="h4" sx={{ fontWeight: 800, mb: 1 }}>Create Account</Typography>
              <Typography color="text.secondary" sx={{ mb: 3 }}>
                Get started with secure management of your deposits.
              </Typography>
              <Box component="form" noValidate onSubmit={handleSubmit(onSubmit)}>
                <Stack spacing={2.25}>
                  {error && <Alert severity="error">{error}</Alert>}
                  <FormTextField
                    name="fullName"
                    label="Full Name"
                    register={register}
                    error={errors.fullName}
                    autoComplete="name"
                    startAdornment={<InputAdornment position="start"><AccountCircleOutlinedIcon color="action" /></InputAdornment>}
                  />
                  <FormTextField
                    name="email"
                    label="Email Address"
                    register={register}
                    error={errors.email}
                    autoComplete="email"
                    startAdornment={<InputAdornment position="start"><EmailOutlinedIcon color="action" /></InputAdornment>}
                  />
                  {import.meta.env.DEV && (
                    <>
                      <Controller
                        name="roles"
                        control={control}
                        render={({ field: { ref, ...field }, fieldState }) => (
                          <TextField
                            {...field}
                            inputRef={ref}
                            select
                            fullWidth
                            required
                            label="Account Roles (Local Testing)"
                            disabled={loading}
                            error={Boolean(fieldState.error)}
                            helperText={fieldState.error?.message || 'Select one or more roles. Choose Product Administrator and Rate Maker/Checker to access all management screens.'}
                            slotProps={{
                              select: {
                                multiple: true,
                                renderValue: (selected) => (
                                  <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 0.5 }}>
                                    {selected.map((value) => (
                                      <Chip key={value} size="small" label={registrationRoles.find((role) => role.value === value)?.label || value} />
                                    ))}
                                  </Box>
                                ),
                              },
                            }}
                          >
                            {registrationRoles.map((role) => (
                              <MenuItem key={role.value} value={role.value}>
                                <Checkbox checked={field.value.includes(role.value)} size="small" />
                                <ListItemText primary={role.label} secondary={role.description} sx={{ whiteSpace: 'normal' }} />
                              </MenuItem>
                            ))}
                          </TextField>
                        )}
                      />
                      <Alert severity="info">
                        Local testing only. Sends a roles array to the auth API; the backend must support and authorize multiple-role assignment.
                        {' '}A checker still cannot approve a rate they created.
                      </Alert>
                    </>
                  )}
                  <PasswordField name="password" label="Password" register={register} error={errors.password} autoComplete="new-password" />
                  <Typography variant="caption" color="text.secondary">
                    At least 8 characters, including uppercase, lowercase, a number, and a special character.
                  </Typography>
                  <PasswordField name="confirmPassword" label="Confirm Password" register={register} error={errors.confirmPassword} autoComplete="new-password" />
                  <LoadingButton type="submit" variant="contained" loading={loading} fullWidth>
                    Create Account
                  </LoadingButton>
                  <Typography align="center" color="text.secondary" fontSize={14}>
                    Already have an account?{' '}
                    <Link component={RouterLink} to="/login" underline="hover" fontWeight={700}>Sign in</Link>
                  </Typography>
                </Stack>
              </Box>
            </>
          )}
        </CardContent>
      </Card>
    </AuthLayout>
  )
}
