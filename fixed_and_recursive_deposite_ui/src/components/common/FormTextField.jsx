import { TextField } from '@mui/material'

export default function FormTextField({
  name,
  label,
  register,
  error,
  type = 'text',
  autoComplete,
  startAdornment,
  ...props
}) {
  return (
    <TextField
      {...props}
      {...(register ? register(name) : {})}
      name={name}
      label={label}
      type={type}
      autoComplete={autoComplete}
      fullWidth
      error={Boolean(error)}
      helperText={error?.message}
      slotProps={{
        input: startAdornment ? { startAdornment } : undefined,
      }}
    />
  )
}

