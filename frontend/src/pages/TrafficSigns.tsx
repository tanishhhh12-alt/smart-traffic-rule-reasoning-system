import { useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useMutation, useQuery } from '@tanstack/react-query'
import {
  AlertTriangle,
  ArrowRight,
  Ban,
  CircleAlert,
  ImagePlus,
  Info,
  Loader2,
  Search,
  Sparkles,
  TrafficCone,
  Upload,
  X,
} from 'lucide-react'
import { api, errorMessage } from '../lib/api'
import type { RecognitionResponse, Sign, SignCategory } from '../lib/types'
import { Badge, Button, Card, EmptyState, Modal, PageHeader, Select, Spinner } from '../components/ui'
import { titleCase } from '../lib/format'
import { useToast } from '../context/ToastContext'

const categories: { value: 'ALL' | SignCategory; label: string }[] = [
  { value: 'ALL', label: 'All signs' },
  { value: 'MANDATORY', label: 'Mandatory' },
  { value: 'CAUTIONARY', label: 'Cautionary' },
  { value: 'INFORMATORY', label: 'Informatory' },
]

const categoryMeta: Record<string, { tone: 'danger' | 'warning' | 'primary'; icon: typeof Ban; ring: string; bg: string }> = {
  MANDATORY: { tone: 'danger', icon: Ban, ring: 'ring-danger/30', bg: 'bg-danger/5' },
  CAUTIONARY: { tone: 'warning', icon: AlertTriangle, ring: 'ring-accent/30', bg: 'bg-accent/5' },
  INFORMATORY: { tone: 'primary', icon: Info, ring: 'ring-primary/30', bg: 'bg-primary/5' },
}

export default function TrafficSigns() {
  const [category, setCategory] = useState<'ALL' | SignCategory>('ALL')
  const [search, setSearch] = useState('')
  const [selected, setSelected] = useState<Sign | null>(null)
  const [recognition, setRecognition] = useState<RecognitionResponse | null>(null)
  const [preview, setPreview] = useState<string | null>(null)
  const [file, setFile] = useState<File | null>(null)
  const fileInput = useRef<HTMLInputElement>(null)
  const { push } = useToast()

  const signsQuery = useQuery({
    queryKey: ['signs'],
    queryFn: async () => {
      const { data } = await api.get<Sign[]>('/signs')
      return data
    },
  })

  const recognizeMutation = useMutation({
    mutationFn: async (image: File) => {
      const form = new FormData()
      form.append('image', image)
      const { data } = await api.post<RecognitionResponse>('/signs/recognize', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      return data
    },
    onSuccess: (data) => {
      setRecognition(data)
      setSelected(data.sign)
      push(`Best match: ${data.sign.name} (${Math.round(data.confidence * 100)}% heuristic confidence).`, 'success')
    },
    onError: (error) => push(errorMessage(error, 'Could not recognise the image.'), 'error'),
  })

  const filtered = useMemo(() => {
    const all = signsQuery.data ?? []
    const term = search.trim().toLowerCase()
    return all.filter((sign) => {
      const matchesCategory = category === 'ALL' || sign.category === category
      const matchesText =
        !term || sign.name.toLowerCase().includes(term) || sign.meaning.toLowerCase().includes(term)
      return matchesCategory && matchesText
    })
  }, [signsQuery.data, category, search])

  const handleFile = (next: File | undefined) => {
    if (!next) return
    if (!['image/png', 'image/jpeg', 'image/jpg'].includes(next.type)) {
      push('Only PNG and JPEG images are accepted.', 'error')
      return
    }
    if (next.size > 2 * 1024 * 1024) {
      push('Image must be 2 MB or smaller.', 'error')
      return
    }
    setFile(next)
    setRecognition(null)
    setPreview(URL.createObjectURL(next))
  }

  const clearFile = () => {
    setFile(null)
    setRecognition(null)
    if (preview) URL.revokeObjectURL(preview)
    setPreview(null)
    if (fileInput.current) fileInput.current.value = ''
  }

  return (
    <div>
      <PageHeader
        eyebrow="Reference"
        title="Traffic signs & recognition"
        description="Browse mandatory, cautionary and informatory signs linked to their governing provisions, or upload a photo for a lightweight heuristic match."
      />

      <div className="grid gap-5 lg:grid-cols-[1.5fr_0.75fr]">
        <div className="space-y-4">
          <Card className="p-4">
            <div className="flex flex-col gap-3 sm:flex-row">
              <div className="relative flex-1">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <input
                  value={search}
                  onChange={(event) => setSearch(event.target.value)}
                  placeholder="Search signs by name or meaning…"
                  className="h-10 w-full rounded-lg border border-slate-300 bg-white pl-9 pr-3 text-sm text-secondary placeholder:text-slate-400 focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
                />
              </div>
              <Select value={category} onChange={(event) => setCategory(event.target.value as 'ALL' | SignCategory)} className="sm:w-48">
                {categories.map((item) => (
                  <option key={item.value} value={item.value}>{item.label}</option>
                ))}
              </Select>
            </div>
          </Card>

          {signsQuery.isLoading ? (
            <Card>
              <Spinner label="Loading signs…" />
            </Card>
          ) : filtered.length === 0 ? (
            <Card>
              <EmptyState icon={<TrafficCone className="h-6 w-6" />} title="No signs match" description="Try another category or clear the search." />
            </Card>
          ) : (
            <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
              {filtered.map((sign) => {
                const meta = categoryMeta[sign.category] ?? categoryMeta.INFORMATORY
                const Icon = meta.icon
                return (
                  <button
                    key={sign.id}
                    type="button"
                    onClick={() => setSelected(sign)}
                    className="group flex h-full flex-col rounded-xl border border-slate-200 bg-white p-4 text-left shadow-card transition hover:-translate-y-0.5 hover:border-primary/40 dark:border-slate-800 dark:bg-surface-dark"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <span className={`flex h-11 w-11 items-center justify-center rounded-xl ring-1 ${meta.ring} ${meta.bg}`}>
                        <Icon
                          className={`h-5 w-5 ${
                            sign.category === 'MANDATORY' ? 'text-danger' : sign.category === 'CAUTIONARY' ? 'text-accent-dark dark:text-accent' : 'text-primary'
                          }`}
                        />
                      </span>
                      <Badge tone={meta.tone}>{titleCase(sign.category)}</Badge>
                    </div>
                    <h3 className="mt-3 text-sm font-semibold text-secondary group-hover:text-primary dark:text-white">{sign.name}</h3>
                    <p className="mt-1 line-clamp-2 flex-1 text-[11px] leading-relaxed text-slate-500 dark:text-slate-400">{sign.meaning}</p>
                    <span className="mt-3 inline-flex items-center gap-1 text-[10px] font-semibold text-primary opacity-0 transition group-hover:opacity-100">
                      View details <ArrowRight className="h-2.5 w-2.5" />
                    </span>
                  </button>
                )
              })}
            </div>
          )}
        </div>

        {/* Recogniser */}
        <div className="space-y-4">
          <Card className="overflow-hidden">
            <div className="border-b border-slate-100 px-5 py-4 dark:border-slate-800">
              <h3 className="flex items-center gap-2 text-sm font-semibold text-secondary dark:text-white">
                <ImagePlus className="h-4 w-4 text-primary" /> Sign recognition
              </h3>
              <p className="mt-0.5 text-[11px] leading-relaxed text-slate-400">
                Upload a PNG or JPEG up to 2 MB. Recognition is a lightweight colour and filename heuristic by default —
                no local vision model, so it runs on low-end hardware.
              </p>
            </div>
            <div className="p-5">
              <input
                ref={fileInput}
                type="file"
                accept="image/png,image/jpeg"
                className="hidden"
                onChange={(event) => handleFile(event.target.files?.[0])}
              />
              {preview ? (
                <div className="relative overflow-hidden rounded-xl border border-slate-200 dark:border-slate-700">
                  <img src={preview} alt="Selected sign preview" className="h-44 w-full object-cover" />
                  <button
                    type="button"
                    onClick={clearFile}
                    aria-label="Remove image"
                    className="absolute right-2 top-2 rounded-full bg-secondary/70 p-1.5 text-white backdrop-blur transition hover:bg-secondary"
                  >
                    <X className="h-3.5 w-3.5" />
                  </button>
                </div>
              ) : (
                <button
                  type="button"
                  onClick={() => fileInput.current?.click()}
                  onDragOver={(event) => event.preventDefault()}
                  onDrop={(event) => {
                    event.preventDefault()
                    handleFile(event.dataTransfer.files?.[0])
                  }}
                  className="flex h-44 w-full flex-col items-center justify-center gap-2 rounded-xl border-2 border-dashed border-slate-300 text-slate-400 transition hover:border-primary/50 hover:bg-primary/5 dark:border-slate-700"
                >
                  <Upload className="h-6 w-6" />
                  <span className="text-xs font-medium">Click or drop an image here</span>
                  <span className="text-[10px]">PNG or JPEG · max 2 MB</span>
                </button>
              )}

              <Button
                className="mt-3 w-full"
                disabled={!file}
                loading={recognizeMutation.isPending}
                onClick={() => file && recognizeMutation.mutate(file)}
                icon={recognizeMutation.isPending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Sparkles className="h-4 w-4" />}
              >
                {recognizeMutation.isPending ? 'Analysing…' : 'Recognise sign'}
              </Button>

              {recognition && (
                <div className="mt-3 rounded-xl border border-primary/15 bg-primary/5 p-3">
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-xs font-semibold text-secondary dark:text-white">{recognition.sign.name}</p>
                    <Badge tone="primary">{Math.round(recognition.confidence * 100)}%</Badge>
                  </div>
                  <p className="mt-1 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">{recognition.sign.meaning}</p>
                  <p className="mt-2 font-mono text-[10px] uppercase tracking-wide text-slate-400">Method: {recognition.method}</p>
                  <p className="mt-1 text-[10px] leading-relaxed text-slate-400">{recognition.note}</p>
                </div>
              )}
            </div>
          </Card>

          <Card className="border-accent/25 bg-accent/5 p-4">
            <p className="flex items-center gap-2 text-xs font-semibold text-accent-dark dark:text-accent">
              <CircleAlert className="h-3.5 w-3.5" /> About the recogniser
            </p>
            <p className="mt-1.5 text-[11px] leading-relaxed text-slate-600 dark:text-slate-300">
              The demo uses the dominant colour profile and filename hints, so treat the result as a suggestion. Enable the
              optional vision provider with <span className="font-mono">SIGN_VISION_ENABLED=true</span> and an API key for
              better matching.
            </p>
          </Card>
        </div>
      </div>

      <Modal
        open={selected !== null}
        onClose={() => setSelected(null)}
        title={selected?.name ?? ''}
        footer={
          <>
            <Button variant="ghost" onClick={() => setSelected(null)}>Close</Button>
            {selected?.ruleSection && (
              <LinkButton section={selected.ruleSection} />
            )}
          </>
        }
      >
        {selected && (
          <div className="space-y-3">
            <div className="flex flex-wrap items-center gap-2">
              <Badge tone={categoryMeta[selected.category]?.tone ?? 'neutral'}>{titleCase(selected.category)}</Badge>
              {selected.ruleSection && <span className="font-mono text-[11px] font-semibold text-primary">§ {selected.ruleSection}</span>}
            </div>
            <div className={`flex items-center justify-center rounded-xl py-8 ring-1 ${categoryMeta[selected.category]?.ring ?? 'ring-slate-200'} ${categoryMeta[selected.category]?.bg ?? 'bg-slate-50'}`}>
              {(() => {
                const Icon = categoryMeta[selected.category]?.icon ?? Info
                return (
                  <Icon
                    className={`h-14 w-14 ${
                      selected.category === 'MANDATORY' ? 'text-danger' : selected.category === 'CAUTIONARY' ? 'text-accent' : 'text-primary'
                    }`}
                  />
                )
              })()}
            </div>
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-400">Meaning</p>
              <p className="mt-1 text-sm leading-relaxed text-slate-600 dark:text-slate-300">{selected.meaning}</p>
            </div>
            {selected.ruleTitle && (
              <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 dark:border-slate-700 dark:bg-slate-900/60">
                <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-400">Linked provision</p>
                <p className="mt-0.5 text-xs text-slate-600 dark:text-slate-300">
                  § {selected.ruleSection} · {selected.ruleTitle}
                </p>
              </div>
            )}
            <p className="text-[11px] leading-relaxed text-slate-400">
              Sign images are represented by category icons in this demo build. Always follow the physical sign and any
              direction from a police officer.
            </p>
          </div>
        )}
      </Modal>
    </div>
  )
}

function LinkButton({ section }: { section: string }) {
  return (
    <Link to={`/rules?q=${encodeURIComponent(section)}`}>
      <Button icon={<ArrowRight className="h-3.5 w-3.5" />}>View rule</Button>
    </Link>
  )
}
