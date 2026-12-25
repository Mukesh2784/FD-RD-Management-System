import { useCallback, useMemo, useState } from 'react'
import { Alert, Box, Button, Chip, Dialog, DialogContent, DialogTitle, IconButton, Stack, TextField, Typography } from '@mui/material'
import AddRoundedIcon from '@mui/icons-material/AddRounded'
import CloseRoundedIcon from '@mui/icons-material/CloseRounded'
import SearchRoundedIcon from '@mui/icons-material/SearchRounded'
import { useSnackbar } from 'notistack'
import { useSelector } from 'react-redux'
import { operationsApi } from '../../../services/operationsApi'
import ResourceDialog from '../components/ResourceDialog'
import ResourceTable from '../components/ResourceTable'
import { formatMoney, getErrorMessage, hasAnyRole, unwrapList } from '../portalUtils'
import { accountSchema } from '../portalSchemas'

function currentDate() {
  const date = new Date()
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

export default function AccountsPage() {
  const user = useSelector((state) => state.auth.user)
  const canOperate = hasAnyRole(user, ['PRODUCT_ADMIN'])
  const { enqueueSnackbar } = useSnackbar()
  const [customerId, setCustomerId] = useState(user?.customerId || user?.customerCode || '')
  const [accounts, setAccounts] = useState([])
  const [products, setProducts] = useState([])
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [dialogOpen, setDialogOpen] = useState(false)
  const [selectedAccount, setSelectedAccount] = useState(null)
  const [lookupId, setLookupId] = useState('')
  const accountFields = useMemo(() => [
    { name: 'customerId', label: 'Customer ID' },
    {
      name: 'productCode',
      label: 'Deposit Product',
      options: products.map((product) => ({ value: product.productCode, label: `${product.productName} (${product.productCode} · ${product.productType})` })),
    },
    { name: 'customerSegment', label: 'Customer Segment', defaultValue: 'RETAIL' },
    { name: 'currency', label: 'Currency', defaultValue: 'INR' },
    { name: 'amount', label: 'Deposit Amount', type: 'number', min: 0.01 },
    { name: 'tenureMonths', label: 'Tenure (months)', type: 'number', min: 1, step: 1 },
    { name: 'openingDate', label: 'Opening Date', type: 'date' },
  ], [products])

  const showOpenAccountDialog = async () => {
    setError('')
    try {
      const availableProducts = unwrapList(await operationsApi.listProducts()).filter((product) => product.active)
      setProducts(availableProducts)
      if (!availableProducts.length) {
        setError('No active deposit products are available.')
        return
      }
      setDialogOpen(true)
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    }
  }

  const loadAccounts = useCallback(async (event) => {
    event?.preventDefault()
    if (!customerId.trim()) {
      setError('Enter the customer ID assigned by the customer service.')
      return
    }
    setLoading(true)
    setError('')
    try {
      setAccounts(unwrapList(await operationsApi.listAccounts(customerId.trim())))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
      setAccounts([])
    } finally {
      setLoading(false)
    }
  }, [customerId])

  const openAccount = async (values) => {
    const payload = {
      customerId: values.customerId.trim(),
      productCode: values.productCode.trim(),
      customerSegment: values.customerSegment.trim(),
      currency: values.currency.trim().toUpperCase(),
      amount: Number(values.amount),
      tenureMonths: Number(values.tenureMonths),
      openingDate: values.openingDate,
    }
    setSaving(true)
    setError('')
    try {
      await operationsApi.openAccount(payload)
      setDialogOpen(false)
      enqueueSnackbar('Deposit account opened.', { variant: 'success' })
      setCustomerId(payload.customerId)
      await operationsApi.listAccounts(payload.customerId).then((result) => setAccounts(unwrapList(result)))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setSaving(false)
    }
  }

  const getAccount = async (id) => {
    setError('')
    try {
      setSelectedAccount(await operationsApi.getAccount(id))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    }
  }

  const closeAccount = useCallback(async (account) => {
    setError('')
    try {
      await operationsApi.closeAccount(account.id)
      enqueueSnackbar('Deposit account closed.', { variant: 'success' })
      await loadAccounts()
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    }
  }, [enqueueSnackbar, loadAccounts])

  const columns = [
    { key: 'accountNumber', label: 'Account Number' },
    { key: 'productCode', label: 'Product' },
    { key: 'productType', label: 'Type', render: (row) => <Chip size="small" label={row.productType || '—'} color={row.productType === 'FD' ? 'primary' : 'secondary'} /> },
    { key: 'amount', label: 'Principal', render: (row) => formatMoney(row.amount, row.currency) },
    { key: 'annualInterestRate', label: 'Rate', render: (row) => `${row.annualInterestRate ?? '—'}%` },
    { key: 'tenureMonths', label: 'Tenure', render: (row) => `${row.tenureMonths ?? '—'} months` },
    { key: 'maturityDate', label: 'Maturity date' },
    { key: 'status', label: 'Status', render: (row) => <Chip size="small" label={row.status || 'Unknown'} color={row.status === 'ACTIVE' ? 'success' : 'default'} /> },
    {
      key: 'actions',
      label: 'Actions',
      render: (row) => (
        <Stack direction="row" spacing={0.5}>
          <Button size="small" onClick={() => getAccount(row.id)}>Details</Button>
          {canOperate && row.status === 'ACTIVE' && <Button size="small" color="error" onClick={() => closeAccount(row)}>Close</Button>}
        </Stack>
      ),
    },
  ]

  return (
    <Stack spacing={2.5}>
      <Box>
        <Typography variant="h4" sx={{ fontWeight: 800 }}>Deposit accounts</Typography>
        <Typography color="text.secondary" sx={{ mt: 0.5 }}>Open and retrieve fixed or recurring deposit accounts.</Typography>
      </Box>
      {canOperate && <Alert severity="info">Account creation and closure require PRODUCT_ADMIN according to the deposit service security policy.</Alert>}
      {!user?.customerId && !user?.customerCode && hasAnyRole(user, ['CUSTOMER']) && (
        <Alert severity="info">Your auth profile has no linked customer ID. Use the customer ID assigned by customer service.</Alert>
      )}
      {error && <Alert severity="error">{error}</Alert>}
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5} sx={{ alignItems: { sm: 'center' } }}>
        <Box component="form" onSubmit={loadAccounts} sx={{ display: 'flex', gap: 1, width: { xs: '100%', sm: 440 } }}>
          <TextField fullWidth label="Customer ID" value={customerId} onChange={(event) => setCustomerId(event.target.value)} />
          <Button type="submit" variant="contained" startIcon={<SearchRoundedIcon />} disabled={loading || !customerId.trim()}>Find</Button>
        </Box>
        {canOperate && <Button variant="outlined" startIcon={<AddRoundedIcon />} onClick={showOpenAccountDialog}>Open account</Button>}
      </Stack>
      <ResourceTable
        title="Accounts"
        description={customerId ? `Customer ID: ${customerId}` : 'Search by customer ID to load accounts'}
        columns={columns}
        rows={accounts}
        loading={loading}
        error={null}
        onRefresh={customerId ? () => loadAccounts() : undefined}
        emptyMessage={customerId ? 'No deposit accounts returned for this customer.' : 'Enter a customer ID to retrieve accounts.'}
      />
      <Box component="form" onSubmit={(event) => { event.preventDefault(); getAccount(lookupId) }} sx={{ display: 'flex', gap: 1, maxWidth: 430 }}>
        <TextField fullWidth label="Account database ID" value={lookupId} onChange={(event) => setLookupId(event.target.value)} />
        <Button type="submit" variant="outlined" disabled={!lookupId.trim()}>Get account</Button>
      </Box>
      <ResourceDialog
        open={dialogOpen}
        title="Open a fixed or recurring deposit"
        fields={accountFields}
        schema={accountSchema}
        error={error}
        description="Use a customer code with verified KYC and an active product. The amount, tenure, segment, currency, and opening date must match an approved rate."
        initialValues={{ customerId, openingDate: currentDate(), productCode: products[0]?.productCode }}
        loading={saving}
        onClose={() => setDialogOpen(false)}
        onSubmit={openAccount}
        submitLabel="Open deposit"
      />
      <Dialog open={Boolean(selectedAccount)} onClose={() => setSelectedAccount(null)} maxWidth="sm" fullWidth>
        <DialogTitle>
          Deposit account details
          <IconButton aria-label="Close" onClick={() => setSelectedAccount(null)} sx={{ float: 'right' }}><CloseRoundedIcon /></IconButton>
        </DialogTitle>
        <DialogContent sx={{ pb: 3 }}>
          {selectedAccount && (
            <Stack spacing={1}>
              {[
                ['Account number', selectedAccount.accountNumber],
                ['Customer ID', selectedAccount.customerId],
                ['Product', `${selectedAccount.productCode} (${selectedAccount.productType})`],
                ['Principal', formatMoney(selectedAccount.amount, selectedAccount.currency)],
                ['Interest rate', `${selectedAccount.annualInterestRate}% p.a.`],
                ['Tenure', `${selectedAccount.tenureMonths} months`],
                ['Opening date', selectedAccount.openingDate],
                ['Maturity date', selectedAccount.maturityDate],
                ['Status', selectedAccount.status],
              ].map(([label, value]) => <Typography key={label}><strong>{label}:</strong> {value ?? '—'}</Typography>)}
            </Stack>
          )}
        </DialogContent>
      </Dialog>
    </Stack>
  )
}
