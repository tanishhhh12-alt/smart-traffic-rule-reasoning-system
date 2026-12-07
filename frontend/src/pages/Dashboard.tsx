import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import {
  ArrowRight,
  BookOpen,
  Brain,
  Gauge,
  History,
  Scale,
  Sparkles,
  TrendingUp,
  TriangleAlert,
} from 'lucide-react'
import { api } from '../lib/api'
import type { HistoryItem, PageResponse, Rule, Sign } from '../lib/types'
import { useAuth } from '../context/AuthContext'
import { Button, Card, CardHeader, ConfidenceBar, PageHeader, Skeleton, StatCard, VerdictBadge } from '../components/ui'
import { formatDate, relativeTime, titleCase, verdictTone } from '../lib/format'

const suggestions = [
  'I rode a bike without a helmet to a hospital in an emergency.',
  'I crossed a red light because a police officer waved me through.',
  'My car insurance expired yesterday and I drove it to work.',
]

const quickLinks = [
  { to: '/ask', label: 'New reasoning', body: 'Describe a scenario', icon: Sparkles, tone: 'bg-primary/10 text-primary' },
  { to: '/rules', label: 'Search rules', body: '22 verified provisions', icon: BookOpen, tone: 'bg-accent/15 text-accent-dark dark:text-accent' },
  { to: '/violations', label: 'Penalty checker', body: 'Look up a fine', icon: Scale, tone: 'bg-success/10 text-success' },
  { to: '/signs', label: 'Traffic signs', body: '15 sign references', icon: Gauge, tone: 'bg-danger/10 text-danger' },
]

export default function Dashboard() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [scenario, setScenario] = useState('')

  const historyQuery = useQuery({
    queryKey: ['history', 'recent'],
    queryFn: async () => {
      const { data } = await api.get<PageResponse<HistoryItem>>('/history', { params: { page: 0, size: 5 } })
      return data
    },
  })

  const rulesQuery = useQuery({
    queryKey: ['rules', 'count'],
    queryFn: async () => {
      const { data } = await api.get<PageResponse<Rule>>('/rules', { params: { page: 0, size: 1 } })
      return data
    },
  })

  const signsQuery = useQuery({
    queryKey: ['signs', 'count'],
    queryFn: async () => {
      const { data } = await api.get<Sign[]>('/signs')
      return data
    },
  })

  const recent = historyQuery.data?.content ?? []
  const averageConfidence = recent.length
    ? recent.reduce((sum, item) => sum + item.confidenceScore, 0) / recent.length
    : 0
  const illegalCount = recent.filter((item) => item.verdict === 'ILLEGAL').length

  const goAsk = () => {
    const trimmed = scenario.trim()
    navigate(trimmed.length >= 10 ? `/ask?q=${encodeURIComponent(trimmed)}` : '/ask')
  }

  return (
    <div>
      <PageHeader
        eyebrow="Dashboard"
        title={`Good to see you, ${user?.name?.split(' ')[0] ?? 'there'}`}
        description="Ask a traffic scenario, search the verified rule base, or review your recent reasoning."
        action={
          <Link to="/ask">
            <Button icon={<Sparkles className="h-4 w-4" />}>New reasoning</Button>
          </Link>
        }
      />

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Your queries"
          value={historyQuery.isLoading ? '—' : historyQuery.data?.totalElements ?? 0}
          hint="Saved in your history"
          icon={<Brain className="h-5 w-5" />}
        />
        <StatCard
          label="Average confidence"
          value={historyQuery.isLoading ? '—' : `${averageConfidence.toFixed(1)}%`}
          hint="Across your last 5 queries"
          icon={<TrendingUp className="h-5 w-5" />}
          tone="success"
        />
        <StatCard
          label="Verified rules"
          value={rulesQuery.isLoading ? '—' : rulesQuery.data?.totalElements ?? 0}
          hint="Active provisions in the database"
          icon={<BookOpen className="h-5 w-5" />}
          tone="warning"
        />
        <StatCard
          label="Traffic signs"
          value={signsQuery.isLoading ? '—' : signsQuery.data?.length ?? 0}
          hint="Mandatory, cautionary, informatory"
          icon={<Gauge className="h-5 w-5" />}
          tone="danger"
        />
      </div>

      <div className="mt-5 grid gap-5 lg:grid-cols-[1.35fr_0.65fr]">
        {/* Ask card */}
        <Card className="overflow-hidden">
          <div className="relative border-b border-slate-100 bg-gradient-to-br from-primary/5 via-transparent to-accent/5 px-5 py-5 dark:border-slate-800">
            <div className="flex items-center gap-2">
              <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-primary text-white">
                <Sparkles className="h-4 w-4" />
              </span>
              <div>
                <h2 className="text-sm font-semibold text-secondary dark:text-white">Ask STRRS</h2>
                <p className="text-xs text-slate-500 dark:text-slate-400">Describe what happened in plain English.</p>
              </div>
            </div>
            <textarea
              value={scenario}
              onChange={(event) => setScenario(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && (event.metaKey || event.ctrlKey)) goAsk()
              }}
              rows={4}
              maxLength={1000}
              placeholder="Example: I crossed a red signal on a two-wheeler because an ambulance was behind me. Is that allowed?"
              className="mt-4 w-full resize-none rounded-xl border border-slate-200 bg-white px-3.5 py-3 text-sm leading-relaxed text-secondary placeholder:text-slate-400 focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
            />
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap gap-1.5">
                {suggestions.slice(0, 2).map((item) => (
                  <button
                    key={item}
                    type="button"
                    onClick={() => setScenario(item)}
                    className="rounded-full border border-slate-200 bg-white px-2.5 py-1 text-[11px] text-slate-500 transition hover:border-primary/40 hover:text-primary dark:border-slate-700 dark:bg-slate-900 dark:text-slate-400"
                  >
                    {item.length > 46 ? `${item.slice(0, 46)}…` : item}
                  </button>
                ))}
              </div>
              <div className="flex items-center gap-2">
                <span className="font-mono text-[10px] text-slate-400">{scenario.length}/1000</span>
                <Button size="sm" onClick={goAsk} icon={<ArrowRight className="h-3.5 w-3.5" />}>
                  Reason
                </Button>
              </div>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-px bg-slate-100 dark:bg-slate-800 sm:grid-cols-4">
            {quickLinks.map((link) => (
              <Link
                key={link.to}
                to={link.to}
                className="group flex flex-col gap-2 bg-white p-4 transition hover:bg-slate-50 dark:bg-surface-dark dark:hover:bg-slate-900/60"
              >
                <span className={`flex h-8 w-8 items-center justify-center rounded-lg ${link.tone}`}>
                  <link.icon className="h-4 w-4" />
                </span>
                <span>
                  <span className="block text-xs font-semibold text-secondary dark:text-white">{link.label}</span>
                  <span className="block text-[11px] text-slate-400">{link.body}</span>
                </span>
              </Link>
            ))}
          </div>
        </Card>

        {/* Snapshot */}
        <div className="space-y-5">
          <Card className="p-5">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-semibold text-secondary dark:text-white">Recent confidence</h3>
              <span className="text-[11px] uppercase tracking-wide text-slate-400">Last 5</span>
            </div>
            {historyQuery.isLoading ? (
              <div className="mt-4 space-y-3">
                <Skeleton className="h-8 w-full" />
                <Skeleton className="h-8 w-5/6" />
              </div>
            ) : recent.length === 0 ? (
              <p className="mt-4 text-xs leading-relaxed text-slate-500 dark:text-slate-400">
                No queries yet. Your first reasoning result will appear here.
              </p>
            ) : (
              <div className="mt-4 space-y-3">
                {recent.slice(0, 3).map((item) => (
                  <Link key={item.id} to={`/reasoning/${item.id}`} className="block group">
                    <div className="mb-1 flex items-center justify-between gap-2">
                      <span className="truncate text-xs font-medium text-slate-600 group-hover:text-primary dark:text-slate-300">
                        {item.scenarioText}
                      </span>
                      <span className="shrink-0 font-mono text-[10px] text-slate-400">
                        {item.confidenceScore.toFixed(0)}%
                      </span>
                    </div>
                    <div className="h-1.5 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                      <div
                        className={`h-full rounded-full ${
                          item.confidenceScore >= 80 ? 'bg-success' : item.confidenceScore >= 60 ? 'bg-accent' : 'bg-danger'
                        }`}
                        style={{ width: `${Math.max(4, item.confidenceScore)}%` }}
                      />
                    </div>
                  </Link>
                ))}
              </div>
            )}
          </Card>

          <Card className="border-accent/25 bg-accent/5 p-5 dark:bg-accent/5">
            <div className="flex items-start gap-3">
              <span className="rounded-lg bg-accent/15 p-2 text-accent-dark dark:text-accent">
                <TriangleAlert className="h-4 w-4" />
              </span>
              <div>
                <h3 className="text-sm font-semibold text-secondary dark:text-white">A quick reminder</h3>
                <p className="mt-1 text-xs leading-relaxed text-slate-600 dark:text-slate-300">
                  STRRS is educational. Penalty amounts are the 2019-amendment baseline and states may notify different
                  amounts. Always confirm with the official source.
                </p>
              </div>
            </div>
          </Card>
        </div>
      </div>

      {/* Recent history */}
      <Card className="mt-5">
        <CardHeader
          title="Recent reasoning"
          subtitle="Your last five scenarios"
          action={
            <Link to="/history" className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline">
              View all <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          }
        />
        {historyQuery.isLoading ? (
          <div className="space-y-3 p-5">
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-12 w-5/6" />
          </div>
        ) : recent.length === 0 ? (
          <div className="flex flex-col items-center gap-3 px-5 py-12 text-center">
            <History className="h-8 w-8 text-slate-300" />
            <p className="text-sm font-medium text-secondary dark:text-white">No reasoning yet</p>
            <p className="max-w-sm text-xs text-slate-500 dark:text-slate-400">
              Ask your first scenario to see the facts, rules, conditions and verified penalty in one place.
            </p>
            <Link to="/ask">
              <Button size="sm" variant="outline" icon={<Sparkles className="h-3.5 w-3.5" />}>
                Ask a scenario
              </Button>
            </Link>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[640px] text-left text-sm">
              <thead>
                <tr className="border-b border-slate-100 text-[11px] uppercase tracking-wide text-slate-400 dark:border-slate-800">
                  <th className="px-5 py-2.5 font-medium">Scenario</th>
                  <th className="px-5 py-2.5 font-medium">Verdict</th>
                  <th className="px-5 py-2.5 font-medium">Confidence</th>
                  <th className="px-5 py-2.5 font-medium">When</th>
                </tr>
              </thead>
              <tbody>
                {recent.map((item) => (
                  <tr
                    key={item.id}
                    onClick={() => navigate(`/reasoning/${item.id}`)}
                    className="cursor-pointer border-b border-slate-50 transition last:border-0 hover:bg-slate-50 dark:border-slate-800/60 dark:hover:bg-slate-900/40"
                  >
                    <td className="max-w-[340px] px-5 py-3">
                      <p className="truncate text-xs font-medium text-secondary dark:text-slate-200">{item.scenarioText}</p>
                      <p className="mt-0.5 text-[10px] text-slate-400">
                        {titleCase(item.category)} · {titleCase(item.vehicleType)}
                      </p>
                    </td>
                    <td className="px-5 py-3">
                      <VerdictBadge verdict={item.verdict} />
                    </td>
                    <td className="px-5 py-3">
                      <div className="flex items-center gap-2">
                        <div className="h-1.5 w-16 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                          <div
                            className={`h-full ${
                              item.confidenceScore >= 80 ? 'bg-success' : item.confidenceScore >= 60 ? 'bg-accent' : 'bg-danger'
                            }`}
                            style={{ width: `${item.confidenceScore}%` }}
                          />
                        </div>
                        <span className="font-mono text-[10px] text-slate-500">{item.confidenceScore.toFixed(1)}%</span>
                      </div>
                    </td>
                    <td className="whitespace-nowrap px-5 py-3 text-[11px] text-slate-400">{relativeTime(item.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <div className="mt-5 grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-surface-dark">
          <p className="text-[11px] uppercase tracking-wide text-slate-400">Verdict mix (recent)</p>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
            {recent.length === 0 ? '—' : `${illegalCount} of ${recent.length} assessed as illegal`}
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-surface-dark">
          <p className="text-[11px] uppercase tracking-wide text-slate-400">Knowledge base</p>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
            {rulesQuery.data?.totalElements ?? '—'} rules · {signsQuery.data?.length ?? '—'} signs
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-surface-dark">
          <p className="text-[11px] uppercase tracking-wide text-slate-400">Account</p>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
            {titleCase(user?.role)} since {formatDate(user?.createdAt)}
          </p>
        </div>
      </div>

      {recent.length > 0 && (
        <div className="mt-5">
          <ConfidenceBar score={averageConfidence} band={averageConfidence >= 80 ? 'High' : averageConfidence >= 60 ? 'Medium' : 'Low'} />
          <p className="mt-1 text-[11px] text-slate-400">
            Average confidence of your recent answers. Open a result to inspect the full breakdown.
          </p>
        </div>
      )}

      <p className="mt-8 text-center text-[11px] leading-relaxed text-slate-400">
        {verdictTone('LEGAL') && 'Green = legal, amber = conditional, red = illegal, grey = uncertain. '}
        STRRS is not a substitute for official legal advice.
      </p>
    </div>
  )
}
