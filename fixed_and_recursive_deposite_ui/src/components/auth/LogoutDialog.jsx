import { Dialog, DialogActions, DialogContent, DialogTitle, Box, Typography } from '@mui/material'
import LogoutRoundedIcon from '@mui/icons-material/LogoutRounded'
import LoadingButton from '../common/LoadingButton'

export default function LogoutDialog({ open, onClose, onConfirm, loading = false }) {
  return (
    <Dialog open={open} onClose={loading ? undefined : onClose} maxWidth="xs" fullWidth>
      <DialogTitle sx={{ textAlign: 'center', pt: 4, pb: 1 }}>
        <Box sx={{ width: 58, height: 58, mx: 'auto', mb: 2, borderRadius: '50%', bgcolor: 'rgba(211,47,47,0.09)', color: 'error.main', display: 'grid', placeItems: 'center' }}>
          <LogoutRoundedIcon />
        </Box>
        <Typography component="h2" variant="h5" fontWeight={800} color="text.primary">
          Are you sure you want to logout?
        </Typography>
      </DialogTitle>
      <DialogContent sx={{ textAlign: 'center', px: 4 }}>
        <Typography color="text.secondary">
          You will be securely signed out of your FD & RD Portal.
        </Typography>
      </DialogContent>
      <DialogActions sx={{ px: 4, pb: 4, gap: 1 }}>
        <LoadingButton variant="outlined" onClick={onClose} disabled={loading} fullWidth>
          Cancel
        </LoadingButton>
        <LoadingButton loading={loading} variant="contained" color="error" onClick={onConfirm} fullWidth>
          Logout
        </LoadingButton>
      </DialogActions>
    </Dialog>
  )
}

