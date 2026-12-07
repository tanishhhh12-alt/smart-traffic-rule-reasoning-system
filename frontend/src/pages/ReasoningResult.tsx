import { useMemo, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { useMutation, useQuery } from '@tanstack/react-query'
import {
  AlertTriangle,
  ArrowLeft,
  ArrowRight,
  BookOpen,
  Brain,
  CheckCircle2,
  Clock,
  Copy,
  Database,
  ExternalLink,
  Flag,
  Gauge,
  Info,
  Lightbulb,
  ListChecks,
  Loader2,
  MessageSquare,
  Scale,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  Star,
  ThumbsDown,
  ThumbsUp,
  XCircle,
} from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import type { ReasoningResponse, ReportType } from '../lib/types'
import { Badge, Button, Card, CardHeader, ConfidenceBar, EmptyState, Label, Modal, Select, Spinner, Textarea, VerdictBadge } from '../components/ui'
import { confidenceTone, formatDateTime, titleCase } from '../lib/format'
import { useToast } from '../context/ToastContext'

const verdictStyles: Record<string, { wrapper: string; icon: typeof CheckCircle2; label: string; description: string }> = {
  LEGAL: {
    wrapper: 'border-success/25 bg-success/5',
    icon: CheckCircle2,
    label: 'Legal on the stated facts',
    description: 'The described conduct appears to comply with the applicable rule. Continue to drive with care.',
  },
  ILLEGAL: {
    wrapper: 'border-danger/25 bg-danger/5',
    icon: XCircle,
    label: 'Violation on the stated facts',
    description: 'A prohibited act is established and no recognised exception applies on the facts provided.',
  },
  CONDITIONAL: {
    wrapper: 'border-accent/30 bg-accent/5',
    icon: AlertTriangle,
    label: 'Conditional — depends on the facts',
    description: 'An exception may apply, but it is not automatic. The competent authority or court decides case by case.',
  },
  UNCERTAIN: {
    wrapper: 'border-slate-300 bg-slate-50 dark:border-slate-700 dark:bg-slate-900/50',
    icon: Info,
    label: 'Uncertain — more facts needed',
    description: 'The engine could not reach a reliable conclusion from the available facts. Add detail and try again.',
  },
}

const breakdownLabels: { key: keyof ReasoningResponse['confidenceBreakdown']; label: string; weight: string; hint: string }[] = [
  { key: 'retrievalStrength', label: 'Retrieval strength', weight: '35%', hint: 'How well the retrieved rules match the facts.' },
  { key: 'citationValidity', label: 'Citation validity', weight: '30%', hint: 'Share of cited sections that exist in the retrieved set.' },
  { key: 'verdictConsistency', label: 'Verdict consistency', weight: '20%', hint: 'Agreement between the symbolic and final verdict.' },
  { key: 'ambiguityFactor', label: 'Clarity of facts', weight: '15%', hint: 'Inverse of the extracted ambiguity level.' },
]

export default function ReasoningResult() {
  const { id } = useParams<{ id: string }>()
  const location = useLocation()
  const navigate = useNavigate()
  const { push } = useToast()
  const seeded = (location.state as { result?: ReasoningResponse } | null)?.result
  const queryId = Number(id)

  const resultQuery = useQuery({
    queryKey: ['reasoning', queryId],
    queryFn: async () => {
      const { data } = await api.get<ReasoningResponse>(`/history/${queryId}`)
      return data
    },
    enabled: Number.isFinite(queryId) && (!seeded || seeded.id !== queryId),
    initialData: seeded && seeded.id === queryId ? seeded : undefined,
  })

  const result = resultQuery.data
  const [copied, setCopied] = useState(false)
  const [rating, setRating] = useState(0)
  const [hoverRating, setHoverRating] = useState(0)
  const [helpful, setHelpful] = useState<boolean | null>(null)
  const [comment, setComment] = useState('')
  const [feedbackSent, setFeedbackSent] = useState(false)
  const [reportOpen, setReportOpen] = useState(false)
  const [reportType, setReportType] = useState<ReportType>('INCORRECT_RULE')
  const [reportText, setReportText] = useState('')

  const feedbackMutation = useMutation({
    mutationFn: async () => {
      const { data } = await api.post('/feedback', {
        queryId,
        rating,
        isHelpful: helpful,
        comment: comment.trim() || undefined,
      })
      return data
    },
    onSuccess: () => {
      setFeedbackSent(true)
      push('Thank you — your feedback helps improve the rule base.', 'success')
    },
    onError: (error) => push(errorMessage(error, 'Could not submit feedback.'), 'error'),
  })

  const reportMutation = useMutation({
    mutationFn: async () => {
      const { data } = await api.post('/reports', {
        ruleId: result?.applicableRules[0]?.id,
        reportType,
        description: reportText.trim(),
      })
      return data
    },
    onSuccess: () => {
      setReportOpen(false)
      setReportText('')
      push('Report submitted. An administrator will review it.', 'success')
    },
    onError: (error) => push(errorMessage(error, 'Could not submit the report.'), 'error'),
  })

  const verdictStyle = useMemo(
    () => (result ? verdictStyles[result.verdict] ?? verdictStyles.UNCERTAIN : verdictStyles.UNCERTAIN),
    [result],
  )

  if (!Number.isFinite(queryId)) {
    return <EmptyState title="Invalid result" description="This reasoning result does not exist." action={<Link to="/history"><Button>Back to history</Button></Link>} />
  }

  if (resultQuery.isLoading) {
    return (
      <div className="flex min-h-[50vh] items-center justify-center">
        <Spinner label="Loading reasoning result…" />
      </div>
    )
  }

  if (resultQuery.isError || !result) {
    return (
      <EmptyState
        icon={<Brain className="h-6 w-6" />}
        title="Result not found"
        description="The result may have been deleted, or it belongs to another account."
        action={
          <div className="flex gap-2">
            <Link to="/history"><Button variant="outline">History</Button></Link>
            <Link to="/ask"><Button icon={<Sparkles className="h-4 w-4" />}>New reasoning</Button></Link>
          </div>
        }
      />
    )
  }

  const VerdictIcon = verdictStyle.icon

  const copyResult = async () => {
    const text = [
      `Scenario: ${result.scenarioText}`,
      `Verdict: ${result.verdict} (confidence ${result.confidenceScore}%)`,
      ...result.reasoningSteps.map((step) => `${step.step}. ${step.fact} [${step.rule}] ${step.inference}`),
      result.primaryPenalty
        ? `Penalty: ${result.primaryPenalty.violationName} — ₹${result.primaryPenalty.firstOffenceFine ?? '—'}`
        : 'Penalty: none recommended',
      `Suggested action: ${result.correctAction}`,
      result.disclaimer,
    ].join('\n')
    try {
      await navigator.clipboard.writeText(text)
      setCopied(true)
      push('Result copied to clipboard.', 'success')
      window.setTimeout(() => setCopied(false), 2500)
    } catch {
      push('Clipboard access was blocked by the browser.', 'error')
    }
  }

  return (
    <div>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <button
          type="button"
          onClick={() => navigate(-1)}
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-500 transition hover:text-primary dark:text-slate-400"
        >
          <ArrowLeft className="h-4 w-4" /> Back
        </button>
        <div className="flex items-center gap-2">
          <Button size="sm" variant="outline" onClick={copyResult} icon={copied ? <CheckCircle2 className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}>
            {copied ? 'Copied' : 'Copy'}
          </Button>
          <Button size="sm" variant="outline" onClick={() => setReportOpen(true)} icon={<Flag className="h-3.5 w-3.5" />}>
            Report
          </Button>
          <Link to="/ask">
            <Button size="sm" icon={<Sparkles className="h-3.5 w-3.5" />}>New scenario</Button>
          </Link>
        </div>
      </div>

      {/* Verdict hero */}
      <Card className={`overflow-hidden border ${verdictStyle.wrapper}`}>
        <div className="px-5 py-5 sm:px-6">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div className="flex items-start gap-3">
              <span className="mt-0.5 rounded-xl bg-white p-2.5 shadow-sm dark:bg-slate-900">
                <VerdictIcon className={`h-5 w-5 ${result.verdict === 'LEGAL' ? 'text-success' : result.verdict === 'ILLEGAL' ? 'text-danger' : result.verdict === 'CONDITIONAL' ? 'text-accent-dark dark:text-accent' : 'text-slate-400'}`} />
              </span>
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <VerdictBadge verdict={result.verdict} />
                  <span className={`rounded-full px-2 py-0.5 text-[10px] font-semibold ${confidenceTone(result.confidenceScore) === 'success' ? 'bg-success/10 text-success' : confidenceTone(result.confidenceScore) === 'warning' ? 'bg-accent/15 text-accent-dark dark:text-accent' : 'bg-danger/10 text-danger'}`}>
                    {result.confidenceBand} confidence
                  </span>
                  {result.outOfScope && <Badge tone="neutral">Out of scope</Badge>}
                </div>
                <h1 className="mt-2 text-lg font-bold leading-snug text-secondary dark:text-white sm:text-xl">
                  {verdictStyle.label}
                </h1>
                <p className="mt-1 max-w-2xl text-sm leading-relaxed text-slate-600 dark:text-slate-300">
                  {verdictStyle.description}
                </p>
              </div>
            </div>
            <div className="shrink-0 rounded-xl bg-white/80 px-4 py-3 text-center shadow-sm dark:bg-slate-900/70 sm:min-w-[112px]">
              <p className="font-mono text-2xl font-bold text-secondary dark:text-white">{result.confidenceScore.toFixed(1)}%</p>
              <p className="mt-0.5 text-[10px] uppercase tracking-wide text-slate-400">Confidence</p>
            </div>
          </div>

          <div className="mt-4 rounded-lg bg-white/70 px-3.5 py-3 text-sm leading-relaxed text-slate-600 dark:bg-slate-950/40 dark:text-slate-300">
            <span className="mr-1.5 font-semibold text-slate-400">Scenario:</span>
            {result.scenarioText}
          </div>

          <div className="mt-3 flex flex-wrap items-center gap-x-4 gap-y-1 text-[11px] text-slate-500 dark:text-slate-400">
            <span className="inline-flex items-center gap-1"><Clock className="h-3 w-3" /> {formatDateTime(result.createdAt)}</span>
            <span className="inline-flex items-center gap-1 font-mono"><Database className="h-3 w-3" /> {result.modelName}</span>
            <span className="inline-flex items-center gap-1"><Gauge className="h-3 w-3" /> {result.latencyMs} ms</span>
            <span>Result #{result.id}</span>
          </div>

          {result.fallbackNotice && (
            <div className="mt-3 flex items-start gap-2 rounded-lg border border-accent/25 bg-accent/10 px-3 py-2 text-xs leading-relaxed text-slate-700 dark:text-slate-200">
              <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-accent-dark dark:text-accent" />
              {result.fallbackNotice}
            </div>
          )}
        </div>
      </Card>

      <div className="mt-5 grid gap-5 lg:grid-cols-[1.4fr_0.8fr]">
        <div className="space-y-5">
          {/* Reasoning steps */}
          <Card>
            <CardHeader
              title="Reasoning trace"
              subtitle="Fact → rule → condition → inference"
              action={<Badge tone="primary">{result.reasoningSteps.length} steps</Badge>}
            />
            <div className="p-5">
              {result.reasoningSteps.length === 0 ? (
                <p className="text-sm text-slate-500 dark:text-slate-400">No reasoning steps were produced.</p>
              ) : (
                <ol className="relative space-y-5 border-l border-slate-200 pl-6 dark:border-slate-700">
                  {result.reasoningSteps.map((step) => (
                    <li key={step.step} className="relative">
                      <span className="absolute -left-[31px] flex h-6 w-6 items-center justify-center rounded-full bg-primary text-[10px] font-bold text-white ring-4 ring-white dark:ring-surface-dark">
                        {step.step}
                      </span>
                      <div className="space-y-2">
                        <div>
                          <p className="text-[10px] font-semibold uppercase tracking-wide text-slate-400">Fact</p>
                          <p className="text-sm leading-relaxed text-secondary dark:text-slate-200">{step.fact}</p>
                        </div>
                        <div className="grid gap-2 sm:grid-cols-2">
                          <div className="rounded-lg border border-slate-200 bg-slate-50 p-2.5 dark:border-slate-700 dark:bg-slate-900/50">
                            <p className="text-[10px] font-semibold uppercase tracking-wide text-slate-400">Rule</p>
                            <p className="mt-0.5 font-mono text-xs text-primary">§ {step.rule}</p>
                            <p className="mt-1 text-[11px] leading-relaxed text-slate-500 dark:text-slate-400">{step.condition}</p>
                          </div>
                          <div className="rounded-lg border border-primary/15 bg-primary/5 p-2.5">
                            <p className="text-[10px] font-semibold uppercase tracking-wide text-primary">Inference</p>
                            <p className="mt-1 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">{step.inference}</p>
                          </div>
                        </div>
                      </div>
                    </li>
                  ))}
                </ol>
              )}
            </div>
          </Card>

          {/* Applicable rules */}
          <Card>
            <CardHeader title="Applicable provisions" subtitle="Retrieved from the active rule base" action={<BookOpen className="h-4 w-4 text-slate-400" />} />
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              {result.applicableRules.length === 0 ? (
                <div className="p-5 text-sm text-slate-500 dark:text-slate-400">No provision was confidently matched.</div>
              ) : (
                result.applicableRules.map((rule) => (
                  <div key={rule.id} className="p-4 sm:px-5">
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div>
                        <p className="font-mono text-[11px] font-semibold text-primary">§ {rule.sectionNo}</p>
                        <h4 className="mt-0.5 text-sm font-semibold text-secondary dark:text-white">{rule.title}</h4>
                      </div>
                      <Badge tone="neutral">{Math.round(rule.relevanceScore * 100)}% relevance</Badge>
                    </div>
                    <p className="mt-2 text-xs leading-relaxed text-slate-500 dark:text-slate-400">{rule.description}</p>
                    <div className="mt-2 flex flex-wrap items-center gap-3 text-[10px] text-slate-400">
                      <span>{rule.actName}</span>
                      {rule.sourceUrl && (
                        <a href={rule.sourceUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 font-semibold text-primary hover:underline">
                          Source <ExternalLink className="h-2.5 w-2.5" />
                        </a>
                      )}
                    </div>
                  </div>
                ))
              )}
            </div>
          </Card>

          {/* Penalty */}
          <Card>
            <CardHeader
              title="Penalty information"
              subtitle="Loaded from the verified penalties table — never generated by AI"
              action={<Scale className="h-4 w-4 text-slate-400" />}
            />
            {result.penalties.length === 0 ? (
              <div className="flex items-start gap-2 p-5 text-sm text-slate-500 dark:text-slate-400">
                <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-success" />
                No penalty is recommended for this verdict, or no linked penalty record exists.
              </div>
            ) : (
              <div className="space-y-3 p-4 sm:p-5">
                {result.penalties.map((penalty) => (
                  <div key={penalty.id} className="rounded-xl border border-slate-200 p-4 dark:border-slate-700">
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div>
                        <p className="text-sm font-semibold text-secondary dark:text-white">{penalty.violationName}</p>
                        <p className="mt-0.5 font-mono text-[10px] text-slate-400">
                          § {penalty.ruleSection} · {penalty.ruleTitle}
                        </p>
                      </div>
                      <Badge tone={penalty.severity === 'SERIOUS' ? 'danger' : penalty.severity === 'MODERATE' ? 'warning' : 'success'}>
                        {penalty.severity}
                      </Badge>
                    </div>
                    <div className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-4">
                      <div>
                        <p className="text-[10px] uppercase tracking-wide text-slate-400">Vehicle</p>
                        <p className="text-xs font-medium text-slate-700 dark:text-slate-200">{titleCase(penalty.vehicleType)}</p>
                      </div>
                      <div>
                        <p className="text-[10px] uppercase tracking-wide text-slate-400">First offence</p>
                        <p className="text-xs font-semibold text-secondary dark:text-white">
                          {penalty.firstOffenceFine === null ? '—' : `₹${penalty.firstOffenceFine.toLocaleString('en-IN')}`}
                        </p>
                      </div>
                      <div>
                        <p className="text-[10px] uppercase tracking-wide text-slate-400">Repeat offence</p>
                        <p className="text-xs font-semibold text-secondary dark:text-white">
                          {penalty.repeatOffenceFine === null ? '—' : `₹${penalty.repeatOffenceFine.toLocaleString('en-IN')}`}
                        </p>
                      </div>
                      <div>
                        <p className="text-[10px] uppercase tracking-wide text-slate-400">Licence action</p>
                        <p className="text-xs text-slate-600 dark:text-slate-300">{penalty.licenceAction ?? '—'}</p>
                      </div>
                    </div>
                    {penalty.imprisonment && (
                      <p className="mt-2 rounded-lg bg-danger/5 px-2.5 py-1.5 text-[11px] text-danger">
                        <span className="font-semibold">Imprisonment:</span> {penalty.imprisonment}
                      </p>
                    )}
                    {penalty.notes && <p className="mt-2 text-[11px] text-slate-400">{penalty.notes}</p>}
                  </div>
                ))}
                <p className="text-[11px] leading-relaxed text-slate-400">
                  These amounts reflect the 2019 amendment baseline for education. State notifications may differ and the
                  final challan is decided by the competent authority.
                </p>
              </div>
            )}
          </Card>
        </div>

        <div className="space-y-5">
          {/* Confidence breakdown */}
          <Card className="p-5">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-semibold text-secondary dark:text-white">Confidence breakdown</h3>
              <span className="font-mono text-xs font-bold text-primary">{result.confidenceScore.toFixed(1)}%</span>
            </div>
            <div className="mt-3">
              <ConfidenceBar score={result.confidenceScore} band={result.confidenceBand} />
            </div>
            <div className="mt-4 space-y-3">
              {breakdownLabels.map((item) => {
                const value = result.confidenceBreakdown[item.key] as number
                return (
                  <div key={item.key} title={item.hint}>
                    <div className="mb-1 flex items-center justify-between text-[11px]">
                      <span className="text-slate-500 dark:text-slate-400">
                        {item.label} <span className="text-slate-300">({item.weight})</span>
                      </span>
                      <span className="font-mono font-semibold text-slate-600 dark:text-slate-300">{Math.round(value * 100)}%</span>
                    </div>
                    <div className="h-1.5 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                      <div className="h-full rounded-full bg-primary/70" style={{ width: `${Math.max(2, value * 100)}%` }} />
                    </div>
                  </div>
                )
              })}
            </div>
            <p className="mt-3 rounded-lg bg-slate-50 px-2.5 py-2 text-[10px] leading-relaxed text-slate-500 dark:bg-slate-900/60 dark:text-slate-400">
              Weighted formula: 35% retrieval + 30% citation validity + 20% verdict consistency + 15% clarity.
              Extracted ambiguity: <span className="font-semibold">{result.confidenceBreakdown.ambiguity}</span>.
            </p>
          </Card>

          {/* Extracted facts */}
          <Card className="p-5">
            <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
              <Brain className="h-4 w-4 text-primary" /> Extracted facts
            </h3>
            <dl className="mt-3 grid grid-cols-2 gap-3 text-xs">
              {[
                ['Vehicle', titleCase(result.facts.vehicleType)],
                ['Signal', titleCase(result.facts.signalState)],
                ['Location', titleCase(result.facts.locationType)],
                ['Emergency', titleCase(result.facts.emergencyContext)],
                ['Category', titleCase(result.facts.primaryCategory)],
                ['Ambiguity', result.facts.ambiguity],
              ].map(([label, value]) => (
                <div key={label} className="rounded-lg border border-slate-200 px-2.5 py-2 dark:border-slate-700">
                  <dt className="text-[10px] uppercase tracking-wide text-slate-400">{label}</dt>
                  <dd className="mt-0.5 font-medium text-slate-700 dark:text-slate-200">{value}</dd>
                </div>
              ))}
            </dl>
            {result.facts.actions.length > 0 && (
              <div className="mt-3">
                <p className="text-[10px] font-semibold uppercase tracking-wide text-slate-400">Actions detected</p>
                <div className="mt-1.5 flex flex-wrap gap-1.5">
                  {result.facts.actions.map((action) => (
                    <Badge key={action} tone="primary">{titleCase(action)}</Badge>
                  ))}
                </div>
              </div>
            )}
            {result.facts.keywords.length > 0 && (
              <div className="mt-3">
                <p className="text-[10px] font-semibold uppercase tracking-wide text-slate-400">Keywords</p>
                <div className="mt-1.5 flex flex-wrap gap-1">
                  {result.facts.keywords.slice(0, 12).map((keyword) => (
                    <span key={keyword} className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] text-slate-500 dark:bg-slate-800 dark:text-slate-400">
                      {keyword}
                    </span>
                  ))}
                </div>
              </div>
            )}
          </Card>

          {/* Correct action */}
          <Card className="border-success/20 p-5">
            <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
              <ListChecks className="h-4 w-4 text-success" /> What you should do
            </h3>
            <p className="mt-2 text-sm leading-relaxed text-slate-600 dark:text-slate-300">{result.correctAction}</p>
          </Card>

          {/* Safety */}
          {result.safetyRecommendations.length > 0 && (
            <Card className="p-5">
              <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
                <Lightbulb className="h-4 w-4 text-accent" /> Safety recommendations
              </h3>
              <ul className="mt-2 space-y-2">
                {result.safetyRecommendations.map((item) => (
                  <li key={item} className="flex items-start gap-2 text-xs leading-relaxed text-slate-600 dark:text-slate-300">
                    <span className="mt-1.5 h-1 w-1 shrink-0 rounded-full bg-accent" />
                    {item}
                  </li>
                ))}
              </ul>
            </Card>
          )}

          {/* Exceptions */}
          {result.exceptions.length > 0 && (
            <Card className="p-5">
              <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
                <ShieldAlert className="h-4 w-4 text-accent" /> Exceptions considered
              </h3>
              <ul className="mt-2 space-y-2">
                {result.exceptions.map((item) => (
                  <li key={item} className="flex items-start gap-2 text-xs leading-relaxed text-slate-600 dark:text-slate-300">
                    <span className="mt-1.5 h-1 w-1 shrink-0 rounded-full bg-slate-400" />
                    {item}
                  </li>
                ))}
              </ul>
            </Card>
          )}

          {/* Related signs */}
          {result.relatedSigns.length > 0 && (
            <Card className="p-5">
              <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
                <Gauge className="h-4 w-4 text-primary" /> Related signs
              </h3>
              <div className="mt-3 space-y-2">
                {result.relatedSigns.map((sign) => (
                  <div key={sign.id} className="rounded-lg border border-slate-200 p-2.5 dark:border-slate-700">
                    <div className="flex items-center justify-between gap-2">
                      <p className="text-xs font-semibold text-secondary dark:text-white">{sign.name}</p>
                      <Badge tone="neutral">{titleCase(sign.category)}</Badge>
                    </div>
                    <p className="mt-1 text-[11px] leading-relaxed text-slate-500 dark:text-slate-400">{sign.meaning}</p>
                  </div>
                ))}
              </div>
            </Card>
          )}

          {/* Feedback */}
          <Card className="p-5">
            <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
              <MessageSquare className="h-4 w-4 text-primary" /> Was this helpful?
            </h3>
            {feedbackSent ? (
              <div className="mt-3 flex items-center gap-2 rounded-lg bg-success/10 px-3 py-2.5 text-xs text-success">
                <CheckCircle2 className="h-4 w-4" /> Feedback recorded — thank you.
              </div>
            ) : (
              <>
                <div className="mt-2 flex items-center gap-1">
                  {[1, 2, 3, 4, 5].map((value) => (
                    <button
                      key={value}
                      type="button"
                      onClick={() => setRating(value)}
                      onMouseEnter={() => setHoverRating(value)}
                      onMouseLeave={() => setHoverRating(0)}
                      aria-label={`Rate ${value} out of 5`}
                      className="p-0.5 transition hover:scale-110"
                    >
                      <Star
                        className={`h-5 w-5 ${
                          value <= (hoverRating || rating) ? 'fill-accent text-accent' : 'text-slate-300 dark:text-slate-600'
                        }`}
                      />
                    </button>
                  ))}
                  <span className="ml-1 text-[10px] text-slate-400">{rating > 0 ? `${rating}/5` : 'Select a rating'}</span>
                </div>
                <div className="mt-3 flex gap-2">
                  <button
                    type="button"
                    onClick={() => setHelpful(true)}
                    className={`inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg border px-2 py-1.5 text-[11px] font-medium transition ${helpful === true ? 'border-success bg-success/10 text-success' : 'border-slate-200 text-slate-500 hover:border-success/40 dark:border-slate-700 dark:text-slate-400'}`}
                  >
                    <ThumbsUp className="h-3 w-3" /> Helpful
                  </button>
                  <button
                    type="button"
                    onClick={() => setHelpful(false)}
                    className={`inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg border px-2 py-1.5 text-[11px] font-medium transition ${helpful === false ? 'border-danger bg-danger/10 text-danger' : 'border-slate-200 text-slate-500 hover:border-danger/40 dark:border-slate-700 dark:text-slate-400'}`}
                  >
                    <ThumbsDown className="h-3 w-3" /> Not helpful
                  </button>
                </div>
                <Textarea
                  value={comment}
                  onChange={(event) => setComment(event.target.value.slice(0, 1000))}
                  rows={2}
                  placeholder="Optional comment"
                  className="mt-2 min-h-[60px] text-xs"
                />
                <Button
                  size="sm"
                  className="mt-2 w-full"
                  disabled={rating === 0}
                  loading={feedbackMutation.isPending}
                  onClick={() => feedbackMutation.mutate()}
                >
                  Submit feedback
                </Button>
              </>
            )}
          </Card>
        </div>
      </div>

      {result.suggestions.length > 0 && (
        <Card className="mt-5 p-5">
          <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
            <Sparkles className="h-4 w-4 text-primary" /> Make the next answer stronger
          </h3>
          <ul className="mt-2 grid gap-1.5 sm:grid-cols-2">
            {result.suggestions.map((suggestion) => (
              <li key={suggestion} className="flex items-start gap-2 text-xs text-slate-500 dark:text-slate-400">
                <ArrowRight className="mt-0.5 h-3 w-3 shrink-0 text-primary" /> {suggestion}
              </li>
            ))}
          </ul>
        </Card>
      )}

      <div className="mt-5 rounded-xl border border-slate-200 bg-slate-50 p-4 text-[11px] leading-relaxed text-slate-500 dark:border-slate-800 dark:bg-slate-900/50 dark:text-slate-400">
        <span className="font-semibold text-slate-600 dark:text-slate-300">Disclaimer:</span> {result.disclaimer}
      </div>

      <Modal
        open={reportOpen}
        onClose={() => setReportOpen(false)}
        title="Report a problem"
        footer={
          <>
            <Button variant="ghost" onClick={() => setReportOpen(false)}>Cancel</Button>
            <Button
              disabled={reportText.trim().length < 10}
              loading={reportMutation.isPending}
              onClick={() => reportMutation.mutate()}
              icon={reportMutation.isPending ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Flag className="h-3.5 w-3.5" />}
            >
              Submit report
            </Button>
          </>
        }
      >
        <div className="space-y-3">
          <div>
            <Label htmlFor="report-type">What is wrong?</Label>
            <Select id="report-type" value={reportType} onChange={(event) => setReportType(event.target.value as ReportType)}>
              <option value="INCORRECT_RULE">Incorrect rule or interpretation</option>
              <option value="OUTDATED_PENALTY">Outdated penalty amount</option>
              <option value="BUG">Technical bug</option>
              <option value="OTHER">Something else</option>
            </Select>
          </div>
          <div>
            <Label htmlFor="report-text">Description</Label>
            <Textarea
              id="report-text"
              value={reportText}
              onChange={(event) => setReportText(event.target.value.slice(0, 1000))}
              rows={4}
              placeholder="Describe the issue and, if possible, the correct source."
            />
            <p className="mt-1 text-right font-mono text-[10px] text-slate-400">{reportText.length}/1000</p>
          </div>
          <p className="text-[11px] text-slate-400">
            The report is linked to {result.applicableRules[0] ? `section ${result.applicableRules[0].sectionNo}` : 'this query'} and reviewed by an administrator.
          </p>
        </div>
      </Modal>
    </div>
  )
}
