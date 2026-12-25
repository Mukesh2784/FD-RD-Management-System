import { Alert, Box, Button, Card, CardContent, CircularProgress, Stack, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material'
import RefreshRoundedIcon from '@mui/icons-material/RefreshRounded'

export default function ResourceTable({
  title,
  description,
  columns,
  rows = [],
  loading = false,
  error,
  onRefresh,
  actions,
  emptyMessage = 'No records to display.',
}) {
  return (
    <Card>
      <CardContent sx={{ p: { xs: 2, sm: 3 } }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: { sm: 'center' }, justifyContent: 'space-between', mb: 2.5 }}>
          <Box>
            <Typography variant="h6" sx={{ fontWeight: 800 }}>{title}</Typography>
            {description && <Typography variant="body2" color="text.secondary">{description}</Typography>}
          </Box>
          <Stack direction="row" spacing={1}>
            {actions}
            {onRefresh && (
              <Button variant="outlined" size="small" startIcon={<RefreshRoundedIcon />} onClick={onRefresh} disabled={loading}>
                Refresh
              </Button>
            )}
          </Stack>
        </Stack>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        {loading ? (
          <Box sx={{ display: 'grid', placeItems: 'center', minHeight: 160 }}><CircularProgress size={28} /></Box>
        ) : rows.length === 0 ? (
          <Typography color="text.secondary" sx={{ textAlign: 'center', py: 6 }}>{emptyMessage}</Typography>
        ) : (
          <TableContainer sx={{ maxHeight: 560 }}>
            <Table stickyHeader size="small">
              <TableHead>
                <TableRow>
                  {columns.map((column) => (
                    <TableCell key={column.key} sx={{ fontWeight: 800, whiteSpace: 'nowrap', bgcolor: '#F6F8FC' }}>
                      {column.label}
                    </TableCell>
                  ))}
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((row, index) => (
                  <TableRow hover key={row.id ?? row.customerCode ?? row.accountNumber ?? row.referenceCode ?? index}>
                    {columns.map((column) => (
                      <TableCell key={column.key} sx={{ whiteSpace: column.wrap ? 'normal' : 'nowrap', '& .MuiButton-sizeSmall': { minHeight: 32 } }}>
                        {column.render ? column.render(row) : (row[column.key] ?? '—')}
                      </TableCell>
                    ))}
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </CardContent>
    </Card>
  )
}
