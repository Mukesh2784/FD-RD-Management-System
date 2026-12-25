import { Box, Typography } from '@mui/material'
import AccountBalanceRoundedIcon from '@mui/icons-material/AccountBalanceRounded'

export default function AppLogo({ compact = false, light = false }) {
  return (
    <Box sx={{ display: 'flex', alignItems: 'center', gap: compact ? 1 : 1.25 }}>
      <Box
        sx={{
          width: compact ? 38 : 44,
          height: compact ? 38 : 44,
          borderRadius: '12px',
          display: 'grid',
          placeItems: 'center',
          color: light ? '#073B70' : '#FFFFFF',
          bgcolor: light ? '#FFFFFF' : 'rgba(255,255,255,0.14)',
          border: light ? '1px solid rgba(7,59,112,0.08)' : '1px solid rgba(255,255,255,0.18)',
        }}
      >
        <AccountBalanceRoundedIcon sx={{ fontSize: compact ? 24 : 28 }} />
      </Box>
      <Box>
        <Typography sx={{ color: light ? '#073B70' : '#FFFFFF', fontWeight: 800, lineHeight: 1.05, fontSize: compact ? 14 : 16 }}>
          FD & RD
        </Typography>
        <Typography sx={{ color: light ? '#5F6B7A' : 'rgba(255,255,255,0.75)', fontWeight: 600, fontSize: compact ? 11 : 12 }}>
          Banking Portal
        </Typography>
      </Box>
    </Box>
  )
}

