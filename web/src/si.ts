// System integrators (SIs): Raj's partner list, kept apart from customer companies and contacts.
// Nothing here goes to the CRM, Raw Data, events, the Excel exports or the Assistant.

export const SI_STATUSES = ['New', 'Contacted', 'Met', 'Working together', 'Not interested']
export const SI_LOG_KINDS = ['Meeting', 'Call', 'Email', 'WhatsApp', 'Other']

export interface Integrator {
  id: string; company: string; contactName: string; designation: string; phone: string; email: string
  city: string; focus: string; status: string; nextFollowUp: string; notes: string; createdAt: string
}

export interface SiMeeting { id: string; siId: string; metOn: string; kind: string; notes: string }

const s = (v: unknown) => (v === null || v === undefined ? '' : String(v))

export const emptyIntegrator = (): Integrator => ({
  id: '', company: '', contactName: '', designation: '', phone: '', email: '',
  city: '', focus: '', status: 'New', nextFollowUp: '', notes: '', createdAt: '',
})

export const emptyMeeting = (siId: string, today: string): SiMeeting => ({ id: '', siId, metOn: today, kind: 'Meeting', notes: '' })

export function integratorFromJson(o: any): Integrator {
  return {
    id: o.id, company: s(o.company), contactName: s(o.contact_name), designation: s(o.designation), phone: s(o.phone),
    email: s(o.email), city: s(o.city), focus: s(o.focus), status: s(o.status) || 'New',
    nextFollowUp: s(o.next_follow_up), notes: s(o.notes), createdAt: s(o.created_at).slice(0, 10),
  }
}

export function integratorToJson(i: Integrator) {
  return {
    company: i.company.trim(), contact_name: i.contactName.trim(), designation: i.designation.trim(), phone: i.phone.trim(),
    email: i.email.trim().toLowerCase(), city: i.city.trim(), focus: i.focus.trim(), status: i.status,
    next_follow_up: i.nextFollowUp || null, notes: i.notes.trim(),
  }
}

export const meetingFromJson = (o: any): SiMeeting =>
  ({ id: o.id, siId: o.si_id, metOn: s(o.met_on), kind: s(o.kind) || 'Meeting', notes: s(o.notes) })

export const meetingToJson = (m: SiMeeting) => ({ si_id: m.siId, met_on: m.metOn, kind: m.kind, notes: m.notes.trim() })

/** An SI whose follow-up day has come, unless they said no. */
export const siFollowUpDue = (i: Integrator, today: string) =>
  !!i.nextFollowUp && i.nextFollowUp <= today && i.status !== 'Not interested'

/** Where an SI stands after logging a contact: a meeting means Met, any other contact means at least Contacted. */
export function statusAfterLog(status: string, kind: string): string {
  if (status === 'Working together' || status === 'Not interested') return status
  if (kind === 'Meeting') return 'Met'
  return status === 'New' ? 'Contacted' : status
}

/** The SI matches a search across company, person, city, focus, phone and email. */
export function siMatches(i: Integrator, q: string): boolean {
  const t = q.trim().toLowerCase()
  if (!t) return true
  return [i.company, i.contactName, i.designation, i.city, i.focus, i.phone, i.email].join(' ').toLowerCase().includes(t)
}

/** A blank-free problem with the form, or '' when it can be saved. */
export function integratorProblem(i: Integrator): string {
  if (!i.company.trim()) return 'Add the SI company name'
  const e = i.email.trim()
  if (e && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(e)) return 'Check the email address'
  return ''
}
