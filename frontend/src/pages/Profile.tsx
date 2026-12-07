import { useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import {
  BadgeCheck,
  CalendarDays,
  CheckCircle2,
  KeyRound,
  Languages,
  Mail,
  ShieldCheck,
  UserRound,
} from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import type { Profile as ProfileType, UserSummary } from '../lib/types'
import { Badge, Button, Card, CardHeader, FieldError, Input, Label, PageHeader, Select } from '../components/ui'
import { formatDate, titleCase } from '../lib/format'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

const profileSchema = z.object({
  name: z.string().min(2, 'Name must be at least 2 characters').max(100),
  email: z.string().min(1, 'Email is required').email('Enter a valid email address'),
  preferredLanguage: z.string().max(10),
})
type ProfileForm = z.infer<typeof profileSchema>

const passwordSchema = z
  .object({
    currentPassword: z.string().min(1, 'Current password is required'),
    newPassword: z
      .string()
      .min(8, 'Use at least 8 characters')
      .max(64)
      .regex(/[a-z]/, 'Include a lower-case letter')
      .regex(/[A-Z]/, 'Include an upper-case letter')
      .regex(/\d/, 'Include a digit'),
    confirmPassword: z.string().min(1, 'Please confirm the new password'),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Passwords do not match',
  })
type PasswordForm = z.infer<typeof passwordSchema>

export default function Profile() {
  const { user, updateUser } = useAuth()
  const { push } = useToast()
  const queryClient = useQueryClient()
  const [saved, setSaved] = useState(false)

  const profileQuery = useQuery({
    queryKey: ['profile'],
    queryFn: async () => {
      const { data } = await api.get<ProfileType>('/profile')
      return data
    },
  })

  const profileForm = useForm<ProfileForm>({
    resolver: zodResolver(profileSchema),
    defaultValues: { name: '', email: '', preferredLanguage: 'en' },
  })

  const passwordForm = useForm<PasswordForm>({
    resolver: zodResolver(passwordSchema),
    defaultValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
  })

  useEffect(() => {
    if (!profileQuery.data) return
    profileForm.reset({
      name: profileQuery.data.name,
      email: profileQuery.data.email,
      preferredLanguage: profileQuery.data.preferredLanguage || 'en',
    })
  }, [profileQuery.data, profileForm])

  const updateMutation = useMutation({
    mutationFn: async (values: ProfileForm) => {
      const { data } = await api.put<ProfileType>('/profile', values)
      return data
    },
    onSuccess: (data) => {
      const summary: UserSummary = {
        id: data.id,
        name: data.name,
        email: data.email,
        role: data.role,
        preferredLanguage: data.preferredLanguage,
        active: data.active,
        createdAt: data.createdAt,
      }
      updateUser(summary)
      void queryClient.invalidateQueries({ queryKey: ['profile'] })
      setSaved(true)
      window.setTimeout(() => setSaved(false), 2500)
      push('Profile updated successfully.', 'success')
    },
    onError: (error) => push(errorMessage(error, 'Could not update the profile.'), 'error'),
  })

  const passwordMutation = useMutation({
    mutationFn: async (values: PasswordForm) => {
      await api.put('/profile/password', values)
    },
    onSuccess: () => {
      passwordForm.reset()
      push('Password changed successfully.', 'success')
    },
    onError: (error) => push(errorMessage(error, 'Could not change the password.'), 'error'),
  })

  const profile = profileQuery.data

  return (
    <div>
      <PageHeader
        eyebrow="Account"
        title="Profile & security"
        description="Manage your account details, preferred language and password."
      />

      <div className="grid gap-5 lg:grid-cols-[0.75fr_1.25fr]">
        {/* Summary */}
        <div className="space-y-5">
          <Card className="p-5">
            <div className="flex items-center gap-3">
              <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-primary/10 text-lg font-bold text-primary">
                {(profile?.name ?? user?.name ?? 'S')
                  .split(' ')
                  .slice(0, 2)
                  .map((part) => part[0]?.toUpperCase())
                  .join('')}
              </span>
              <div className="min-w-0">
                <h2 className="truncate text-base font-bold text-secondary dark:text-white">{profile?.name ?? user?.name}</h2>
                <p className="truncate text-xs text-slate-500 dark:text-slate-400">{profile?.email ?? user?.email}</p>
                <div className="mt-1 flex items-center gap-1.5">
                  <Badge tone={profile?.role === 'ADMIN' ? 'accent' : 'primary'}>{titleCase(profile?.role ?? user?.role)}</Badge>
                  <Badge tone={profile?.active === false ? 'danger' : 'success'}>
                    {profile?.active === false ? 'Inactive' : 'Active'}
                  </Badge>
                </div>
              </div>
            </div>
            <dl className="mt-4 space-y-2.5 border-t border-slate-100 pt-4 text-xs dark:border-slate-800">
              <div className="flex items-center justify-between">
                <dt className="inline-flex items-center gap-1.5 text-slate-400"><Mail className="h-3.5 w-3.5" /> Email</dt>
                <dd className="max-w-[190px] truncate font-medium text-slate-700 dark:text-slate-200">{profile?.email ?? '—'}</dd>
              </div>
              <div className="flex items-center justify-between">
                <dt className="inline-flex items-center gap-1.5 text-slate-400"><Languages className="h-3.5 w-3.5" /> Language</dt>
                <dd className="font-medium text-slate-700 dark:text-slate-200">{profile?.preferredLanguage === 'hi' ? 'Hindi' : 'English'}</dd>
              </div>
              <div className="flex items-center justify-between">
                <dt className="inline-flex items-center gap-1.5 text-slate-400"><CalendarDays className="h-3.5 w-3.5" /> Member since</dt>
                <dd className="font-medium text-slate-700 dark:text-slate-200">{formatDate(profile?.createdAt)}</dd>
              </div>
            </dl>
          </Card>

          <Card className="border-success/20 bg-success/5 p-5">
            <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
              <ShieldCheck className="h-4 w-4 text-success" /> Security status
            </h3>
            <ul className="mt-2 space-y-1.5 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">
              <li className="flex items-center gap-1.5"><CheckCircle2 className="h-3 w-3 text-success" /> Password stored with BCrypt</li>
              <li className="flex items-center gap-1.5"><CheckCircle2 className="h-3 w-3 text-success" /> Short-lived JWT access token</li>
              <li className="flex items-center gap-1.5"><CheckCircle2 className="h-3 w-3 text-success" /> HttpOnly refresh cookie</li>
              <li className="flex items-center gap-1.5"><CheckCircle2 className="h-3 w-3 text-success" /> Rate limiting on auth and AI routes</li>
            </ul>
          </Card>
        </div>

        <div className="space-y-5">
          {/* Profile form */}
          <Card>
            <CardHeader
              title="Personal details"
              subtitle="Changing your email keeps your current session valid."
              action={<UserRound className="h-4 w-4 text-slate-400" />}
            />
            <form className="space-y-4 p-5" onSubmit={profileForm.handleSubmit((values) => updateMutation.mutate(values))} noValidate>
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <Label htmlFor="name">Full name</Label>
                  <Input id="name" placeholder="Your name" {...profileForm.register('name')} />
                  <FieldError message={profileForm.formState.errors.name?.message} />
                </div>
                <div>
                  <Label htmlFor="email">Email address</Label>
                  <Input id="email" type="email" placeholder="you@example.com" {...profileForm.register('email')} />
                  <FieldError message={profileForm.formState.errors.email?.message} />
                </div>
              </div>
              <div className="sm:max-w-xs">
                <Label htmlFor="language">Preferred language</Label>
                <Select id="language" {...profileForm.register('preferredLanguage')}>
                  <option value="en">English</option>
                  <option value="hi">हिन्दी (Hindi)</option>
                </Select>
                <p className="mt-1 text-[10px] text-slate-400">Interface language expansion is planned; answers remain in English.</p>
              </div>
              <div className="flex items-center justify-end gap-2">
                {saved && (
                  <span className="inline-flex items-center gap-1 text-xs font-medium text-success">
                    <BadgeCheck className="h-3.5 w-3.5" /> Saved
                  </span>
                )}
                <Button type="submit" loading={updateMutation.isPending}>Save changes</Button>
              </div>
            </form>
          </Card>

          {/* Password */}
          <Card>
            <CardHeader
              title="Change password"
              subtitle="Use at least 8 characters with upper case, lower case and a digit."
              action={<KeyRound className="h-4 w-4 text-slate-400" />}
            />
            <form className="space-y-4 p-5" onSubmit={passwordForm.handleSubmit((values) => passwordMutation.mutate(values))} noValidate>
              <div>
                <Label htmlFor="currentPassword">Current password</Label>
                <Input id="currentPassword" type="password" autoComplete="current-password" {...passwordForm.register('currentPassword')} />
                <FieldError message={passwordForm.formState.errors.currentPassword?.message} />
              </div>
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <Label htmlFor="newPassword">New password</Label>
                  <Input id="newPassword" type="password" autoComplete="new-password" {...passwordForm.register('newPassword')} />
                  <FieldError message={passwordForm.formState.errors.newPassword?.message} />
                </div>
                <div>
                  <Label htmlFor="confirmPassword">Confirm new password</Label>
                  <Input id="confirmPassword" type="password" autoComplete="new-password" {...passwordForm.register('confirmPassword')} />
                  <FieldError message={passwordForm.formState.errors.confirmPassword?.message} />
                </div>
              </div>
              <div className="flex justify-end">
                <Button type="submit" variant="secondary" loading={passwordMutation.isPending}>Update password</Button>
              </div>
            </form>
          </Card>
        </div>
      </div>
    </div>
  )
}
