import { useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import {
  ArrowUpRight,
  BookOpen,
  ChevronLeft,
  ChevronRight,
  ExternalLink,
  Filter,
  Search,
  Sparkles,
  X,
} from 'lucide-react'
import { api } from '../lib/api'
import type { PageResponse, Rule } from '../lib/types'
import { Badge, Button, Card, EmptyState, Input, Modal, PageHeader, Select, Skeleton } from '../components/ui'
import { titleCase } from '../lib/format'

const categories = ['ALL', 'SIGNAL', 'SPEED', 'PARKING', 'LICENCE', 'SAFETY', 'EMERGENCY']

function categoryTone(category: string) {
  switch (category) {
    case 'SIGNAL':
      return 'danger' as const
    case 'SPEED':
      return 'warning' as const
    case 'PARKING':
      return 'primary' as const
    case 'LICENCE':
      return 'neutral' as const
    case 'SAFETY':
      return 'success' as const
    case 'EMERGENCY':
      return 'accent' as const
    default:
      return 'neutral' as const
  }
}

export default function SearchRules() {
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const initialQ = params.get('q') ?? ''
  const initialCategory = params.get('category') ?? 'ALL'
  const [query, setQuery] = useState(initialQ)
  const [debounced, setDebounced] = useState(initialQ)
  const [category, setCategory] = useState(initialCategory)
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState<Rule | null>(null)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebounced(query.trim())
      setPage(0)
    }, 300)
    return () => window.clearTimeout(timer)
  }, [query])

  useEffect(() => {
    const next = new URLSearchParams()
    if (debounced) next.set('q', debounced)
    if (category !== 'ALL') next.set('category', category)
    setParams(next, { replace: true })
  }, [debounced, category, setParams])

  const rulesQuery = useQuery({
    queryKey: ['rules', debounced, category, page],
    queryFn: async () => {
      const { data } = await api.get<PageResponse<Rule>>('/rules', {
        params: {
          q: debounced || undefined,
          category: category === 'ALL' ? undefined : category,
          page,
          size: 9,
        },
      })
      return data
    },
  })

  const total = rulesQuery.data?.totalElements ?? 0
  const totalPages = rulesQuery.data?.totalPages ?? 0
  const rules = useMemo(() => rulesQuery.data?.content ?? [], [rulesQuery.data])

  const reset = () => {
    setQuery('')
    setCategory('ALL')
    setPage(0)
  }

  return (
    <div>
      <PageHeader
        eyebrow="Knowledge base"
        title="Search verified traffic rules"
        description="Every rule is an active database record with a section number, plain-English summary, legal text and recorded exceptions."
        action={
          <Button variant="outline" icon={<Sparkles className="h-4 w-4" />} onClick={() => navigate('/ask')}>
            Ask instead
          </Button>
        }
      />

      <Card className="p-4">
        <div className="flex flex-col gap-3 sm:flex-row">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <Input
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              placeholder="Search by keyword, section or topic — e.g. helmet, 194C, zebra crossing"
              className="pl-9 pr-9"
              aria-label="Search rules"
            />
            {query && (
              <button
                type="button"
                onClick={() => setQuery('')}
                aria-label="Clear search"
                className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
              >
                <X className="h-4 w-4" />
              </button>
            )}
          </div>
          <div className="sm:hidden">
            <Select value={category} onChange={(event) => { setCategory(event.target.value); setPage(0) }}>
              {categories.map((item) => (
                <option key={item} value={item}>{item === 'ALL' ? 'All categories' : titleCase(item)}</option>
              ))}
            </Select>
          </div>
        </div>

        <div className="mt-3 hidden flex-wrap items-center gap-1.5 sm:flex">
          <Filter className="mr-1 h-3.5 w-3.5 text-slate-400" />
          {categories.map((item) => (
            <button
              key={item}
              type="button"
              onClick={() => {
                setCategory(item)
                setPage(0)
              }}
              className={`rounded-full px-3 py-1 text-xs font-medium transition ${
                category === item
                  ? 'bg-primary text-white'
                  : 'bg-slate-100 text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300 dark:hover:bg-slate-700'
              }`}
            >
              {item === 'ALL' ? 'All' : titleCase(item)}
            </button>
          ))}
        </div>
      </Card>

      <div className="mt-4 flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
        <span>
          {rulesQuery.isLoading ? 'Searching…' : `${total} rule${total === 1 ? '' : 's'} found`}
          {debounced && <span className="ml-1 text-slate-400">for “{debounced}”</span>}
        </span>
        {(debounced || category !== 'ALL') && (
          <button type="button" onClick={reset} className="font-medium text-primary hover:underline">
            Reset filters
          </button>
        )}
      </div>

      {rulesQuery.isLoading ? (
        <div className="mt-4 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }).map((_, index) => (
            <Card key={index} className="p-5">
              <Skeleton className="h-4 w-20" />
              <Skeleton className="mt-3 h-5 w-4/5" />
              <Skeleton className="mt-2 h-3 w-full" />
              <Skeleton className="mt-1 h-3 w-3/4" />
            </Card>
          ))}
        </div>
      ) : rulesQuery.isError ? (
        <div className="mt-4">
          <EmptyState icon={<BookOpen className="h-6 w-6" />} title="Could not load rules" description="Check that the backend is running, then try again." action={<Button onClick={() => rulesQuery.refetch()}>Retry</Button>} />
        </div>
      ) : rules.length === 0 ? (
        <div className="mt-4">
          <EmptyState
            icon={<Search className="h-6 w-6" />}
            title="No matching rule"
            description="Try a broader keyword, a section number such as 183, or clear the category filter."
            action={<Button variant="outline" onClick={reset}>Clear filters</Button>}
          />
        </div>
      ) : (
        <>
          <div className="mt-4 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {rules.map((rule) => (
              <button
                key={rule.id}
                type="button"
                onClick={() => setSelected(rule)}
                className="group flex h-full flex-col rounded-xl border border-slate-200 bg-white p-5 text-left shadow-card transition hover:-translate-y-0.5 hover:border-primary/40 dark:border-slate-800 dark:bg-surface-dark"
              >
                <div className="flex items-center justify-between gap-2">
                  <Badge tone={categoryTone(rule.category)}>{titleCase(rule.category)}</Badge>
                  <span className="font-mono text-[11px] font-semibold text-slate-400">§ {rule.sectionNo}</span>
                </div>
                <h3 className="mt-3 text-sm font-semibold leading-snug text-secondary group-hover:text-primary dark:text-white">
                  {rule.title}
                </h3>
                <p className="mt-2 line-clamp-3 flex-1 text-xs leading-relaxed text-slate-500 dark:text-slate-400">
                  {rule.description}
                </p>
                <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3 dark:border-slate-800">
                  <span className="truncate text-[10px] uppercase tracking-wide text-slate-400">{rule.actName}</span>
                  <ArrowUpRight className="h-3.5 w-3.5 text-slate-300 transition group-hover:text-primary" />
                </div>
              </button>
            ))}
          </div>

          {totalPages > 1 && (
            <div className="mt-6 flex items-center justify-between">
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Page {page + 1} of {totalPages}
              </p>
              <div className="flex gap-2">
                <Button size="sm" variant="outline" disabled={page === 0} onClick={() => setPage((value) => Math.max(0, value - 1))} icon={<ChevronLeft className="h-3.5 w-3.5" />}>
                  Previous
                </Button>
                <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => setPage((value) => value + 1)}>
                  Next <ChevronRight className="h-3.5 w-3.5" />
                </Button>
              </div>
            </div>
          )}
        </>
      )}

      <Modal
        open={selected !== null}
        onClose={() => setSelected(null)}
        title={selected ? `Section ${selected.sectionNo} · ${selected.title}` : ''}
        footer={
          selected ? (
            <>
              <Button variant="ghost" onClick={() => setSelected(null)}>Close</Button>
              <Button onClick={() => navigate(`/ask?q=${encodeURIComponent(`Explain section ${selected.sectionNo}: ${selected.title}`)}`)} icon={<Sparkles className="h-3.5 w-3.5" />}>
                Ask about this
              </Button>
            </>
          ) : undefined
        }
      >
        {selected && (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center gap-2">
              <Badge tone={categoryTone(selected.category)}>{titleCase(selected.category)}</Badge>
              <Badge tone="neutral">{selected.jurisdiction}</Badge>
              {selected.effectiveFrom && <Badge tone="neutral">Effective {selected.effectiveFrom}</Badge>}
            </div>
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-400">Act</p>
              <p className="text-sm text-secondary dark:text-slate-200">{selected.actName}</p>
            </div>
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-400">Plain-English summary</p>
              <p className="mt-1 text-sm leading-relaxed text-slate-600 dark:text-slate-300">{selected.description}</p>
            </div>
            {selected.legalText && (
              <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 dark:border-slate-700 dark:bg-slate-900/60">
                <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-400">Legal text</p>
                <p className="mt-1 text-xs leading-relaxed text-slate-600 dark:text-slate-300">{selected.legalText}</p>
              </div>
            )}
            {selected.exceptions && (
              <div>
                <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-400">Recorded exceptions</p>
                <p className="mt-1 text-xs leading-relaxed text-slate-600 dark:text-slate-300">{selected.exceptions}</p>
              </div>
            )}
            {selected.keywords && (
              <div>
                <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-400">Keywords</p>
                <div className="mt-1.5 flex flex-wrap gap-1.5">
                  {selected.keywords.split(',').slice(0, 12).map((keyword) => (
                    <span key={keyword} className="rounded-full bg-slate-100 px-2 py-0.5 text-[10px] text-slate-500 dark:bg-slate-800 dark:text-slate-400">
                      {keyword.trim()}
                    </span>
                  ))}
                </div>
              </div>
            )}
            {selected.sourceUrl && (
              <a
                href={selected.sourceUrl}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-primary hover:underline"
              >
                Official source <ExternalLink className="h-3 w-3" />
              </a>
            )}
            <p className="text-[11px] leading-relaxed text-slate-400">
              This record is provided for education. Always check the latest gazette notification and any state-specific
              amendment before relying on it.
            </p>
          </div>
        )}
      </Modal>
    </div>
  )
}
