export function Loading({ label = 'Loading…' }) {
  return <p className="py-12 text-center text-slate-500" role="status">{label}</p>
}

export function ErrorMessage({ children }) {
  if (!children) return null
  return <p className="rounded-xl bg-red-50 px-4 py-3 text-sm text-red-800" role="alert">{children}</p>
}

export function EmptyState({ children }) {
  return <p className="rounded-2xl border border-dashed border-stone-300 bg-white/70 p-10 text-center text-slate-500">{children}</p>
}
