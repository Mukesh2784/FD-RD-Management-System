import { createSlice } from '@reduxjs/toolkit'
import {
  forgotPending, forgotFulfilled, forgotRejected, getCurrentUser, loginPending, loginFulfilled, loginRejected,
  logoutUser, registerPending, registerFulfilled, registerRejected,
  resetPending, resetFulfilled, resetRejected,
} from './authThunks'

const initialState = {
  user: null,
  isAuthenticated: false,
  loading: false,
  error: null,
}

const authSlice = createSlice({
  name: 'auth',
  initialState,
  reducers: {
    clearAuthError: (state) => {
      state.error = null
    },
    clearLocalAuth: (state) => {
      state.user = null
      state.isAuthenticated = false
      state.loading = false
      state.error = null
    },
  },
  extraReducers: (builder) => {
    builder
      .addCase(loginPending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(loginFulfilled, (state, action) => {
        state.loading = false
        state.user = action.payload
        state.isAuthenticated = true
      })
      .addCase(loginRejected, (state, action) => {
        state.loading = false
        state.error = action.payload
      })
      .addCase(registerPending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(registerFulfilled, (state) => {
        state.loading = false
      })
      .addCase(registerRejected, (state, action) => {
        state.loading = false
        state.error = action.payload
      })
      .addCase(logoutUser.pending, (state) => {
        state.loading = true
      })
      .addCase(logoutUser.fulfilled, (state) => {
        state.user = null
        state.isAuthenticated = false
        state.loading = false
        state.error = null
      })
      .addCase(logoutUser.rejected, (state, action) => {
        state.user = null
        state.isAuthenticated = false
        state.loading = false
        state.error = action.payload
      })
      .addCase(forgotPending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(forgotFulfilled, (state) => {
        state.loading = false
      })
      .addCase(forgotRejected, (state, action) => {
        state.loading = false
        state.error = action.payload
      })
      .addCase(resetPending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(resetFulfilled, (state) => {
        state.loading = false
      })
      .addCase(resetRejected, (state, action) => {
        state.loading = false
        state.error = action.payload
      })
      .addCase(getCurrentUser.fulfilled, (state, action) => {
        state.user = action.payload
        state.isAuthenticated = true
      })
      .addCase(getCurrentUser.rejected, (state) => {
        state.user = null
        state.isAuthenticated = false
      })
  },
})

export const { clearAuthError, clearLocalAuth } = authSlice.actions
export default authSlice.reducer

