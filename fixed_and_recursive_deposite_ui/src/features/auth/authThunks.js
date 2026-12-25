import { createAction, createAsyncThunk } from '@reduxjs/toolkit'
import { authApi } from '../../services/authApi'
import { clearSession, setAccessToken } from '../../services/apiClient'

export const loginPending = createAction('auth/loginUser/pending')
export const loginFulfilled = createAction('auth/loginUser/fulfilled')
export const loginRejected = createAction('auth/loginUser/rejected')
export const registerPending = createAction('auth/register/pending')
export const registerFulfilled = createAction('auth/register/fulfilled')
export const registerRejected = createAction('auth/register/rejected')
export const forgotPending = createAction('auth/forgotPassword/pending')
export const forgotFulfilled = createAction('auth/forgotPassword/fulfilled')
export const forgotRejected = createAction('auth/forgotPassword/rejected')
export const resetPending = createAction('auth/resetPassword/pending')
export const resetFulfilled = createAction('auth/resetPassword/fulfilled')
export const resetRejected = createAction('auth/resetPassword/rejected')

// Keep passwords and reset tokens out of Redux action metadata.
export const loginUser = (credentials) => async (dispatch) => {
  dispatch(loginPending())
  try {
    const response = await authApi.login(credentials)
    const data = response.data?.data ?? response.data
    if (!data?.user || typeof data.user !== 'object') {
      throw new Error('The authentication service did not return a user profile.')
    }
    setAccessToken(data.accessToken)
    return dispatch(loginFulfilled(data.user))
  } catch (error) {
    clearSession()
    return dispatch(loginRejected(error.message))
  }
}

export const registerUser = (details) => async (dispatch) => {
  dispatch(registerPending())
  try {
    await authApi.register(details)
    return dispatch(registerFulfilled())
  } catch (error) {
    return dispatch(registerRejected(error.message))
  }
}

export const logoutUser = createAsyncThunk('auth/logoutUser', async (_, { rejectWithValue }) => {
  try {
    await authApi.logout()
    return { success: true }
  } catch (error) {
    return rejectWithValue(error.message)
  } finally {
    clearSession()
  }
})

export const forgotPassword = (email) => async (dispatch) => {
  dispatch(forgotPending())
  try {
    const response = await authApi.forgotPassword(email)
    const data = response.data?.data ?? response.data
    if (!data?.challengeId || (typeof data.otp !== 'string' && typeof data.otp !== 'number') || !data.expiresAt) {
      throw new Error('No local OTP details were returned. Check that local OTP mode is enabled.')
    }
    dispatch(forgotFulfilled())
    return { ok: true, challenge: { challengeId: data.challengeId, otp: String(data.otp), expiresAt: data.expiresAt } }
  } catch (error) {
    dispatch(forgotRejected(error.message))
    return { ok: false, error: error.message }
  }
}

export const resetPassword = (payload) => async (dispatch) => {
  dispatch(resetPending())
  try {
    await authApi.resetPassword(payload)
    return dispatch(resetFulfilled())
  } catch (error) {
    return dispatch(resetRejected(error.message))
  }
}

export const getCurrentUser = createAsyncThunk('auth/getCurrentUser', async (_, { rejectWithValue }) => {
  try {
    await authApi.refresh()
    const response = await authApi.getCurrentUser()
    const data = response.data?.data ?? response.data
    const user = data?.user ?? data
    if (!user || typeof user !== 'object') throw new Error('The authentication service did not return a user profile.')
    return user
  } catch (error) {
    clearSession()
    return rejectWithValue({ message: error.message, status: error.status })
  }
})
