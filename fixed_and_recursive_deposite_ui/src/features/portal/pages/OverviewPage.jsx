import { Link as RouterLink } from 'react-router-dom'
import { Alert, Box, Button, Card, CardContent, Chip, Grid, Stack, Typography } from '@mui/material'
import AccountBalanceWalletOutlinedIcon from '@mui/icons-material/AccountBalanceWalletOutlined'
import GroupsOutlinedIcon from '@mui/icons-material/GroupsOutlined'
import PaymentsOutlinedIcon from '@mui/icons-material/PaymentsOutlined'
import PercentOutlinedIcon from '@mui/icons-material/PercentOutlined'
import StorefrontOutlinedIcon from '@mui/icons-material/StorefrontOutlined'
import AssessmentOutlinedIcon from '@mui/icons-material/AssessmentOutlined'
import { useSelector } from 'react-redux'
import { getDisplayName, getRoles, hasAnyRole } from '../portalUtils'

const items = [
  { title: 'Customer records', description: 'Review customer profiles, KYC status, and eligibility.', path: '/dashboard/customers', icon: GroupsOutlinedIcon, roles: [] },
  { title: 'Deposit accounts', description: 'Find deposit accounts and manage them with administrator access.', path: '/dashboard/accounts', icon: AccountBalanceWalletOutlinedIcon, roles: [] },
  { title: 'Deposit products', description: 'View FD and RD product terms and availability.', path: '/dashboard/products', icon: StorefrontOutlinedIcon, roles: [] },
  { title: 'Interest rate versions', description: 'Create drafts and review rate approval workflows.', path: '/dashboard/rates', icon: PercentOutlinedIcon, roles: ['RATE_MAKER', 'RATE_CHECKER', 'AUDITOR'] },
  { title: 'Transactions', description: 'Record transactions and inspect account activity.', path: '/dashboard/transactions', icon: PaymentsOutlinedIcon, roles: ['PRODUCT_ADMIN'] },
  { title: 'Maturity calculations', description: 'Calculate maturity values and review calculation history.', path: '/dashboard/maturity', icon: AssessmentOutlinedIcon, roles: ['PRODUCT_ADMIN'] },
]

export default function OverviewPage() {
  const user = useSelector((state) => state.auth.user)
  const visible = items.filter((item) => !item.roles.length || hasAnyRole(user, item.roles))
  const roles = getRoles(user)

  return (
    <Stack spacing={3}>
      <Box>
        <Typography variant="h4" sx={{ fontWeight: 800, letterSpacing: '-0.7px' }}>
          Welcome back, {getDisplayName(user).split(' ')[0]}
        </Typography>
        <Typography color="text.secondary" sx={{ mt: 0.75 }}>Here are the banking tools available for your role.</Typography>
      </Box>
      <Card sx={{ color: '#FFFFFF', background: 'linear-gradient(115deg, #073B70 0%, #0E5B91 72%, #087E78 100%)', overflow: 'hidden' }}>
        <CardContent sx={{ p: { xs: 2.5, sm: 3.5 }, position: 'relative' }}>
          <Box sx={{ position: 'absolute', width: 220, height: 220, borderRadius: '50%', border: '1px solid rgba(255,255,255,0.12)', right: -52, top: -98 }} />
          <Typography variant="overline" sx={{ color: 'rgba(255,255,255,0.7)', letterSpacing: 1.2 }}>BANKING WORKSPACE</Typography>
          <Typography variant="h5" sx={{ fontWeight: 800, mt: 0.5 }}>Your deposits, managed with confidence.</Typography>
          <Typography sx={{ mt: 1, color: 'rgba(255,255,255,0.76)', maxWidth: 650 }}>
            Access the customer, product, account, rate, transaction and maturity tools permitted for your account.
          </Typography>
          <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap', mt: 2 }}>
            {roles.map((role) => <Chip key={role} label={role.replaceAll('_', ' ')} size="small" sx={{ color: '#FFFFFF', bgcolor: 'rgba(255,255,255,0.14)' }} />)}
          </Stack>
        </CardContent>
      </Card>
      {hasAnyRole(user, ['CUSTOMER']) && !user?.customerId && !user?.customerCode && (
        <Alert severity="info">
          Your login profile does not include a linked customer ID. Enter the customer ID assigned by the customer service to load deposits.
        </Alert>
      )}
      <Grid container spacing={2}>
        {visible.map((item) => {
          const Icon = item.icon
          return (
            <Grid key={item.path} size={{ xs: 12, sm: 6, xl: 4 }}>
              <Card sx={{ height: '100%', transition: 'transform 160ms ease, box-shadow 160ms ease', '&:hover': { transform: 'translateY(-2px)', boxShadow: '0 20px 46px rgba(23,43,77,0.13)' } }}>
                <CardContent sx={{ p: 2.5 }}>
                  <Box sx={{ width: 44, height: 44, display: 'grid', placeItems: 'center', borderRadius: 2, bgcolor: 'rgba(7,59,112,0.08)', color: 'primary.main', mb: 2 }}>
                    <Icon />
                  </Box>
                  <Typography sx={{ fontWeight: 800, fontSize: 16 }}>{item.title}</Typography>
                  <Typography variant="body2" color="text.secondary" sx={{ mt: 0.75, minHeight: 42 }}>{item.description}</Typography>
                  <Button component={RouterLink} to={item.path} sx={{ mt: 1, px: 0 }}>
                    Open workspace
                  </Button>
                </CardContent>
              </Card>
            </Grid>
          )
        })}
      </Grid>
      <Typography variant="caption" color="text.secondary">
        Screen data is loaded from the connected services when you open a workspace. No sample banking data is shown.
      </Typography>
    </Stack>
  )
}
