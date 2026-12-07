import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { AlertCircle, ArrowRight, Eye, EyeOff, Lock, Mail, ShieldCheck, Sparkles } from 'lucide-react'
import { Logo } from '../components/Logo'
import { Button, FieldError, Input, Label } from '../components/ui'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

const schema = z.object({
  email: z.string().min(1, 'Email is required').email('Enter a valid email address'),
  password: z.string().min(1, 'Password is required'),
})

type FormValues = z.infer<typeof schema>

export default function Login() {
  const { login } = useAuth()
  const { push } = useToast()
  const navigate = useNavigate()
  const location = useLocation()
  const [serverError, setServerError] = useState<string | null>(null)
  const [showPassword, setShowPassword] = useState(false)
  const from = (location.state as { from?: string } | null)?.from ?? '/dashboard'

  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({ resolver: zodResolver(schema), defaultValues: { email: '', password: '' } })

  const onSubmit = async (values: FormValues) => {
    setServerError(null)
    try {
      const user = await login(values.email.trim(), values.password)
      push(`Welcome back, ${user.name.split(' ')[0]}!`, 'success')
      navigate(from, { replace: true })
    } catch (error) {
      setServerError(error instanceof Error ? error.message : 'Unable to sign in.')
    }
  }

  const fillDemo = (role: 'user' | 'admin') => {
    setValue('email', role === 'admin' ? 'admin@strrs.local' : 'user@strrs.local')
    setValue('password', role === 'admin' ? 'Admin@123' : 'User@123')
    setServerError(null)
  }

  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      {/* Brand panel */}
      <div className="relative hidden overflow-hidden bg-secondary px-10 py-12 text-white lg:flex lg:flex-col">
        <div className="pointer-events-none absolute inset-0 bg-grid bg-grid opacity-20" />
        <div className="pointer-events-none absolute -left-24 top-1/3 h-80 w-80 rounded-full bg-primary/30 blur-3xl" />
        <div className="pointer-events-none absolute bottom-0 right-0 h-72 w-72 rounded-full bg-accent/20 blur-3xl" />
        <div className="relative">
          <Logo className="[&_span]:text-white" />
        </div>
        <div className="relative my-auto max-w-md">
          <span className="inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/5 px-3 py-1 text-xs font-medium text-slate-200">
            <Sparkles className="h-3.5 w-3.5 text-accent" /> Explainable legal reasoning
          </span>
          <h1 className="mt-5 text-4xl font-bold leading-tight">
            Every verdict has a <span className="text-accent">trail</span> you can follow.
          </h1>
          <p className="mt-4 text-sm leading-relaxed text-slate-300">
            STRRS combines a deterministic symbolic engine, a verified rule base and database-grounded penalties. No
            invented sections. No guessed fines.
          </p>
          <div className="mt-8 space-y-3">
            {[
              'Facts → rules → conditions → inference',
              'Citation verification against active rules',
              'Fine amounts loaded from the penalties table',
              'Optional AI explanation with safe fallback',
            ].map((item) => (
              <div key={item} className="flex items-start gap-2.5 text-sm text-slate-200">
                <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-success" />
                {item}
              </div>
            ))}
          </div>
        </div>
        <p className="relative text-xs text-slate-500">
          Educational guidance only — not legal advice.
        </p>
      </div>

      {/* Form */}
      <div className="flex min-h-screen flex-col justify-center bg-light px-5 py-10 dark:bg-dark sm:px-10">
        <div className="mx-auto w-full max-w-md">
          <div className="mb-8 lg:hidden">
            <Logo />
          </div>
          <h2 className="text-2xl font-bold tracking-tight text-secondary dark:text-white">Welcome back</h2>
          <p className="mt-1.5 text-sm text-slate-500 dark:text-slate-400">
            Sign in to reason about a traffic scenario or browse the rule base.
          </p>

          {serverError && (
            <div className="mt-5 flex items-start gap-2 rounded-lg border border-danger/20 bg-danger/5 px-3 py-2.5 text-sm text-danger">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{serverError}</span>
            </div>
          )}

          <form className="mt-6 space-y-4" onSubmit={handleSubmit(onSubmit)} noValidate>
            <div>
              <Label htmlFor="email">Email address</Label>
              <div className="relative">
                <Mail className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <Input
                  id="email"
                  type="email"
                  autoComplete="email"
                  placeholder="you@example.com"
                  className="pl-9"
                  {...register('email')}
                />
              </div>
              <FieldError message={errors.email?.message} />
            </div>

            <div>
              <Label htmlFor="password">Password</Label>
              <div className="relative">
                <Lock className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <Input
                  id="password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  placeholder="Your password"
                  className="pl-9 pr-10"
                  {...register('password')}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((value) => !value)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                >
                  {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
              <FieldError message={errors.password?.message} />
            </div>

            <Button type="submit" className="w-full" size="lg" loading={isSubmitting} icon={<ArrowRight className="h-4 w-4" />}>
              Sign in
            </Button>
          </form>

          <div className="mt-6 rounded-xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-surface-dark">
            <p className="mb-2 text-[11px] font-semibold uppercase tracking-wide text-slate-400">Demo accounts</p>
            <div className="grid gap-2 sm:grid-cols-2">
              <button
                type="button"
                onClick={() => fillDemo('user')}
                className="rounded-lg border border-slate-200 px-3 py-2 text-left transition hover:border-primary/40 hover:bg-primary/5 dark:border-slate-700"
              >
                <span className="block text-xs font-semibold text-secondary dark:text-white">Standard user</span>
                <span className="block font-mono text-[10px] text-slate-500 dark:text-slate-400">user@strrs.local</span>
              </button>
              <button
                type="button"
                onClick={() => fillDemo('admin')}
                className="rounded-lg border border-slate-200 px-3 py-2 text-left transition hover:border-primary/40 hover:bg-primary/5 dark:border-slate-700"
              >
                <span className="block text-xs font-semibold text-secondary dark:text-white">Administrator</span>
                <span className="block font-mono text-[10px] text-slate-500 dark:text-slate-400">admin@strrs.local</span>
              </button>
            </div>
          </div>

          <p className="mt-6 text-center text-sm text-slate-500 dark:text-slate-400">
            New to STRRS?{' '}
            <Link to="/register" className="font-semibold text-primary hover:underline">
              Create an account
            </Link>
          </p>
        </div>
      </div>
    </div>
  )
}
