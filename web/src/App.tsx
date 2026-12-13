import { Suspense, lazy, useCallback, useEffect, useMemo, useRef, useState } from 'react'
import * as api from './api.ts'
import {
  CONTACT_DEPARTMENTS, CONTACT_TITLES, contactsWithoutCompany, NOT_HELD, VISIT_STATUSES, daysText, rawDataQueue, rawDataState, COMPANY_FILTERS, competitorText, crmStatus, dmyShort, emptyCompany, hasCompetitorInfo, openNextActions, waNumber, todayIso, visitFromCompany,
  type Company, type Contact, type Profile, type Visit, type VisitRow,
} from './model.ts'
import { CompanyForm, ContactForm, SimilarHint, saveContactAndCompany } from './forms.tsx'
import { ContactChips, Field, Initials, Modal, OptionSelect, StageSelect, TypeTag, download, shortDate, type Run, type Say } from './ui.tsx'
import { DealsView } from './Deals.tsx'
import { IntegratorsView } from './Integrators.tsx'
import { SearchView } from './SearchView.tsx'
import { TimelineModal } from './Timeline.tsx'
import { VisitPhotos } from './Photos.tsx'
import { CheckInOut, ThankYouButton } from './visitbits.tsx'
import { planText, reportText } from './report.ts'
import { REPORT_BANNER_HOUR, TODO_KINDS, TODO_TITLES, assistantTodos, syncState, todoChanges, unreportedToday, type Todo, type TodoSeen } from './assistant.ts'
import { trackerSheet, verticalSheet } from './sheets.ts'
import { buildXlsx } from './xlsx.ts'
import { PLACEHOLDERS, fillTemplate, gmailUrl, mailtoUrl, type EmailContext, type EmailTemplate } from './email.ts'

type Tab = 'plan' | 'report' | 'history' | 'companies' | 'contacts' | 'map' | 'deals' | 'sis' | 'search' | 'templates' | 'assistant'

// The map (Leaflet) loads only when the Map tab opens.
const MapView = lazy(() => import('./MapView.tsx').then(m => ({ default: m.MapView })))

const APK_URL = 'https://github.com/raj38h/My-crm-app/releases/latest'
const SYNC_TEXT = 'Sync CRM now'

function niceDate(iso: string) {
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d).toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' })
}
function greeting() {
  const h = new Date().getHours()
  return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening'
}
/** "14:30" -> "2:30 PM" */
function to12(t: string) {
  if (!t) return ''
  const [h, m] = t.split(':').map(Number)
  return `${h % 12 === 0 ? 12 : h % 12}:${String(m).padStart(2, '0')} ${h < 12 ? 'AM' : 'PM'}`
}
/** "2:30 PM" -> "14:30" */
function to24(t: string) {
  const m = t.match(/^(\d{1,2}):(\d{2})\s*([AP]M)$/i)
  if (!m) return ''
  let h = Number(m[1]) % 12
  if (m[3].toUpperCase() === 'PM') h += 12
  return `${String(h).padStart(2, '0')}:${m[2]}`
}
/** dd-MM-yy <-> yyyy-mm-dd */
function shortToIso(s: string) {
  const m = s.match(/^(\d{2})-(\d{2})-(\d{2})$/)
  return m ? `20${m[3]}-${m[2]}-${m[1]}` : ''
}

export default function App() {
  const [signedIn, setSignedIn] = useState(api.isSignedIn())
  const [tab, setTab] = useState<Tab>('plan')
  const [date, setDate] = useState(todayIso())
  // The calendar day, kept current while the page stays open (overnight, or in a background tab).
  const [today, setToday] = useState(todayIso())
  // The hour, kept current, so the evening report reminder shows up without a reload.
  const [hour, setHour] = useState(new Date().getHours())
  /** How many visits are saved in the database for the chosen date (the plan on screen may be cleared). */
  const [daySaved, setDaySaved] = useState(0)
  const [contactsLoaded, setContactsLoaded] = useState(false)
  const [companies, setCompanies] = useState<Company[]>([])
  const [contacts, setContacts] = useState<Contact[]>([])
  const [plan, setPlan] = useState<Visit[]>([])
  const [savedCount, setSavedCount] = useState(0)
  const [report, setReport] = useState<Visit[]>([])
  const [busy, setBusy] = useState(0)
  const [toast, setToast] = useState('')
  const [review, setReview] = useState<null | { kind: 'plan' | 'report'; text: string }>(null)
  const [allRows, setAllRows] = useState<VisitRow[] | null>(null)
  const [templates, setTemplates] = useState<EmailTemplate[]>([])
  const [emailing, setEmailing] = useState<null | { to: string; ctx: EmailContext }>(null)
  // Company and contact editors and the account timeline, opened from any tab (Companies, Map, Search…).
  const [coEdit, setCoEdit] = useState<null | { c: Company; isNew: boolean }>(null)
  const [ctEdit, setCtEdit] = useState<null | { c: Contact; isNew: boolean }>(null)
  const [timeline, setTimeline] = useState<Company | null>(null)
  const [ownerName, setOwnerName] = useState('')
  /** A company to add once the plan for today has loaded (Add to plan from the map on another day). */
  const pendingAdd = useRef<Company | null>(null)

  const say = useCallback((msg: string) => {
    setToast(msg)
    window.setTimeout(() => setToast(t => (t === msg ? '' : t)), 3500)
  }, [])

  const run = useCallback(async (fn: () => Promise<void>) => {
    setBusy(b => b + 1)
    try { await fn() } catch (e) {
      say(e instanceof Error ? e.message : 'Something went wrong')
      if (!api.isSignedIn()) setSignedIn(false)
    } finally { setBusy(b => b - 1) }
  }, [say])

  const reloadCompanies = useCallback(() => run(async () => setCompanies(await api.companies())), [run])
  const reloadContacts = useCallback(() => run(async () => { setContacts(await api.contacts()); setContactsLoaded(true) }), [run])

  const reloadVisits = useCallback(() => run(async () => setAllRows(await api.allVisits())), [run])
  const reloadTemplates = useCallback(() => run(async () => setTemplates(await api.templates())), [run])

  useEffect(() => {
    if (!signedIn) return
    reloadCompanies()
    reloadContacts()
    reloadVisits()
    reloadTemplates()
    api.profile().then(p => setOwnerName(p.ownerName), () => {})
  }, [signedIn, reloadCompanies, reloadContacts, reloadVisits, reloadTemplates])

  // On a new day, a page still showing yesterday moves to today, so the morning plan isn't saved over yesterday's.
  useEffect(() => {
    const check = () => {
      setHour(new Date().getHours())
      const t = todayIso()
      if (t === today) return
      setDate(d => (d === today ? t : d))
      setToday(t)
    }
    const timer = window.setInterval(check, 60_000)
    window.addEventListener('focus', check)
    document.addEventListener('visibilitychange', check)
    return () => { window.clearInterval(timer); window.removeEventListener('focus', check); document.removeEventListener('visibilitychange', check) }
  }, [today])

  const todos = useMemo(() => allRows ? assistantTodos(companies, contacts, allRows, today) : [], [companies, contacts, allRows, today])

  // Browser alert for what changed since the last visit (new to-dos, events created, approvals).
  useEffect(() => {
    // Compare only once everything has loaded: a half-loaded list would make old to-dos look new.
    if (!allRows || !companies.length || !contactsLoaded) return
    const KEY = 'assistant_seen'
    const raw = localStorage.getItem(KEY)
    const lines = raw ? todoChanges(JSON.parse(raw) as TodoSeen[], todos, companies, allRows) : []
    localStorage.setItem(KEY, JSON.stringify(todos.map(t => ({ key: t.key, kind: t.kind, company: t.company, late: t.late }))))
    if (lines.length && 'Notification' in window && Notification.permission === 'granted') {
      new Notification('CRM assistant', { body: lines.slice(0, 5).join('\n') + (lines.length > 5 ? `\n+${lines.length - 5} more` : ''), icon: '/icon.svg' })
    }
  }, [todos]) // eslint-disable-line react-hooks/exhaustive-deps

  // Evening reminder: today's visits with no report status yet. One browser alert a day while the page is open.
  const unreported = allRows ? unreportedToday(allRows, today) : 0
  const remindReport = unreported > 0 && hour >= REPORT_BANNER_HOUR
  useEffect(() => {
    if (!remindReport || localStorage.getItem('report_reminded') === today) return
    localStorage.setItem('report_reminded', today)
    if ('Notification' in window && Notification.permission === 'granted') {
      new Notification("Fill today's report", { body: `${unreported} visit${unreported === 1 ? '' : 's'} from today ${unreported === 1 ? 'has' : 'have'} no report yet.`, icon: '/icon.svg' })
    }
  }, [remindReport, today]) // eslint-disable-line react-hooks/exhaustive-deps

  // Load the saved plan (and the report, which starts from it) whenever the date changes.
  useEffect(() => {
    if (!signedIn) return
    run(async () => {
      const saved = await api.visitsFor(date)
      setPlan(saved)
      setReport(saved)
      setSavedCount(saved.length)
      setDaySaved(saved.length)
      const add = pendingAdd.current
      pendingAdd.current = null
      if (add && !saved.some(v => v.companyId === add.id)) addVisit(add)
    })
  }, [signedIn, date, run]) // eslint-disable-line react-hooks/exhaustive-deps

  const accountNo = useCallback((id: string | null) => companies.find(c => c.id === id)?.crmAccountNo ?? '', [companies])
  const contactsFor = useCallback((id: string | null) => contacts.filter(c => c.companyId && c.companyId === id), [contacts])

  // Report rows: default status Held, phone/email from saved contacts.
  const reportRows = useMemo(() => report.map(v => {
    const c = contactsFor(v.companyId).find(p => p.name.toLowerCase() === v.contactName.toLowerCase())
    return { ...v, status: crmStatus(v.status), contactPhone: v.contactPhone || c?.phone || '', contactEmail: v.contactEmail || c?.email || '', department: v.department || c?.department || '' }
  }), [report, contactsFor])

  function toggle(c: Company) {
    if (plan.some(v => v.companyId === c.id)) { setPlan(plan.filter(v => v.companyId !== c.id)); return }
    addVisit(c)
  }

  /** Adds today's visit to the plan: from the map, the plan opens on today with the company added. */
  function addToPlan(c: Company) {
    setTab('plan')
    if (date !== today) { pendingAdd.current = c; setDate(today); return }
    if (!plan.some(v => v.companyId === c.id)) addVisit(c)
  }

  /** A new visit for a company, filled from its contacts and the last visit there. */
  function addVisit(c: Company, day = date) {
    let v = visitFromCompany(c)
    const people = contactsFor(c.id)
    if (!v.contactName && people.length) v = { ...v, contactName: people[0].name, designation: v.designation || people[0].designation }
    setPlan(p => (p.some(x => x.companyId === c.id) ? p : [...p, v]))
    api.lastVisit(c.id, day).then(last => {
      if (!last) return
      setPlan(p => p.map(x => x.companyId !== c.id ? x : {
        ...x,
        visitStage: x.visitStage || last.visitStage,
        consultant: x.consultant || last.consultant,
        contactName: x.contactName || last.contactName,
        designation: x.designation || last.designation,
      }))
    }).catch(() => {})
  }

  async function saveAndSend(kind: 'plan' | 'report', text: string, send: boolean) {
    // Open the WhatsApp tab right away (inside the click), or the browser blocks it as a pop-up.
    const tab = send ? window.open('', '_blank') : null
    await run(async () => {
      const list = kind === 'plan' ? plan : reportRows
      await api.savePlan(date, list)
      const saved = await api.visitsFor(date)
      // Start fresh after saving: the plan screen is cleared for the next plan; the saved one stays in History.
      setPlan([]); setReport(saved); setSavedCount(0); setDaySaved(saved.length)
      setCompanies(await api.companies())
      setAllRows(await api.allVisits())
      if (send) {
        const url = 'https://wa.me/?text=' + encodeURIComponent(text)
        if (tab) tab.location.href = url
        else window.location.href = url
      } else say(kind === 'plan' ? 'Plan saved' : 'Report saved')
      setReview(null)
      setTab('plan')
    })
  }

  if (!signedIn) return <Login onDone={() => setSignedIn(true)} />

  return (
    <div className="app">
      <header className="hero">
        <div className="hero-inner">
          <div className="hero-top">
            <div className="brand"><img src="/icon.svg" alt="" /> Visit Plan</div>
            <nav className="tabs">
              {([['plan', "Today's Plan"], ['report', 'Day report'], ['history', 'History'], ['companies', 'Companies'], ['contacts', 'Contacts'], ['map', 'Map'], ['deals', 'Deals'], ['sis', 'System integrators'], ['search', '🔍 Search'], ['templates', 'Templates'], ['assistant', 'Assistant']] as [Tab, string][])
                .map(([t, label]) => (
                  <button key={t} className={tab === t ? 'on' : ''} onClick={() => setTab(t)}>
                    {label}{t === 'assistant' && todos.length > 0 && <span className="count">{todos.length}</span>}
                  </button>
                ))}
            </nav>
            <div className="hero-right">
              <a className="ghost" href={APK_URL} target="_blank" rel="noopener">Android app</a>
              <button className="ghost" onClick={() => { api.signOut(); setSignedIn(false) }}>Sign out</button>
            </div>
          </div>
          {(tab === 'plan' || tab === 'report') && (
            <div className="hero-title">
              <div>
                <div className="greet">{greeting()}</div>
                <h1>{tab === 'plan' ? "Today's Plan" : "Today's Report"}</h1>
              </div>
              <label className="date-pill">
                <span>📅 {niceDate(date)}</span>
                <input type="date" value={date} onChange={e => e.target.value && setDate(e.target.value)} />
              </label>
            </div>
          )}
        </div>
        {busy > 0 && <div className="bar" />}
      </header>

      <main className="main">
        {tab === 'plan' && remindReport && (
          <div className="note remind">
            <span>Today's report isn't filled yet ({unreported} visit{unreported === 1 ? '' : 's'}).</span>
            <button className="link" onClick={() => { setDate(today); setTab('report') }}>Fill now</button>
          </div>
        )}
        {tab === 'plan' && (
          <PlanView
            companies={companies} plan={plan} setPlan={setPlan} savedCount={savedCount} daySaved={daySaved}
            onOpenSaved={() => run(async () => { const saved = await api.visitsFor(date); setPlan(saved); setSavedCount(saved.length) })}
            onClear={() => { setPlan([]); setSavedCount(0) }} toggle={toggle} contactsFor={contactsFor} accountNo={accountNo}
            onAddCompany={name => run(async () => {
              await api.saveCompany({ ...emptyCompany(), name }, true)
              const list = await api.companies()
              setCompanies(list)
              const c = list.find(x => x.name === name)
              if (c) toggle(c)
            })}
            onReview={() => setReview({ kind: 'plan', text: planText(date, plan) })}
          />
        )}
        {tab === 'report' && (
          <ReportView
            rows={reportRows} setRows={setReport} contactsFor={contactsFor} accountNo={accountNo}
            goPlan={() => setTab('plan')}
            onEmail={v => setEmailing({
              to: v.contactEmail,
              ctx: { name: v.contactName, company: v.companyName, designation: v.designation, date, stage: v.visitStage },
            })}
            onReview={() => setReview({ kind: 'report', text: reportText(date, reportRows, accountNo) })}
            onSaveNow={() => saveAndSend('report', reportText(date, reportRows, accountNo), false)}
            saving={busy > 0} run={run} say={say} ownerName={ownerName}
          />
        )}
        {tab === 'history' && (
          <HistoryView
            run={run} say={say} accountNo={accountNo} today={today}
            onEdit={d => { setDate(d); setTab('plan') }}
          />
        )}
        {tab === 'companies' && (
          <CompaniesView companies={companies} contacts={contacts} run={run} say={say} onProfile={pr => setOwnerName(pr.ownerName)}
            onEdit={(c, isNew) => setCoEdit({ c, isNew })} onTimeline={setTimeline}
            onAddContact={c => setCtEdit({ c: { id: '', companyId: c.id, name: '', designation: '', phone: '', email: '', department: '' }, isNew: true })} />
        )}
        {tab === 'contacts' && (
          <ContactsView contacts={contacts} companies={companies} today={today} onEdit={(c, isNew) => setCtEdit({ c, isNew })}
            onEmail={c => setEmailing({
              to: c.email,
              ctx: { name: c.name, company: companies.find(x => x.id === c.companyId)?.name ?? '', designation: c.designation, date: todayIso(), stage: '' },
            })} />
        )}
        {tab === 'map' && (
          <Suspense fallback={<div className="panel empty big">Loading the map…</div>}>
            <MapView companies={companies} onAddToPlan={addToPlan} onEditCompany={c => setCoEdit({ c, isNew: false })} />
          </Suspense>
        )}
        {tab === 'deals' && <DealsView companies={companies} run={run} say={say} />}
        {tab === 'sis' && <IntegratorsView run={run} say={say} />}
        {tab === 'search' && (
          <SearchView companies={companies} contacts={contacts} visits={allRows ?? []} run={run}
            onCompany={setTimeline} onContact={c => setCtEdit({ c, isNew: false })} />
        )}
        {tab === 'templates' && <TemplatesView templates={templates} reload={reloadTemplates} run={run} />}
        {tab === 'assistant' && (
          <AssistantView todos={todos} loaded={allRows !== null} say={say} onRefresh={() => { reloadCompanies(); reloadContacts(); reloadVisits() }}
            rows={allRows ?? []} companies={companies} today={today} run={run} onOpenCompany={setTimeline}
            onDone={id => run(async () => { await api.setNextDone(id, true); setAllRows(await api.allVisits()); say('Marked done') })} />
        )}
      </main>

      {review && (
        <Modal title={review.kind === 'plan' ? 'Final plan' : 'Final report'} onClose={() => setReview(null)} wide>
          <p className="muted">Edit anything, then send.</p>
          {review.kind === 'plan' && daySaved > 0 && savedCount === 0 && (
            <p className="warn-text">{niceDate(date)} already has a saved plan ({daySaved} visit{daySaved === 1 ? '' : 's'}). Saving replaces it.</p>
          )}
          <textarea className="final" value={review.text} onChange={e => setReview({ ...review, text: e.target.value })} />
          <div className="row gap end">
            <button className="btn soft" onClick={() => setReview({
              ...review, text: review.kind === 'plan' ? planText(date, plan) : reportText(date, reportRows, accountNo),
            })}>Reset</button>
            <button className="btn soft" onClick={() => { navigator.clipboard.writeText(review.text); say('Copied') }}>Copy</button>
            <button className="btn soft" disabled={busy > 0} onClick={() => saveAndSend(review.kind, review.text, false)}>Save only</button>
            <button className="btn wa" disabled={busy > 0 || !review.text.trim()} onClick={() => saveAndSend(review.kind, review.text, true)}>
              Save &amp; send on WhatsApp
            </button>
          </div>
        </Modal>
      )}
      {emailing && (
        <EmailModal to={emailing.to} ctx={emailing.ctx} templates={templates} onClose={() => setEmailing(null)}
          goTemplates={() => { setEmailing(null); setTab('templates') }} say={say} />
      )}
      {coEdit && (
        <Modal title={coEdit.isNew ? 'Add company' : 'Edit company'} onClose={() => setCoEdit(null)}>
          <CompanyForm key={coEdit.c.id || 'new'} initial={coEdit.c} companies={companies}
            contacts={coEdit.isNew ? [] : contacts.filter(x => x.companyId === coEdit.c.id)} onCancel={() => setCoEdit(null)}
            onTimeline={coEdit.isNew ? undefined : () => { setTimeline(coEdit.c); setCoEdit(null) }}
            onOpenOther={c => setCoEdit({ c, isNew: false })}
            onDelete={coEdit.isNew ? undefined : () => {
              if (!confirm(`Delete ${coEdit.c.name}? Its past visits stay in the sheets.`)) return
              run(async () => { await api.deleteCompany(coEdit.c.id); setCoEdit(null); setCompanies(await api.companies()) })
            }}
            onSave={c => run(async () => { await api.saveCompany(c, coEdit.isNew); setCoEdit(null); setCompanies(await api.companies()); say(`${c.name.trim()} saved`) })} />
        </Modal>
      )}
      {ctEdit && (
        <Modal title={ctEdit.isNew ? 'Add contact' : 'Edit contact'} onClose={() => setCtEdit(null)}>
          <ContactForm key={ctEdit.c.id || 'new'} initial={ctEdit.c} companies={companies} contacts={contacts} onCancel={() => setCtEdit(null)}
            onOpenContact={c => setCtEdit({ c, isNew: false })}
            onDelete={ctEdit.isNew ? undefined : () => {
              if (!confirm(`Delete ${ctEdit.c.name}?`)) return
              run(async () => { await api.deleteContact(ctEdit.c.id); setCtEdit(null); reloadContacts() })
            }}
            onSave={(c, newCo, website) => run(async () => {
              const msg = await saveContactAndCompany(c, ctEdit.isNew, newCo, companies, website)
              setCtEdit(null); reloadContacts(); if (newCo) reloadCompanies(); say(msg)
            })} />
        </Modal>
      )}
      {timeline && (
        <TimelineModal company={companies.find(c => c.id === timeline.id) ?? timeline} contacts={contacts} companies={companies}
          ownerName={ownerName} run={run} say={say} onClose={() => setTimeline(null)}
          onEdit={() => { setCoEdit({ c: companies.find(c => c.id === timeline.id) ?? timeline, isNew: false }); setTimeline(null) }} />
      )}
      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}

// ---------------- Login ----------------

function Login({ onDone }: { onDone: () => void }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [err, setErr] = useState('')
  const [busy, setBusy] = useState(false)
  return (
    <div className="login">
      <form className="login-card" onSubmit={async e => {
        e.preventDefault(); setBusy(true); setErr('')
        try { await api.signIn(email.trim(), password); onDone() } catch (x) { setErr(x instanceof Error ? x.message : 'Sign in failed') } finally { setBusy(false) }
      }}>
        <img src="/icon.svg" alt="" className="login-icon" />
        <h1>Visit Plan</h1>
        <p className="muted">Sign in with the same account as the phone app.</p>
        <input className="input" type="email" placeholder="Email" autoComplete="username" value={email} onChange={e => setEmail(e.target.value)} required />
        <input className="input" type="password" placeholder="Password" autoComplete="current-password" value={password} onChange={e => setPassword(e.target.value)} required />
        {err && <div className="err">{err}</div>}
        <button className="btn primary big" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
      </form>
    </div>
  )
}

// ---------------- Plan ----------------

function PlanView(p: {
  companies: Company[]; plan: Visit[]; setPlan: (f: (v: Visit[]) => Visit[]) => void; toggle: (c: Company) => void
  savedCount: number; daySaved: number; onOpenSaved: () => void; onClear: () => void
  contactsFor: (id: string | null) => Contact[]; accountNo: (id: string | null) => string
  onAddCompany: (name: string) => void; onReview: () => void
}) {
  const [q, setQ] = useState('')
  const filtered = p.companies.filter(c => c.name.toLowerCase().includes(q.trim().toLowerCase()))
  const exact = p.companies.some(c => c.name.toLowerCase() === q.trim().toLowerCase())
  const update = (i: number, v: Visit) => p.setPlan(list => list.map((x, j) => (j === i ? v : x)))
  const move = (i: number, d: number) => p.setPlan(list => {
    const j = i + d
    if (j < 0 || j >= list.length) return list
    const out = [...list]; const [x] = out.splice(i, 1); out.splice(j, 0, x); return out
  })
  return (
    <div className="split">
      <section className="panel pick">
        <div className="panel-head">
          <h2>Companies</h2>
          <span className="chip sun">{p.plan.length} selected</span>
        </div>
        {p.plan.length === 0 && p.daySaved > 0 && (
          <div className="note">
            <span>{p.daySaved} visit{p.daySaved === 1 ? '' : 's'} already saved for this date.</span>
            <button className="link" onClick={p.onOpenSaved}>Open saved plan</button>
          </div>
        )}
        {p.plan.length > 0 && (
          <div className="note">
            <span>{p.savedCount > 0
              ? `Showing the plan you saved for this date (${p.savedCount} visit${p.savedCount === 1 ? '' : 's'}).`
              : `${p.plan.length} selected.`}</span>
            <button className="link" onClick={p.onClear}>{p.savedCount > 0 ? 'Start fresh' : 'Clear'}</button>
          </div>
        )}
        <input className="input search" placeholder="Search companies" value={q} onChange={e => setQ(e.target.value)} />
        {q.trim() && !exact && <button className="link" onClick={() => { p.onAddCompany(q.trim()); setQ('') }}>+ Add new company “{q.trim()}”</button>}
        {q.trim() && !exact && <SimilarHint name={q} companies={p.companies}
          onPick={c => { if (!p.plan.some(v => v.companyId === c.id)) p.toggle(c); setQ('') }} />}
        <div className="pick-list">
          {filtered.map(c => {
            const idx = p.plan.findIndex(v => v.companyId === c.id)
            return (
              <button key={c.id} className={'pick-row' + (idx >= 0 ? ' on' : '')} onClick={() => p.toggle(c)}>
                <span className="badge">{idx >= 0 ? String(idx + 1).padStart(2, '0') : <Initials name={c.name} />}</span>
                <span className="pick-text">
                  <span className="name">{c.name}</span>
                  <span className="sub">{[c.crmAccountNo && `A/C ${c.crmAccountNo}`, c.industry].filter(Boolean).join(' · ')}</span>
                </span>
                <TypeTag type={c.customerType} />
              </button>
            )
          })}
          {!filtered.length && <div className="empty">No companies match.</div>}
        </div>
      </section>
      <section className="panel">
        <div className="panel-head">
          <h2>Visit details</h2>
          <button className="btn primary" disabled={!p.plan.length} onClick={p.onReview}>Review final plan →</button>
        </div>
        {!p.plan.length && <div className="empty big">Pick the companies you'll visit today from the list.</div>}
        <div className="cards">
          {p.plan.map((v, i) => (
            <div className="card" key={v.companyId ?? v.companyName}>
              <div className="card-head">
                <span className="badge solid">{String(i + 1).padStart(2, '0')}</span>
                <div className="grow">
                  <div className="name">{v.companyName}</div>
                  {p.accountNo(v.companyId) && <div className="sub">CRM {p.accountNo(v.companyId)}</div>}
                </div>
                <button className="icon" title="Move up" disabled={i === 0} onClick={() => move(i, -1)}>↑</button>
                <button className="icon" title="Move down" disabled={i === p.plan.length - 1} onClick={() => move(i, 1)}>↓</button>
                <button className="icon" title="Remove" onClick={() => p.setPlan(l => l.filter((_, j) => j !== i))}>✕</button>
              </div>
              <div className="grid2">
                <Field label="Type of customer">
                  <div className="chips">{['New', 'Existing'].map(t =>
                    <button key={t} className={'chip' + (v.customerType === t ? ' sel' : '')} onClick={() => update(i, { ...v, customerType: t })}>{t}</button>)}
                  </div>
                </Field>
                <Field label="Meeting time">
                  <input className="input" type="time" value={to24(v.meetingTime)} onChange={e => update(i, { ...v, meetingTime: to12(e.target.value) })} />
                </Field>
              </div>
              <Field label="Type of visit / stage">
                <StageSelect value={v.visitStage} onChange={s => update(i, { ...v, visitStage: s })} />
              </Field>
              <ContactChips people={p.contactsFor(v.companyId)} v={v} onPick={c => update(i, { ...v, contactName: c.name, designation: c.designation || v.designation, department: c.department })} />
              <div className="grid2">
                <Field label="Contact person name"><input className="input" value={v.contactName} onChange={e => update(i, { ...v, contactName: e.target.value })} /></Field>
                <Field label="Designation"><OptionSelect options={CONTACT_TITLES} value={v.designation} onChange={s => update(i, { ...v, designation: s })} /></Field>
              </div>
              <Field label="Consultant / project name"><input className="input" value={v.consultant} onChange={e => update(i, { ...v, consultant: e.target.value })} /></Field>
            </div>
          ))}
        </div>
      </section>
    </div>
  )
}

// ---------------- Day report ----------------

function ReportView(p: {
  rows: Visit[]; setRows: (f: (v: Visit[]) => Visit[]) => void; contactsFor: (id: string | null) => Contact[]
  accountNo: (id: string | null) => string; goPlan: () => void; onReview: () => void; onEmail: (v: Visit) => void
  onSaveNow: () => void; saving: boolean; run: Run; say: Say; ownerName: string
}) {
  const update = (i: number, v: Visit) => p.setRows(() => p.rows.map((x, j) => (j === i ? v : x)))
  // Spoken feedback is added to what is already typed (read fresh, as the note may change while listening).
  const addSpoken = (i: number, said: string) => p.setRows(rows => rows.map((x, j) => {
    if (j !== i) return x
    const t = said.charAt(0).toUpperCase() + said.slice(1)
    return { ...x, feedback: x.feedback.trim() ? x.feedback.trimEnd() + ' ' + t : t }
  }))
  if (!p.rows.length) return (
    <div className="panel"><div className="empty big">
      No plan saved for this date yet. <button className="link" onClick={p.goPlan}>Make today's plan</button>
    </div></div>
  )
  return (
    <section className="panel">
      <div className="panel-head">
        <h2>What happened at each visit</h2>
        <button className="btn primary" onClick={p.onReview}>Review report →</button>
      </div>
      <div className="note">
        <span>All visits start as Held. Change only the ones that didn't happen{speechApi() ? ', speak each note,' : ''} then save.</span>
        <span className="row gap">
          <button className="btn soft" onClick={() => p.setRows(() => p.rows.map(v => ({ ...v, status: 'Held' })))}>✓ All held</button>
          <button className="btn primary" disabled={p.saving} onClick={p.onSaveNow}>Save report</button>
        </span>
      </div>
      <div className="cards two">
        {p.rows.map((v, i) => (
          <div className={'card' + (NOT_HELD.has(v.status) ? ' dim' : '')} key={(v.companyId ?? v.companyName) + i}>
            <div className="card-head">
              <span className="badge solid">{String(i + 1).padStart(2, '0')}</span>
              <div className="grow">
                <div className="name">{v.companyName}</div>
                <div className="sub">{[v.customerType, v.visitStage].filter(Boolean).join(' · ')}</div>
              </div>
              <button className="btn soft" title="Email this customer from a template" onClick={() => p.onEmail(v)}>✉ Email</button>
            </div>
            <Field label="Visit status">
              <div className="chips">{VISIT_STATUSES.map(s =>
                <button key={s} className={'chip' + (v.status === s ? (s === 'Held' ? ' sel' : ' warn') : '')} onClick={() => update(i, { ...v, status: s })}>{s}</button>)}
              </div>
            </Field>
            <Field label="Type of visit / stage"><StageSelect value={v.visitStage} onChange={s => update(i, { ...v, visitStage: s })} /></Field>
            <ContactChips people={p.contactsFor(v.companyId)} v={v} onPick={c => update(i, {
              ...v, contactName: c.name, designation: c.designation || v.designation,
              contactPhone: c.phone || v.contactPhone, contactEmail: c.email || v.contactEmail, department: c.department,
            })} />
            <div className="grid2">
              <Field label="Contact person name"><input className="input" value={v.contactName} onChange={e => update(i, { ...v, contactName: e.target.value })} /></Field>
              <Field label="Designation"><OptionSelect options={CONTACT_TITLES} value={v.designation} onChange={s => update(i, { ...v, designation: s })} /></Field>
              <Field label="Department"><OptionSelect options={CONTACT_DEPARTMENTS} value={v.department} onChange={s => update(i, { ...v, department: s })} /></Field>
              <Field label="Contact no"><input className="input" type="tel" value={v.contactPhone} onChange={e => update(i, { ...v, contactPhone: e.target.value })} /></Field>
              <Field label="Email ID"><input className="input" type="email" value={v.contactEmail} onChange={e => update(i, { ...v, contactEmail: e.target.value })} /></Field>
            </div>
            <Field label="Consultant / project name"><input className="input" value={v.consultant} onChange={e => update(i, { ...v, consultant: e.target.value })} /></Field>
            <Field label="Feedback">
              <textarea className="input area" placeholder="What was discussed" value={v.feedback} onChange={e => update(i, { ...v, feedback: e.target.value })} />
              <MicButton onText={t => addSpoken(i, t)} />
            </Field>
            {/* Raj's own follow-up: saved with the report, never in the report text, the sheets or the CRM. */}
            <div className="grid2 next">
              <Field label="Next action"><input className="input" placeholder="e.g. Send quote for 16 cameras" value={v.nextAction} onChange={e => update(i, { ...v, nextAction: e.target.value })} /></Field>
              <Field label="Due"><input className="input" type="date" value={/^\d{4}-\d{2}-\d{2}$/.test(v.nextDate) ? v.nextDate : ''} onChange={e => update(i, { ...v, nextDate: e.target.value })} /></Field>
            </div>
            <div className="row gap top-gap">
              <CheckInOut v={v} run={p.run} onChange={(f, iso) => p.setRows(rows => rows.map((x, j) => (j === i ? { ...x, [f]: iso } : x)))} />
            </div>
            {v.status === 'Held' && (
              <div className="top-gap"><ThankYouButton contactName={v.contactName} phone={v.contactPhone} company={v.companyName} ownerName={p.ownerName} /></div>
            )}
            {v.id ? <VisitPhotos visitId={v.id} companyId={v.companyId} run={p.run} say={p.say} />
              : <p className="sub">Photos: save the plan first</p>}
          </div>
        ))}
      </div>
    </section>
  )
}

type SpeechResultList = ArrayLike<ArrayLike<{ transcript: string }>>
interface Recognizer {
  lang: string; interimResults: boolean; maxAlternatives: number
  onresult: ((e: { results: SpeechResultList }) => void) | null; onerror: (() => void) | null; onend: (() => void) | null
  start: () => void
}

/** The browser's speech to text (Chrome, Edge, Safari), or null where there is none. */
function speechApi(): (new () => Recognizer) | null {
  const w = window as unknown as { SpeechRecognition?: new () => Recognizer; webkitSpeechRecognition?: new () => Recognizer }
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null
}

function MicButton({ onText }: { onText: (t: string) => void }) {
  const [on, setOn] = useState(false)
  const Rec = speechApi()
  if (!Rec) return null
  const listen = () => {
    if (on) return
    const r = new Rec()
    r.lang = 'en-IN'; r.interimResults = false; r.maxAlternatives = 1
    r.onresult = e => { const t = e.results[0]?.[0]?.transcript?.trim(); if (t) onText(t) }
    r.onerror = () => setOn(false)
    r.onend = () => setOn(false)
    setOn(true)
    try { r.start() } catch { setOn(false) }
  }
  return <button type="button" className={'btn soft mic' + (on ? ' on' : '')} onClick={listen}>{on ? '● Listening…' : '🎤 Speak'}</button>
}

// ---------------- History ----------------

const SYNC_CLASS: Record<string, string> = { 'In CRM': 'done', 'Waiting': 'wait', 'Needs A/C ID': 'off', 'Report first': 'off' }

function HistoryView(p: {
  run: (f: () => Promise<void>) => Promise<void>; say: (s: string) => void
  accountNo: (id: string | null) => string; today: string; onEdit: (date: string) => void
}) {
  const [days, setDays] = useState<[string, VisitRow[]][] | null>(null)
  const [show, setShow] = useState<null | { title: string; text: string }>(null)
  useEffect(() => {
    p.run(async () => {
      const rows = await api.allVisits()
      const m = new Map<string, VisitRow[]>()
      for (const r of rows) { if (!m.has(r.date)) m.set(r.date, []); m.get(r.date)!.push(r) }
      setDays([...m.entries()].sort((a, b) => b[0].localeCompare(a[0])))
    })
  }, []) // eslint-disable-line react-hooks/exhaustive-deps
  const open = (d: string, report: boolean) => p.run(async () => {
    const v = await api.visitsFor(d)
    setShow({ title: `${report ? 'Report' : 'Plan'} · ${dmyShort(d)}`, text: report ? reportText(d, v) : planText(d, v) })
  })
  return (
    <section className="panel">
      <div className="panel-head"><h2>History</h2><span className="muted">Past plans and reports</span></div>
      {days && !days.length && <div className="empty big">No saved days yet. Plans and reports you save will show up here.</div>}
      <div className="cards two">
        {(days ?? []).map(([d, rows]) => {
          const sync = rows.map(r => syncState(r, p.accountNo(r.companyId), p.today))
          const tracked = sync.filter(Boolean).length
          const inCrm = sync.filter(x => x === 'In CRM').length
          return (
          <div className="card" key={d}>
            <div className="card-head">
              <div className="grow"><div className="name">{niceDate(d)}</div></div>
              {tracked > 0 && <span className={'chip' + (inCrm === tracked ? ' soft-sel' : '')}>{inCrm}/{tracked} in CRM</span>}
              <span className="chip">{rows.length} visit{rows.length === 1 ? '' : 's'}</span>
            </div>
            <ul className="hist">
              {rows.map((r, i) => (
                <li key={i} className={NOT_HELD.has(r.status) ? 'muted' : ''}>
                  {r.companyName}{NOT_HELD.has(r.status) ? ` (${r.status})` : ''}{r.feedback ? ` – ${r.feedback}` : ''}
                  {sync[i] && <> <span className={'tag sync ' + SYNC_CLASS[sync[i]]}>{sync[i]}</span></>}
                </li>
              ))}
            </ul>
            <div className="row gap">
              <button className="btn soft" onClick={() => open(d, false)}>Plan</button>
              <button className="btn soft" onClick={() => open(d, true)}>Report</button>
              <span className="grow" />
              <button className="link" onClick={() => p.onEdit(d)}>Edit</button>
            </div>
          </div>
          )
        })}
      </div>
      {show && (
        <Modal title={show.title} onClose={() => setShow(null)} wide>
          <pre className="final ro">{show.text}</pre>
          <div className="row gap end">
            <button className="btn soft" onClick={() => { navigator.clipboard.writeText(show.text); p.say('Copied') }}>Copy</button>
            <a className="btn wa" target="_blank" rel="noopener" href={'https://wa.me/?text=' + encodeURIComponent(show.text)}>Send on WhatsApp</a>
          </div>
        </Modal>
      )}
    </section>
  )
}

// ---------------- Assistant ----------------

function AssistantView({ todos, loaded, say, onRefresh, rows, companies, today, onDone, onOpenCompany }: {
  todos: Todo[]; loaded: boolean; say: (s: string) => void; onRefresh: () => void
  rows: VisitRow[]; companies: Company[]; today: string; run: Run; onDone: (visitId: string) => void; onOpenCompany: (c: Company) => void
}) {
  // Raj's own promises from visits. Kept apart from the CRM to-dos: not in their count or alerts.
  const next = useMemo(() => openNextActions(rows, today), [rows, today])
  const [perm, setPerm] = useState('Notification' in window ? Notification.permission : 'denied')
  const [sync, setSync] = useState<null | { url: string; copied: boolean }>(null)
  return (
    <section className="panel">
      <div className="panel-head">
        <h2>CRM assistant</h2>
        <span className="muted">Claude works through this list in your Chrome every evening while your PC is on.</span>
      </div>
      <div className="row gap">
        <button className="btn" disabled={!todos.length} onClick={async () => {
          // Claude starts the CRM run when it gets this message in the project chat.
          const copied = await navigator.clipboard.writeText(SYNC_TEXT).then(() => true, () => false)
          let url = ''
          try { url = (await api.profile()).claudeUrl ?? '' } catch { /* falls back below */ }
          setSync({ url: url || 'https://claude.ai', copied })
        }}>Sync CRM now</button>
        <button className="btn soft" onClick={onRefresh}>Refresh</button>
        {perm === 'default' && (
          <button className="btn soft" onClick={() => Notification.requestPermission().then(setPerm)}>Turn on alerts</button>
        )}
      </div>
      {next.length > 0 && (
        <div>
          <h3 className="todo-head">Next actions <span className="chip">{next.length}</span></h3>
          <div className="cards two">
            {next.map(({ visit: v, overdue }) => {
              const co = companies.find(c => c.id === v.companyId)
              return (
                <div className={'card' + (overdue ? ' late' : '')} key={v.id || v.date + v.companyName}>
                  <div className="card-head">
                    <div className="grow">
                      <div className="name">{co ? <button className="link inline" onClick={() => onOpenCompany(co)}>{v.companyName}</button> : v.companyName}</div>
                      <div>{v.nextAction}</div>
                      <div className={overdue ? 'overdue' : 'sub'}>{v.nextDate ? `Due ${shortDate(v.nextDate)}` : 'No due date'} · from visit {dmyShort(v.date)}</div>
                    </div>
                    {v.id && <button className="btn soft small" onClick={() => onDone(v.id!)}>✓ Done</button>}
                  </div>
                </div>
              )
            })}
          </div>
          <h3 className="todo-head">CRM to-dos <span className="chip">{todos.length}</span></h3>
        </div>
      )}
      {loaded && !todos.length && <div className="empty big">All done. Nothing waiting in the CRM.</div>}
      {sync && (
        <Modal title="Sync CRM now" onClose={() => setSync(null)}>
          <ol className="steps">
            <li>{sync.copied ? <>Copied <b>{SYNC_TEXT}</b>.</> : <>Copy this: <b>{SYNC_TEXT}</b></>}</li>
            <li>Open your CRM chat in Claude, paste it in the message box and press Send.</li>
            <li>Claude adds the data in your Chrome. Keep the PC and Chrome on.</li>
          </ol>
          <div className="row gap end">
            <button className="btn soft" onClick={() => setSync(null)}>Close</button>
            <a className="btn" href={sync.url} target="_blank" rel="noopener" onClick={() => { say('Paste "Sync CRM now" in the chat and press Send'); setSync(null) }}>Open CRM chat</a>
          </div>
        </Modal>
      )}
      {TODO_KINDS.map(kind => {
        const list = todos.filter(t => t.kind === kind)
        if (!list.length) return null
        return (
          <div key={kind}>
            <h3 className="todo-head">{TODO_TITLES[kind]} <span className="chip">{list.length}</span></h3>
            <div className="cards two">
              {list.map(t => (
                <div className={'card' + (t.late ? ' late' : '')} key={t.key}>
                  <div className="name">{t.company}{t.late && <> <span className="tag late">Over 3 days</span></>}</div>
                  <div className="muted">{t.detail}</div>
                </div>
              ))}
            </div>
          </div>
        )
      })}
    </section>
  )
}

// ---------------- Companies ----------------

const COMPETITOR_FILTER = 'Has competitor info'

function CompaniesView(p: {
  companies: Company[]; contacts: Contact[]; run: Run; say: Say; onProfile: (p: Profile) => void
  onEdit: (c: Company, isNew: boolean) => void; onTimeline: (c: Company) => void; onAddContact: (c: Company) => void
}) {
  const [q, setQ] = useState('')
  const [settings, setSettings] = useState<Profile | null>(null)
  const [filter, setFilter] = useState('All')
  const people = (id: string) => p.contacts.filter(x => x.companyId === id)
  const matches = (c: Company, f: string) => f === 'All' || (f === COMPETITOR_FILTER ? hasCompetitorInfo(c)
    : f === 'No A/C ID' ? !c.crmAccountNo.trim() : rawDataState(c, people(c.id)) === f)
  // Search also looks at the competitor notes (they never go to the sheets).
  const words = q.trim().toLowerCase().split(/\s+/).filter(Boolean)
  const hay = (c: Company) => [c.name, c.crmAccountNo, c.industry, c.compCameras, c.compTelecom, c.compAccess].join(' ').toLowerCase()
  const list = p.companies.filter(c => matches(c, filter) && words.every(w => hay(c).includes(w)))
  const stamp = dmyShort(todayIso())

  const exportSheet = (vertical: boolean) => p.run(async () => {
    const [prof, rows, cos] = await Promise.all([api.profile(), api.allVisits(), api.companies()])
    const sheet = vertical ? verticalSheet(prof, cos, rows, todayIso()) : trackerSheet(cos, rows, todayIso())
    const name = vertical ? `Key Accounts ${prof.quarter || 'List'} ${stamp}.xlsx` : `Visit Tracker ${stamp}.xlsx`
    download(name.replace(/\//g, '-'), buildXlsx([sheet]))
  })

  return (
    <section className="panel">
      <div className="panel-head wrap">
        <h2>Companies <span className="muted">· {p.companies.length}</span></h2>
        <div className="row gap">
          <button className="btn soft" onClick={() => exportSheet(true)}>⬇ Vertical sheet</button>
          <button className="btn soft" onClick={() => exportSheet(false)}>⬇ Visit tracker</button>
          <button className="btn soft" onClick={() => p.run(async () => setSettings(await api.profile()))}>Sheet settings</button>
          <button className="btn primary" onClick={() => p.onEdit(emptyCompany(), true)}>+ Add company</button>
        </div>
      </div>
      <input className="input search" placeholder="Search name, A/C ID, industry or competitor" value={q} onChange={e => setQ(e.target.value)} />
      <div className="chips">{[...COMPANY_FILTERS, COMPETITOR_FILTER].map(f =>
        <button key={f} className={'chip' + (filter === f ? ' sel' : '')} onClick={() => setFilter(f)}>{f} · {p.companies.filter(c => matches(c, f)).length}</button>)}
      </div>
      <div className="table-wrap">
        <table className="table">
          <thead><tr><th>#</th><th>Company</th><th>A/C ID</th><th>Type</th><th>Industry</th><th>Contact</th><th></th></tr></thead>
          <tbody>
            {list.map(c => (
              <tr key={c.id} onClick={() => p.onEdit(c, false)}>
                <td className="muted">{c.sr ?? ''}</td>
                <td>
                  <span className="strong">{c.name}</span>{c.lat != null && <span title="On the map"> 📍</span>}
                  {hasCompetitorInfo(c) && <div className="sub">{competitorText(c)}</div>}
                </td>
                <td>{c.crmAccountNo || <span className="muted">{rawDataState(c, people(c.id))}</span>}</td>
                <td><TypeTag type={c.customerType} /></td>
                <td>{c.industry}</td>
                <td>{[c.contactName, c.designation].filter(Boolean).join(' · ')}</td>
                <td onClick={e => e.stopPropagation()}>
                  <span className="row gap nowrap">
                    <button className="btn soft small" title="Visits, deals, quotes and photos" onClick={() => p.onTimeline(c)}>🕑 Timeline</button>
                    <button className="btn soft small" title={`Add a contact at ${c.name}`} onClick={() => p.onAddContact(c)}>+ Contact</button>
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {settings && (
        <Modal title="Sheet settings" onClose={() => setSettings(null)}>
          <p className="muted">Used in the vertical sheet's Emp ID, Owner and Quarter columns.</p>
          <Field label="Emp ID"><input className="input" value={settings.empId} onChange={e => setSettings({ ...settings, empId: e.target.value })} /></Field>
          <Field label="Owner name"><input className="input" value={settings.ownerName} onChange={e => setSettings({ ...settings, ownerName: e.target.value })} /></Field>
          <Field label="Quarter"><input className="input" value={settings.quarter} onChange={e => setSettings({ ...settings, quarter: e.target.value })} /></Field>
          <div className="row gap end">
            <button className="btn soft" onClick={() => setSettings(null)}>Cancel</button>
            <button className="btn primary" onClick={() => p.run(async () => { await api.saveProfile(settings); p.onProfile(settings); setSettings(null); p.say('Sheet settings saved') })}>Save</button>
          </div>
        </Modal>
      )}
    </section>
  )
}

// ---------------- Contacts ----------------

const CONTACT_FILTERS = ['All', 'Raw Data to create', 'Over 3 days']

function ContactsView(p: { contacts: Contact[]; companies: Company[]; today: string; onEdit: (c: Contact, isNew: boolean) => void; onEmail: (c: Contact) => void }) {
  const [q, setQ] = useState('')
  const [filter, setFilter] = useState('All')
  const coName = (id: string | null) => p.companies.find(c => c.id === id)?.name ?? ''
  // Contacts whose company has no A/C ID and whose Raw Data isn't filed yet, newest first.
  const queue = useMemo(() => rawDataQueue(p.companies, p.contacts, p.today), [p.companies, p.contacts, p.today])
  const waiting = new Map(queue.map(x => [x.contact.id, x]))
  const noCompany = useMemo(() => contactsWithoutCompany(p.contacts, p.companies), [p.contacts, p.companies])
  const inFilter = (f: string) => f === 'All' ? p.contacts
    : [...queue.filter(x => f !== 'Over 3 days' || x.late).map(x => x.contact), ...(f === 'Raw Data to create' ? noCompany : [])]
  const list = inFilter(filter).filter(c => (c.name + ' ' + c.designation + ' ' + c.department + ' ' + coName(c.companyId)).toLowerCase().includes(q.trim().toLowerCase()))
  return (
    <section className="panel">
      <div className="panel-head">
        <h2>Contacts <span className="muted">· {p.contacts.length}</span></h2>
        <button className="btn primary" onClick={() => p.onEdit({ id: '', companyId: null, name: '', designation: '', phone: '', email: '', department: '' }, true)}>+ Add contact</button>
      </div>
      <input className="input search" placeholder="Search name, designation or company" value={q} onChange={e => setQ(e.target.value)} />
      <div className="chips">{CONTACT_FILTERS.map(f =>
        <button key={f} className={'chip' + (filter === f ? ' sel' : '')} onClick={() => setFilter(f)}>{f} · {inFilter(f).length}</button>)}
      </div>
      <div className="contact-grid">
        {list.map(c => (
          <div className="card contact" key={c.id} onClick={() => p.onEdit(c, false)}>
            <div className="card-head">
              <Initials name={c.name} />
              <div className="grow">
                <div className="name">{c.name}</div>
                <div className="sub">{[c.department, c.designation].filter(Boolean).join(' · ')}</div>
              </div>
            </div>
            <div className="sub strong">{coName(c.companyId) || 'No company'}</div>
            {!coName(c.companyId) && <div><span className="tag late">Pick a company for Raw Data</span></div>}
            {waiting.has(c.id) && (() => {
              const w = waiting.get(c.id)!
              return <div><span className={'tag ' + (w.late ? 'late' : 'new')}>Raw Data to create{w.days !== null ? ` · ${daysText(w.days)}` : ''}</span></div>
            })()}
            <div className="row gap" onClick={e => e.stopPropagation()}>
              {c.phone && <a className="chip" href={`tel:${c.phone}`}>📞 {c.phone}</a>}
              {c.phone && <a className="chip" target="_blank" rel="noopener" href={`https://wa.me/${waNumber(c.phone)}`}>WhatsApp</a>}
              {c.email && <button className="chip" title="Email from a template" onClick={() => p.onEmail(c)}>✉ {c.email}</button>}
            </div>
          </div>
        ))}
      </div>
    </section>
  )
}

// ---------------- Email templates ----------------

function TemplatesView(p: { templates: EmailTemplate[]; reload: () => void; run: (f: () => Promise<void>) => Promise<void> }) {
  const [edit, setEdit] = useState<null | { t: EmailTemplate; isNew: boolean }>(null)
  return (
    <section className="panel">
      <div className="panel-head">
        <h2>Email templates <span className="muted">· {p.templates.length}</span></h2>
        <button className="btn primary" onClick={() => setEdit({ t: { id: '', name: '', subject: '', body: '' }, isNew: true })}>+ Add template</button>
      </div>
      <p className="muted">Write a template once, e.g. Introduction or Follow-up. After a visit, tap ✉ Email on the day report or on a contact, pick a template, and Gmail opens with it filled in.</p>
      {!p.templates.length && <div className="empty big">No templates yet. Add your first one.</div>}
      <div className="cards two">
        {p.templates.map(t => (
          <div className="card contact" key={t.id} onClick={() => setEdit({ t, isNew: false })}>
            <div className="name">{t.name}</div>
            <div className="sub strong">{t.subject}</div>
            <div className="sub clamp">{t.body}</div>
          </div>
        ))}
      </div>
      {edit && (
        <Modal title={edit.isNew ? 'Add template' : 'Edit template'} onClose={() => setEdit(null)} wide>
          <TemplateForm initial={edit.t} onCancel={() => setEdit(null)}
            onDelete={edit.isNew ? undefined : () => {
              if (!confirm(`Delete the ${edit.t.name} template?`)) return
              p.run(async () => { await api.deleteTemplate(edit.t.id); setEdit(null); p.reload() })
            }}
            onSave={t => p.run(async () => { await api.saveTemplate(t, edit.isNew); setEdit(null); p.reload() })} />
        </Modal>
      )}
    </section>
  )
}

function TemplateForm({ initial, onSave, onCancel, onDelete }: { initial: EmailTemplate; onSave: (t: EmailTemplate) => void; onCancel: () => void; onDelete?: () => void }) {
  const [t, setT] = useState(initial)
  return (
    <>
      <Field label="Template name"><input className="input" placeholder="e.g. Introduction" value={t.name} onChange={e => setT({ ...t, name: e.target.value })} /></Field>
      <Field label="Subject"><input className="input" value={t.subject} onChange={e => setT({ ...t, subject: e.target.value })} /></Field>
      <Field label="Message"><textarea className="input area tall" value={t.body} onChange={e => setT({ ...t, body: e.target.value })} /></Field>
      <p className="muted">Blanks filled in for you: {PLACEHOLDERS.join(' ')}. Your Gmail signature is added by Gmail.</p>
      <div className="row gap end">
        {onDelete && <button className="btn danger" onClick={onDelete}>Delete</button>}
        <span className="grow" />
        <button className="btn soft" onClick={onCancel}>Cancel</button>
        <button className="btn primary" disabled={!t.name.trim()} onClick={() => onSave(t)}>Save</button>
      </div>
    </>
  )
}

const isPhone = () => /Android|iPhone|iPad|iPod/i.test(navigator.userAgent)

function EmailModal({ to: to0, ctx, templates, onClose, goTemplates, say }: {
  to: string; ctx: EmailContext; templates: EmailTemplate[]; onClose: () => void; goTemplates: () => void; say: (s: string) => void
}) {
  const [picked, setPicked] = useState('')
  const [to, setTo] = useState(to0)
  const [subject, setSubject] = useState('')
  const [body, setBody] = useState('')
  const pick = (t: EmailTemplate) => { setPicked(t.id); setSubject(fillTemplate(t.subject, ctx)); setBody(fillTemplate(t.body, ctx)) }
  const open = () => {
    if (isPhone()) window.location.href = mailtoUrl(to, subject, body)
    else window.open(gmailUrl(to, subject, body), '_blank', 'noopener')
    onClose()
  }
  return (
    <Modal title={`Email ${ctx.company || ctx.name}`} onClose={onClose} wide>
      {!templates.length ? (
        <div className="empty">No templates yet. <button className="link" onClick={goTemplates}>Add a template</button></div>
      ) : (
        <>
          <Field label="Template">
            <div className="chips">{templates.map(t =>
              <button key={t.id} className={'chip' + (picked === t.id ? ' sel' : '')} onClick={() => pick(t)}>{t.name}</button>)}
            </div>
          </Field>
          <Field label="To"><input className="input" type="email" value={to} onChange={e => setTo(e.target.value.trim())} /></Field>
          {!to && <p className="warn-text">No email for this contact yet. Type it here.</p>}
          <Field label="Subject"><input className="input" value={subject} onChange={e => setSubject(e.target.value)} /></Field>
          <Field label="Message"><textarea className="input area tall" value={body} onChange={e => setBody(e.target.value)} /></Field>
          <p className="muted">Check it, then press Send in Gmail.</p>
          <div className="row gap end">
            <button className="btn soft" disabled={!body} onClick={() => { navigator.clipboard.writeText(body); say('Copied') }}>Copy</button>
            <button className="btn primary" disabled={!picked || !to} onClick={open}>Open in Gmail</button>
          </div>
        </>
      )}
    </Modal>
  )
}
