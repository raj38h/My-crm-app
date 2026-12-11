import { useEffect, useRef, type ReactNode } from 'react'
import { VISIT_STAGES, contactLabel, matchOption, type Contact, type Visit } from './model.ts'

/** Runs an API call with the busy bar and shows any error as a toast. */
export type Run = (f: () => Promise<void>) => Promise<void>
export type Say = (s: string) => void

export function Field({ label, children }: { label: string; children: ReactNode }) {
  return <label className="field"><span className="label">{label}</span>{children}</label>
}

export function ContactChips({ people, v, onPick }: { people: Contact[]; v: Visit; onPick: (c: Contact) => void }) {
  if (!people.length) return null
  return (
    <div className="chips">
      {people.map(c => (
        <button key={c.id} className={'chip' + (c.name.toLowerCase() === v.contactName.toLowerCase() ? ' soft-sel' : '')} onClick={() => onPick(c)}>
          👤 {contactLabel(c)}
        </button>
      ))}
    </div>
  )
}

/** Only the CRM "Activity Types" options; an older free-text value is kept until changed. */
export function StageSelect({ value, onChange }: { value: string; onChange: (s: string) => void }) {
  const known = VISIT_STAGES.some(s => s.toLowerCase() === value.toLowerCase())
  return (
    <select className="input" value={value} onChange={e => onChange(e.target.value)}>
      <option value="">Choose…</option>
      {!known && value && <option value={value}>{value} (old)</option>}
      {VISIT_STAGES.map(s => <option key={s} value={s}>{s}</option>)}
    </select>
  )
}

/** A Vtiger picklist (Title, Department). A saved value that isn't on the list is kept until changed. */
export function OptionSelect({ options, value, onChange }: { options: string[]; value: string; onChange: (s: string) => void }) {
  const match = matchOption(options, value)
  return (
    <select className="input" value={match ?? value} onChange={e => onChange(e.target.value)}>
      <option value="">Choose…</option>
      {!match && value.trim() && <option value={value}>{value} (old)</option>}
      {options.map(s => <option key={s} value={s}>{s}</option>)}
    </select>
  )
}

export function Initials({ name }: { name: string }) {
  const letters = name.split(/[ .-]/).filter(Boolean).slice(0, 2).map(w => w[0].toUpperCase()).join('')
  return <span className="initials">{letters}</span>
}

export function TypeTag({ type }: { type: string }) {
  return <span className={'tag ' + (type === 'New' ? 'new' : 'old')}>{type}</span>
}

// Open modals, newest last: Escape closes only the one on top.
const open: (() => void)[] = []

export function Modal({ title, onClose, children, wide }: { title: string; onClose: () => void; children: ReactNode; wide?: boolean }) {
  const close = useRef(onClose)
  close.current = onClose
  useEffect(() => {
    const me = () => close.current()
    open.push(me)
    const k = (e: KeyboardEvent) => { if (e.key === 'Escape' && open[open.length - 1] === me) me() }
    window.addEventListener('keydown', k)
    return () => { window.removeEventListener('keydown', k); open.splice(open.indexOf(me), 1) }
  }, [])
  return (
    <div className="scrim" onMouseDown={onClose}>
      <div className={'modal' + (wide ? ' wide' : '')} onMouseDown={e => e.stopPropagation()}>
        <div className="modal-head"><h2>{title}</h2><button className="icon" onClick={onClose}>✕</button></div>
        {children}
      </div>
    </div>
  )
}

/** Saves bytes or a blob as a file in Downloads. */
export function download(name: string, data: Uint8Array | Blob, type = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet') {
  const blob = data instanceof Blob ? data : new Blob([data as BlobPart], { type })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob); a.download = name
  document.body.appendChild(a); a.click(); a.remove()
  setTimeout(() => URL.revokeObjectURL(a.href), 2000)
}

/** yyyy-mm-dd -> "11 Dec 2026" */
export function shortDate(iso: string) {
  const [y, m, d] = iso.split('-').map(Number)
  if (!y || !m || !d) return iso
  return new Date(y, m - 1, d).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })
}
