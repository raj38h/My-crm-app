import { useEffect, useMemo, useState } from 'react'
import * as api from './api.ts'
import { todayIso, waNumber } from './model.ts'
import {
  SI_LOG_KINDS, SI_STATUSES, emptyIntegrator, emptyMeeting, integratorProblem, siFollowUpDue, siMatches, statusAfterLog,
  type Integrator, type SiMeeting,
} from './si.ts'
import { Field, Initials, Modal, shortDate, type Run, type Say } from './ui.tsx'

const STATUS_CLASS: Record<string, string> = { New: 'new', Contacted: 'wait', Met: 'done', 'Working together': 'done', 'Not interested': 'off' }
const FILTERS = ['All', 'Follow-up due', ...SI_STATUSES]

function Chips({ options, value, onChange }: { options: string[]; value: string; onChange: (s: string) => void }) {
  return <div className="chips">{options.map(o =>
    <button key={o} type="button" className={'chip' + (value === o ? ' sel' : '')} onClick={() => onChange(o)}>{o}</button>)}</div>
}

// ---------------- Forms ----------------

function IntegratorForm({ initial, logs, onSave, onCancel, onDelete, onLog, onEditLog }: {
  initial: Integrator; logs: SiMeeting[]
  onSave: (i: Integrator) => void; onCancel: () => void; onDelete?: () => void
  onLog?: () => void; onEditLog: (m: SiMeeting) => void
}) {
  const [i, setI] = useState(initial)
  const problem = integratorProblem(i)
  const set = (k: keyof Integrator) => (e: { target: { value: string } }) => setI({ ...i, [k]: e.target.value })
  return (
    <>
      <div className="grid2">
        <Field label="SI company"><input className="input" value={i.company} onChange={set('company')} autoFocus={!i.id} /></Field>
        <Field label="Contact name"><input className="input" value={i.contactName} onChange={set('contactName')} /></Field>
        <Field label="Designation"><input className="input" value={i.designation} onChange={set('designation')} /></Field>
        <Field label="City"><input className="input" value={i.city} onChange={set('city')} /></Field>
        <Field label="Phone"><input className="input" inputMode="tel" value={i.phone} onChange={set('phone')} /></Field>
        <Field label="Email"><input className="input" type="email" value={i.email} onChange={set('email')} /></Field>
      </div>
      <Field label="What they do"><input className="input" placeholder="e.g. CCTV and access control for hotels" value={i.focus} onChange={set('focus')} /></Field>
      <Field label="Status"><Chips options={SI_STATUSES} value={i.status} onChange={status => setI({ ...i, status })} /></Field>
      <Field label="Next follow-up"><input className="input" type="date" value={i.nextFollowUp} onChange={set('nextFollowUp')} /></Field>
      <Field label="Notes"><textarea className="input area" value={i.notes} onChange={set('notes')} /></Field>
      {i.id && (
        <div className="field">
          <div className="row gap">
            <span className="label grow">Meetings and calls · {logs.length}</span>
            {onLog && <button type="button" className="btn soft small" onClick={onLog}>+ Log meeting or call</button>}
          </div>
          {!logs.length && <div className="sub">Nothing logged yet.</div>}
          {logs.map(m => (
            <div key={m.id} className="card contact" onClick={() => onEditLog(m)}>
              <div className="sub strong">{shortDate(m.metOn)} · {m.kind}</div>
              {m.notes && <div className="sub clamp">{m.notes}</div>}
            </div>
          ))}
        </div>
      )}
      {problem && (i.company || i.email) && <p className="note warn-note"><span>{problem}</span></p>}
      <div className="row gap end">
        {onDelete && <button className="btn danger" onClick={onDelete}>Delete</button>}
        <span className="grow" />
        <button className="btn soft" onClick={onCancel}>Cancel</button>
        <button className="btn primary" disabled={!!problem} onClick={() => onSave(i)}>Save</button>
      </div>
    </>
  )
}

function MeetingForm({ initial, si, onSave, onCancel, onDelete }: {
  initial: SiMeeting; si: Integrator
  onSave: (m: SiMeeting, nextFollowUp: string) => void; onCancel: () => void; onDelete?: () => void
}) {
  const [m, setM] = useState(initial)
  const [next, setNext] = useState(si.nextFollowUp)
  return (
    <>
      <p className="muted">{[si.company, si.contactName].filter(Boolean).join(' · ')}</p>
      <Field label="Date"><input className="input" type="date" value={m.metOn} onChange={e => setM({ ...m, metOn: e.target.value })} /></Field>
      <Field label="How"><Chips options={SI_LOG_KINDS} value={m.kind} onChange={kind => setM({ ...m, kind })} /></Field>
      <Field label="What was said"><textarea className="input area" value={m.notes} onChange={e => setM({ ...m, notes: e.target.value })} /></Field>
      <Field label="Next follow-up"><input className="input" type="date" value={next} onChange={e => setNext(e.target.value)} /></Field>
      <div className="row gap end">
        {onDelete && <button className="btn danger" onClick={onDelete}>Delete</button>}
        <span className="grow" />
        <button className="btn soft" onClick={onCancel}>Cancel</button>
        <button className="btn primary" disabled={!m.metOn} onClick={() => onSave(m, next)}>Save</button>
      </div>
    </>
  )
}

// ---------------- Tab ----------------

export function IntegratorsView({ run, say }: { run: Run; say: Say }) {
  const [list, setList] = useState<Integrator[] | null>(null)
  const [logs, setLogs] = useState<SiMeeting[]>([])
  const [q, setQ] = useState('')
  const [filter, setFilter] = useState('All')
  const [editing, setEditing] = useState<Integrator | null>(null)
  const [logging, setLogging] = useState<{ m: SiMeeting; si: Integrator } | null>(null)
  const today = todayIso()
  const load = () => run(async () => {
    const [l, m] = await Promise.all([api.integrators(), api.siMeetings()])
    setList(l); setLogs(m)
    // Keep an open form in step with what was saved.
    setEditing(e => e && e.id ? (l.find(x => x.id === e.id) ?? null) : e)
  })
  useEffect(() => { load() }, []) // eslint-disable-line react-hooks/exhaustive-deps

  const inFilter = (i: Integrator, f: string) => f === 'All' || (f === 'Follow-up due' ? siFollowUpDue(i, today) : i.status === f)
  const shown = useMemo(() => (list ?? []).filter(i => inFilter(i, filter) && siMatches(i, q)), [list, filter, q]) // eslint-disable-line react-hooks/exhaustive-deps
  const lastLog = (id: string) => logs.find(m => m.siId === id)

  const saveLog = (m: SiMeeting, si: Integrator, next: string) => run(async () => {
    await api.saveSiMeeting(m)
    const status = m.id ? si.status : statusAfterLog(si.status, m.kind)
    if (status !== si.status || next !== si.nextFollowUp) await api.saveIntegrator({ ...si, status, nextFollowUp: next })
    setLogging(null); await load(); say('Saved')
  })

  return (
    <section className="panel">
      <div className="panel-head">
        <h2>System integrators <span className="muted">· {list?.length ?? 0}</span></h2>
        <button className="btn primary" onClick={() => setEditing(emptyIntegrator())}>+ Add SI</button>
      </div>
      <p className="muted">Your SI partners, kept apart from customers. Nothing here goes to the CRM.</p>
      <input className="input search" placeholder="Search company, person, city or what they do" value={q} onChange={e => setQ(e.target.value)} />
      <div className="chips">{FILTERS.map(f =>
        <button key={f} className={'chip' + (filter === f ? ' sel' : '')} onClick={() => setFilter(f)}>{f} · {(list ?? []).filter(i => inFilter(i, f)).length}</button>)}
      </div>
      {list && !shown.length && <div className="empty big">{list.length ? 'No SIs here.' : 'No SIs yet. Add one with + Add SI.'}</div>}
      <div className="contact-grid">
        {shown.map(i => {
          const due = siFollowUpDue(i, today)
          const last = lastLog(i.id)
          return (
            <div className="card contact" key={i.id} onClick={() => setEditing(i)}>
              <div className="card-head">
                <Initials name={i.contactName || i.company} />
                <div className="grow">
                  <div className="name">{i.company}</div>
                  <div className="sub">{[i.contactName, i.designation, i.city].filter(Boolean).join(' · ')}</div>
                </div>
                <span className={'tag sync ' + (STATUS_CLASS[i.status] ?? 'old')}>{i.status}</span>
              </div>
              {i.focus && <div className="sub clamp">{i.focus}</div>}
              {last && <div className="sub">Last {last.kind.toLowerCase()} {shortDate(last.metOn)}</div>}
              {i.nextFollowUp && <div className={due ? 'overdue' : 'sub'}>{due ? 'Follow-up due ' : 'Follow up '}{shortDate(i.nextFollowUp)}</div>}
              <div className="row gap" onClick={e => e.stopPropagation()}>
                {i.phone && <a className="chip" href={`tel:${i.phone}`}>📞 {i.phone}</a>}
                {i.phone && <a className="chip" target="_blank" rel="noopener" href={`https://wa.me/${waNumber(i.phone)}`}>WhatsApp</a>}
                {i.email && <span className="chip">✉ {i.email}</span>}
                <button className="chip" onClick={() => setLogging({ m: emptyMeeting(i.id, today), si: i })}>+ Log</button>
              </div>
            </div>
          )
        })}
      </div>
      {editing && (
        <Modal title={editing.id ? 'Edit SI' : 'Add SI'} onClose={() => setEditing(null)} wide>
          <IntegratorForm key={editing.id ? `${editing.id}|${editing.status}|${editing.nextFollowUp}` : 'new'} initial={editing} logs={logs.filter(m => m.siId === editing.id)}
            onCancel={() => setEditing(null)}
            onLog={() => setLogging({ m: emptyMeeting(editing.id, today), si: editing })}
            onEditLog={m => setLogging({ m, si: editing })}
            onDelete={editing.id ? () => {
              if (!window.confirm('Delete this SI and its meeting log?')) return
              run(async () => { await api.deleteIntegrator(editing.id); setEditing(null); await load() })
            } : undefined}
            onSave={i => run(async () => { await api.saveIntegrator(i); setEditing(null); await load(); say('SI saved') })} />
        </Modal>
      )}
      {logging && (
        <Modal title={logging.m.id ? 'Edit log' : 'Log meeting or call'} onClose={() => setLogging(null)}>
          <MeetingForm initial={logging.m} si={logging.si} onCancel={() => setLogging(null)}
            onDelete={logging.m.id ? () => {
              if (!window.confirm('Delete this entry?')) return
              run(async () => { await api.deleteSiMeeting(logging.m.id); setLogging(null); await load() })
            } : undefined}
            onSave={(m, next) => saveLog(m, logging.si, next)} />
        </Modal>
      )}
    </section>
  )
}
