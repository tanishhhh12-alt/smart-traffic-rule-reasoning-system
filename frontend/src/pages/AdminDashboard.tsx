import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  Activity,
  BarChart3,
  ClipboardList,
  Database,
  FileWarning,
  Gauge,
  MessageSquare,
  Search,
  ShieldCheck,
  Star,
  Users,
} from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import type {
  Analytics,
  AuditLogView,
  FeedbackView,
  PageResponse,
  ReportStatus,
  ReportView,
  UserAdminView,
} from '../lib/types'
import {
  Badge,
  Button,
  Card,
  CardHeader,
  EmptyState,
  Input,
  Label,
  Modal,
  PageHeader,
  Select,
  Skeleton,
  StatCard,
  Textarea,
} from '../components/ui'
import { formatDate, formatDateTime, relativeTime, titleCase } from '../lib/format'
import { useToast } from '../context/ToastContext'

type Tab = 'overview' | 'users' | 'reports' | 'feedback' | 'audit'

const tabs: { id: Tab; label: string; icon: typeof BarChart3 }[] = [
  { id: 'overview', label: 'Overview', icon: BarChart3 },
  { id: 'users', label: 'Users', icon: Users },
  { id: 'reports', label: 'Reports', icon: FileWarning },
  { id: 'feedback', label: 'Feedback', icon: MessageSquare },
  { id: 'audit', label: 'Audit log', icon: ClipboardList },
]

const statusOptions: ReportStatus[] = ['OPEN', 'IN_REVIEW', 'RESOLVED', 'REJECTED']

export default function AdminDashboard() {
  const [tab, setTab] = useState<Tab>('overview')
  const [userSearch, setUserSearch] = useState('')
  const [userPage, setUserPage] = useState(0)
  const [reportStatus, setReportStatus] = useState<'ALL' | ReportStatus>('ALL')
  const [reportPage, setReportPage] = useState(0)
  const [feedbackPage, setFeedbackPage] = useState(0)
  const [auditPage, setAuditPage] = useState(0)
  const [reportTarget, setReportTarget] = useState<ReportView | null>(null)
  const [nextStatus, setNextStatus] = useState<ReportStatus>('IN_REVIEW')
  const [adminResponse, setAdminResponse] = useState('')
  const queryClient = useQueryClient()
  const { push } = useToast()

  const analyticsQuery = useQuery({
    queryKey: ['admin', 'analytics'],
    queryFn: async () => {
      const { data } = await api.get<Analytics>('/admin/analytics')
      return data
    },
    enabled: tab === 'overview',
  })

  const usersQuery = useQuery({
    queryKey: ['admin', 'users', userSearch, userPage],
    queryFn: async () => {
      const { data } = await api.get<PageResponse<UserAdminView>>('/admin/users', {
        params: { q: userSearch.trim() || undefined, page: userPage, size: 10 },
      })
      return data
    },
    enabled: tab === 'users',
  })

  const reportsQuery = useQuery({
    queryKey: ['admin', 'reports', reportStatus, reportPage],
    queryFn: async () => {
      const { data } = await api.get<PageResponse<ReportView>>('/admin/reports', {
        params: { status: reportStatus === 'ALL' ? undefined : reportStatus, page: reportPage, size: 10 },
      })
      return data
    },
    enabled: tab === 'reports',
  })

  const feedbackQuery = useQuery({
    queryKey: ['admin', 'feedback', feedbackPage],
    queryFn: async () => {
      const { data } = await api.get<PageResponse<FeedbackView>>('/admin/feedback', { params: { page: feedbackPage, size: 10 } })
      return data
    },
    enabled: tab === 'feedback',
  })

  const auditQuery = useQuery({
    queryKey: ['admin', 'audit', auditPage],
    queryFn: async () => {
      const { data } = await api.get<PageResponse<AuditLogView>>('/admin/audit-logs', { params: { page: auditPage, size: 15 } })
      return data
    },
    enabled: tab === 'audit',
  })

  const statusMutation = useMutation({
    mutationFn: async ({ id, active }: { id: number; active: boolean }) => {
      const { data } = await api.put<UserAdminView>(`/admin/users/${id}/status`, { active })
      return data
    },
    onSuccess: (data) => {
      push(`${data.name} is now ${data.active ? 'active' : 'deactivated'}.`, 'success')
      void queryClient.invalidateQueries({ queryKey: ['admin', 'users'] })
    },
    onError: (error) => push(errorMessage(error, 'Could not update the user.'), 'error'),
  })

  const reportMutation = useMutation({
    mutationFn: async () => {
      if (!reportTarget) return null
      const { data } = await api.put<ReportView>(`/admin/reports/${reportTarget.id}`, {
        status: nextStatus,
        adminResponse: adminResponse.trim() || undefined,
      })
      return data
    },
    onSuccess: (data) => {
      if (data) {
        push(`Report #${data.id} moved to ${titleCase(data.status)}.`, 'success')
        setReportTarget(null)
        void queryClient.invalidateQueries({ queryKey: ['admin', 'reports'] })
        void queryClient.invalidateQueries({ queryKey: ['admin', 'analytics'] })
      }
    },
    onError: (error) => push(errorMessage(error, 'Could not update the report.'), 'error'),
  })

  const analytics = analyticsQuery.data
  const maxDaily = Math.max(1, ...(analytics?.dailyQueries.map((item) => item.count) ?? [1]))

  return (
    <div>
      <PageHeader
        eyebrow="Administration"
        title="Admin dashboard"
        description="Monitor usage, manage accounts, review reports and inspect the audit trail."
        action={<Badge tone="accent"><ShieldCheck className="h-3 w-3" /> Administrator</Badge>}
      />

      <div className="mb-5 flex gap-1 overflow-x-auto rounded-xl border border-slate-200 bg-white p-1 dark:border-slate-800 dark:bg-surface-dark">
        {tabs.map((item) => (
          <button
            key={item.id}
            type="button"
            onClick={() => setTab(item.id)}
            className={`inline-flex shrink-0 items-center gap-1.5 rounded-lg px-3 py-2 text-xs font-medium transition ${
              tab === item.id
                ? 'bg-primary text-white'
                : 'text-slate-500 hover:bg-slate-100 hover:text-secondary dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-white'
            }`}
          >
            <item.icon className="h-3.5 w-3.5" /> {item.label}
          </button>
        ))}
      </div>

      {tab === 'overview' && (
        <div className="space-y-5">
          {analyticsQuery.isLoading ? (
            <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
              {Array.from({ length: 8 }).map((_, index) => <Skeleton key={index} className="h-24" />)}
            </div>
          ) : analyticsQuery.isError || !analytics ? (
            <EmptyState icon={<BarChart3 className="h-6 w-6" />} title="Analytics unavailable" description="Retry after checking the backend." action={<Button onClick={() => analyticsQuery.refetch()}>Retry</Button>} />
          ) : (
            <>
              <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
                <StatCard label="Total users" value={analytics.totalUsers} hint={`${analytics.activeUsers} active`} icon={<Users className="h-5 w-5" />} />
                <StatCard label="Total queries" value={analytics.totalQueries} hint={`${analytics.queriesToday} today`} icon={<Activity className="h-5 w-5" />} tone="success" />
                <StatCard label="Average confidence" value={`${analytics.averageConfidence.toFixed(1)}%`} hint="All AI queries" icon={<Gauge className="h-5 w-5" />} tone="warning" />
                <StatCard label="Open reports" value={analytics.openReports} hint={`${analytics.feedbackCount} feedback entries`} icon={<FileWarning className="h-5 w-5" />} tone="danger" />
                <StatCard label="Rules" value={analytics.totalRules} icon={<Database className="h-5 w-5" />} />
                <StatCard label="Violations" value={analytics.totalViolations} icon={<FileWarning className="h-5 w-5" />} tone="warning" />
                <StatCard label="Traffic signs" value={analytics.totalSigns} icon={<ShieldCheck className="h-5 w-5" />} tone="success" />
                <StatCard label="Average rating" value={analytics.averageRating > 0 ? analytics.averageRating.toFixed(1) : '—'} hint="Out of 5" icon={<Star className="h-5 w-5" />} tone="danger" />
              </div>

              <div className="grid gap-5 lg:grid-cols-2">
                <Card>
                  <CardHeader title="Queries per day" subtitle="Recent activity trend" />
                  <div className="p-5">
                    {analytics.dailyQueries.length === 0 ? (
                      <p className="text-sm text-slate-500 dark:text-slate-400">No query activity yet.</p>
                    ) : (
                      <div className="flex h-40 items-end gap-2">
                        {analytics.dailyQueries.map((item) => (
                          <div key={item.date} className="group flex flex-1 flex-col items-center gap-1">
                            <span className="text-[9px] font-mono text-slate-400 opacity-0 transition group-hover:opacity-100">{item.count}</span>
                            <div
                              className="w-full rounded-t-md bg-primary/70 transition group-hover:bg-primary"
                              style={{ height: `${Math.max(4, (item.count / maxDaily) * 100)}%` }}
                              title={`${item.date}: ${item.count}`}
                            />
                            <span className="text-[9px] text-slate-400">{item.date}</span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </Card>

                <Card>
                  <CardHeader title="Verdict distribution" subtitle="Across all stored queries" />
                  <div className="space-y-3 p-5">
                    {Object.entries(analytics.verdictCounts).length === 0 ? (
                      <p className="text-sm text-slate-500 dark:text-slate-400">No verdict data yet.</p>
                    ) : (
                      Object.entries(analytics.verdictCounts).map(([verdict, count]) => {
                        const total = Math.max(1, Object.values(analytics.verdictCounts).reduce((sum, value) => sum + value, 0))
                        return (
                          <div key={verdict}>
                            <div className="mb-1 flex items-center justify-between text-[11px]">
                              <span className="font-medium text-slate-600 dark:text-slate-300">{titleCase(verdict)}</span>
                              <span className="font-mono text-slate-400">{count}</span>
                            </div>
                            <div className="h-2 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                              <div
                                className={`h-full rounded-full ${
                                  verdict === 'LEGAL' ? 'bg-success' : verdict === 'ILLEGAL' ? 'bg-danger' : verdict === 'CONDITIONAL' ? 'bg-accent' : 'bg-slate-400'
                                }`}
                                style={{ width: `${(count / total) * 100}%` }}
                              />
                            </div>
                          </div>
                        )
                      })
                    )}
                  </div>
                </Card>

                <Card>
                  <CardHeader title="Top rule categories" subtitle="From retrieved-rule mappings" />
                  <div className="p-5">
                    {analytics.topCategories.length === 0 ? (
                      <p className="text-sm text-slate-500 dark:text-slate-400">No category data yet.</p>
                    ) : (
                      <div className="space-y-2.5">
                        {analytics.topCategories.slice(0, 6).map((item) => (
                          <div key={item.category} className="flex items-center gap-3">
                            <span className="w-24 shrink-0 text-[11px] font-medium text-slate-600 dark:text-slate-300">{titleCase(item.category)}</span>
                            <div className="h-2 flex-1 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                              <div className="h-full rounded-full bg-primary/70" style={{ width: `${Math.min(100, (item.count / Math.max(1, analytics.topCategories[0]?.count ?? 1)) * 100)}%` }} />
                            </div>
                            <span className="w-8 text-right font-mono text-[10px] text-slate-400">{item.count}</span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </Card>

                <Card>
                  <CardHeader title="Low-confidence queries" subtitle="Candidates for rule-base improvement" />
                  <div className="divide-y divide-slate-100 dark:divide-slate-800">
                    {analytics.lowConfidenceQueries.length === 0 ? (
                      <p className="p-5 text-sm text-slate-500 dark:text-slate-400">No low-confidence queries.</p>
                    ) : (
                      analytics.lowConfidenceQueries.map((item) => (
                        <div key={item.id} className="px-5 py-3">
                          <div className="flex items-center justify-between gap-2">
                            <Badge tone={item.verdict === 'UNCERTAIN' ? 'neutral' : 'danger'}>{item.verdict}</Badge>
                            <span className="font-mono text-[10px] text-danger">{item.confidence.toFixed(1)}%</span>
                          </div>
                          <p className="mt-1 line-clamp-2 text-xs text-slate-600 dark:text-slate-300">{item.scenario}</p>
                          <p className="mt-0.5 text-[10px] text-slate-400">{relativeTime(item.createdAt)}</p>
                        </div>
                      ))
                    )}
                  </div>
                </Card>
              </div>
            </>
          )}
        </div>
      )}

      {tab === 'users' && (
        <Card>
          <CardHeader
            title="User accounts"
            subtitle="Deactivated users cannot sign in."
            action={
              <div className="relative w-56">
                <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-slate-400" />
                <Input
                  value={userSearch}
                  onChange={(event) => {
                    setUserSearch(event.target.value)
                    setUserPage(0)
                  }}
                  placeholder="Search name or email"
                  className="h-9 pl-8 text-xs"
                />
              </div>
            }
          />
          {usersQuery.isLoading ? (
            <div className="space-y-2 p-4">{Array.from({ length: 5 }).map((_, index) => <Skeleton key={index} className="h-12" />)}</div>
          ) : (usersQuery.data?.content.length ?? 0) === 0 ? (
            <EmptyState icon={<Users className="h-6 w-6" />} title="No users found" description="Try another search." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[720px] text-left text-xs">
                <thead>
                  <tr className="border-b border-slate-100 text-[10px] uppercase tracking-wide text-slate-400 dark:border-slate-800">
                    <th className="px-5 py-2.5 font-medium">User</th>
                    <th className="px-5 py-2.5 font-medium">Role</th>
                    <th className="px-5 py-2.5 font-medium">Queries</th>
                    <th className="px-5 py-2.5 font-medium">Joined</th>
                    <th className="px-5 py-2.5 font-medium">Status</th>
                    <th className="px-5 py-2.5 text-right font-medium">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {usersQuery.data?.content.map((item) => (
                    <tr key={item.id} className="border-b border-slate-50 last:border-0 dark:border-slate-800/60">
                      <td className="px-5 py-3">
                        <p className="font-semibold text-secondary dark:text-slate-200">{item.name}</p>
                        <p className="text-[10px] text-slate-400">{item.email}</p>
                      </td>
                      <td className="px-5 py-3"><Badge tone={item.role === 'ADMIN' ? 'accent' : 'primary'}>{item.role}</Badge></td>
                      <td className="px-5 py-3 font-mono text-slate-500 dark:text-slate-400">{item.queryCount}</td>
                      <td className="px-5 py-3 text-slate-500 dark:text-slate-400">{formatDate(item.createdAt)}</td>
                      <td className="px-5 py-3"><Badge tone={item.active ? 'success' : 'danger'}>{item.active ? 'Active' : 'Disabled'}</Badge></td>
                      <td className="px-5 py-3 text-right">
                        <Button
                          size="sm"
                          variant={item.active ? 'outline' : 'success'}
                          onClick={() => statusMutation.mutate({ id: item.id, active: !item.active })}
                          loading={statusMutation.isPending && statusMutation.variables?.id === item.id}
                        >
                          {item.active ? 'Deactivate' : 'Activate'}
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <Pager page={userPage} totalPages={usersQuery.data?.totalPages ?? 0} onChange={setUserPage} />
        </Card>
      )}

      {tab === 'reports' && (
        <Card>
          <CardHeader
            title="User reports"
            subtitle="Rule corrections, outdated penalties and bugs."
            action={
              <Select
                value={reportStatus}
                onChange={(event) => {
                  setReportStatus(event.target.value as 'ALL' | ReportStatus)
                  setReportPage(0)
                }}
                className="h-9 w-40 text-xs"
              >
                <option value="ALL">All statuses</option>
                {statusOptions.map((status) => <option key={status} value={status}>{titleCase(status)}</option>)}
              </Select>
            }
          />
          {reportsQuery.isLoading ? (
            <div className="space-y-2 p-4">{Array.from({ length: 4 }).map((_, index) => <Skeleton key={index} className="h-16" />)}</div>
          ) : (reportsQuery.data?.content.length ?? 0) === 0 ? (
            <EmptyState icon={<FileWarning className="h-6 w-6" />} title="No reports" description="No reports match this status." />
          ) : (
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              {reportsQuery.data?.content.map((report) => (
                <div key={report.id} className="p-5">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <div className="flex flex-wrap items-center gap-1.5">
                        <Badge tone={report.status === 'OPEN' ? 'danger' : report.status === 'IN_REVIEW' ? 'warning' : report.status === 'RESOLVED' ? 'success' : 'neutral'}>
                          {titleCase(report.status)}
                        </Badge>
                        <Badge tone="neutral">{titleCase(report.reportType)}</Badge>
                        {report.ruleSection && <span className="font-mono text-[10px] text-primary">§ {report.ruleSection}</span>}
                      </div>
                      <p className="mt-1.5 text-xs text-slate-600 dark:text-slate-300">{report.description}</p>
                      <p className="mt-1 text-[10px] text-slate-400">
                        {report.userName} · {formatDateTime(report.createdAt)}
                      </p>
                      {report.adminResponse && (
                        <p className="mt-2 rounded-lg bg-slate-50 px-2.5 py-1.5 text-[11px] text-slate-500 dark:bg-slate-900/60 dark:text-slate-400">
                          <span className="font-semibold">Admin:</span> {report.adminResponse}
                        </p>
                      )}
                    </div>
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        setReportTarget(report)
                        setNextStatus(report.status === 'OPEN' ? 'IN_REVIEW' : report.status)
                        setAdminResponse(report.adminResponse ?? '')
                      }}
                    >
                      Review
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          )}
          <Pager page={reportPage} totalPages={reportsQuery.data?.totalPages ?? 0} onChange={setReportPage} />
        </Card>
      )}

      {tab === 'feedback' && (
        <Card>
          <CardHeader title="Feedback" subtitle="Ratings and comments from reasoning results." />
          {feedbackQuery.isLoading ? (
            <div className="space-y-2 p-4">{Array.from({ length: 4 }).map((_, index) => <Skeleton key={index} className="h-16" />)}</div>
          ) : (feedbackQuery.data?.content.length ?? 0) === 0 ? (
            <EmptyState icon={<MessageSquare className="h-6 w-6" />} title="No feedback yet" description="Feedback will appear here after users rate a result." />
          ) : (
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              {feedbackQuery.data?.content.map((item) => (
                <div key={item.id} className="p-5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <span className="flex items-center gap-0.5">
                        {Array.from({ length: 5 }).map((_, index) => (
                          <Star key={index} className={`h-3 w-3 ${index < item.rating ? 'fill-accent text-accent' : 'text-slate-300 dark:text-slate-600'}`} />
                        ))}
                      </span>
                      <Badge tone={item.isHelpful === true ? 'success' : item.isHelpful === false ? 'danger' : 'neutral'}>
                        {item.isHelpful === true ? 'Helpful' : item.isHelpful === false ? 'Not helpful' : 'Unrated'}
                      </Badge>
                    </div>
                    <span className="text-[10px] text-slate-400">{formatDateTime(item.createdAt)}</span>
                  </div>
                  {item.comment && <p className="mt-1.5 text-xs text-slate-600 dark:text-slate-300">{item.comment}</p>}
                  <p className="mt-1 text-[10px] text-slate-400">
                    {item.userName}{item.scenarioText ? ` · ${item.scenarioText.slice(0, 120)}` : ''}
                  </p>
                </div>
              ))}
            </div>
          )}
          <Pager page={feedbackPage} totalPages={feedbackQuery.data?.totalPages ?? 0} onChange={setFeedbackPage} />
        </Card>
      )}

      {tab === 'audit' && (
        <Card>
          <CardHeader title="Audit log" subtitle="Administrative actions recorded by the server." />
          {auditQuery.isLoading ? (
            <div className="space-y-2 p-4">{Array.from({ length: 5 }).map((_, index) => <Skeleton key={index} className="h-10" />)}</div>
          ) : (auditQuery.data?.content.length ?? 0) === 0 ? (
            <EmptyState icon={<ClipboardList className="h-6 w-6" />} title="No audit entries" description="Administrative changes will be recorded here." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[640px] text-left text-xs">
                <thead>
                  <tr className="border-b border-slate-100 text-[10px] uppercase tracking-wide text-slate-400 dark:border-slate-800">
                    <th className="px-5 py-2.5 font-medium">When</th>
                    <th className="px-5 py-2.5 font-medium">Admin</th>
                    <th className="px-5 py-2.5 font-medium">Action</th>
                    <th className="px-5 py-2.5 font-medium">Entity</th>
                    <th className="px-5 py-2.5 font-medium">Details</th>
                  </tr>
                </thead>
                <tbody>
                  {auditQuery.data?.content.map((log) => (
                    <tr key={log.id} className="border-b border-slate-50 last:border-0 dark:border-slate-800/60">
                      <td className="whitespace-nowrap px-5 py-2.5 text-slate-400">{formatDateTime(log.createdAt)}</td>
                      <td className="px-5 py-2.5 text-slate-600 dark:text-slate-300">{log.adminName}</td>
                      <td className="px-5 py-2.5"><Badge tone="primary">{titleCase(log.action)}</Badge></td>
                      <td className="px-5 py-2.5 font-mono text-[10px] text-slate-500 dark:text-slate-400">
                        {log.entity}{log.entityId ? `#${log.entityId}` : ''}
                      </td>
                      <td className="max-w-[260px] px-5 py-2.5 text-slate-500 dark:text-slate-400">
                        <span className="line-clamp-2">{log.details ?? '—'}</span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <Pager page={auditPage} totalPages={auditQuery.data?.totalPages ?? 0} onChange={setAuditPage} />
        </Card>
      )}

      <Modal
        open={reportTarget !== null}
        onClose={() => setReportTarget(null)}
        title={reportTarget ? `Review report #${reportTarget.id}` : ''}
        footer={
          <>
            <Button variant="ghost" onClick={() => setReportTarget(null)}>Cancel</Button>
            <Button loading={reportMutation.isPending} onClick={() => reportMutation.mutate()}>Save review</Button>
          </>
        }
      >
        {reportTarget && (
          <div className="space-y-3">
            <div className="rounded-lg bg-slate-50 p-3 text-xs text-slate-600 dark:bg-slate-900/60 dark:text-slate-300">
              {reportTarget.description}
            </div>
            <div>
              <Label htmlFor="report-status">Status</Label>
              <Select id="report-status" value={nextStatus} onChange={(event) => setNextStatus(event.target.value as ReportStatus)}>
                {statusOptions.map((status) => <option key={status} value={status}>{titleCase(status)}</option>)}
              </Select>
            </div>
            <div>
              <Label htmlFor="admin-response">Administrator response</Label>
              <Textarea
                id="admin-response"
                value={adminResponse}
                onChange={(event) => setAdminResponse(event.target.value.slice(0, 1000))}
                rows={3}
                placeholder="Explain the resolution or the correction made."
              />
            </div>
            <p className="text-[10px] text-slate-400">
              Submitted by {reportTarget.userName}
              {reportTarget.ruleSection ? ` · linked to § ${reportTarget.ruleSection}` : ''}
            </p>
          </div>
        )}
      </Modal>
    </div>
  )
}

function Pager({ page, totalPages, onChange }: { page: number; totalPages: number; onChange: (page: number) => void }) {
  if (totalPages <= 1) return null
  return (
    <div className="flex items-center justify-between border-t border-slate-100 px-5 py-3 dark:border-slate-800">
      <p className="text-[11px] text-slate-400">Page {page + 1} of {totalPages}</p>
      <div className="flex gap-2">
        <Button size="sm" variant="outline" disabled={page === 0} onClick={() => onChange(Math.max(0, page - 1))}>Previous</Button>
        <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>Next</Button>
      </div>
    </div>
  )
}
