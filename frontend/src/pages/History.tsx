import { useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  ArrowRight,
  Brain,
  CalendarClock,
  ChevronLeft,
  ChevronRight,
  Filter,
  History as HistoryIcon,
  Search,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import type { HistoryItem, PageResponse, Verdict } from '../lib/types'
import { Badge, Button, Card, EmptyState, Modal, PageHeader, Skeleton, VerdictBadge } from '../components/ui'
import { formatDateTime, relativeTime, titleCase } from '../lib/format'
import { useToast } from '../context/ToastContext'

const verdicts: ('ALL' | Verdict)[] = ['ALL', 'LEGAL', 'ILLEGAL', 'CONDITIONAL', 'UNCERTAIN']

export default function History() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { push } = useToast()
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [verdict, setVerdict] = useState<'ALL' | Verdict>('ALL')
  const [deleteTarget, setDeleteTarget] = useState<HistoryItem | null>(null)
  const [clearOpen, setClearOpen] = useState(false)

  const historyQuery = useQuery({
    queryKey: ['history', page],
    queryFn: async () => {
      const { data } = await api.get<PageResponse<HistoryItem>>('/history', { params: { page, size: 10 } })
      return data
    },
  })

  const deleteMutation = useMutation({
    mutationFn: async (id: number) => {
      await api.delete(`/history/${id}`)
    },
    onSuccess: () => {
      setDeleteTarget(null)
      push('Query removed from history.', 'success')
      void queryClient.invalidateQueries({ queryKey: ['history'] })
      void queryClient.invalidateQueries({ queryKey: ['history', 'recent'] })
    },
    onError: (error) => push(errorMessage(error, 'Could not delete the query.'), 'error'),
  })

  const clearMutation = useMutation({
    mutationFn: async () => {
      await api.delete('/history')
    },
    onSuccess: () => {
      setClearOpen(false)
      setPage(0)
      push('History cleared.', 'success')
      void queryClient.invalidateQueries({ queryKey: ['history'] })
      void queryClient.invalidateQueries({ queryKey: ['history', 'recent'] })
    },
    onError: (error) => push(errorMessage(error, 'Could not clear history.'), 'error'),
  })

  const items = useMemo(() => {
    const content = historyQuery.data?.content ?? []
    const term = search.trim().toLowerCase()
    return content.filter((item) => {
      const matchesTerm = !term || item.scenarioText.toLowerCase().includes(term)
      const matchesVerdict = verdict === 'ALL' || item.verdict === verdict
      return matchesTerm && matchesVerdict
    })
  }, [historyQuery.data?.content, search, verdict])

  const totalElements = historyQuery.data?.totalElements ?? 0
  const totalPages = historyQuery.data?.totalPages ?? 0
  const hasFilters = search.trim().length > 0 || verdict !== 'ALL'

  return (
    <div>
      <PageHeader
        eyebrow="Your activity"
        title="Reasoning history"
        description="Every query is stored with its verdict, confidence and full reasoning trace. Open one to review the facts and citations."
        action={
          <div className="flex items-center gap-2">
            {totalElements > 0 && (
              <Button variant="ghost" size="sm" onClick={() => setClearOpen(true)} icon={<Trash2 className="h-3.5 w-3.5" />}>
                Clear all
              </Button>
            )}
            <Link to="/ask">
              <Button size="sm" icon={<Sparkles className="h-3.5 w-3.5" />}>New scenario</Button>
            </Link>
          </div>
        }
      />

      <Card className="p-3.5">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Filter this page by scenario text…"
              className="h-9 w-full rounded-lg border border-slate-300 bg-white pl-9 pr-8 text-sm text-secondary placeholder:text-slate-400 focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
            />
            {search && (
              <button type="button" onClick={() => setSearch('')} aria-label="Clear filter" className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600">
                <X className="h-3.5 w-3.5" />
              </button>
            )}
          </div>
          <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5">
            <Filter className="h-3.5 w-3.5 shrink-0 text-slate-400" />
            {verdicts.map((item) => (
              <button
                key={item}
                type="button"
                onClick={() => setVerdict(item)}
                className={`whitespace-nowrap rounded-full px-2.5 py-1 text-[11px] font-medium transition ${
                  verdict === item
                    ? 'bg-primary text-white'
                    : 'bg-slate-100 text-slate-500 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-400 dark:hover:bg-slate-700'
                }`}
              >
                {item === 'ALL' ? 'All' : titleCase(item)}
              </button>
            ))}
          </div>
        </div>
      </Card>

      <div className="mt-4 flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
        <span>
          {historyQuery.isLoading
            ? 'Loading history…'
            : `${items.length} shown${hasFilters ? ' (filtered)' : ''} · ${totalElements} total`}
        </span>
        {hasFilters && (
          <button
            type="button"
            onClick={() => {
              setSearch('')
              setVerdict('ALL')
            }}
            className="font-medium text-primary hover:underline"
          >
            Clear filters
          </button>
        )}
      </div>

      {historyQuery.isLoading ? (
        <div className="mt-3 space-y-3">
          {Array.from({ length: 5 }).map((_, index) => (
            <Card key={index} className="p-4">
              <Skeleton className="h-4 w-3/4" />
              <Skeleton className="mt-2 h-3 w-1/2" />
            </Card>
          ))}
        </div>
      ) : historyQuery.isError ? (
        <div className="mt-3">
          <EmptyState
            icon={<HistoryIcon className="h-6 w-6" />}
            title="Could not load history"
            description="Check the backend connection and try again."
            action={<Button onClick={() => historyQuery.refetch()}>Retry</Button>}
          />
        </div>
      ) : items.length === 0 ? (
        <div className="mt-3">
          <EmptyState
            icon={<HistoryIcon className="h-6 w-6" />}
            title={hasFilters ? 'No matching query on this page' : 'Your history is empty'}
            description={
              hasFilters
                ? 'Try a different verdict filter or clear the search.'
                : 'Ask your first traffic scenario and it will be saved here with its full reasoning trace.'
            }
            action={
              hasFilters ? (
                <Button variant="outline" onClick={() => { setSearch(''); setVerdict('ALL') }}>Clear filters</Button>
              ) : (
                <Link to="/ask"><Button icon={<Sparkles className="h-4 w-4" />}>Ask a scenario</Button></Link>
              )
            }
          />
        </div>
      ) : (
        <div className="mt-3 space-y-2.5">
          {items.map((item) => (
            <Card key={item.id} className="group p-4 transition hover:border-primary/30">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
                <button
                  type="button"
                  onClick={() => navigate(`/reasoning/${item.id}`)}
                  className="min-w-0 flex-1 text-left"
                >
                  <div className="flex flex-wrap items-center gap-2">
                    <VerdictBadge verdict={item.verdict} />
                    <Badge tone="neutral">{titleCase(item.category)}</Badge>
                    <span className="inline-flex items-center gap-1 text-[10px] text-slate-400">
                      <CalendarClock className="h-3 w-3" /> {relativeTime(item.createdAt)}
                    </span>
                  </div>
                  <p className="mt-1.5 line-clamp-2 text-sm font-medium leading-snug text-secondary group-hover:text-primary dark:text-slate-100">
                    {item.scenarioText}
                  </p>
                  <p className="mt-1 text-[10px] text-slate-400">
                    {titleCase(item.vehicleType)} · {item.modelName} · {item.latencyMs} ms · {formatDateTime(item.createdAt)}
                  </p>
                </button>

                <div className="flex shrink-0 items-center gap-3 sm:flex-col sm:items-end sm:gap-1.5">
                  <div className="flex items-center gap-2">
                    <div className="h-1.5 w-20 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                      <div
                        className={`h-full ${item.confidenceScore >= 80 ? 'bg-success' : item.confidenceScore >= 60 ? 'bg-accent' : 'bg-danger'}`}
                        style={{ width: `${Math.max(3, item.confidenceScore)}%` }}
                      />
                    </div>
                    <span className="font-mono text-[11px] font-semibold text-slate-500 dark:text-slate-400">
                      {item.confidenceScore.toFixed(1)}%
                    </span>
                  </div>
                  <div className="flex items-center gap-1">
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() => navigate(`/reasoning/${item.id}`)}
                      aria-label="Open result"
                      icon={<ArrowRight className="h-3.5 w-3.5" />}
                    >
                      Open
                    </Button>
                    <button
                      type="button"
                      onClick={() => setDeleteTarget(item)}
                      aria-label="Delete query"
                      className="rounded-md p-1.5 text-slate-300 transition hover:bg-danger/10 hover:text-danger"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <div className="mt-5 flex items-center justify-between">
          <p className="text-xs text-slate-500 dark:text-slate-400">Page {page + 1} of {totalPages}</p>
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

      <div className="mt-6 flex items-start gap-2 rounded-xl border border-slate-200 bg-slate-50 p-4 text-[11px] leading-relaxed text-slate-500 dark:border-slate-800 dark:bg-slate-900/50 dark:text-slate-400">
        <Brain className="mt-0.5 h-4 w-4 shrink-0 text-primary" />
        <p>
          History is private to your account. Administrators can only see anonymised analytics and the reports you submit
          for review. You can delete individual queries or clear the whole history at any time.
        </p>
      </div>

      <Modal
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        title="Delete this query?"
        footer={
          <>
            <Button variant="ghost" onClick={() => setDeleteTarget(null)}>Cancel</Button>
            <Button
              variant="danger"
              loading={deleteMutation.isPending}
              onClick={() => deleteTarget && deleteMutation.mutate(deleteTarget.id)}
              icon={<Trash2 className="h-3.5 w-3.5" />}
            >
              Delete
            </Button>
          </>
        }
      >
        <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-300">
          This removes the query and its reasoning trace from your history. This action cannot be undone.
        </p>
        {deleteTarget && (
          <p className="mt-2 rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-500 dark:bg-slate-900/60 dark:text-slate-400">
            “{deleteTarget.scenarioText}”
          </p>
        )}
      </Modal>

      <Modal
        open={clearOpen}
        onClose={() => setClearOpen(false)}
        title="Clear all history?"
        footer={
          <>
            <Button variant="ghost" onClick={() => setClearOpen(false)}>Cancel</Button>
            <Button variant="danger" loading={clearMutation.isPending} onClick={() => clearMutation.mutate()} icon={<Trash2 className="h-3.5 w-3.5" />}>
              Clear everything
            </Button>
          </>
        }
      >
        <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-300">
          All {totalElements} saved queries and their reasoning traces will be permanently deleted. Your account and
          feedback records are not affected.
        </p>
      </Modal>
    </div>
  )
}
