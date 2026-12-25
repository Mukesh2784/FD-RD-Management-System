import { useState } from 'react'
import { Alert, Box, Button, Card, CardContent, Stack, TextField, Typography } from '@mui/material'
import CalculateRoundedIcon from '@mui/icons-material/CalculateRounded'
import HistoryRoundedIcon from '@mui/icons-material/HistoryRounded'
import { useSnackbar } from 'notistack'
import { operationsApi } from '../../../services/operationsApi'
import ResourceTable from '../components/ResourceTable'
import { formatMoney, getErrorMessage, unwrapList } from '../portalUtils'

const columns = [
  { key: 'id', label: 'Calculation ID' },
  { key: 'accountNumber', label: 'Account' },
  { key: 'productType', label: 'Type' },
  { key: 'principal', label: 'Principal', render: (row) => formatMoney(row.principal, null) },
  { key: 'annualInterestRate', label: 'Rate', render: (row) => `${row.annualInterestRate}%` },
  { key: 'tenureMonths', label: 'Tenure', render: (row) => `${row.tenureMonths} months` },
  { key: 'interest', label: 'Interest', render: (row) => formatMoney(row.interest, null) },
  { key: 'maturityAmount', label: 'Maturity amount', render: (row) => formatMoney(row.maturityAmount, null) },
  { key: 'maturityDate', label: 'Maturity date' },
  { key: 'rateVersionId', label: 'Rate version' },
  { key: 'calculatedAt', label: 'Calculated at' },
]

export default function MaturityPage() {
  const { enqueueSnackbar } = useSnackbar()
  const [accountId, setAccountId] = useState('')
  const [history, setHistory] = useState([])
  const [latest, setLatest] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const loadHistory = async (event) => {
    event?.preventDefault()
    if (!accountId.trim()) {
      setError('Enter an account ID to load maturity history.')
      return
    }
    setLoading(true)
    setError('')
    try {
      setHistory(unwrapList(await operationsApi.listMaturityHistory(accountId.trim())))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
      setHistory([])
    } finally {
      setLoading(false)
    }
  }

  const calculate = async () => {
    if (!accountId.trim()) {
      setError('Enter an account ID before calculating maturity.')
      return
    }
    setLoading(true)
    setError('')
    try {
      setLatest(await operationsApi.calculateMaturity(accountId.trim()))
      enqueueSnackbar('Maturity calculation completed.', { variant: 'success' })
      setHistory(unwrapList(await operationsApi.listMaturityHistory(accountId.trim())))
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  const rows = history

  return (
    <Stack spacing={2.5}>
      <Box>
        <Typography variant="h4" sx={{ fontWeight: 800 }}>Maturity calculations</Typography>
        <Typography color="text.secondary" sx={{ mt: 0.5 }}>Calculate projected maturity and retrieve saved calculation history.</Typography>
      </Box>
      <Alert severity="info">Maturity APIs are restricted to PRODUCT_ADMIN by the interest and maturity service.</Alert>
      {error && <Alert severity="error">{error}</Alert>}
      <Card>
        <CardContent>
          <Box component="form" onSubmit={loadHistory} sx={{ display: 'flex', flexWrap: 'wrap', gap: 1.5, alignItems: 'center' }}>
            <TextField required type="number" label="Account ID" value={accountId} onChange={(event) => setAccountId(event.target.value)} slotProps={{ htmlInput: { min: 1, step: 1 } }} sx={{ width: { xs: '100%', sm: 240 } }} />
            <Button type="submit" variant="outlined" startIcon={<HistoryRoundedIcon />} disabled={loading || !accountId.trim()}>Load history</Button>
            <Button variant="contained" startIcon={<CalculateRoundedIcon />} onClick={calculate} disabled={loading || !accountId.trim()}>Calculate maturity</Button>
          </Box>
        </CardContent>
      </Card>
      {latest && (
        <Card sx={{ color: '#FFFFFF', bgcolor: 'primary.main' }}>
          <CardContent>
            <Typography variant="overline" sx={{ opacity: 0.75 }}>LATEST RESULT · {latest.accountNumber}</Typography>
            <Typography variant="h4" sx={{ fontWeight: 800, mt: 1 }}>{formatMoney(latest.maturityAmount, null)}</Typography>
            <Typography sx={{ opacity: 0.8, mt: 0.5 }}>
              Principal {formatMoney(latest.principal, null)} · Interest {formatMoney(latest.interest, null)} · Maturity {latest.maturityDate}
            </Typography>
            <Typography variant="caption" sx={{ opacity: 0.8 }}>Amounts are in the deposit account currency; the maturity API does not return a currency code.</Typography>
          </CardContent>
        </Card>
      )}
      <ResourceTable
        title="Calculation history"
        description={accountId ? `Account ID: ${accountId}` : 'Enter an account ID to retrieve history'}
        columns={columns}
        rows={rows}
        loading={loading}
        onRefresh={accountId ? () => loadHistory() : undefined}
        emptyMessage="No maturity calculations returned for this account."
      />
    </Stack>
  )
}
