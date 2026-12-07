import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, errorMessage, refreshSession, setAccessToken, TOKEN_KEY, USER_KEY } from '../lib/api'
import type { AuthResponse, Profile, UserSummary } from '../lib/types'

interface AuthContextValue {
  user: UserSummary | null
  initializing: boolean
  login: (email: string, password: string) => Promise<UserSummary>
  register: (payload: RegisterPayload) => Promise<UserSummary>
  logout: () => Promise<void>
  updateUser: (user: UserSummary) => void
}

export interface RegisterPayload {
  name: string
  email: string
  password: string
  confirmPassword: string
  acceptedDisclaimer: boolean
}

const AuthContext = createContext<AuthContextValue | null>(null)

function readStoredUser(): UserSummary | null {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? (JSON.parse(raw) as UserSummary) : null
  } catch {
    return null
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserSummary | null>(readStoredUser)
  const [initializing, setInitializing] = useState(true)

  const persist = useCallback((auth: AuthResponse) => {
    setAccessToken(auth.accessToken)
    localStorage.setItem(USER_KEY, JSON.stringify(auth.user))
    setUser(auth.user)
    return auth.user
  }, [])

  const clear = useCallback(() => {
    setAccessToken(null)
    localStorage.removeItem(USER_KEY)
    setUser(null)
  }, [])

  useEffect(() => {
    let cancelled = false
    const hydrate = async () => {
      const token = localStorage.getItem(TOKEN_KEY)
      if (!token) {
        setInitializing(false)
        return
      }
      try {
        const { data } = await api.get<Profile>('/profile')
        if (cancelled) return
        const summary: UserSummary = {
          id: data.id,
          name: data.name,
          email: data.email,
          role: data.role,
          preferredLanguage: data.preferredLanguage,
          active: data.active,
          createdAt: data.createdAt,
        }
        localStorage.setItem(USER_KEY, JSON.stringify(summary))
        setUser(summary)
      } catch {
        try {
          const refreshed = await refreshSession()
          if (!cancelled) setUser(refreshed.user)
        } catch {
          if (!cancelled) clear()
        }
      } finally {
        if (!cancelled) setInitializing(false)
      }
    }
    void hydrate()
    return () => {
      cancelled = true
    }
  }, [clear])

  const login = useCallback(
    async (email: string, password: string) => {
      try {
        const { data } = await api.post<AuthResponse>('/auth/login', { email, password })
        return persist(data)
      } catch (error) {
        throw new Error(errorMessage(error, 'Unable to sign in.'))
      }
    },
    [persist],
  )

  const register = useCallback(
    async (payload: RegisterPayload) => {
      try {
        const { data } = await api.post<AuthResponse>('/auth/register', payload)
        return persist(data)
      } catch (error) {
        throw new Error(errorMessage(error, 'Unable to create the account.'))
      }
    },
    [persist],
  )

  const logout = useCallback(async () => {
    try {
      await api.post('/auth/logout')
    } catch {
      // Clearing the local session is what matters; the cookie expires server-side.
    } finally {
      clear()
    }
  }, [clear])

  const updateUser = useCallback((next: UserSummary) => {
    localStorage.setItem(USER_KEY, JSON.stringify(next))
    setUser(next)
  }, [])

  const value = useMemo(
    () => ({ user, initializing, login, register, logout, updateUser }),
    [user, initializing, login, register, logout, updateUser],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used inside AuthProvider')
  return context
}
