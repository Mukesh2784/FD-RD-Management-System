import { useCallback, useEffect, useState } from 'react'
import { Alert, Box, Button, Card, CardContent, Chip, Grid, Stack, TextField, Typography } from '@mui/material'
import AddRoundedIcon from '@mui/icons-material/AddRounded'
import { useSnackbar } from 'notistack'
import { useSelector } from 'react-redux'
import { operationsApi } from '../../../services/operationsApi'
import ResourceDialog from '../components/ResourceDialog'
import ResourceDetails from '../components/ResourceDetails'
import ResourceTable from '../components/ResourceTable'
import { getErrorMessage, hasAnyRole, unwrapList } from '../portalUtils'
import { productSchema } from '../portalSchemas'

const productFields = [
  { name: 'productCode', label: 'Product Code' },
  { name: 'productName', label: 'Product Name' },
  { name: 'productType', label: 'Product Type', options: [{ value: 'FD', label: 'Fixed Deposit (FD)' }, { value: 'RD', label: 'Recurring Deposit (RD)' }] },
  { name: 'minDepositAmount', label: 'Minimum Deposit', type: 'number', min: 0.01 },
  { name: 'maxDepositAmount', label: 'Maximum Deposit', type: 'number', min: 0.01 },
  { name: 'minTenureMonths', label: 'Minimum Tenure (months)', type: 'number', step: 1, min: 1 },
  { name: 'maxTenureMonths', label: 'Maximum Tenure (months)', type: 'number', step: 1, min: 1 },
]

function localDate() {
  const date = new Date()
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

export default function ProductsPage() {
  const user = useSelector((state) => state.auth.user)
  const canManage = hasAnyRole(user, ['PRODUCT_ADMIN'])
  const { enqueueSnackbar } = useSnackbar()
  const [products, setProducts] = useState([])
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [dialog, setDialog] = useState({ open: false, product: null })
  const [selected, setSelected] = useState(null)
  const [rateQuery, setRateQuery] = useState({
    productCode: '', customerSegment: 'RETAIL', currency: 'INR', amount: '', tenureMonths: '', asOfDate: localDate(),
  })
  const [rateResult, setRateResult] = useState(null)
  const [rateLoading, setRateLoading] = useState(false)
  const [rateError, setRateError] = useState('')

  const loadProducts = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      setProducts(unwrapList(await operationsApi.listProducts()))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    let active = true
    queueMicrotask(() => {
      if (active) loadProducts()
    })
    return () => { active = false }
  }, [loadProducts])

  const saveProduct = async (values) => {
    const payload = {
      productCode: values.productCode.trim(),
      productName: values.productName.trim(),
      productType: values.productType,
      minDepositAmount: Number(values.minDepositAmount),
      maxDepositAmount: Number(values.maxDepositAmount),
      minTenureMonths: Number(values.minTenureMonths),
      maxTenureMonths: Number(values.maxTenureMonths),
    }
    if (payload.minDepositAmount > payload.maxDepositAmount || payload.minTenureMonths > payload.maxTenureMonths) {
      setError('Maximum deposit and tenure must be greater than or equal to their minimums.')
      return
    }
    setSaving(true)
    setError('')
    try {
      if (dialog.product) await operationsApi.updateProduct(dialog.product.productCode, payload)
      else await operationsApi.createProduct(payload)
      setDialog({ open: false, product: null })
      enqueueSnackbar(dialog.product ? 'Product updated.' : 'Product created.', { variant: 'success' })
      await loadProducts()
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setSaving(false)
    }
  }

  const changeStatus = async (product) => {
    setError('')
    try {
      await operationsApi.productAction(product.productCode, product.active ? 'deactivate' : 'activate')
      enqueueSnackbar(`Product ${product.active ? 'deactivated' : 'activated'}.`, { variant: 'success' })
      await loadProducts()
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    }
  }

  const getProduct = async (code) => {
    setError('')
    try {
      setSelected(await operationsApi.getProduct(code))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    }
  }

  const calculateRate = async (event) => {
    event.preventDefault()
    setRateLoading(true)
    setRateError('')
    setRateResult(null)
    try {
      const params = {
        productCode: rateQuery.productCode.trim(),
        customerSegment: rateQuery.customerSegment.trim(),
        currency: rateQuery.currency.trim().toUpperCase(),
        amount: Number(rateQuery.amount),
        tenureMonths: Number(rateQuery.tenureMonths),
        asOfDate: rateQuery.asOfDate,
      }
      setRateResult(await operationsApi.getApplicableRate(params))
    } catch (requestError) {
      setRateError(getErrorMessage(requestError))
    } finally {
      setRateLoading(false)
    }
  }

  const rows = products
  const columns = [
    { key: 'productCode', label: 'Code' },
    { key: 'productName', label: 'Product' },
    { key: 'productType', label: 'Type', render: (row) => <Chip size="small" label={row.productType || '—'} color={row.productType === 'FD' ? 'primary' : 'secondary'} /> },
    { key: 'minDepositAmount', label: 'Min. Deposit', render: (row) => Number(row.minDepositAmount).toLocaleString('en-IN') },
    { key: 'maxDepositAmount', label: 'Max. Deposit', render: (row) => Number(row.maxDepositAmount).toLocaleString('en-IN') },
    { key: 'minTenureMonths', label: 'Tenure (months)', render: (row) => `${row.minTenureMonths}–${row.maxTenureMonths}` },
    { key: 'active', label: 'Status', render: (row) => <Chip size="small" label={row.active ? 'Active' : 'Inactive'} color={row.active ? 'success' : 'default'} /> },
    {
      key: 'actions',
      label: 'Actions',
      render: (row) => (
        <Stack direction="row" spacing={0.5}>
          <Button size="small" onClick={() => getProduct(row.productCode)}>Details</Button>
          {canManage && <>
            <Button size="small" onClick={() => { setError(''); setDialog({ open: true, product: row }) }}>Edit</Button>
            <Button size="small" color={row.active ? 'error' : 'success'} onClick={() => changeStatus(row)}>{row.active ? 'Deactivate' : 'Activate'}</Button>
          </>}
        </Stack>
      ),
    },
  ]

  return (
    <Stack spacing={2.5}>
      <Box>
        <Typography variant="h4" sx={{ fontWeight: 800 }}>Deposit products</Typography>
        <Typography color="text.secondary" sx={{ mt: 0.5 }}>Explore FD and RD product terms and check the applicable interest rate.</Typography>
      </Box>
      {error && <Alert severity="error">{error}</Alert>}
      <ResourceTable
        title="Available products"
        description="Product list from the product and rate service"
        columns={columns}
        rows={rows}
        loading={loading}
        onRefresh={loadProducts}
        emptyMessage="No deposit products returned by the service."
        actions={canManage && <Button variant="contained" size="small" startIcon={<AddRoundedIcon />} onClick={() => { setError(''); setDialog({ open: true, product: null }) }}>New product</Button>}
      />
      <Card>
        <CardContent sx={{ p: { xs: 2, sm: 3 } }}>
          <Typography variant="h6" sx={{ fontWeight: 800 }}>Find an applicable rate</Typography>
          <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5, mb: 2.5 }}>
            Uses the rate service’s applicable-rate endpoint for product, segment, currency, amount, tenure, and date.
          </Typography>
          <Box component="form" onSubmit={calculateRate}>
            <Grid container spacing={1.5}>
              {[
                ['productCode', 'Product Code'],
                ['customerSegment', 'Customer Segment'],
                ['currency', 'Currency'],
                ['amount', 'Deposit Amount'],
                ['tenureMonths', 'Tenure (months)'],
                ['asOfDate', 'As of Date'],
              ].map(([name, label]) => (
                <Grid key={name} size={{ xs: 12, sm: 6, md: 4 }}>
                  <TextField
                    fullWidth required label={label}
                    type={name === 'asOfDate' ? 'date' : ['amount', 'tenureMonths'].includes(name) ? 'number' : 'text'}
                    value={rateQuery[name]}
                    onChange={(event) => setRateQuery((state) => ({ ...state, [name]: event.target.value }))}
                    slotProps={{
                      inputLabel: name === 'asOfDate' ? { shrink: true } : undefined,
                      htmlInput: name === 'amount' ? { min: 0.01, step: 'any' } :
                        name === 'tenureMonths' ? { min: 1, step: 1 } :
                          name === 'currency' ? { pattern: '[A-Za-z]{3}', maxLength: 3 } : undefined,
                    }}
                  />
                </Grid>
              ))}
              <Grid size={{ xs: 12 }}>
                <Button type="submit" variant="contained" disabled={rateLoading}>Check rate</Button>
              </Grid>
            </Grid>
          </Box>
          {rateError && <Alert severity="error" sx={{ mt: 2 }}>{rateError}</Alert>}
          {rateResult && (
            <Alert severity="success" sx={{ mt: 2 }}>
              Applicable rate: <strong>{rateResult.annualInterestRate}% p.a.</strong>
              {' · '}Version {rateResult.versionNumber ?? rateResult.id}
              {' · '}Effective from {rateResult.effectiveFrom}
            </Alert>
          )}
        </CardContent>
      </Card>
      <ResourceDialog
        open={dialog.open}
        title={dialog.product ? 'Edit deposit product' : 'Create deposit product'}
        fields={productFields.map((field) => ({
          ...field,
          readOnly: Boolean(dialog.product) && ['productCode', 'productType'].includes(field.name),
        }))}
        schema={productSchema}
        error={error}
        description="Set the allowed amount and tenure ranges. Product code and type cannot be changed after creation."
        initialValues={dialog.product || {}}
        loading={saving}
        onClose={() => setDialog({ open: false, product: null })}
        onSubmit={saveProduct}
        submitLabel={dialog.product ? 'Save changes' : 'Create product'}
      />
      <ResourceDetails
        title="Deposit product details"
        record={selected}
        onClose={() => setSelected(null)}
        fields={[
          ['id', 'Product ID'], ['productCode', 'Code'], ['productName', 'Name'], ['productType', 'Type'],
          ['minDepositAmount', 'Minimum amount'], ['maxDepositAmount', 'Maximum amount'],
          ['minTenureMonths', 'Minimum months'], ['maxTenureMonths', 'Maximum months'],
          ['active', 'Active'], ['createdAt', 'Created'], ['updatedAt', 'Updated'],
        ]}
      />
    </Stack>
  )
}
