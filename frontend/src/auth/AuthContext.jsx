import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import api from '../api/client.js'

const AuthContext = createContext(null)

function readStoredUser() {
  try {
    return JSON.parse(localStorage.getItem('showly.user') || 'null')
  } catch {
    localStorage.removeItem('showly.user')
    return null
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readStoredUser)

  const saveAuth = useCallback((response) => {
    localStorage.setItem('showly.token', response.accessToken)
    const nextUser = {
      id: response.userId,
      name: response.name,
      email: response.email,
      role: response.role,
    }
    localStorage.setItem('showly.user', JSON.stringify(nextUser))
    setUser(nextUser)
    return nextUser
  }, [])

  const login = useCallback(async (credentials) => {
    const { data } = await api.post('/auth/login', credentials)
    return saveAuth(data)
  }, [saveAuth])

  const register = useCallback(async (details) => {
    const { data } = await api.post('/auth/register', details)
    return saveAuth(data)
  }, [saveAuth])

  const logout = useCallback(() => {
    localStorage.removeItem('showly.token')
    localStorage.removeItem('showly.user')
    setUser(null)
  }, [])

  useEffect(() => {
    window.addEventListener('showly:unauthorized', logout)
    return () => window.removeEventListener('showly:unauthorized', logout)
  }, [logout])

  const value = useMemo(() => ({
    user,
    isAuthenticated: Boolean(user && localStorage.getItem('showly.token')),
    login,
    register,
    logout,
  }), [user, login, register, logout])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used within AuthProvider')
  return context
}
