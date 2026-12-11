import { useEffect, useMemo, useState, type ReactNode } from 'react'
import * as api from './api.ts'
import { rupees, type Company, type Contact, type Opportunity, type Quote, type VisitRow } from './model.ts'
import { searchAll } from './search.ts'
import { shortDate, type Run } from './ui.tsx'

/** One box that searches companies, contacts, visits, deals and quotes. */
export function SearchView({ companies, contacts, visits, run, onCompany, onContact }: {
  companies: Company[]; contacts: Contact[]; visits: VisitRow[]; run: Run
  onCompany: (c: Company) => void; onContact: (c: Contact) => void
}) {
  const [q, setQ] = useState('')
  const [deals, setDeals] = useState<Opportunity[]>([])
  const [quotes, setQuotes] = useState<Quote[]>([])
  // Deals and quotes are loaded when Search opens; the rest is already in the app.
  useEffect(() => { run(async () => { const [d, x] = await Promise.all([api.deals(), api.quotes()]); setDeals(d); setQuotes(x) }) }, []) // eslint-disable-line react-hooks/exhaustive-deps
  const r = useMemo(() => searchAll(q, { companies, contacts, visits, opportunities: deals, quotes }), [q, companies, contacts, visits, deals, quotes])
  const byId = (id: string | null) => companies.find(c => c.id === id)
  const coName = (id: string | null) => byId(id)?.name ?? ''
  const openCo = (id: string | null) => { const c = byId(id); if (c) onCompany(c) }
  const total = r.companies.length + r.contacts.length + r.visits.length + r.opportunities.length + r.quotes.length
  const group = (title: string, n: number, rows: ReactNode) => n > 0 && (
    <div>
      <h3 className="todo-head">{title} <span className="chip">{n === 50 ? '50+' : n}</span></h3>
      <div className="results">{rows}</div>
    </div>
  )
  return (
    <section className="panel">
      <div className="panel-head"><h2>Search</h2><span className="muted">Companies, contacts, visits, deals and quotes</span></div>
      <input className="input search" autoFocus placeholder="Type a name, number, product, competitor…" value={q} onChange={e => setQ(e.target.value)} />
      {q.trim() && !total && <div className="empty big">Nothing matches “{q.trim()}”.</div>}
      {group('Companies', r.companies.length, r.companies.map(c => (
        <button key={c.id} className="result" onClick={() => onCompany(c)}>
          <span className="name">{c.name}</span>
          <span className="sub">{[c.crmAccountNo ? `A/C ${c.crmAccountNo}` : 'No A/C ID', c.city, c.compCameras, c.compTelecom, c.compAccess].filter(Boolean).join(' · ')}</span>
        </button>
      )))}
      {group('Contacts', r.contacts.length, r.contacts.map(c => (
        <button key={c.id} className="result" onClick={() => onContact(c)}>
          <span className="name">{c.name}</span>
          <span className="sub">{[coName(c.companyId), c.designation, c.phone, c.email].filter(Boolean).join(' · ')}</span>
        </button>
      )))}
      {group('Visits', r.visits.length, r.visits.map((v, i) => (
        <button key={(v.id || '') + i} className="result" onClick={() => openCo(v.companyId)} disabled={!byId(v.companyId)}>
          <span className="name">{shortDate(v.date)} · {v.companyName}</span>
          <span className="sub">{[v.stage, v.contact, v.feedback, v.nextAction && `➜ ${v.nextAction}`].filter(Boolean).join(' · ')}</span>
        </button>
      )))}
      {group('Deals', r.opportunities.length, r.opportunities.map(d => (
        <button key={d.id} className="result" onClick={() => openCo(d.companyId)}>
          <span className="name">{coName(d.companyId)} · {[d.category, d.product].filter(Boolean).join(' · ')}</span>
          <span className="sub">{[d.stage, rupees(d.value), d.notes].filter(Boolean).join(' · ')}</span>
        </button>
      )))}
      {group('Quotes', r.quotes.length, r.quotes.map(x => (
        <button key={x.id} className="result" onClick={() => openCo(x.companyId)} disabled={!byId(x.companyId)}>
          <span className="name">{[x.quoteNo, x.companyName].filter(Boolean).join(' · ')}</span>
          <span className="sub">{[x.status, rupees(x.value), x.products].filter(Boolean).join(' · ')}</span>
        </button>
      )))}
    </section>
  )
}
