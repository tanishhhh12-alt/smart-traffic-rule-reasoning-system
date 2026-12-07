import { Link } from 'react-router-dom'
import {
  ArrowRight,
  BadgeCheck,
  BookOpen,
  Brain,
  ChevronRight,
  Database,
  Fingerprint,
  Gavel,
  Languages,
  LayoutDashboard,
  Moon,
  Scale,
  ShieldCheck,
  Sparkles,
  Sun,
  TrafficCone,
} from 'lucide-react'
import { Logo } from '../components/Logo'
import { Button } from '../components/ui'
import { useAuth } from '../context/AuthContext'
import { useTheme } from '../context/ThemeContext'

const examples = [
  'I crossed a red signal on a bike because an ambulance was behind me. Is it legal?',
  'My car has an expired insurance policy and I drove it to the garage. What fine applies?',
  'I was riding without a helmet on a two-wheeler in a school zone. What does the law say?',
]

const features = [
  {
    icon: Scale,
    title: 'Symbolic rule engine',
    body: 'Facts are extracted, rules are matched and preconditions are evaluated deterministically — so every answer can be traced, not guessed.',
  },
  {
    icon: BadgeCheck,
    title: 'Citation verification',
    body: 'Only sections that exist in the retrieved, active rule set may appear in a response. Unverified citations are removed automatically.',
  },
  {
    icon: Database,
    title: 'Database-grounded penalties',
    body: 'Fine amounts, repeat-offence rules and licence actions come from the penalties table — never from a language model.',
  },
  {
    icon: Brain,
    title: 'Optional AI, safe fallback',
    body: 'Add an OpenAI or Gemini key to enrich explanations. If the provider is unavailable, the deterministic engine answers instead.',
  },
  {
    icon: Fingerprint,
    title: 'Confidence you can audit',
    body: 'A weighted score combines retrieval strength, citation validity, verdict consistency and ambiguity — with a full breakdown.',
  },
  {
    icon: Languages,
    title: 'Built for Indian roads',
    body: 'Signals, helmets, seat belts, zebra crossings, emergency vehicles, permits and more, based on the Motor Vehicles Act.',
  },
]

const workflow = [
  { step: '01', title: 'Describe the situation', body: 'Write the scenario in plain English — road, vehicle, signal and what happened.' },
  { step: '02', title: 'Facts are extracted', body: 'The engine identifies vehicle type, signal state, location, actions and emergency context.' },
  { step: '03', title: 'Rules are evaluated', body: 'Retrieved provisions are checked against conditions and exceptions, including police direction.' },
  { step: '04', title: 'Answer is verified', body: 'Citations are validated, penalties are loaded from the database and confidence is scored.' },
]

export default function Landing() {
  const { user } = useAuth()
  const { resolved, setTheme } = useTheme()

  return (
    <div className="min-h-screen overflow-hidden bg-light text-secondary dark:bg-dark dark:text-slate-100">
      <header className="sticky top-0 z-40 border-b border-slate-200/70 bg-light/80 backdrop-blur dark:border-slate-800/80 dark:bg-dark/80">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
          <Logo />
          <div className="flex items-center gap-1.5 sm:gap-3">
            <button
              type="button"
              onClick={() => setTheme(resolved === 'dark' ? 'light' : 'dark')}
              aria-label="Toggle theme"
              className="rounded-lg p-2 text-slate-500 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800"
            >
              {resolved === 'dark' ? <Sun className="h-[18px] w-[18px]" /> : <Moon className="h-[18px] w-[18px]" />}
            </button>
            {user ? (
              <Link to="/dashboard">
                <Button size="sm" icon={<LayoutDashboard className="h-4 w-4" />}>
                  Dashboard
                </Button>
              </Link>
            ) : (
              <>
                <Link to="/login" className="hidden sm:block">
                  <Button variant="ghost" size="sm">Sign in</Button>
                </Link>
                <Link to="/register">
                  <Button size="sm">Get started</Button>
                </Link>
              </>
            )}
          </div>
        </div>
      </header>

      <main>
        {/* Hero */}
        <section className="relative">
          <div className="pointer-events-none absolute inset-0 bg-grid bg-grid opacity-60 [mask-image:radial-gradient(ellipse_at_top,black,transparent_72%)] dark:opacity-30" />
          <div className="relative mx-auto grid max-w-6xl gap-12 px-4 py-16 sm:px-6 lg:grid-cols-[1.1fr_0.9fr] lg:items-center lg:py-24">
            <div className="animate-fade-up">
              <span className="inline-flex items-center gap-2 rounded-full border border-primary/20 bg-primary/5 px-3 py-1 text-xs font-semibold text-primary">
                <Sparkles className="h-3.5 w-3.5" />
                Explainable AI for Indian traffic law
              </span>
              <h1 className="mt-5 text-4xl font-extrabold leading-[1.08] tracking-tight sm:text-5xl lg:text-[56px]">
                Know the rule.
                <br />
                Understand the{' '}
                <span className="relative whitespace-nowrap text-primary">
                  reasoning
                  <svg className="absolute -bottom-2 left-0 h-3 w-full text-accent/70" viewBox="0 0 200 12" preserveAspectRatio="none" aria-hidden="true">
                    <path d="M2 8c50-6 100-6 196 0" stroke="currentColor" strokeWidth="4" fill="none" strokeLinecap="round" />
                  </svg>
                </span>
                .
              </h1>
              <p className="mt-6 max-w-xl text-base leading-relaxed text-slate-600 dark:text-slate-400">
                STRRS turns a plain-English traffic scenario into a grounded legal assessment: the applicable
                section, the conditions that were checked, the exceptions considered, the database penalty and a
                calibrated confidence score.
              </p>
              <div className="mt-8 flex flex-wrap items-center gap-3">
                <Link to={user ? '/ask' : '/register'}>
                  <Button size="lg" icon={<Sparkles className="h-4 w-4" />}>
                    {user ? 'Reason about a scenario' : 'Start reasoning free'}
                  </Button>
                </Link>
                <Link to="/login">
                  <Button size="lg" variant="outline" icon={<BookOpen className="h-4 w-4" />}>
                    Explore the rules
                  </Button>
                </Link>
              </div>
              <div className="mt-6 flex flex-wrap items-center gap-x-5 gap-y-2 text-xs text-slate-500 dark:text-slate-400">
                <span className="inline-flex items-center gap-1.5">
                  <ShieldCheck className="h-4 w-4 text-success" /> No penalty guesses
                </span>
                <span className="inline-flex items-center gap-1.5">
                  <Gavel className="h-4 w-4 text-primary" /> 22 curated provisions
                </span>
                <span className="inline-flex items-center gap-1.5">
                  <TrafficCone className="h-4 w-4 text-accent" /> 15 traffic signs
                </span>
              </div>
            </div>

            {/* Hero card */}
            <div className="relative animate-fade-up lg:pl-4">
              <div className="absolute -inset-4 -z-10 rounded-[2rem] bg-gradient-to-tr from-primary/15 via-accent/10 to-transparent blur-2xl" />
              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card dark:border-slate-800 dark:bg-surface-dark">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-primary/10 text-primary">
                      <Brain className="h-4 w-4" />
                    </span>
                    <div>
                      <p className="text-xs font-semibold text-secondary dark:text-white">Reasoning result</p>
                      <p className="text-[10px] uppercase tracking-wide text-slate-400">Symbolic engine</p>
                    </div>
                  </div>
                  <span className="rounded-full bg-success/10 px-2.5 py-1 text-[10px] font-bold uppercase tracking-wide text-success">
                    Verified
                  </span>
                </div>

                <div className="mt-4 rounded-xl bg-slate-50 p-3 text-xs leading-relaxed text-slate-600 dark:bg-slate-900/70 dark:text-slate-300">
                  “I crossed a red signal on a bike because an ambulance was behind me.”
                </div>

                <div className="mt-4 flex items-center gap-2">
                  <span className="rounded-full bg-accent/15 px-2.5 py-1 text-[10px] font-bold uppercase tracking-wide text-accent-dark dark:text-accent">
                    Conditional
                  </span>
                  <span className="rounded-full bg-slate-100 px-2.5 py-1 text-[10px] font-semibold text-slate-500 dark:bg-slate-800 dark:text-slate-400">
                    Confidence 72.4%
                  </span>
                </div>

                <div className="mt-4 space-y-3">
                  {[
                    ['Fact', 'Red signal, two-wheeler, ambulance present'],
                    ['Rule', 'Section 119 — obey traffic signals'],
                    ['Condition', 'Emergency does not authorise crossing a red junction'],
                    ['Inference', 'Violation may be excused only case by case'],
                  ].map(([label, value]) => (
                    <div key={label} className="flex gap-3 text-xs">
                      <span className="w-16 shrink-0 font-mono text-[10px] uppercase tracking-wide text-slate-400">{label}</span>
                      <span className="text-slate-600 dark:text-slate-300">{value}</span>
                    </div>
                  ))}
                </div>

                <div className="mt-4 rounded-lg border border-accent/20 bg-accent/5 px-3 py-2 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">
                  <span className="font-semibold text-accent-dark dark:text-accent">Penalty from database:</span>{' '}
                  ₹1,000 first offence · licence may be suspended
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Example prompts */}
        <section className="border-y border-slate-200 bg-white/60 py-5 dark:border-slate-800 dark:bg-surface-dark/40">
          <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-3 px-4 sm:px-6">
            <span className="text-xs font-semibold uppercase tracking-wide text-slate-400">Try asking</span>
            {examples.map((example) => (
              <Link
                key={example}
                to={user ? `/ask?q=${encodeURIComponent(example)}` : '/register'}
                className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 bg-white px-3 py-1.5 text-xs text-slate-600 transition hover:border-primary/40 hover:text-primary dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
              >
                {example.length > 58 ? `${example.slice(0, 58)}…` : example}
                <ChevronRight className="h-3 w-3" />
              </Link>
            ))}
          </div>
        </section>

        {/* Features */}
        <section className="mx-auto max-w-6xl px-4 py-20 sm:px-6">
          <div className="mx-auto max-w-2xl text-center">
            <p className="text-xs font-semibold uppercase tracking-[0.15em] text-primary">Why STRRS</p>
            <h2 className="mt-2 text-3xl font-bold tracking-tight sm:text-4xl">Grounded answers, not confident guesses</h2>
            <p className="mt-3 text-sm leading-relaxed text-slate-500 dark:text-slate-400">
              Language models are useful for explanation but unreliable for legal citations. STRRS separates the two:
              deterministic reasoning decides, and the optional model only helps explain.
            </p>
          </div>
          <div className="mt-10 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {features.map((feature) => (
              <div
                key={feature.title}
                className="group rounded-xl border border-slate-200 bg-white p-5 transition hover:-translate-y-0.5 hover:border-primary/30 hover:shadow-card dark:border-slate-800 dark:bg-surface-dark"
              >
                <span className="flex h-10 w-10 items-center justify-center rounded-lg bg-primary/10 text-primary transition group-hover:bg-primary group-hover:text-white">
                  <feature.icon className="h-5 w-5" />
                </span>
                <h3 className="mt-4 text-sm font-semibold text-secondary dark:text-white">{feature.title}</h3>
                <p className="mt-1.5 text-xs leading-relaxed text-slate-500 dark:text-slate-400">{feature.body}</p>
              </div>
            ))}
          </div>
        </section>

        {/* Workflow */}
        <section className="border-y border-slate-200 bg-white py-20 dark:border-slate-800 dark:bg-surface-dark/50">
          <div className="mx-auto max-w-6xl px-4 sm:px-6">
            <div className="grid gap-10 lg:grid-cols-[0.8fr_1.2fr] lg:items-start">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.15em] text-primary">How it works</p>
                <h2 className="mt-2 text-3xl font-bold tracking-tight">Four steps from question to verified answer</h2>
                <p className="mt-3 text-sm leading-relaxed text-slate-500 dark:text-slate-400">
                  Every response exposes the facts used, the section applied, the condition checked and the inference
                  drawn. If the facts are insufficient, STRRS says so instead of inventing a verdict.
                </p>
                <Link to="/register" className="mt-6 inline-flex items-center gap-2 text-sm font-semibold text-primary hover:underline">
                  Create a free account <ArrowRight className="h-4 w-4" />
                </Link>
              </div>
              <div className="grid gap-3 sm:grid-cols-2">
                {workflow.map((item) => (
                  <div key={item.step} className="rounded-xl border border-slate-200 p-5 dark:border-slate-800">
                    <span className="font-mono text-xs font-bold text-primary">{item.step}</span>
                    <h3 className="mt-2 text-sm font-semibold text-secondary dark:text-white">{item.title}</h3>
                    <p className="mt-1 text-xs leading-relaxed text-slate-500 dark:text-slate-400">{item.body}</p>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </section>

        {/* CTA */}
        <section className="mx-auto max-w-6xl px-4 py-20 sm:px-6">
          <div className="relative overflow-hidden rounded-2xl bg-secondary px-6 py-12 text-center dark:bg-primary-900/40 sm:px-12">
            <div className="pointer-events-none absolute inset-0 bg-grid bg-grid opacity-20" />
            <div className="relative">
              <h2 className="text-2xl font-bold text-white sm:text-3xl">Make every traffic answer explainable</h2>
              <p className="mx-auto mt-3 max-w-xl text-sm leading-relaxed text-slate-300">
                Free to use for learning and demonstration. Sign in with the demo account and ask your first scenario in
                under a minute.
              </p>
              <div className="mt-7 flex flex-wrap items-center justify-center gap-3">
                <Link to={user ? '/dashboard' : '/register'}>
                  <Button size="lg" icon={<Sparkles className="h-4 w-4" />}>
                    {user ? 'Open dashboard' : 'Get started free'}
                  </Button>
                </Link>
                <Link to="/login">
                  <Button size="lg" variant="onDark">
                    Use demo account
                  </Button>
                </Link>
              </div>
              <p className="mt-4 font-mono text-[11px] text-slate-400">
                user@strrs.local · User@123
              </p>
            </div>
          </div>
        </section>
      </main>

      <footer className="border-t border-slate-200 py-8 dark:border-slate-800">
        <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-4 px-4 text-xs text-slate-500 dark:text-slate-400 sm:flex-row sm:px-6">
          <div className="flex items-center gap-2">
            <Logo compact />
            <span>© {new Date().getFullYear()} STRRS · Third-year project</span>
          </div>
          <p className="max-w-md text-center leading-relaxed sm:text-right">
            Educational guidance only. Not legal advice, a challan decision, or a court ruling.
          </p>
        </div>
      </footer>
    </div>
  )
}
