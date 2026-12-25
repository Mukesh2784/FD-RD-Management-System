import { useMemo, useState } from 'react'
import { Alert, Box, Button, Chip, Dialog, DialogContent, DialogTitle, IconButton, Stack, TextField, Typography } from '@mui/material'
import AddRoundedIcon from '@mui/icons-material/AddRounded'
import CloseRoundedIcon from '@mui/icons-material/CloseRounded'
import SearchRoundedIcon from '@mui/icons-material/SearchRounded'
import { useSnackbar } from 'notistack'
import { operationsApi } from '../../../services/operationsApi'
import ResourceDialog from '../components/ResourceDialog'
import ResourceTable from '../components/ResourceTable'
import { formatMoney, getErrorMessage, unwrapList } from '../portalUtils'
import { transactionSchema } from '../portalSchemas'

const transactionFields = [
  { name: 'accountId', label: 'Account ID', type: 'number', min: 1, step: 1 },
  { name: 'referenceCode', label: 'Reference Code' },
  { name: 'type', label: 'Transaction Type', options: [{ value: 'FD_FUNDING', label: 'FD Funding' }, { value: 'RD_INSTALLMENT', label: 'RD Installment' }] },
  { name: 'amount', label: 'Amount', type: 'number', min: 0.01 },
  { name: 'installmentNumber', label: 'Installment Number (RD only)', type: 'number', min: 1, step: 1, required: false },
]

export default function TransactionsPage() {
  const { enqueueSnackbar } = useSnackbar()
  const [accountId, setAccountId] = useState('')
  const [transactionId, setTransactionId] = useState('')
  const [transactions, setTransactions] = useState([])
  const [selected, setSelected] = useState(null)
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [dialogOpen, setDialogOpen] = useState(false)

  const loadTransactions = async (event) => {
    event?.preventDefault()
    if (!accountId.trim()) {
      setError('Enter an account ID to retrieve its transaction history.')
      return
    }
    setLoading(true)
    setError('')
    try {
      setTransactions(unwrapList(await operationsApi.listAccountTransactions(accountId.trim())))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
      setTransactions([])
    } finally {
      setLoading(false)
    }
  }

  const createTransaction = async (values) => {
    const payload = {
      accountId: Number(values.accountId),
      referenceCode: values.referenceCode.trim(),
      type: values.type,
      amount: Number(values.amount),
      ...(values.installmentNumber ? { installmentNumber: Number(values.installmentNumber) } : {}),
    }
    setSaving(true)
    setError('')
    try {
      const account = await operationsApi.getAccount(payload.accountId)
      if (account.status !== 'ACTIVE') throw new Error('Only active deposit accounts can accept transactions.')
      if (account.productType === 'FD' && payload.type !== 'FD_FUNDING') {
        throw new Error('Fixed deposit accounts accept FD funding transactions only.')
      }
      if (account.productType === 'RD' && payload.type !== 'RD_INSTALLMENT') {
        throw new Error('Recurring deposit accounts accept RD installment transactions only.')
      }
      if (Number(payload.amount) !== Number(account.amount)) {
        throw new Error(`Transaction amount must match the account amount (${account.amount} ${account.currency}).`)
      }
      if (payload.type === 'FD_FUNDING' && payload.installmentNumber !== undefined) {
        throw new Error('FD funding cannot include an installment number.')
      }
      if (payload.type === 'RD_INSTALLMENT' &&
          (!payload.installmentNumber || payload.installmentNumber > account.tenureMonths)) {
        throw new Error(`RD installment number must be between 1 and ${account.tenureMonths}.`)
      }
      await operationsApi.recordTransaction(payload)
      setDialogOpen(false)
      setAccountId(String(payload.accountId))
      enqueueSnackbar('Transaction recorded.', { variant: 'success' })
      await operationsApi.listAccountTransactions(payload.accountId).then((result) => setTransactions(unwrapList(result)))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setSaving(false)
    }
  }

  const getTransaction = async (event) => {
    event.preventDefault()
    if (!transactionId.trim()) return
    setLoading(true)
    setError('')
    try {
      setSelected(await operationsApi.getTransaction(transactionId.trim()))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  const columns = useMemo(() => [
    { key: 'id', label: 'ID' },
    { key: 'referenceCode', label: 'Reference' },
    { key: 'accountNumber', label: 'Account' },
    { key: 'type', label: 'Type', render: (row) => <Chip size="small" label={row.type === 'FD_FUNDING' ? 'FD Funding' : row.type === 'RD_INSTALLMENT' ? 'RD Installment' : row.type || '—'} /> },
    { key: 'amount', label: 'Amount', render: (row) => formatMoney(row.amount, row.currency) },
    { key: 'installmentNumber', label: 'Installment' },
    { key: 'status', label: 'Status', render: (row) => <Chip size="small" label={row.status || 'Unknown'} color={row.status === 'RECORDED' ? 'success' : 'default'} /> },
    { key: 'createdAt', label: 'Created' },
  ], [])

  return (
    <Stack spacing={2.5}>
      <Box>
        <Typography variant="h4" sx={{ fontWeight: 800 }}>Transactions</Typography>
        <Typography color="text.secondary" sx={{ mt: 0.5 }}>Record FD funding or RD installments and review account transaction history.</Typography>
      </Box>
      <Alert severity="info">Transaction APIs are restricted to PRODUCT_ADMIN by the transaction service.</Alert>
      {error && <Alert severity="error">{error}</Alert>}
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5} sx={{ justifyContent: 'space-between' }}>
        <Box component="form" onSubmit={loadTransactions} sx={{ display: 'flex', gap: 1, maxWidth: 470, width: '100%' }}>
          <TextField fullWidth label="Account ID" value={accountId} onChange={(event) => setAccountId(event.target.value)} />
          <Button type="submit" variant="contained" startIcon={<SearchRoundedIcon />} disabled={loading || !accountId.trim()}>History</Button>
        </Box>
        <Button variant="outlined" startIcon={<AddRoundedIcon />} onClick={() => { setError(''); setDialogOpen(true) }}>Record transaction</Button>
      </Stack>
      <ResourceTable
        title="Account activity"
        description={accountId ? `Account ID: ${accountId}` : 'Search by account ID'}
        columns={columns}
        rows={transactions}
        loading={loading}
        error={null}
        onRefresh={accountId ? () => loadTransactions() : undefined}
        emptyMessage="No transactions returned for this account."
      />
      <Box component="form" onSubmit={getTransaction} sx={{ display: 'flex', gap: 1, maxWidth: 470 }}>
        <TextField fullWidth label="Transaction ID" value={transactionId} onChange={(event) => setTransactionId(event.target.value)} />
        <Button type="submit" variant="outlined" disabled={!transactionId.trim() || loading}>Get transaction</Button>
      </Box>
      <ResourceDialog
        open={dialogOpen}
        title="Record transaction"
        fields={transactionFields}
        schema={transactionSchema}
        error={error}
        description="The amount must match the deposit account. Provide an installment number for RD; leave it blank for FD funding."
        initialValues={{ accountId, type: 'FD_FUNDING' }}
        loading={saving}
        onClose={() => setDialogOpen(false)}
        onSubmit={createTransaction}
        submitLabel="Record"
      />
      <Dialog open={Boolean(selected)} onClose={() => setSelected(null)} maxWidth="xs" fullWidth>
        <DialogTitle>
          Transaction details
          <IconButton aria-label="Close" onClick={() => setSelected(null)} sx={{ float: 'right' }}><CloseRoundedIcon /></IconButton>
        </DialogTitle>
        <DialogContent sx={{ pb: 3 }}>
          {selected && (
            <Stack spacing={1}>
              <Typography><strong>ID:</strong> {selected.id}</Typography>
              <Typography><strong>Reference:</strong> {selected.referenceCode}</Typography>
              <Typography><strong>Account:</strong> {selected.accountNumber}</Typography>
              <Typography><strong>Customer:</strong> {selected.customerId}</Typography>
              <Typography><strong>Type:</strong> {selected.type}</Typography>
              <Typography><strong>Amount:</strong> {formatMoney(selected.amount, selected.currency)}</Typography>
              <Typography><strong>Installment:</strong> {selected.installmentNumber ?? 'Not applicable'}</Typography>
              <Typography><strong>Status:</strong> {selected.status}</Typography>
              <Typography><strong>Created:</strong> {selected.createdAt}</Typography>
            </Stack>
          )}
        </DialogContent>
      </Dialog>
    </Stack>
  )
}
