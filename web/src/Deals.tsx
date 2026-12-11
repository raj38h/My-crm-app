import { useEffect, useMemo, useState } from 'react'
import * as api from './api.ts'
import {
  DEAL_CATEGORIES, DEAL_STAGES, QUOTE_STATUSES, emptyDeal, emptyQuote, followUpDue, isOpenDeal, openDealsValue, rupees, todayIso,
  type Company, type Opportunity, type Quote,
} from './model.ts'
import { SimilarHint } from './forms.tsx'
import { Field, Modal, shortDate, type Run, type Say } from './ui.tsx'

/** A rupee amount typed in: digits only; blank = not known. */
function MoneyInput({ value, onChange }: { value: number | null; onChange: (v: number | null) => void }) {
  return <input className="input" inputMode="numeric" placeholder="₹" value={value ?? ''}
    onChange={e => { const d = e.target.value.replace(/\D/g, '').slice(0, 13); onChange(d ? Number(d) : null) }} />
}

function Chips({ options, value, onChange }: { options: string[]; value: string; onChange: (s: string) => void }) {
  return <div className="chips">{options.map(o =>
    <button key={o} type="button" className={'chip' + (value === o ? ' sel' : '')} onClick={() => onChange(o)}>{o}</button>)}</div>
}

const STAGE_CLASS: Record<string, string> = { Won: 'done', Lost: 'off', Sent: 'wait', Revised: 'wait' }

// ---------------- Forms ----------------

export function DealForm({ initial, companyName, onSave, onCancel, onDelete }: {
  initial: Opportunity; companyName: string; onSave: (d: Opportunity) => void; onCancel: () => void; onDelete?: () => void
}) {
  const [d, setD] = useState(initial)
  return (
    <>
      <p className="muted">{companyName}</p>
      <Field label="Category"><Chips options={DEAL_CATEGORIES} value={d.category} onChange={category => setD({ ...d, category })} /></Field>
      <Field label="Product"><input className="input" placeholder="e.g. 32 IP cameras + NVR" value={d.product} onChange={e => setD({ ...d, product: e.target.value })} /></Field>
      <div className="grid2">
        <Field label="Value (₹)"><MoneyInput value={d.value} onChange={value => setD({ ...d, value })} /></Field>
        <Field label="Expected close"><input className="input" type="date" value={d.expectedClose} onChange={e => setD({ ...d, expectedClose: e.target.value })} /></Field>
      </div>
      <Field label="Stage"><Chips options={DEAL_STAGES} value={d.stage} onChange={stage => setD({ ...d, stage })} /></Field>
      <Field label="Notes"><textarea className="input area" value={d.notes} onChange={e => setD({ ...d, notes: e.target.value })} /></Field>
      <div className="row gap end">
        {onDelete && <button className="btn danger" onClick={onDelete}>Delete</button>}
        <span className="grow" />
        <button className="btn soft" onClick={onCancel}>Cancel</button>
        <button className="btn primary" disabled={!d.product.trim() && !d.category} onClick={() => onSave(d)}>Save</button>
      </div>
    </>
  )
}

/** A quote. With `confirming`, Save also clears the "Check" mark (a company must be picked first). */
export function QuoteForm({ initial, companies, deals, confirming, onSave, onCancel, onDelete }: {
  initial: Quote; companies: Company[]; deals: Opportunity[]; confirming?: boolean
  onSave: (q: Quote) => void; onCancel: () => void; onDelete?: () => void
}) {
  const [q, setQ] = useState(initial)
  const companyDeals = deals.filter(d => d.companyId === q.companyId)
  const pickCompany = (id: string | null) => {
    const co = companies.find(c => c.id === id)
    setQ({ ...q, companyId: id, companyName: co?.name ?? q.companyName, opportunityId: null })
  }
  return (
    <>
      {confirming && <p className="note warn-note"><span>Added from mail: check the details, then confirm.</span></p>}
      <Field label="Company">
        <select className="input" value={q.companyId ?? ''} onChange={e => pickCompany(e.target.value || null)}>
          <option value="">— Choose company —</option>
          {[...companies].sort((a, b) => a.name.localeCompare(b.name)).map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
        </select>
      </Field>
      {!q.companyId && q.companyName && (
        <>
          <p className="muted">Named on the quote: {q.companyName}</p>
          <SimilarHint name={q.companyName} companies={companies} onPick={c => pickCompany(c.id)} />
        </>
      )}
      <div className="grid2">
        <Field label="Date"><input className="input" type="date" value={q.quoteDate} onChange={e => setQ({ ...q, quoteDate: e.target.value })} /></Field>
        <Field label="Quote no"><input className="input" value={q.quoteNo} onChange={e => setQ({ ...q, quoteNo: e.target.value })} /></Field>
      </div>
      <Field label="Products"><input className="input" value={q.products} onChange={e => setQ({ ...q, products: e.target.value })} /></Field>
      <div className="grid2">
        <Field label="Value (₹)"><MoneyInput value={q.value} onChange={value => setQ({ ...q, value })} /></Field>
        <Field label="Follow-up"><input className="input" type="date" value={q.followUp} onChange={e => setQ({ ...q, followUp: e.target.value })} /></Field>
      </div>
      <Field label="Status"><Chips options={QUOTE_STATUSES} value={q.status} onChange={status => setQ({ ...q, status })} /></Field>
      {companyDeals.length > 0 && (
        <Field label="For deal">
          <select className="input" value={q.opportunityId ?? ''} onChange={e => setQ({ ...q, opportunityId: e.target.value || null })}>
            <option value="">— None —</option>
            {companyDeals.map(d => <option key={d.id} value={d.id}>{[d.category, d.product].filter(Boolean).join(' · ')}</option>)}
          </select>
        </Field>
      )}
      <Field label="Notes"><textarea className="input area" value={q.notes} onChange={e => setQ({ ...q, notes: e.target.value })} /></Field>
      <div className="row gap end">
        {onDelete && <button className="btn danger" onClick={onDelete}>Delete</button>}
        <span className="grow" />
        <button className="btn soft" onClick={onCancel}>Cancel</button>
        <button className="btn primary" disabled={!q.companyId && !q.companyName.trim() || (confirming && !q.companyId)}
          onClick={() => onSave(confirming ? { ...q, needsReview: false } : q)}>{confirming ? 'Confirm' : 'Save'}</button>
      </div>
    </>
  )
}

// ---------------- Rows ----------------

export function DealRow({ d, company, onOpen }: { d: Opportunity; company?: string; onOpen: () => void }) {
  return (
    <div className="card contact" onClick={onOpen}>
      <div className="card-head">
        <div className="grow">
          <div className="name">{[d.category, d.product].filter(Boolean).join(' · ') || 'Deal'}</div>
          <div className="sub">{[company, d.expectedClose && `close ${shortDate(d.expectedClose)}`].filter(Boolean).join(' · ')}</div>
        </div>
        {d.value !== null && <span className="strong">{rupees(d.value)}</span>}
        <span className={'tag sync ' + (STAGE_CLASS[d.stage] ?? 'old')}>{d.stage}</span>
      </div>
      {d.notes && <div className="sub clamp">{d.notes}</div>}
    </div>
  )
}

export function QuoteRow({ q, today, onOpen, onConfirm }: { q: Quote; today: string; onOpen: () => void; onConfirm?: () => void }) {
  const due = followUpDue(q, today)
  return (
    <div className="card contact" onClick={onOpen}>
      <div className="card-head">
        <div className="grow">
          <div className="name">{q.quoteNo || 'Quote'} · {q.companyName || 'No company'}</div>
          <div className="sub">{[q.quoteDate && shortDate(q.quoteDate), q.products].filter(Boolean).join(' · ')}</div>
        </div>
        {q.value !== null && <span className="strong">{rupees(q.value)}</span>}
        <span className={'tag sync ' + (STAGE_CLASS[q.status] ?? 'old')}>{q.status}</span>
      </div>
      <div className="row gap">
        {q.followUp && <span className={due ? 'overdue' : 'sub'}>Follow up {shortDate(q.followUp)}</span>}
        {q.needsReview && <span className="tag late">Check</span>}
        {q.needsReview && onConfirm && <button className="btn soft small" onClick={e => { e.stopPropagation(); onConfirm() }}>Confirm</button>}
      </div>
    </div>
  )
}

// ---------------- Editing (shared by the Deals tab and the timeline) ----------------

type Editing = null | { kind: 'deal'; d: Opportunity } | { kind: 'quote'; q: Quote; confirming?: boolean }

/** The deal and quote forms in a modal, saving through the API. */
export function useDealEditor(companies: Company[], deals: Opportunity[], run: Run, say: Say, reload: () => void) {
  const [editing, setEditing] = useState<Editing>(null)
  const coName = (id: string | null) => companies.find(c => c.id === id)?.name ?? ''
  /** Confirm a mail-added quote: straight away when it has a company, else pick one first. */
  const confirm = (q: Quote) => q.companyId
    ? run(async () => { await api.saveQuote({ ...q, needsReview: false }); reload(); say('Quote confirmed') })
    : setEditing({ kind: 'quote', q, confirming: true })
  const modal = editing && (editing.kind === 'deal' ? (
    <Modal title={editing.d.id ? 'Edit deal' : 'Add deal'} onClose={() => setEditing(null)}>
      <DealForm initial={editing.d} companyName={coName(editing.d.companyId)} onCancel={() => setEditing(null)}
        onDelete={editing.d.id ? () => {
          if (!window.confirm('Delete this deal?')) return
          run(async () => { await api.deleteDeal(editing.d.id); setEditing(null); reload() })
        } : undefined}
        onSave={d => run(async () => { await api.saveDeal(d); setEditing(null); reload(); say('Deal saved') })} />
    </Modal>
  ) : (
    <Modal title={editing.confirming ? 'Confirm quote' : editing.q.id ? 'Edit quote' : 'Add quote'} onClose={() => setEditing(null)}>
      <QuoteForm initial={editing.q} companies={companies} deals={deals} confirming={editing.confirming} onCancel={() => setEditing(null)}
        onDelete={editing.q.id ? () => {
          if (!window.confirm('Delete this quote?')) return
          run(async () => { await api.deleteQuote(editing.q.id); setEditing(null); reload() })
        } : undefined}
        onSave={q => run(async () => { await api.saveQuote(q); setEditing(null); reload(); say('Quote saved') })} />
    </Modal>
  ))
  return {
    modal, confirm,
    editDeal: (d: Opportunity) => setEditing({ kind: 'deal', d }),
    editQuote: (q: Quote) => setEditing({ kind: 'quote', q, confirming: q.needsReview && !q.companyId }),
  }
}

// ---------------- Deals tab ----------------

const QUOTE_FILTERS = ['All', 'Follow-up due', 'Needs review', ...QUOTE_STATUSES]

export function DealsView({ companies, run, say }: { companies: Company[]; run: Run; say: Say }) {
  const [mode, setMode] = useState<'deals' | 'quotes'>('deals')
  const [deals, setDeals] = useState<Opportunity[] | null>(null)
  const [quotes, setQuotes] = useState<Quote[] | null>(null)
  const [stage, setStage] = useState('Open')
  const [qFilter, setQFilter] = useState('All')
  const [adding, setAdding] = useState<null | 'deal' | 'quote'>(null)
  const today = todayIso()
  const load = () => run(async () => { const [d, q] = await Promise.all([api.deals(), api.quotes()]); setDeals(d); setQuotes(q) })
  useEffect(() => { load() }, []) // eslint-disable-line react-hooks/exhaustive-deps
  const ed = useDealEditor(companies, deals ?? [], run, say, load)
  const coName = (id: string | null) => companies.find(c => c.id === id)?.name ?? ''
  const dealIn = (d: Opportunity, f: string) => f === 'All' || (f === 'Open' ? isOpenDeal(d) : d.stage === f)
  const quoteIn = (q: Quote, f: string) => f === 'All' || (f === 'Follow-up due' ? followUpDue(q, today) : f === 'Needs review' ? q.needsReview : q.status === f)
  const shownDeals = useMemo(() => (deals ?? []).filter(d => dealIn(d, stage)), [deals, stage]) // eslint-disable-line react-hooks/exhaustive-deps
  const shownQuotes = useMemo(() => (quotes ?? []).filter(q => quoteIn(q, qFilter)), [quotes, qFilter]) // eslint-disable-line react-hooks/exhaustive-deps
  const sorted = [...companies].sort((a, b) => a.name.localeCompare(b.name))
  return (
    <section className="panel">
      <div className="panel-head wrap">
        <div className="chips">
          <button className={'chip' + (mode === 'deals' ? ' sel' : '')} onClick={() => setMode('deals')}>Deals · {deals?.length ?? 0}</button>
          <button className={'chip' + (mode === 'quotes' ? ' sel' : '')} onClick={() => setMode('quotes')}>Quotes · {quotes?.length ?? 0}</button>
        </div>
        {mode === 'deals' && deals && <span className="strong">Open deals: {rupees(openDealsValue(deals)) || '₹0'}</span>}
        <button className="btn primary" onClick={() => setAdding(mode === 'deals' ? 'deal' : 'quote')}>+ Add {mode === 'deals' ? 'deal' : 'quote'}</button>
      </div>
      {mode === 'deals' ? (
        <>
          <div className="chips">{['Open', 'All', ...DEAL_STAGES].map(f =>
            <button key={f} className={'chip' + (stage === f ? ' sel' : '')} onClick={() => setStage(f)}>{f} · {(deals ?? []).filter(d => dealIn(d, f)).length}</button>)}
          </div>
          {deals && !shownDeals.length && <div className="empty big">No deals here yet. Add one from a company's timeline or with + Add deal.</div>}
          <div className="cards two top-gap">
            {shownDeals.map(d => <DealRow key={d.id} d={d} company={coName(d.companyId)} onOpen={() => ed.editDeal(d)} />)}
          </div>
        </>
      ) : (
        <>
          <div className="chips">{QUOTE_FILTERS.map(f =>
            <button key={f} className={'chip' + (qFilter === f ? ' sel' : '')} onClick={() => setQFilter(f)}>{f} · {(quotes ?? []).filter(q => quoteIn(q, f)).length}</button>)}
          </div>
          {quotes && !shownQuotes.length && <div className="empty big">No quotes here.</div>}
          <div className="cards two top-gap">
            {shownQuotes.map(q => <QuoteRow key={q.id} q={q} today={today} onOpen={() => ed.editQuote(q)} onConfirm={() => ed.confirm(q)} />)}
          </div>
        </>
      )}
      {adding && (
        <Modal title={adding === 'deal' ? 'Add deal for…' : 'Add quote for…'} onClose={() => setAdding(null)}>
          <Field label="Company">
            <select className="input" defaultValue="" onChange={e => {
              const id = e.target.value
              if (!id) return
              setAdding(null)
              if (adding === 'deal') ed.editDeal(emptyDeal(id))
              else ed.editQuote({ ...emptyQuote(id, today), companyName: coName(id) })
            }}>
              <option value="">— Choose company —</option>
              {sorted.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </Field>
        </Modal>
      )}
      {ed.modal}
    </section>
  )
}
