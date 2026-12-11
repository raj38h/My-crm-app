import { useEffect, useState } from 'react'
import * as api from './api.ts'
import {
  NOT_HELD, competitorText, crmStatus, emptyDeal, emptyQuote, isOpenDeal, rawDataState, todayIso,
  type Company, type Contact, type Opportunity, type Photo, type Quote, type Visit,
} from './model.ts'
import { DealRow, QuoteRow, useDealEditor } from './Deals.tsx'
import { PhotoGrid } from './Photos.tsx'
import { CheckInOut, ThankYouButton, checkText } from './visitbits.tsx'
import { Modal, shortDate, type Run, type Say } from './ui.tsx'

/** Everything about one account: its state, competitors, deals, quotes, then every visit newest first. */
export function TimelineModal({ company, contacts, companies, ownerName, run, say, onClose, onEdit }: {
  company: Company; contacts: Contact[]; companies: Company[]; ownerName: string; run: Run; say: Say
  onClose: () => void; onEdit: () => void
}) {
  const [visits, setVisits] = useState<{ date: string; visit: Visit }[] | null>(null)
  const [deals, setDeals] = useState<Opportunity[]>([])
  const [quotes, setQuotes] = useState<Quote[]>([])
  const [photos, setPhotos] = useState<Photo[]>([])
  const [allDeals, setAllDeals] = useState(false)
  const today = todayIso()
  const load = () => run(async () => {
    const [v, d, q, p] = await Promise.all([api.companyVisits(company.id), api.deals(company.id), api.quotes(company.id), api.visitPhotos({ companyId: company.id })])
    setVisits(v); setDeals(d); setQuotes(q); setPhotos(p)
  })
  useEffect(() => { load() }, [company.id]) // eslint-disable-line react-hooks/exhaustive-deps
  const ed = useDealEditor(companies, deals, run, say, load)
  const people = contacts.filter(p => p.companyId === company.id)
  const state = company.crmAccountNo ? `A/C ${company.crmAccountNo}` : rawDataState(company, people)
  const comp = competitorText(company)
  const shownDeals = allDeals ? deals : deals.filter(isOpenDeal)
  const phoneOf = (v: Visit) => v.contactPhone || people.find(p => p.name.toLowerCase() === v.contactName.trim().toLowerCase())?.phone || ''
  const patch = (id: string | undefined, f: Partial<Visit>) => setVisits(list => list && list.map(x => x.visit.id === id ? { ...x, visit: { ...x.visit, ...f } } : x))
  return (
    <Modal title={company.name} onClose={onClose} wide>
      <div className="row gap">
        <span className={'tag ' + (company.crmAccountNo ? 'old' : 'new')}>{state}</span>
        {company.city && <span className="muted">{company.city}</span>}
        <span className="grow" />
        <button className="btn soft small" onClick={onEdit}>Edit company</button>
      </div>
      {comp && <p className="muted">Competitors · {comp}</p>}

      <h3 className="todo-head">Deals <span className="chip">{shownDeals.length}</span>
        {deals.some(d => !isOpenDeal(d)) && <button className="link" onClick={() => setAllDeals(!allDeals)}>{allDeals ? 'Open only' : 'Show won/lost'}</button>}
        <span className="grow" /><button className="btn soft small" onClick={() => ed.editDeal(emptyDeal(company.id))}>+ Deal</button>
      </h3>
      <div className="cards">{shownDeals.map(d => <DealRow key={d.id} d={d} onOpen={() => ed.editDeal(d)} />)}</div>

      <h3 className="todo-head">Quotes <span className="chip">{quotes.length}</span>
        <span className="grow" /><button className="btn soft small" onClick={() => ed.editQuote({ ...emptyQuote(company.id, today), companyName: company.name })}>+ Quote</button>
      </h3>
      <div className="cards">{quotes.map(q => <QuoteRow key={q.id} q={q} today={today} onOpen={() => ed.editQuote(q)} onConfirm={() => ed.confirm(q)} />)}</div>

      <h3 className="todo-head">Visits <span className="chip">{visits?.length ?? 0}</span></h3>
      {visits && !visits.length && <div className="empty">No visits yet.</div>}
      <div className="timeline">
        {(visits ?? []).map(({ date, visit: v }) => {
          const pics = photos.filter(p => p.visitId === v.id)
          const held = !NOT_HELD.has(v.status) && !!v.status
          return (
            <div className={'tl-item' + (NOT_HELD.has(v.status) ? ' muted' : '')} key={v.id || date}>
              <div className="row gap">
                <span className="strong">{shortDate(date)}</span>
                {v.visitStage && <span className="chip">{v.visitStage}</span>}
                {v.status && <span className={'tag sync ' + (held ? 'done' : 'off')}>{crmStatus(v.status)}</span>}
                {checkText(v) && <span className="sub">{checkText(v)}</span>}
              </div>
              {v.contactName && <div className="sub">👤 {[v.contactName, v.designation].filter(Boolean).join(' · ')}</div>}
              {v.feedback && <div className="pre">{v.feedback}</div>}
              {v.nextAction.trim() && (
                <div className={v.nextDone ? 'sub done-text' : ''}>
                  ➜ {v.nextAction}{v.nextDate && <span className={!v.nextDone && v.nextDate < today ? ' overdue' : ' sub'}> · due {shortDate(v.nextDate)}</span>}
                  {v.nextDone ? ' · done' : v.id && <button className="link" onClick={() => run(async () => { await api.setNextDone(v.id!, true); patch(v.id, { nextDone: true }) })}>Done</button>}
                </div>
              )}
              <PhotoGrid photos={pics} run={run} say={say} onDeleted={load} />
              {date === today && <CheckInOut v={v} run={run} onChange={(f, iso) => patch(v.id, { [f]: iso })} />}
              {held && <div><ThankYouButton contactName={v.contactName} phone={phoneOf(v)} company={company.name} ownerName={ownerName} /></div>}
            </div>
          )
        })}
      </div>
      {ed.modal}
    </Modal>
  )
}
