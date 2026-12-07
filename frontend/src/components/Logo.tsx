import { Link } from 'react-router-dom'
import { cn } from '../lib/utils'

export function Logo({ compact = false, className }: { compact?: boolean; className?: string }) {
  return (
    <Link to="/" className={cn('group inline-flex items-center gap-2.5', className)} aria-label="STRRS home">
      <span className="relative flex h-9 w-9 items-center justify-center rounded-xl bg-primary text-white shadow-sm transition group-hover:shadow-glow">
        <svg viewBox="0 0 24 24" fill="none" className="h-5 w-5" aria-hidden="true">
          <path d="M6 4h12v4H6zM6 10h8v4H6zM16 10h2v4h-2z" fill="currentColor" opacity=".95" />
          <circle cx="8" cy="18" r="1.7" fill="currentColor" />
          <circle cx="16" cy="18" r="1.7" fill="currentColor" />
        </svg>
      </span>
      {!compact && (
        <span className="leading-tight">
          <span className="block text-sm font-extrabold tracking-tight text-secondary dark:text-white">STRRS</span>
          <span className="block text-[10px] font-medium uppercase tracking-[0.12em] text-slate-400">
            Traffic Rule Reasoning
          </span>
        </span>
      )}
    </Link>
  )
}
