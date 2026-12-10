import { ASSISTANT_START, NOT_HELD, dmyShort, emailProblem, rawDataLookup, rawDataMissing, rawDataState, type Company, type Contact, type VisitRow } from './model.ts'

/** One thing the CRM assistant (Claude) or Raj still has to do. Same logic as Assistant.kt in the phone app. */
export interface Todo {
  key: string
  kind: TodoKind
  company: string
  companyId: string | null
  detail: string
}

export type TodoKind = 'report' | 'event' | 'hold' | 'rawdata' | 'contact' | 'missing' | 'approval'

export const TODO_TITLES: Record<TodoKind, string> = {
  report: 'Fill day report',
  event: 'Create CRM event',
  hold: 'Event waits for A/C ID',
  rawdata: 'File Raw Data',
  contact: 'Add contact to CRM',
  missing: 'Raw Data needs info',
  approval: 'Waiting for approval',
}

/** Order the groups are shown in. */
export const TODO_KINDS: TodoKind[] = ['report', 'event', 'rawdata', 'contact', 'missing', 'approval', 'hold']

/**
 * What still needs doing in the CRM:
 * - held visits (reported, or older than a week) with no CRM event yet: "event" when the company has an A/C ID, else "hold";
 * - companies with a contact but no A/C ID: "rawdata" when every Raw Data field is there, else "missing";
 * - Raw Data sent and not yet approved: "approval";
 * - contacts added in the app at a company that has an A/C ID but not yet in the CRM: "contact" (filed as Raw Data, Account Created = Yes);
 * - days in the last week whose plan has visits with no report status: "report".
 */
export function assistantTodos(companies: Company[], contacts: Contact[], visits: VisitRow[], today: string): Todo[] {
  const out: Todo[] = []
  const weekAgo = addDays(today, -7)
  const unreported = [...new Set(visits.filter(v => !v.status && v.date < today && v.date >= weekAgo).map(v => v.date))].sort()
  for (const d of unreported) {
    const n = visits.filter(v => v.date === d && !v.status).length
    out.push({ key: `report|${d}`, kind: 'report', company: dmyShort(d), companyId: null, detail: `${n} visit${n === 1 ? '' : 's'} without a status` })
  }
  const byId = new Map(companies.map(c => [c.id, c]))
  const seen = new Set<string>()
  for (const v of visits) {
    if (NOT_HELD.has(v.status) || v.crmEventId) continue
    // A recent visit needs its day report first (it may not have happened); older blank ones were held.
    if (v.date > today || (!v.status && v.date >= weekAgo)) continue
    const c = v.companyId ? byId.get(v.companyId) : undefined
    const kind: TodoKind = c?.crmAccountNo ? 'event' : 'hold'
    // Before the Assistant, events were made by hand: an old visit with no status is already in the CRM.
    if (kind === 'event' && !v.status && v.date < ASSISTANT_START) continue
    const key = `${kind}|${v.companyId ?? v.companyName.toLowerCase()}|${v.date}`
    if (seen.has(key)) continue
    seen.add(key)
    const why = kind === 'event' ? (v.stage || 'stage not set') : (c ? rawDataState(c, contacts.filter(p => p.companyId === c.id)) || 'No A/C ID' : 'Company not in the app')
    out.push({ key, kind, company: c?.name ?? v.companyName, companyId: v.companyId, detail: `${dmyShort(v.date)} · ${why}` })
  }
  for (const c of companies) {
    if (c.crmAccountNo) {
      for (const p of contacts) {
        if (p.companyId !== c.id || p.crmContactId) continue
        const problem = emailProblem(p.email) ?? (p.email ? null : 'no email')
        out.push({ key: `contact|${p.id}`, kind: 'contact', company: c.name, companyId: c.id, detail: p.name + (problem ? ` · ${problem}` : '') })
      }
      continue
    }
    const people = contacts.filter(p => p.companyId === c.id)
    const state = rawDataState(c, people)
    if (state === 'Awaiting approval') {
      out.push({ key: `approval|${c.id}`, kind: 'approval', company: c.name, companyId: c.id, detail: c.rawDataNo ? `Raw Data ${c.rawDataNo}` : 'Raw Data sent' })
    } else if (state === 'Raw Data pending') {
      const missing = rawDataMissing(c, people)
      out.push(missing.length
        ? { key: `raw|${c.id}`, kind: 'missing', company: c.name, companyId: c.id, detail: 'Needs ' + missing.join(', ') }
        : { key: `raw|${c.id}`, kind: 'rawdata', company: c.name, companyId: c.id, detail: lookupNote(c) })
    }
  }
  return out
}

/** "Ready to file", plus the company details Claude will look up while filing. */
function lookupNote(c: Company): string {
  const look = rawDataLookup(c)
  return look.length ? 'Ready · Claude fills ' + look.join(', ') : 'Ready to file'
}

/** What the last check remembered: enough to tell what is new and what got done. */
export interface TodoSeen { key: string; kind: TodoKind; company: string }

/**
 * Lines for a notification: new to-dos, events created and Raw Data approved since the last check.
 * "Event created" only when the visit now has a CRM event, and "approved" only when the company now has
 * an A/C ID, so a visit marked Not Held or a removed company doesn't read as done.
 */
export function todoChanges(prev: TodoSeen[], now: Todo[], companies: Company[], visits: VisitRow[]): string[] {
  const before = new Set(prev.map(t => t.key))
  const after = new Set(now.map(t => t.key))
  const withEvent = new Set(visits.filter(v => v.crmEventId).map(v => `event|${v.companyId ?? v.companyName.toLowerCase()}|${v.date}`))
  const withAc = new Set(companies.filter(c => c.crmAccountNo).map(c => `approval|${c.id}`))
  const out: string[] = []
  for (const p of prev) {
    if (after.has(p.key)) continue
    if (p.kind === 'event' && withEvent.has(p.key)) out.push(`Event created: ${p.company}`)
    if (p.kind === 'approval' && withAc.has(p.key)) out.push(`Raw Data approved: ${p.company}`)
  }
  for (const t of now) if (!before.has(t.key) && t.kind !== 'hold') out.push(`${TODO_TITLES[t.kind]}: ${t.company}`)
  return out
}

/** yyyy-mm-dd plus n days. */
function addDays(iso: string, n: number) {
  const [y, m, d] = iso.split('-').map(Number)
  const t = new Date(Date.UTC(y, m - 1, d + n))
  return t.toISOString().slice(0, 10)
}
