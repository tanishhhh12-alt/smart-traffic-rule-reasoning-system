import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import {
  ArrowUpRight,
  Car,
  ChevronRight,
  CircleDollarSign,
  ExternalLink,
  Gavel,
  Scale,
  Search,
  ShieldAlert,
  Sparkles,
} from 'lucide-react'
import { api } from '../lib/api'
import type { Violation, ViolationCheck } from '../lib/types'
import { Badge, Button, Card, EmptyState, Label, PageHeader, Select, Skeleton } from '../components/ui'
import { formatCurrency, severityTone, titleCase } from '../lib/format'

const vehicleTypes = [
  { value: 'LMV', label: 'Car / light motor vehicle' },
  { value: 'TWO_WHEELER', label: 'Two-wheeler' },
  { value: 'HMV', label: 'Heavy motor vehicle' },
  { value: 'ALL', label: 'Any vehicle' },
]

export default function ViolationChecker() {
  const [search, setSearch] = useState('')
  const [debounced, setDebounced] = useState('')
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [vehicleType, setVehicleType] = useState('LMV')
  const [offence, setOffence] = useState<'FIRST' | 'REPEAT'>('FIRST')
  const [checkEnabled, setCheckEnabled] = useState(false)

  useEffect(() => {
    const timer = window.setTimeout(() => setDebounced(search.trim()), 300)
    return () => window.clearTimeout(timer)
  }, [search])

  const violationsQuery = useQuery({
    queryKey: ['violations', debounced],
    queryFn: async () => {
      const { data } = await api.get<Violation[]>('/violations', { params: { q: debounced || undefined } })
      return data
    },
  })

  const violations = useMemo(() => violationsQuery.data ?? [], [violationsQuery.data])
  const selected = violations.find((item) => item.id === selectedId) ?? null

  useEffect(() => {
    if (!selected && violations.length > 0) {
      setSelectedId(violations[0].id)
    }
  }, [violations, selected])

  useEffect(() => {
    setCheckEnabled(false)
  }, [selectedId, vehicleType, offence])

  const checkQuery = useQuery({
    queryKey: ['violation-check', selectedId, vehicleType, offence],
    queryFn: async () => {
      const { data } = await api.get<ViolationCheck>('/violations/check', {
        params: { violationId: selectedId, vehicleType, offence },
      })
      return data
    },
    enabled: checkEnabled && selectedId !== null,
  })

  const runCheck = () => {
    if (selectedId === null) return
    setCheckEnabled(false)
    window.setTimeout(() => setCheckEnabled(true), 0)
  }

  return (
    <div>
      <PageHeader
        eyebrow="Penalty lookup"
        title="Violation & penalty checker"
        description="Select an offence, choose the vehicle class and offence count, then read the fine and licence action from the verified database."
        action={
          <Link to="/ask">
            <Button variant="outline" icon={<Sparkles className="h-4 w-4" />}>Ask about a scenario</Button>
          </Link>
        }
      />

      <div className="grid gap-5 lg:grid-cols-[0.9fr_1.4fr]">
        {/* List */}
        <Card className="flex max-h-[calc(100vh-12rem)] flex-col overflow-hidden lg:sticky lg:top-20">
          <div className="border-b border-slate-100 p-4 dark:border-slate-800">
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <input
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                placeholder="Search violations…"
                className="h-10 w-full rounded-lg border border-slate-300 bg-white pl-9 pr-3 text-sm text-secondary placeholder:text-slate-400 focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
              />
            </div>
            <p className="mt-2 text-[11px] text-slate-400">
              {violationsQuery.isLoading ? 'Loading…' : `${violations.length} offence${violations.length === 1 ? '' : 's'}`}
            </p>
          </div>
          <div className="flex-1 overflow-y-auto">
            {violationsQuery.isLoading ? (
              <div className="space-y-2 p-3">
                {Array.from({ length: 6 }).map((_, index) => (
                  <Skeleton key={index} className="h-14 w-full" />
                ))}
              </div>
            ) : violations.length === 0 ? (
              <div className="p-4">
                <EmptyState icon={<Search className="h-5 w-5" />} title="No offence found" description="Try a different keyword such as helmet, speed or parking." />
              </div>
            ) : (
              <ul className="divide-y divide-slate-100 dark:divide-slate-800">
                {violations.map((violation) => (
                  <li key={violation.id}>
                    <button
                      type="button"
                      onClick={() => setSelectedId(violation.id)}
                      className={`flex w-full items-start gap-3 px-4 py-3 text-left transition ${
                        selectedId === violation.id
                          ? 'bg-primary/5'
                          : 'hover:bg-slate-50 dark:hover:bg-slate-900/50'
                      }`}
                    >
                      <span
                        className={`mt-0.5 rounded-md p-1.5 ${
                          selectedId === violation.id ? 'bg-primary text-white' : 'bg-slate-100 text-slate-400 dark:bg-slate-800'
                        }`}
                      >
                        <Gavel className="h-3.5 w-3.5" />
                      </span>
                      <span className="min-w-0 flex-1">
                        <span className="block truncate text-xs font-semibold text-secondary dark:text-white">{violation.name}</span>
                        <span className="mt-0.5 block font-mono text-[10px] text-slate-400">§ {violation.ruleSection}</span>
                      </span>
                      <ChevronRight className={`mt-1 h-3.5 w-3.5 shrink-0 ${selectedId === violation.id ? 'text-primary' : 'text-slate-300'}`} />
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </Card>

        {/* Detail */}
        <div className="space-y-5">
          {!selected ? (
            <Card>
              <EmptyState
                icon={<Scale className="h-6 w-6" />}
                title="Choose an offence"
                description="Pick a violation from the list to see its statutory section, severity and the penalty for each vehicle class."
              />
            </Card>
          ) : (
            <>
              <Card className="p-5">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone={severityTone(selected.severity)}>{selected.severity}</Badge>
                      <span className="font-mono text-[11px] font-semibold text-primary">§ {selected.ruleSection}</span>
                    </div>
                    <h2 className="mt-2 text-lg font-bold text-secondary dark:text-white">{selected.name}</h2>
                    <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">{selected.ruleTitle}</p>
                  </div>
                  <Link to={`/ask?q=${encodeURIComponent(`What is the penalty for ${selected.name.toLowerCase()} under section ${selected.ruleSection}?`)}`}>
                    <Button size="sm" variant="outline" icon={<Sparkles className="h-3.5 w-3.5" />}>Ask STRRS</Button>
                  </Link>
                </div>
                {selected.description && (
                  <p className="mt-3 text-sm leading-relaxed text-slate-600 dark:text-slate-300">{selected.description}</p>
                )}
                <p className="mt-2 text-[11px] uppercase tracking-wide text-slate-400">{selected.actName}</p>
              </Card>

              {/* Checker */}
              <Card>
                <div className="border-b border-slate-100 px-5 py-4 dark:border-slate-800">
                  <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
                    <CircleDollarSign className="h-4 w-4 text-primary" /> Calculate the applicable penalty
                  </h3>
                  <p className="mt-0.5 text-[11px] text-slate-400">Vehicle class and offence count select the correct database row.</p>
                </div>
                <div className="grid gap-3 p-5 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
                  <div>
                    <Label htmlFor="vehicle-type">Vehicle class</Label>
                    <Select id="vehicle-type" value={vehicleType} onChange={(event) => setVehicleType(event.target.value)}>
                      {vehicleTypes.map((item) => (
                        <option key={item.value} value={item.value}>{item.label}</option>
                      ))}
                    </Select>
                  </div>
                  <div>
                    <Label htmlFor="offence">Offence</Label>
                    <Select id="offence" value={offence} onChange={(event) => setOffence(event.target.value as 'FIRST' | 'REPEAT')}>
                      <option value="FIRST">First offence</option>
                      <option value="REPEAT">Repeat offence</option>
                    </Select>
                  </div>
                  <Button onClick={runCheck} loading={checkQuery.isFetching} icon={<Car className="h-4 w-4" />}>
                    Check
                  </Button>
                </div>

                {checkQuery.isError && (
                  <p className="mx-5 mb-5 rounded-lg bg-danger/5 px-3 py-2 text-xs text-danger">
                    Could not calculate this penalty. Please try another vehicle class.
                  </p>
                )}

                {checkQuery.data && (
                  <div className="mx-5 mb-5 rounded-xl border border-primary/15 bg-primary/5 p-4">
                    <div className="flex flex-wrap items-start justify-between gap-3">
                      <div>
                        <p className="text-[10px] font-semibold uppercase tracking-wide text-primary">Applicable fine</p>
                        <p className="mt-0.5 text-3xl font-bold text-secondary dark:text-white">
                          {formatCurrency(checkQuery.data.fine)}
                        </p>
                        <p className="mt-0.5 text-[11px] text-slate-500 dark:text-slate-400">
                          {checkQuery.data.violationName} · {titleCase(checkQuery.data.vehicleType)} · {checkQuery.data.offence.toLowerCase()} offence
                        </p>
                      </div>
                      <Badge tone={severityTone(checkQuery.data.severity)}>{checkQuery.data.severity}</Badge>
                    </div>
                    <div className="mt-3 grid gap-2 sm:grid-cols-3">
                      <div className="rounded-lg bg-white/70 px-3 py-2 dark:bg-slate-900/60">
                        <p className="text-[10px] uppercase tracking-wide text-slate-400">Repeat fine</p>
                        <p className="text-xs font-semibold text-slate-700 dark:text-slate-200">{formatCurrency(checkQuery.data.repeatFine)}</p>
                      </div>
                      <div className="rounded-lg bg-white/70 px-3 py-2 dark:bg-slate-900/60">
                        <p className="text-[10px] uppercase tracking-wide text-slate-400">Imprisonment</p>
                        <p className="text-xs font-medium text-slate-700 dark:text-slate-200">{checkQuery.data.imprisonment ?? '—'}</p>
                      </div>
                      <div className="rounded-lg bg-white/70 px-3 py-2 dark:bg-slate-900/60">
                        <p className="text-[10px] uppercase tracking-wide text-slate-400">Licence action</p>
                        <p className="text-xs font-medium text-slate-700 dark:text-slate-200">{checkQuery.data.licenceAction ?? '—'}</p>
                      </div>
                    </div>
                    {checkQuery.data.notes && <p className="mt-2 text-[11px] text-slate-500 dark:text-slate-400">{checkQuery.data.notes}</p>}
                    {checkQuery.data.sourceUrl && (
                      <a href={checkQuery.data.sourceUrl} target="_blank" rel="noreferrer" className="mt-2 inline-flex items-center gap-1 text-[11px] font-semibold text-primary hover:underline">
                        Official source <ExternalLink className="h-3 w-3" />
                      </a>
                    )}
                  </div>
                )}
              </Card>

              {/* All penalties */}
              <Card>
                <div className="border-b border-slate-100 px-5 py-4 dark:border-slate-800">
                  <h3 className="text-sm font-semibold text-secondary dark:text-white">Penalty schedule</h3>
                  <p className="mt-0.5 text-[11px] text-slate-400">Every stored vehicle class for this offence.</p>
                </div>
                {selected.penalties.length === 0 ? (
                  <p className="p-5 text-sm text-slate-500 dark:text-slate-400">No penalty rows are linked to this offence.</p>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full min-w-[560px] text-left text-xs">
                      <thead>
                        <tr className="border-b border-slate-100 text-[10px] uppercase tracking-wide text-slate-400 dark:border-slate-800">
                          <th className="px-5 py-2.5 font-medium">Vehicle class</th>
                          <th className="px-5 py-2.5 font-medium">First offence</th>
                          <th className="px-5 py-2.5 font-medium">Repeat</th>
                          <th className="px-5 py-2.5 font-medium">Licence action</th>
                        </tr>
                      </thead>
                      <tbody>
                        {selected.penalties.map((penalty) => (
                          <tr key={penalty.id} className="border-b border-slate-50 last:border-0 dark:border-slate-800/60">
                            <td className="px-5 py-3 font-medium text-secondary dark:text-slate-200">{titleCase(penalty.vehicleType)}</td>
                            <td className="px-5 py-3 text-slate-600 dark:text-slate-300">{formatCurrency(penalty.firstOffenceFine)}</td>
                            <td className="px-5 py-3 text-slate-600 dark:text-slate-300">{formatCurrency(penalty.repeatOffenceFine)}</td>
                            <td className="px-5 py-3 text-slate-500 dark:text-slate-400">{penalty.licenceAction ?? '—'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </Card>

              <div className="flex items-start gap-2 rounded-xl border border-accent/25 bg-accent/5 p-4 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">
                <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-accent-dark dark:text-accent" />
                <p>
                  <strong className="font-semibold">Educational baseline.</strong> Amounts follow the 2019 Motor Vehicles
                  (Amendment) Act. State governments may notify different fines, and compounding or court outcomes can vary.
                  Verify the current official notification before relying on a figure.
                </p>
              </div>
            </>
          )}
        </div>
      </div>

      <p className="mt-6 flex items-center justify-center gap-1 text-[11px] text-slate-400">
        Looking for the legal text? <Link to="/rules" className="inline-flex items-center gap-0.5 font-semibold text-primary hover:underline">Search the rule base <ArrowUpRight className="h-3 w-3" /></Link>
      </p>
    </div>
  )
}
