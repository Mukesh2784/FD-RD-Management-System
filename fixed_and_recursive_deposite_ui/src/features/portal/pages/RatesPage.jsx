import { useCallback, useEffect, useState } from 'react'
import { Alert, Box, Button, Chip, MenuItem, Stack, TextField, Typography } from '@mui/material'
import AddRoundedIcon from '@mui/icons-material/AddRounded'
import { useSnackbar } from 'notistack'
import { useSelector } from 'react-redux'
import { operationsApi } from '../../../services/operationsApi'
import ResourceDialog from '../components/ResourceDialog'
import ResourceDetails from '../components/ResourceDetails'
import ResourceTable from '../components/ResourceTable'
import { formatMoney, getErrorMessage, hasAnyRole, unwrapList } from '../portalUtils'
import { rateSchema } from '../portalSchemas'

const statuses = ['DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED']
const rateFields = [
  { name: 'productCode', label: 'Product Code' },
  { name: 'customerSegment', label: 'Customer Segment', defaultValue: 'RETAIL' },
  { name: 'currency', label: 'Currency', defaultValue: 'INR' },
  { name: 'minTenureMonths', label: 'Minimum Tenure (months)', type: 'number', step: 1, min: 1 },
  { name: 'maxTenureMonths', label: 'Maximum Tenure (months)', type: 'number', step: 1, min: 1 },
  { name: 'minAmount', label: 'Minimum Amount', type: 'number', min: 0.01 },
  { name: 'maxAmount', label: 'Maximum Amount', type: 'number', min: 0.01 },
  { name: 'annualInterestRate', label: 'Annual Interest Rate (%)', type: 'number', min: 0 },
  { name: 'effectiveFrom', label: 'Effective From', type: 'date' },
  { name: 'effectiveTo', label: 'Effective To (optional)', type: 'date', required: false },
]

export default function RatesPage() {
  const user = useSelector((state) => state.auth.user)
  const canCreate = hasAnyRole(user, ['RATE_MAKER'])
  const canApprove = hasAnyRole(user, ['RATE_CHECKER'])
  const { enqueueSnackbar } = useSnackbar()
  const [rates, setRates] = useState([])
  const [status, setStatus] = useState('DRAFT')
  const [productId, setProductId] = useState('')
  const [rateId, setRateId] = useState('')
  const [selected, setSelected] = useState(null)
  const [filter, setFilter] = useState({ type: 'status', value: 'DRAFT' })
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [dialogOpen, setDialogOpen] = useState(false)

  const loadByStatus = useCallback(async (nextStatus) => {
    setStatus(nextStatus)
    setLoading(true)
    setError('')
    try {
      setRates(unwrapList(await operationsApi.listRatesByStatus(nextStatus)))
      setFilter({ type: 'status', value: nextStatus })
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    let active = true
    queueMicrotask(() => {
      if (active) loadByStatus('DRAFT')
    })
    return () => { active = false }
  }, [loadByStatus])

  const loadByProduct = async (event, id = productId.trim()) => {
    event?.preventDefault()
    if (!id) {
      setError('Enter the product database ID to filter rates.')
      return
    }
    setLoading(true)
    setError('')
    try {
      setRates(unwrapList(await operationsApi.listRatesByProduct(id)))
      setFilter({ type: 'product', value: id })
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  const refreshRates = () => filter.type === 'product'
    ? loadByProduct(undefined, filter.value)
    : loadByStatus(filter.value)

  const getRate = async (event) => {
    event.preventDefault()
    setLoading(true)
    setError('')
    try {
      setSelected(await operationsApi.getRate(rateId.trim()))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  const saveRate = async (values) => {
    const payload = {
      productCode: values.productCode.trim(),
      customerSegment: values.customerSegment.trim(),
      currency: values.currency.trim().toUpperCase(),
      minTenureMonths: Number(values.minTenureMonths),
      maxTenureMonths: Number(values.maxTenureMonths),
      minAmount: Number(values.minAmount),
      maxAmount: Number(values.maxAmount),
      annualInterestRate: Number(values.annualInterestRate),
      effectiveFrom: values.effectiveFrom,
      effectiveTo: values.effectiveTo || null,
    }
    if (payload.maxTenureMonths < payload.minTenureMonths || payload.maxAmount < payload.minAmount) {
      setError('Maximum tenure and amount must be greater than or equal to their minimums.')
      return
    }
    setSaving(true)
    setError('')
    try {
      await operationsApi.createRate(payload)
      setDialogOpen(false)
      enqueueSnackbar('Rate draft created.', { variant: 'success' })
      await loadByStatus('DRAFT')
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setSaving(false)
    }
  }

  const actOnRate = async (row, action) => {
    setError('')
    try {
      await operationsApi.rateAction(row.id, action)
      enqueueSnackbar(`Rate ${action.replace('-', ' ')} completed.`, { variant: 'success' })
      await refreshRates()
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    }
  }

  const columns = [
    { key: 'id', label: 'Version ID' },
    { key: 'productCode', label: 'Product' },
    { key: 'customerSegment', label: 'Segment' },
    { key: 'currency', label: 'Currency' },
    { key: 'tenure', label: 'Tenure (months)', render: (row) => `${row.minTenureMonths}–${row.maxTenureMonths}` },
    { key: 'range', label: 'Amount range', render: (row) => `${formatMoney(row.minAmount, row.currency)} – ${formatMoney(row.maxAmount, row.currency)}` },
    { key: 'annualInterestRate', label: 'Rate', render: (row) => `${row.annualInterestRate}%` },
    { key: 'effectiveFrom', label: 'Effective from' },
    { key: 'effectiveTo', label: 'Effective to' },
    { key: 'createdBy', label: 'Maker' },
    { key: 'approvalStatus', label: 'Status', render: (row) => <Chip size="small" label={row.approvalStatus || 'Unknown'} color={row.approvalStatus === 'APPROVED' ? 'success' : row.approvalStatus === 'REJECTED' ? 'error' : 'warning'} /> },
    {
      key: 'actions',
      label: 'Workflow',
      render: (row) => (
        <Stack direction="row" spacing={0.5}>
          {canCreate && row.approvalStatus === 'DRAFT' && <Button size="small" onClick={() => actOnRate(row, 'submit')}>Submit</Button>}
          {canApprove && row.approvalStatus === 'PENDING_APPROVAL' && (
            <>
              <Button size="small" color="success" onClick={() => actOnRate(row, 'approve')}>Approve</Button>
              <Button size="small" color="error" onClick={() => actOnRate(row, 'reject')}>Reject</Button>
            </>
          )}
        </Stack>
      ),
    },
  ]

  return (
    <Stack spacing={2.5}>
      <Box>
        <Typography variant="h4" sx={{ fontWeight: 800 }}>Interest rate management</Typography>
        <Typography color="text.secondary" sx={{ mt: 0.5 }}>Create rate drafts and progress them through maker-checker approval.</Typography>
      </Box>
      <Alert severity="info">
        Only the draft's creator can submit it. A checker cannot approve or reject their own rate. The service enforces these ownership rules.
      </Alert>
      {error && <Alert severity="error">{error}</Alert>}
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5} sx={{ alignItems: { sm: 'center' } }}>
        <TextField
          select
          label="Approval status"
          value={status}
          onChange={(event) => {
            const value = event.target.value
            setStatus(value)
            loadByStatus(value)
          }}
          sx={{ minWidth: 220 }}
        >
          {statuses.map((value) => <MenuItem key={value} value={value}>{value.replaceAll('_', ' ')}</MenuItem>)}
        </TextField>
        <Box component="form" onSubmit={loadByProduct} sx={{ display: 'flex', gap: 1 }}>
          <TextField required type="number" label="Product database ID" value={productId} onChange={(event) => setProductId(event.target.value)} slotProps={{ htmlInput: { min: 1, step: 1 } }} />
          <Button type="submit" variant="outlined" disabled={!productId.trim() || loading}>Filter</Button>
        </Box>
      </Stack>
      <ResourceTable
        title={filter.type === 'product' ? `Rates for product ID ${filter.value}` : `${filter.value.replaceAll('_', ' ')} rate versions`}
        columns={columns}
        rows={rates}
        loading={loading}
        onRefresh={refreshRates}
        emptyMessage="No rate versions found for this filter."
        actions={canCreate && <Button variant="contained" size="small" startIcon={<AddRoundedIcon />} onClick={() => { setError(''); setDialogOpen(true) }}>New draft</Button>}
      />
      <Box component="form" onSubmit={getRate} sx={{ display: 'flex', gap: 1, maxWidth: 470 }}>
        <TextField required fullWidth type="number" label="Rate version ID" value={rateId} onChange={(event) => setRateId(event.target.value)} slotProps={{ htmlInput: { min: 1, step: 1 } }} />
        <Button type="submit" variant="outlined" disabled={!rateId.trim() || loading}>Get rate</Button>
      </Box>
      <ResourceDialog
        open={dialogOpen}
        title="Create rate draft"
        fields={rateFields}
        schema={rateSchema}
        error={error}
        description="Create a draft for maker-checker approval. Currency uses three letters, and the end date is optional."
        initialValues={{ effectiveFrom: new Date().toISOString().slice(0, 10) }}
        loading={saving}
        onClose={() => setDialogOpen(false)}
        onSubmit={saveRate}
        submitLabel="Create draft"
      />
      <ResourceDetails
        title="Rate version details"
        record={selected}
        onClose={() => setSelected(null)}
        fields={[
          ['id', 'Rate ID'], ['productCode', 'Product'], ['versionNumber', 'Version'],
          ['customerSegment', 'Segment'], ['currency', 'Currency'],
          ['minAmount', 'Minimum amount'], ['maxAmount', 'Maximum amount'],
          ['minTenureMonths', 'Minimum months'], ['maxTenureMonths', 'Maximum months'],
          ['annualInterestRate', 'Annual rate (%)'], ['effectiveFrom', 'Effective from'], ['effectiveTo', 'Effective to'],
          ['approvalStatus', 'Status'], ['createdBy', 'Created by'], ['approvedBy', 'Approved by'],
          ['createdAt', 'Created'], ['updatedAt', 'Updated'],
        ]}
      />
    </Stack>
  )
}
