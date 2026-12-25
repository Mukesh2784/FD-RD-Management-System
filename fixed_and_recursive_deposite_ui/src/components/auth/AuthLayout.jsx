import { Box, List, ListItem, ListItemIcon, ListItemText, Typography, useMediaQuery, useTheme } from '@mui/material'
import AccountBalanceRoundedIcon from '@mui/icons-material/AccountBalanceRounded'
import SavingsOutlinedIcon from '@mui/icons-material/SavingsOutlined'
import TrendingUpRoundedIcon from '@mui/icons-material/TrendingUpRounded'
import EventAvailableRoundedIcon from '@mui/icons-material/EventAvailableRounded'
import ReceiptLongRoundedIcon from '@mui/icons-material/ReceiptLongRounded'
import AppLogo from '../common/AppLogo'

const features = [
  ['Open Fixed Deposits', AccountBalanceRoundedIcon],
  ['Manage Recurring Deposits', SavingsOutlinedIcon],
  ['Track Interest and Maturity', TrendingUpRoundedIcon],
  ['Manage Maturity Instructions', EventAvailableRoundedIcon],
  ['View Tax and TDS Statements', ReceiptLongRoundedIcon],
]

export default function AuthLayout({ children }) {
  const theme = useTheme()
  const compact = useMediaQuery(theme.breakpoints.down('md'))

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', gridTemplateColumns: compact ? '1fr' : '46% 54%', bgcolor: 'background.default' }}>
      <Box
        sx={{
          position: 'relative',
          overflow: 'hidden',
          px: { xs: 3, sm: 5, md: 7 },
          py: { xs: 3, md: 5 },
          minHeight: compact ? 220 : '100vh',
          bgcolor: 'primary.main',
          color: '#FFFFFF',
          display: 'flex',
          flexDirection: 'column',
        }}
      >
        <Box sx={{ position: 'absolute', width: 320, height: 320, borderRadius: '50%', bgcolor: 'rgba(255,255,255,0.055)', right: -150, bottom: -120 }} />
        <AppLogo />
        {!compact && (
          <Box sx={{ my: 'auto', maxWidth: 470, position: 'relative' }}>
            <Typography variant="h3" sx={{ fontWeight: 800, letterSpacing: '-1px', lineHeight: 1.12, mb: 2 }}>
              Manage Your Deposits with Confidence
            </Typography>
            <Typography sx={{ color: 'rgba(255,255,255,0.78)', lineHeight: 1.7, mb: 3, maxWidth: 430 }}>
              Securely manage your Fixed Deposits and Recurring Deposits in one place.
            </Typography>
            <List disablePadding sx={{ display: 'grid', gap: 1 }}>
              {features.map(([label, Icon]) => (
                <ListItem key={label} disableGutters sx={{ py: 0.35 }}>
                  <ListItemIcon sx={{ minWidth: 40, color: '#63D2B1' }}>
                    <Icon fontSize="small" />
                  </ListItemIcon>
                  <ListItemText primary={label} primaryTypographyProps={{ fontSize: 14, fontWeight: 600 }} />
                </ListItem>
              ))}
            </List>
          </Box>
        )}
      </Box>
      <Box sx={{ display: 'grid', placeItems: 'center', p: { xs: 2, sm: 4, md: 6 } }}>{children}</Box>
    </Box>
  )
}

