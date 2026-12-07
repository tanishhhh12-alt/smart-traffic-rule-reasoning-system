import { Link, useNavigate } from 'react-router-dom'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { AlertCircle, ArrowRight, Check, Eye, EyeOff, Lock, Mail, UserRound } from 'lucide-react'
import { Logo } from '../components/Logo'
import { Button, FieldError, Input, Label } from '../components/ui'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

const schema = z
  .object({
    name: z.string().min(2, 'Name must be at least 2 characters').max(100),
    email: z.string().min(1, 'Email is required').email('Enter a valid email address'),
    password: z
      .string()
      .min(8, 'Use at least 8 characters')
      .max(64)
      .regex(/[a-z]/, 'Include a lower-case letter')
      .regex(/[A-Z]/, 'Include an upper-case letter')
      .regex(/\d/, 'Include a digit'),
    confirmPassword: z.string().min(1, 'Please confirm your password'),
    acceptedDisclaimer: z.literal(true, {
      errorMap: () => ({ message: 'You must accept the educational disclaimer' }),
    }),
  })
  .refine((values) => values.password === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Passwords do not match',
  })

type FormValues = z.infer<typeof schema>

const rules = [
  'At least 8 characters',
  'One upper-case and one lower-case letter',
  'At least one digit',
]

export default function Register() {
  const { register: registerUser } = useAuth()
  const { push } = useToast()
  const navigate = useNavigate()
  const [serverError, setServerError] = useState<string | null>(null)
  const [showPassword, setShowPassword] = useState(false)

  const {
    register,
    handleSubmit,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { name: '', email: '', password: '', confirmPassword: '', acceptedDisclaimer: false as true },
  })

  const password = watch('password') ?? ''

  const onSubmit = async (values: FormValues) => {
    setServerError(null)
    try {
      const user = await registerUser({
        name: values.name.trim(),
        email: values.email.trim(),
        password: values.password,
        confirmPassword: values.confirmPassword,
        acceptedDisclaimer: true,
      })
      push(`Account created. Welcome, ${user.name.split(' ')[0]}!`, 'success')
      navigate('/dashboard', { replace: true })
    } catch (error) {
      setServerError(error instanceof Error ? error.message : 'Unable to create the account.')
    }
  }

  return (
    <div className="flex min-h-screen flex-col bg-light dark:bg-dark">
      <header className="mx-auto flex w-full max-w-6xl items-center justify-between px-5 py-5 sm:px-8">
        <Logo />
        <Link to="/login" className="text-sm font-medium text-slate-500 hover:text-primary dark:text-slate-400">
          Already have an account? <span className="font-semibold text-primary">Sign in</span>
        </Link>
      </header>

      <main className="mx-auto grid w-full max-w-6xl flex-1 gap-10 px-5 pb-12 sm:px-8 lg:grid-cols-[0.9fr_1.1fr] lg:items-start lg:pt-8">
        <div className="hidden lg:block">
          <span className="inline-flex items-center gap-2 rounded-full border border-primary/20 bg-primary/5 px-3 py-1 text-xs font-semibold text-primary">
            Create your free account
          </span>
          <h1 className="mt-4 text-4xl font-bold leading-tight tracking-tight text-secondary dark:text-white">
            Reason about the road with confidence.
          </h1>
          <p className="mt-4 max-w-md text-sm leading-relaxed text-slate-500 dark:text-slate-400">
            Save your reasoning history, rate helpful answers, report outdated penalties and explore the verified rule
            base. Your account keeps everything in one place.
          </p>
          <div className="mt-8 space-y-3 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-surface-dark">
            {[
              ['Grounded in law', 'Motor Vehicles Act and Rules of the Road Regulations'],
              ['Transparent', 'Every step shows the fact, rule, condition and inference'],
              ['Practical', 'Fine amounts and licence actions from the database'],
              ['Educational', 'A clear disclaimer on every answer'],
            ].map(([title, body]) => (
              <div key={title} className="flex items-start gap-3">
                <span className="mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-success/10 text-success">
                  <Check className="h-3.5 w-3.5" />
                </span>
                <div>
                  <p className="text-sm font-semibold text-secondary dark:text-white">{title}</p>
                  <p className="text-xs text-slate-500 dark:text-slate-400">{body}</p>
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="mx-auto w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-card dark:border-slate-800 dark:bg-surface-dark sm:p-8">
          <h2 className="text-xl font-bold text-secondary dark:text-white">Create an account</h2>
          <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">It takes less than a minute.</p>

          {serverError && (
            <div className="mt-4 flex items-start gap-2 rounded-lg border border-danger/20 bg-danger/5 px-3 py-2.5 text-sm text-danger">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{serverError}</span>
            </div>
          )}

          <form className="mt-5 space-y-4" onSubmit={handleSubmit(onSubmit)} noValidate>
            <div>
              <Label htmlFor="name">Full name</Label>
              <div className="relative">
                <UserRound className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <Input id="name" autoComplete="name" placeholder="Priya Sharma" className="pl-9" {...register('name')} />
              </div>
              <FieldError message={errors.name?.message} />
            </div>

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
                  autoComplete="new-password"
                  placeholder="Create a strong password"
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
              <ul className="mt-2 grid gap-1">
                {rules.map((rule) => {
                  const passed =
                    (rule.includes('8 characters') && password.length >= 8) ||
                    (rule.includes('upper-case') && /[a-z]/.test(password) && /[A-Z]/.test(password)) ||
                    (rule.includes('digit') && /\d/.test(password))
                  return (
                    <li
                      key={rule}
                      className={`flex items-center gap-1.5 text-[11px] ${
                        passed ? 'text-success' : 'text-slate-400'
                      }`}
                    >
                      <Check className={`h-3 w-3 ${passed ? 'opacity-100' : 'opacity-40'}`} /> {rule}
                    </li>
                  )
                })}
              </ul>
            </div>

            <div>
              <Label htmlFor="confirmPassword">Confirm password</Label>
              <div className="relative">
                <Lock className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <Input
                  id="confirmPassword"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="new-password"
                  placeholder="Re-enter your password"
                  className="pl-9"
                  {...register('confirmPassword')}
                />
              </div>
              <FieldError message={errors.confirmPassword?.message} />
            </div>

            <label className="flex cursor-pointer items-start gap-2.5 rounded-lg bg-slate-50 p-3 dark:bg-slate-900/60">
              <input
                type="checkbox"
                className="mt-0.5 h-4 w-4 rounded border-slate-300 text-primary focus:ring-primary"
                {...register('acceptedDisclaimer')}
              />
              <span className="text-xs leading-relaxed text-slate-500 dark:text-slate-400">
                I understand that STRRS provides <strong className="font-semibold text-slate-700 dark:text-slate-200">educational guidance only</strong>{' '}
                and is not a substitute for legal advice, an official challan decision, or a court ruling.
              </span>
            </label>
            <FieldError message={errors.acceptedDisclaimer?.message} />

            <Button type="submit" className="w-full" size="lg" loading={isSubmitting} icon={<ArrowRight className="h-4 w-4" />}>
              Create account
            </Button>
          </form>

          <p className="mt-4 text-center text-xs text-slate-400">
            By continuing you agree to use STRRS responsibly and to verify the latest gazette notification.
          </p>
        </div>
      </main>
    </div>
  )
}
