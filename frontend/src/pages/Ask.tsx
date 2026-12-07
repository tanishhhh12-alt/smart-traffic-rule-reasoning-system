import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { useMutation } from '@tanstack/react-query'
import {
  ArrowRight,
  Brain,
  Check,
  CircleAlert,
  Database,
  FileCheck2,
  Info,
  Loader2,
  MessageSquareQuote,
  ShieldCheck,
  Sparkles,
  Wand2,
} from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import type { ReasoningResponse } from '../lib/types'
import { Button, Card, PageHeader, Textarea } from '../components/ui'
import { useToast } from '../context/ToastContext'

const examples = [
  'I crossed a red signal on a two-wheeler because an ambulance was behind me. Is it legal?',
  'I was riding a bike without a helmet to take my child to hospital. What penalty applies?',
  'A police officer waved me through a red light and I crossed. Can I still be fined?',
  'I drove my car at 90 km/h in a 60 km/h school zone. What is the fine?',
  'I parked my car in a no-parking area and blocked a footpath. What does the law say?',
  'My bike has no valid insurance and I rode it to the mechanic. Is that an offence?',
]

const steps = [
  { icon: Wand2, title: 'Normalise', body: 'Clean the text and check it is a traffic scenario.' },
  { icon: Brain, title: 'Extract facts', body: 'Identify vehicle, signal, location, action and exceptions.' },
  { icon: Database, title: 'Retrieve rules', body: 'Match active provisions by keywords, category and predicates.' },
  { icon: FileCheck2, title: 'Verify', body: 'Validate citations and load penalties from the database.' },
]

export default function Ask() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const { push } = useToast()
  const [scenario, setScenario] = useState(params.get('q') ?? '')

  useEffect(() => {
    const query = params.get('q')
    if (query) setScenario(query)
  }, [params])

  const mutation = useMutation({
    mutationFn: async (text: string) => {
      const { data } = await api.post<ReasoningResponse>('/ai/ask', { scenario: text })
      return data
    },
    onSuccess: (data) => {
      navigate(`/reasoning/${data.id}`, { state: { result: data } })
    },
    onError: (error) => {
      push(errorMessage(error, 'The reasoning request failed.'), 'error')
    },
  })

  const submit = () => {
    const trimmed = scenario.trim()
    if (trimmed.length < 10) {
      push('Please describe the scenario in at least 10 characters.', 'error')
      return
    }
    if (trimmed.length > 1000) {
      push('Please keep the scenario under 1000 characters.', 'error')
      return
    }
    mutation.mutate(trimmed)
  }

  return (
    <div>
      <PageHeader
        eyebrow="Reasoning"
        title="Describe a traffic scenario"
        description="Include your vehicle, the signal or sign, your location and what you did. The more precise the facts, the more reliable the answer."
      />

      <div className="grid gap-5 lg:grid-cols-[1.5fr_0.85fr]">
        <div className="space-y-5">
          <Card className="overflow-hidden">
            <div className="flex items-center justify-between border-b border-slate-100 px-5 py-3.5 dark:border-slate-800">
              <div className="flex items-center gap-2">
                <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-primary/10 text-primary">
                  <MessageSquareQuote className="h-4 w-4" />
                </span>
                <div>
                  <p className="text-sm font-semibold text-secondary dark:text-white">Your scenario</p>
                  <p className="text-[11px] text-slate-400">Plain English, 10–1000 characters</p>
                </div>
              </div>
              <span className="font-mono text-[10px] text-slate-400">{scenario.length}/1000</span>
            </div>

            <div className="p-5">
              <Textarea
                value={scenario}
                onChange={(event) => setScenario(event.target.value.slice(0, 1000))}
                onKeyDown={(event) => {
                  if (event.key === 'Enter' && (event.metaKey || event.ctrlKey)) submit()
                }}
                rows={7}
                placeholder="Example: I was riding a two-wheeler on a city road. The signal was red, but an ambulance with a siren was behind me, so I crossed the stop line and moved aside. Was that a violation?"
                disabled={mutation.isPending}
                aria-label="Traffic scenario"
              />

              <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
                <span className="inline-flex items-center gap-1.5 text-[11px] text-slate-400">
                  <Info className="h-3.5 w-3.5" />
                  <span className="hidden sm:inline">Ctrl/⌘ + Enter to submit</span>
                  <span className="sm:hidden">Tip: be specific about the signal</span>
                </span>
                <Button
                  onClick={submit}
                  loading={mutation.isPending}
                  icon={mutation.isPending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Sparkles className="h-4 w-4" />}
                >
                  {mutation.isPending ? 'Reasoning…' : 'Analyse scenario'}
                </Button>
              </div>
            </div>

            {mutation.isPending && (
              <div className="border-t border-slate-100 bg-primary/5 px-5 py-4 dark:border-slate-800">
                <div className="flex items-center gap-2 text-xs font-medium text-primary">
                  <Loader2 className="h-3.5 w-3.5 animate-spin" />
                  Extracting facts, retrieving rules and verifying citations…
                </div>
                <div className="mt-3 grid gap-2 sm:grid-cols-4">
                  {steps.map((step, index) => (
                    <div key={step.title} className="flex items-center gap-1.5 rounded-lg bg-white/70 px-2 py-1.5 text-[10px] text-slate-500 dark:bg-slate-900/60 dark:text-slate-400">
                      <step.icon className="h-3 w-3 text-primary" />
                      {step.title}
                      {index < 3 && <span className="ml-auto text-slate-300">→</span>}
                    </div>
                  ))}
                </div>
              </div>
            )}
          </Card>

          <Card>
            <div className="border-b border-slate-100 px-5 py-3.5 dark:border-slate-800">
              <p className="text-sm font-semibold text-secondary dark:text-white">Try an example</p>
              <p className="text-[11px] text-slate-400">Click to load it into the scenario box.</p>
            </div>
            <div className="grid gap-2 p-4 sm:grid-cols-2">
              {examples.map((example) => (
                <button
                  key={example}
                  type="button"
                  onClick={() => setScenario(example)}
                  disabled={mutation.isPending}
                  className="group flex items-start gap-2 rounded-lg border border-slate-200 p-3 text-left text-xs leading-relaxed text-slate-600 transition hover:border-primary/40 hover:bg-primary/5 disabled:opacity-60 dark:border-slate-700 dark:text-slate-300"
                >
                  <ArrowRight className="mt-0.5 h-3.5 w-3.5 shrink-0 text-slate-300 transition group-hover:text-primary" />
                  {example}
                </button>
              ))}
            </div>
          </Card>
        </div>

        <div className="space-y-5">
          <Card className="p-5">
            <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
              <Brain className="h-4 w-4 text-primary" /> How STRRS reasons
            </h3>
            <div className="mt-4 space-y-4">
              {steps.map((step, index) => (
                <div key={step.title} className="flex gap-3">
                  <div className="flex flex-col items-center">
                    <span className="flex h-7 w-7 items-center justify-center rounded-full bg-primary/10 text-primary">
                      <step.icon className="h-3.5 w-3.5" />
                    </span>
                    {index < steps.length - 1 && <span className="mt-1 h-full w-px bg-slate-200 dark:bg-slate-700" />}
                  </div>
                  <div className="pb-1">
                    <p className="text-xs font-semibold text-secondary dark:text-white">
                      {index + 1}. {step.title}
                    </p>
                    <p className="mt-0.5 text-[11px] leading-relaxed text-slate-500 dark:text-slate-400">{step.body}</p>
                  </div>
                </div>
              ))}
            </div>
          </Card>

          <Card className="border-success/20 bg-success/5 p-5">
            <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
              <ShieldCheck className="h-4 w-4 text-success" /> What the engine will not do
            </h3>
            <ul className="mt-3 space-y-2 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">
              {[
                'Invent a section number that is not in the active rule set.',
                'Guess a fine amount instead of reading it from the database.',
                'Treat an ambulance as automatic permission to cross a red light.',
                'Provide a confident verdict when the facts are insufficient.',
              ].map((item) => (
                <li key={item} className="flex items-start gap-2">
                  <Check className="mt-0.5 h-3 w-3 shrink-0 text-success" /> {item}
                </li>
              ))}
            </ul>
          </Card>

          <div className="rounded-xl border border-accent/25 bg-accent/5 p-4">
            <p className="flex items-center gap-2 text-xs font-semibold text-accent-dark dark:text-accent">
              <CircleAlert className="h-3.5 w-3.5" /> Educational guidance
            </p>
            <p className="mt-1.5 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">
              STRRS is a learning and demonstration tool. It is not legal advice, an official challan decision, or a
              court ruling. Verify the latest notification and any state-specific rule.
            </p>
          </div>
        </div>
      </div>
    </div>
  )
}
