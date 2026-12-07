import { useEffect, type ReactNode } from 'react'
import { Link, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import Layout from './components/Layout'
import { ProtectedRoute } from './components/ProtectedRoute'
import { Button, EmptyState } from './components/ui'
import { useAuth } from './context/AuthContext'
import Landing from './pages/Landing'
import Login from './pages/Login'
import Register from './pages/Register'
import Dashboard from './pages/Dashboard'
import Ask from './pages/Ask'
import ReasoningResult from './pages/ReasoningResult'
import SearchRules from './pages/SearchRules'
import ViolationChecker from './pages/ViolationChecker'
import TrafficSigns from './pages/TrafficSigns'
import History from './pages/History'
import Profile from './pages/Profile'
import Settings from './pages/Settings'
import AdminDashboard from './pages/AdminDashboard'

function ScrollToTop() {
  const location = useLocation()
  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'instant' as ScrollBehavior })
  }, [location.pathname])
  return null
}

function GuestRoute({ children }: { children: ReactNode }) {
  const { user, initializing } = useAuth()
  if (initializing) return null
  if (user) return <Navigate to="/dashboard" replace />
  return <>{children}</>
}

export default function App() {
  return (
    <>
      <ScrollToTop />
      <Routes>
        <Route path="/" element={<Landing />} />
        <Route path="/login" element={<GuestRoute><Login /></GuestRoute>} />
        <Route path="/register" element={<GuestRoute><Register /></GuestRoute>} />

        <Route
          element={
            <ProtectedRoute>
              <Layout />
            </ProtectedRoute>
          }
        >
          <Route path="/dashboard" element={<Dashboard />} />
          <Route path="/rules" element={<SearchRules />} />
          <Route path="/ask" element={<Ask />} />
          <Route path="/reasoning/:id" element={<ReasoningResult />} />
          <Route path="/violations" element={<ViolationChecker />} />
          <Route path="/signs" element={<TrafficSigns />} />
          <Route path="/history" element={<History />} />
          <Route path="/profile" element={<Profile />} />
          <Route path="/settings" element={<Settings />} />
        </Route>

        <Route
          path="/admin"
          element={
            <ProtectedRoute adminOnly>
              <Layout />
            </ProtectedRoute>
          }
        >
          <Route index element={<AdminDashboard />} />
        </Route>

        <Route
          path="*"
          element={
            <div className="flex min-h-screen items-center justify-center bg-light px-4 dark:bg-dark">
              <EmptyState
                icon={<span className="font-mono text-lg font-bold">404</span>}
                title="Page not found"
                description="The page you are looking for does not exist or has moved."
                action={
                  <div className="flex gap-2">
                    <Link to="/"><Button variant="outline">Home</Button></Link>
                    <Link to="/dashboard"><Button>Dashboard</Button></Link>
                  </div>
                }
              />
            </div>
          }
        />
      </Routes>
    </>
  )
}
