import { Button, CircularProgress } from '@mui/material'

export default function LoadingButton({ loading = false, children, disabled, startIcon, ...props }) {
  return (
    <Button
      {...props}
      disabled={disabled || loading}
      startIcon={loading ? <CircularProgress size={18} color="inherit" /> : startIcon}
    >
      {loading ? 'Please wait...' : children}
    </Button>
  )
}

