import { useState } from 'react'
import { Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, TextField, Typography } from '@mui/material'
import LoadingButton from '../../../components/common/LoadingButton'

export default function ResourceDialog({
  open,
  title,
  fields,
  initialValues = {},
  loading = false,
  onClose,
  onSubmit,
  submitLabel = 'Save',
  error,
  schema,
  description,
}) {
  const fieldValues = JSON.stringify(fields.map((field) => [
    field.name,
    initialValues[field.name] ?? field.defaultValue ?? '',
  ]))

  return (
    <Dialog open={open} onClose={loading ? undefined : onClose} fullWidth maxWidth="md">
      <ResourceForm
        key={open ? fieldValues : 'closed'}
        {...{ title, fields, initialValues, loading, onClose, onSubmit, submitLabel, error, schema, description }}
      />
    </Dialog>
  )
}

function ResourceForm({ title, fields, initialValues, loading, onClose, onSubmit, submitLabel, error, schema, description }) {
  const [fieldErrors, setFieldErrors] = useState({})

  const handleSubmit = (event) => {
    event.preventDefault()
    const values = Object.fromEntries(new FormData(event.currentTarget).entries())
    const result = schema?.safeParse(values)
    if (result && !result.success) {
      setFieldErrors(Object.fromEntries(result.error.issues.map((issue) => [issue.path[0], issue.message])))
      return
    }
    setFieldErrors({})
    onSubmit(result?.data ?? values)
  }

  return (
    <form onSubmit={handleSubmit}>
      <DialogTitle sx={{ fontWeight: 800 }}>{title}</DialogTitle>
      <DialogContent>
        {description && <Typography color="text.secondary" variant="body2" sx={{ mb: 2 }}>{description}</Typography>}
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2, pt: 1 }}>
          {fields.map((field) => (
            <TextField
              key={field.name}
              name={field.name}
              label={field.label}
              type={field.type || 'text'}
              defaultValue={initialValues[field.name] ?? field.defaultValue ?? ''}
              required={field.required !== false}
              fullWidth
              select={Boolean(field.options)}
              multiline={Boolean(field.multiline)}
              minRows={field.multiline ? 3 : undefined}
              error={Boolean(fieldErrors[field.name])}
              helperText={fieldErrors[field.name] || field.helperText}
              slotProps={{
                htmlInput: field.type === 'number' ? { min: field.min ?? 0, step: field.step ?? 'any' } : undefined,
                inputLabel: field.type === 'date' ? { shrink: true } : undefined,
                input: { readOnly: Boolean(field.readOnly) || loading },
              }}
            >
              {field.options?.map((option) => (
                <MenuItem key={option.value} value={option.value}>{option.label}</MenuItem>
              ))}
            </TextField>
          ))}
        </Box>
      </DialogContent>
      <DialogActions sx={{ px: 3, pb: 2.5 }}>
        <Button onClick={onClose} disabled={loading}>Cancel</Button>
        <LoadingButton type="submit" variant="contained" loading={loading}>{submitLabel}</LoadingButton>
      </DialogActions>
    </form>
  )
}
