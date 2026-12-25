import { useCallback, useEffect, useMemo, useState } from 'react'
import { Alert, Box, Button, Chip, Dialog, DialogContent, DialogTitle, IconButton, InputAdornment, Stack, TextField, Typography } from '@mui/material'
import AddRoundedIcon from '@mui/icons-material/AddRounded'
import CloseRoundedIcon from '@mui/icons-material/CloseRounded'
import SearchRoundedIcon from '@mui/icons-material/SearchRounded'
import { useSelector } from 'react-redux'
import { useSnackbar } from 'notistack'
import { operationsApi } from '../../../services/operationsApi'
import ResourceDialog from '../components/ResourceDialog'
import ResourceDetails from '../components/ResourceDetails'
import ResourceTable from '../components/ResourceTable'
import { getErrorMessage, hasAnyRole, unwrapList } from '../portalUtils'
import { customerSchema } from '../portalSchemas'

const customerFields = [
  { name: 'customerCode', label: 'Customer Code' },
  { name: 'fullName', label: 'Full Name' },
  { name: 'email', label: 'Email Address', type: 'email' },
  { name: 'mobileNumber', label: 'Mobile Number', type: 'tel', helperText: '10 digits, without a country code.' },
  { name: 'dateOfBirth', label: 'Date of Birth', type: 'date' },
]

export default function CustomersPage() {
  const user = useSelector((state) => state.auth.user)
  const canManage = hasAnyRole(user, ['PRODUCT_ADMIN'])
  const { enqueueSnackbar } = useSnackbar()
  const [customers, setCustomers] = useState([])
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [query, setQuery] = useState('')
  const [dialog, setDialog] = useState({ open: false, customer: null })
  const [eligibility, setEligibility] = useState(null)
  const [selected, setSelected] = useState(null)

  const loadCustomers = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      setCustomers(unwrapList(await operationsApi.listCustomers()))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    let active = true
    queueMicrotask(() => {
      if (active) loadCustomers()
    })
    return () => { active = false }
  }, [loadCustomers])

  const filteredCustomers = useMemo(() => {
    const text = query.toLowerCase().trim()
    if (!text) return customers
    return customers.filter((customer) =>
      [customer.customerCode, customer.fullName, customer.email, customer.mobileNumber]
        .some((value) => String(value ?? '').toLowerCase().includes(text)))
  }, [customers, query])

  const saveCustomer = async (values) => {
    setSaving(true)
    setError('')
    try {
      const payload = {
        customerCode: values.customerCode.trim(),
        fullName: values.fullName.trim(),
        email: values.email.trim(),
        mobileNumber: values.mobileNumber.trim(),
        dateOfBirth: values.dateOfBirth,
      }
      if (dialog.customer) await operationsApi.updateCustomer(dialog.customer.customerCode, payload)
      else await operationsApi.createCustomer(payload)
      setDialog({ open: false, customer: null })
      enqueueSnackbar(dialog.customer ? 'Customer updated.' : 'Customer created.', { variant: 'success' })
      await loadCustomers()
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setSaving(false)
    }
  }

  const getCustomer = async (code) => {
    setError('')
    try {
      setSelected(await operationsApi.getCustomer(code))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    }
  }

  const performAction = async (customer, action) => {
    setError('')
    try {
      if (action === 'eligibility') {
        setEligibility(await operationsApi.getEligibility(customer.customerCode))
        return
      }
      await operationsApi.customerAction(customer.customerCode, action)
      enqueueSnackbar(`Customer ${action.replace('-', ' ')} completed.`, { variant: 'success' })
      await loadCustomers()
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    }
  }

  const columns = [
    { key: 'customerCode', label: 'Customer ID' },
    { key: 'fullName', label: 'Customer' },
    { key: 'email', label: 'Email' },
    { key: 'mobileNumber', label: 'Mobile' },
    { key: 'kycStatus', label: 'KYC', render: (row) => <Chip size="small" label={row.kycStatus || 'Unknown'} color={row.kycStatus === 'VERIFIED' ? 'success' : 'warning'} /> },
    { key: 'active', label: 'Account', render: (row) => <Chip size="small" label={row.active ? 'Active' : 'Inactive'} color={row.active ? 'success' : 'default'} /> },
    {
      key: 'actions',
      label: 'Actions',
      render: (row) => (
        <Stack direction="row" spacing={0.5}>
          <Button size="small" onClick={() => getCustomer(row.customerCode)}>Details</Button>
          <Button size="small" onClick={() => performAction(row, 'eligibility')}>Eligibility</Button>
          {canManage && (
            <>
              <Button size="small" onClick={() => { setError(''); setDialog({ open: true, customer: row }) }}>Edit</Button>
              {row.kycStatus === 'PENDING' && <Button size="small" color="success" onClick={() => performAction(row, 'verify-kyc')}>Verify</Button>}
              {row.kycStatus === 'PENDING' && <Button size="small" color="error" onClick={() => performAction(row, 'reject-kyc')}>Reject</Button>}
              <Button size="small" onClick={() => performAction(row, row.active ? 'deactivate' : 'activate')}>
                {row.active ? 'Deactivate' : 'Activate'}
              </Button>
            </>
          )}
        </Stack>
      ),
    },
  ]

  return (
    <Stack spacing={2.5}>
      <Box>
        <Typography variant="h4" sx={{ fontWeight: 800 }}>Customer records</Typography>
        <Typography color="text.secondary" sx={{ mt: 0.5 }}>Review customer profiles, KYC status, and eligibility.</Typography>
      </Box>
      <Alert severity="info">Customers must be active and KYC-verified before opening a deposit. Only pending KYC can be verified or rejected.</Alert>
      <TextField
        value={query}
        label="Search customers"
        onChange={(event) => setQuery(event.target.value)}
        placeholder="Search by customer ID, name, email or mobile"
        sx={{ maxWidth: 480 }}
        slotProps={{ input: { startAdornment: <InputAdornment position="start"><SearchRoundedIcon color="action" /></InputAdornment> } }}
      />
      <ResourceTable
        title="Customers"
        description={`${filteredCustomers.length} record${filteredCustomers.length === 1 ? '' : 's'}`}
        columns={columns}
        rows={filteredCustomers}
        loading={loading}
        error={error}
        onRefresh={loadCustomers}
        emptyMessage="No customer records returned by the service."
        actions={canManage && <Button variant="contained" size="small" startIcon={<AddRoundedIcon />} onClick={() => { setError(''); setDialog({ open: true, customer: null }) }}>Add customer</Button>}
      />
      <ResourceDialog
        open={dialog.open}
        title={dialog.customer ? 'Edit customer' : 'Create customer'}
        fields={customerFields.map((field) => ({ ...field, readOnly: Boolean(dialog.customer) && field.name === 'customerCode' }))}
        schema={customerSchema}
        error={error}
        description="New customers start active with pending KYC. The customer code cannot be changed after creation."
        initialValues={dialog.customer || {}}
        loading={saving}
        onClose={() => setDialog({ open: false, customer: null })}
        onSubmit={saveCustomer}
        submitLabel={dialog.customer ? 'Save changes' : 'Create customer'}
      />
      <ResourceDetails
        title="Customer profile"
        record={selected}
        onClose={() => setSelected(null)}
        fields={[
          ['customerCode', 'Customer code'], ['fullName', 'Full name'], ['email', 'Email'],
          ['mobileNumber', 'Mobile number'], ['dateOfBirth', 'Date of birth'],
          ['kycStatus', 'KYC status'], ['active', 'Active'], ['createdAt', 'Created'], ['updatedAt', 'Updated'],
        ]}
      />
      <Dialog open={Boolean(eligibility)} onClose={() => setEligibility(null)} maxWidth="xs" fullWidth>
        <DialogTitle>
          Eligibility result
          <IconButton aria-label="Close" onClick={() => setEligibility(null)} sx={{ float: 'right' }}><CloseRoundedIcon /></IconButton>
        </DialogTitle>
        <DialogContent sx={{ pb: 3 }}>
          {eligibility && (
            <Stack spacing={1}>
              <Typography><strong>Customer:</strong> {eligibility.customerCode}</Typography>
              <Typography><strong>Eligible:</strong> {eligibility.eligible ? 'Yes' : 'No'}</Typography>
              <Typography><strong>Active:</strong> {eligibility.active ? 'Yes' : 'No'}</Typography>
              <Typography><strong>KYC status:</strong> {eligibility.kycStatus}</Typography>
              <Typography><strong>Reason:</strong> {eligibility.reason || '—'}</Typography>
            </Stack>
          )}
        </DialogContent>
      </Dialog>
    </Stack>
  )
}
