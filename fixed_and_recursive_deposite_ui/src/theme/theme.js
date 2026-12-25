import { createTheme } from '@mui/material/styles'

const theme = createTheme({
  palette: {
    primary: { main: '#073B70', dark: '#052E56', light: '#2D5F91', contrastText: '#FFFFFF' },
    secondary: { main: '#07966F', contrastText: '#FFFFFF' },
    background: { default: '#F4F7FB', paper: '#FFFFFF' },
    text: { primary: '#172B4D', secondary: '#5F6B7A' },
    success: { main: '#07966F' },
    error: { main: '#D32F2F' },
  },
  typography: {
    fontFamily: 'Inter, Roboto, "Helvetica Neue", Arial, sans-serif',
    button: { textTransform: 'none', fontWeight: 700 },
  },
  shape: { borderRadius: 12 },
  components: {
    MuiButton: {
      styleOverrides: {
        root: { minHeight: 48, borderRadius: 10, boxShadow: 'none' },
      },
    },
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          borderRadius: 10,
          backgroundColor: '#FFFFFF',
          '&.Mui-focused': { boxShadow: '0 0 0 3px rgba(7,59,112,0.08)' },
        },
      },
    },
    MuiCard: {
      styleOverrides: {
        root: { borderRadius: 16, boxShadow: '0 18px 50px rgba(23,43,77,0.10)' },
      },
    },
  },
})

export default theme

