import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useMutation, useQuery } from '@tanstack/react-query'
import {
  Bell,
  Check,
  Database,
  Info,
  Laptop,
  LogOut,
  Moon,
  Palette,
  ServerCog,
  ShieldCheck,
  Sparkles,
  Sun,
  Trash2,
} from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import type { Profile } from '../lib/types'
import { Badge, Button, Card, CardHeader, PageHeader } from '../components/ui'
import { useTheme } from '../context/ThemeContext'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

const themeOptions = [
  { value: 'light' as const, label: 'Light', icon: Sun, body: 'Bright surfaces for daytime use.' },
  { value: 'dark' as const, label: 'Dark', icon: Moon, body: 'Reduced glare in low light.' },
  { value: 'system' as const, label: 'System', icon: Laptop, body: 'Follow your operating system.' },
]

export default function Settings() {
  const { theme, setTheme } = useTheme()
  const { user, logout } = useAuth()
  const { push } = useToast()
  const navigate = useNavigate()

  const [language, setLanguage] = useState(user?.preferredLanguage ?? 'en')
  const [emailDigest, setEmailDigest] = useState(() => localStorage.getItem('strrs.notify.digest') === 'true')
  const [safetyTips, setSafetyTips] = useState(() => localStorage.getItem('strrs.notify.tips') !== 'false')

  const profileQuery = useQuery({
    queryKey: ['profile'],
    queryFn: async () => {
      const { data } = await api.get<Profile>('/profile')
      return data
    },
  })

  useEffect(() => {
    if (profileQuery.data?.preferredLanguage) setLanguage(profileQuery.data.preferredLanguage)
  }, [profileQuery.data?.preferredLanguage])

  const languageMutation = useMutation({
    mutationFn: async () => {
      const profile = profileQuery.data
      if (!profile) return null
      const { data } = await api.put<Profile>('/profile', {
        name: profile.name,
        email: profile.email,
        preferredLanguage: language,
      })
      return data
    },
    onSuccess: (data) => {
      if (data) push(`Preferred language saved as ${data.preferredLanguage === 'hi' ? 'Hindi' : 'English'}.`, 'success')
    },
    onError: (error) => push(errorMessage(error, 'Could not save the language preference.'), 'error'),
  })

  const handleLogout = async () => {
    await logout()
    navigate('/login', { replace: true })
  }

  return (
    <div>
      <PageHeader
        eyebrow="Preferences"
        title="Settings"
        description="Personalise the appearance, language and local notifications. Security controls stay close to your account."
      />

      <div className="grid gap-5 lg:grid-cols-[1.3fr_0.7fr]">
        <div className="space-y-5">
          {/* Appearance */}
          <Card>
            <CardHeader title="Appearance" subtitle="Applies instantly and is remembered on this device." action={<Palette className="h-4 w-4 text-slate-400" />} />
            <div className="grid gap-3 p-5 sm:grid-cols-3">
              {themeOptions.map((option) => (
                <button
                  key={option.value}
                  type="button"
                  onClick={() => setTheme(option.value)}
                  className={`relative rounded-xl border p-4 text-left transition ${
                    theme === option.value
                      ? 'border-primary bg-primary/5 ring-1 ring-primary/30'
                      : 'border-slate-200 hover:border-primary/40 dark:border-slate-700'
                  }`}
                >
                  {theme === option.value && (
                    <span className="absolute right-2.5 top-2.5 flex h-5 w-5 items-center justify-center rounded-full bg-primary text-white">
                      <Check className="h-3 w-3" />
                    </span>
                  )}
                  <span className={`flex h-9 w-9 items-center justify-center rounded-lg ${theme === option.value ? 'bg-primary text-white' : 'bg-slate-100 text-slate-500 dark:bg-slate-800 dark:text-slate-400'}`}>
                    <option.icon className="h-4 w-4" />
                  </span>
                  <p className="mt-2.5 text-xs font-semibold text-secondary dark:text-white">{option.label}</p>
                  <p className="mt-0.5 text-[10px] leading-relaxed text-slate-400">{option.body}</p>
                </button>
              ))}
            </div>
          </Card>

          {/* Language */}
          <Card>
            <CardHeader title="Language" subtitle="Saved to your profile and used for future localisation." />
            <div className="flex flex-col gap-3 p-5 sm:flex-row sm:items-end">
              <div className="flex-1">
                <label htmlFor="settings-language" className="mb-1.5 block text-sm font-medium text-slate-700 dark:text-slate-300">
                  Preferred language
                </label>
                <select
                  id="settings-language"
                  value={language}
                  onChange={(event) => setLanguage(event.target.value)}
                  className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm text-secondary focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
                >
                  <option value="en">English</option>
                  <option value="hi">हिन्दी (Hindi)</option>
                </select>
              </div>
              <Button onClick={() => languageMutation.mutate()} loading={languageMutation.isPending} disabled={!profileQuery.data}>
                Save language
              </Button>
            </div>
            <p className="px-5 pb-5 text-[11px] leading-relaxed text-slate-400">
              The current release presents rule explanations in English. The preference is stored so a future bilingual
              interface can use it.
            </p>
          </Card>

          {/* Notifications */}
          <Card>
            <CardHeader title="Local notifications" subtitle="Stored on this device only — no email is sent by this demo." action={<Bell className="h-4 w-4 text-slate-400" />} />
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              <label className="flex cursor-pointer items-center justify-between gap-4 px-5 py-4">
                <span>
                  <span className="block text-sm font-medium text-secondary dark:text-white">Weekly learning digest</span>
                  <span className="block text-[11px] text-slate-400">A reminder to review the rules you searched.</span>
                </span>
                <input
                  type="checkbox"
                  checked={emailDigest}
                  onChange={(event) => {
                    setEmailDigest(event.target.checked)
                    localStorage.setItem('strrs.notify.digest', String(event.target.checked))
                    push('Notification preference updated.', 'info')
                  }}
                  className="h-4 w-4 rounded border-slate-300 text-primary focus:ring-primary"
                />
              </label>
              <label className="flex cursor-pointer items-center justify-between gap-4 px-5 py-4">
                <span>
                  <span className="block text-sm font-medium text-secondary dark:text-white">Safety tips</span>
                  <span className="block text-[11px] text-slate-400">Show contextual road-safety reminders in results.</span>
                </span>
                <input
                  type="checkbox"
                  checked={safetyTips}
                  onChange={(event) => {
                    setSafetyTips(event.target.checked)
                    localStorage.setItem('strrs.notify.tips', String(event.target.checked))
                    push('Notification preference updated.', 'info')
                  }}
                  className="h-4 w-4 rounded border-slate-300 text-primary focus:ring-primary"
                />
              </label>
            </div>
          </Card>

          {/* Data & account */}
          <Card>
            <CardHeader title="Data & account" subtitle="You control your saved reasoning history." />
            <div className="space-y-3 p-5">
              <Link
                to="/history"
                className="flex items-center justify-between rounded-lg border border-slate-200 px-4 py-3 transition hover:border-primary/40 dark:border-slate-700"
              >
                <span className="flex items-center gap-2 text-sm text-slate-600 dark:text-slate-300">
                  <Trash2 className="h-4 w-4 text-slate-400" /> Review or clear history
                </span>
                <span className="text-[11px] text-slate-400">Open history →</span>
              </Link>
              <button
                type="button"
                onClick={handleLogout}
                className="flex w-full items-center justify-between rounded-lg border border-danger/25 bg-danger/5 px-4 py-3 text-sm font-medium text-danger transition hover:bg-danger/10"
              >
                <span className="flex items-center gap-2"><LogOut className="h-4 w-4" /> Sign out of this device</span>
                <span className="text-[11px] opacity-70">End session</span>
              </button>
            </div>
          </Card>
        </div>

        <div className="space-y-5">
          <Card className="p-5">
            <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
              <ServerCog className="h-4 w-4 text-primary" /> System information
            </h3>
            <dl className="mt-3 space-y-2.5 text-xs">
              {[
                ['Application', 'STRRS 1.0.0'],
                ['API base', import.meta.env.VITE_API_URL ?? '/api (proxied)'],
                ['Frontend', 'React 18 · TypeScript · Vite'],
                ['Backend', 'Spring Boot 3 · MySQL 8 / H2 dev'],
                ['Reasoning', 'Symbolic engine + optional LLM'],
              ].map(([label, value]) => (
                <div key={label} className="flex items-start justify-between gap-3">
                  <dt className="shrink-0 text-slate-400">{label}</dt>
                  <dd className="text-right font-medium text-slate-600 dark:text-slate-300">{value}</dd>
                </div>
              ))}
            </dl>
            <div className="mt-3 flex flex-wrap gap-1.5">
              <Badge tone="success"><ShieldCheck className="h-3 w-3" /> JWT + BCrypt</Badge>
              <Badge tone="primary"><Database className="h-3 w-3" /> DB penalties</Badge>
              <Badge tone="accent"><Sparkles className="h-3 w-3" /> Explainable</Badge>
            </div>
          </Card>

          <Card className="border-accent/25 bg-accent/5 p-5">
            <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
              <Info className="h-4 w-4 text-accent-dark dark:text-accent" /> Disclaimer
            </h3>
            <p className="mt-2 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">
              STRRS is an educational third-year project. It does not provide legal advice, does not issue a challan and
              does not replace a court or traffic authority. Penalty amounts are a baseline and may differ by state.
              Always verify the latest official notification.
            </p>
          </Card>

          <Card className="p-5">
            <h3 className="text-sm font-semibold text-secondary dark:text-white">About the rule base</h3>
            <p className="mt-2 text-[11px] leading-relaxed text-slate-500 dark:text-slate-400">
              Provisions are curated from the Motor Vehicles Act, 1988 and the Rules of the Road Regulations, 2017. Each
              rule carries a section number, plain-English summary, legal text, keywords and recorded exceptions. The
              optional AI provider only explains — it never supplies a citation or fine.
            </p>
            <Link to="/rules" className="mt-3 inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline">
              Browse the knowledge base →
            </Link>
          </Card>
        </div>
      </div>
    </div>
  )
}
