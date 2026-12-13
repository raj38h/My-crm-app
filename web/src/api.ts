import {
  companyFromJson, contactChange, contactFromJson, dealFromJson, dealToJson, photoFromJson, quoteFromJson, quoteToJson, visitFromJson, visitToJson,
  type Company, type Contact, type Opportunity, type Photo, type Profile, type Quote, type Visit, type VisitRow,
} from './model.ts'
import type { EmailTemplate } from './email.ts'
import {
  integratorFromJson, integratorToJson, meetingFromJson, meetingToJson, type Integrator, type SiMeeting,
} from './si.ts'

const BASE = 'https://xngisheppihkqfvtarxw.supabase.co'
// Publishable (public) key, same one the Android app ships with.
const KEY = 'sb_publishable_B3ujPMyChCKQuSJ6v4dqIg_Haf-tmgv'
const STORE = 'visitplan.session'

interface Session { access_token: string; refresh_token: string; expires_at: number; email: string }

export class ApiError extends Error {}

function load(): Session | null {
  try { return JSON.parse(localStorage.getItem(STORE) || 'null') } catch { return null }
}
function save(o: any, fallbackEmail = '') {
  const s: Session = {
    access_token: o.access_token,
    refresh_token: o.refresh_token,
    expires_at: Math.floor(Date.now() / 1000) + (o.expires_in ?? 3600) - 60,
    email: o.user?.email ?? fallbackEmail,
  }
  localStorage.setItem(STORE, JSON.stringify(s))
}

export const isSignedIn = () => load() !== null
export const signedInEmail = () => load()?.email ?? ''
export const signOut = () => localStorage.removeItem(STORE)

class HttpError extends Error {
  constructor(public code: number, message: string) { super(message) }
}

async function raw(method: string, path: string, body?: unknown, token?: string, headers: Record<string, string> = {}) {
  const res = await fetch(BASE + path, {
    method,
    headers: {
      apikey: KEY,
      Authorization: `Bearer ${token ?? KEY}`,
      'Content-Type': 'application/json',
      Accept: 'application/json',
      ...headers,
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const text = await res.text()
  if (!res.ok) {
    let msg = ''
    try { const o = JSON.parse(text); msg = o.msg || o.message || o.error_description || o.error || '' } catch { /* not json */ }
    throw new HttpError(res.status, msg || `Request failed (${res.status})`)
  }
  return text ? JSON.parse(text) : null
}

let refreshing: Promise<string> | null = null

/**
 * One refresh at a time: Supabase refresh tokens are single-use, so parallel refreshes can get the
 * session revoked. Only a refresh token the server rejects signs Raj out; a network blip does not.
 */
function refresh(): Promise<string> {
  refreshing ??= (async () => {
    const s = load()
    if (!s) throw new ApiError('Please sign in again')
    try {
      const o = await raw('POST', '/auth/v1/token?grant_type=refresh_token', { refresh_token: s.refresh_token })
      save(o, s.email)
      return o.access_token as string
    } catch (e) {
      if (e instanceof HttpError && [400, 401, 403].includes(e.code)) {
        signOut()
        throw new ApiError('Session expired. Please sign in again.')
      }
      throw e
    }
  })().finally(() => { refreshing = null })
  return refreshing
}

async function token(): Promise<string> {
  const s = load()
  if (!s) throw new ApiError('Please sign in again')
  if (Date.now() / 1000 < s.expires_at) return s.access_token
  return refresh()
}

async function req(method: string, path: string, body?: unknown, headers: Record<string, string> = {}) {
  try {
    return await raw(method, path, body, await token(), headers)
  } catch (e) {
    if (!(e instanceof HttpError) || e.code !== 401) throw toApi(e)
    // Token rejected early (clock skew, revoked): refresh once and try again.
    try { return await raw(method, path, body, await refresh(), headers) } catch (e2) { throw toApi(e2) }
  }
}

const toApi = (e: unknown) => (e instanceof HttpError ? new ApiError(e.message) : e)

export async function signIn(email: string, password: string) {
  try {
    save(await raw('POST', '/auth/v1/token?grant_type=password', { email, password }), email)
  } catch (e) { throw toApi(e) }
}

export async function companies(): Promise<Company[]> {
  return (await req('GET', '/rest/v1/companies?select=*&order=sr.asc.nullslast,name.asc')).map(companyFromJson)
}

export async function contacts(): Promise<Contact[]> {
  return (await req('GET', '/rest/v1/contacts?select=id,company_id,name,designation,phone,email,department,vtiger_contact_id,created_at&order=name.asc')).map(contactFromJson)
}

export async function saveContact(c: Contact, isNew: boolean) {
  const o = { company_id: c.companyId, name: c.name.trim(), designation: c.designation.trim(), phone: c.phone.trim(), email: c.email.trim(), department: c.department.trim() }
  if (isNew) await req('POST', '/rest/v1/contacts', o)
  else await req('PATCH', `/rest/v1/contacts?id=eq.${c.id}`, o)
}

export async function deleteContact(id: string) { await req('DELETE', `/rest/v1/contacts?id=eq.${id}`) }

export async function saveCompany(c: Company, isNew: boolean) {
  const o = {
    name: c.name.trim(), customer_type: c.customerType, contact_name: c.contactName.trim(), designation: c.designation.trim(),
    consultant: c.consultant.trim(), crm_account_no: c.crmAccountNo.trim().toUpperCase() || null, industry: c.industry.trim(),
    sub_industry: c.subIndustry.trim(), cin: c.cin.trim().toUpperCase(), gstin: c.gstin.trim().toUpperCase(),
    website: c.website.trim(), ownership: c.ownership, city: c.city.trim().toUpperCase(), pincode: c.pincode.trim(), employees: c.employees,
    annual_revenue: c.annualRevenue,
    // Map location and competitor notes: Raj's own, never used by the CRM run, Raw Data or the sheets.
    lat: c.lat ?? null, lng: c.lng ?? null,
    comp_cameras: (c.compCameras ?? '').trim(), comp_telecom: (c.compTelecom ?? '').trim(), comp_access: (c.compAccess ?? '').trim(),
  }
  if (isNew) await req('POST', '/rest/v1/companies', o)
  else await req('PATCH', `/rest/v1/companies?id=eq.${c.id}`, o)
}

/** Adds a company by name (customer type New) and returns its id. */
export async function addCompany(name: string): Promise<string> {
  const rows = await req('POST', '/rest/v1/companies', { name: name.trim(), customer_type: 'New' }, { Prefer: 'return=representation' })
  return rows[0].id
}

/** Sets the website on a company just added (from a scanned business card). */
export async function setCompanyWebsite(id: string, website: string) {
  await req('PATCH', `/rest/v1/companies?id=eq.${id}`, { website: website.trim() })
}

export async function deleteCompany(id: string) { await req('DELETE', `/rest/v1/companies?id=eq.${id}`) }

export async function lastVisit(companyId: string, before: string): Promise<Visit | null> {
  const arr = await req('GET', `/rest/v1/visits?select=*&company_id=eq.${companyId}&plan_date=lt.${before}&order=plan_date.desc&limit=1`)
  return arr.length ? visitFromJson(arr[0]) : null
}

/** Supabase sends at most 1,000 rows per request, so read the visits page by page. */
const PAGE = 1000

export async function allVisits(): Promise<VisitRow[]> {
  const arr: any[] = []
  for (let from = 0; ; from += PAGE) {
    const page = await req('GET', `/rest/v1/visits?select=id,plan_date,company_id,company_name,visit_stage,contact_name,designation,status,feedback,contact_phone,department,crm_event_id,next_action,next_date,next_done,checkin_at,checkout_at&order=plan_date.asc,seq.asc,id.asc&limit=${PAGE}&offset=${from}`)
    arr.push(...page)
    if (page.length < PAGE) break
  }
  return arr.map((o: any) => ({
    date: o.plan_date, companyId: o.company_id ?? null, companyName: o.company_name ?? '', stage: o.visit_stage ?? '',
    contact: o.contact_name ?? '', designation: o.designation ?? '', status: o.status ?? '', feedback: o.feedback ?? '',
    phone: o.contact_phone ?? '', department: o.department ?? '', crmEventId: o.crm_event_id ?? '',
    id: o.id ?? '', nextAction: o.next_action ?? '', nextDate: o.next_date ?? '', nextDone: o.next_done === true,
    checkinAt: o.checkin_at ?? null, checkoutAt: o.checkout_at ?? null,
  }))
}

export async function profile(): Promise<Profile> {
  const arr = await req('GET', '/rest/v1/profile?select=*')
  const o = arr[0] ?? {}
  return { empId: o.emp_id ?? '', ownerName: o.owner_name ?? '', quarter: o.quarter ?? '', claudeUrl: o.claude_url ?? '' }
}

export async function saveProfile(p: Profile) {
  await req('POST', '/rest/v1/profile?on_conflict=user_id',
    { emp_id: p.empId.trim(), owner_name: p.ownerName.trim(), quarter: p.quarter.trim() },
    { Prefer: 'resolution=merge-duplicates,return=minimal' })
}

export async function visitsFor(date: string): Promise<Visit[]> {
  return (await req('GET', `/rest/v1/visits?select=*&plan_date=eq.${date}&order=seq.asc`)).map(visitFromJson)
}

/**
 * Saves the day's plan or report. Visits already saved are updated in place (matched by row id, else by company),
 * new ones are added, and only then are dropped ones deleted, so a lost connection never wipes the day.
 * The CRM event link is never written here, so the CRM run's links survive any save.
 * Also keeps each company's contact and the Contacts list up to date (same as the phone app).
 */
export async function savePlan(date: string, visits: Visit[]) {
  const existing: { id: string; company_id: string | null; company_name: string }[] =
    await req('GET', `/rest/v1/visits?select=id,company_id,company_name&plan_date=eq.${date}&order=seq.asc`)
  const free = [...existing]
  const take = (v: Visit) => {
    let i = v.id ? free.findIndex(e => e.id === v.id) : -1
    if (i < 0) i = free.findIndex(e => v.companyId ? e.company_id === v.companyId : !e.company_id && e.company_name.toLowerCase() === v.companyName.toLowerCase())
    return i < 0 ? null : free.splice(i, 1)[0].id
  }
  const added: object[] = []
  for (const [i, v] of visits.entries()) {
    const id = take(v)
    const row = visitToJson(v, date, i + 1)
    if (id) await req('PATCH', `/rest/v1/visits?id=eq.${id}`, row)
    else added.push(row)
  }
  if (added.length) await req('POST', '/rest/v1/visits', added)
  if (free.length) await req('DELETE', `/rest/v1/visits?id=in.(${free.map(e => e.id).join(',')})`)

  const named = visits.filter(v => v.companyId && v.contactName.trim())
  const people = named.length ? await contacts() : []
  // New people are added only where the company has no A/C ID yet (they make its Raw Data). At CRM accounts a
  // typed name may just be spelt differently from the CRM contact, so only an exact match is updated there.
  const withAc = new Set<string>(named.length
    ? (await req('GET', `/rest/v1/companies?select=id&crm_account_no=neq.&id=in.(${[...new Set(named.map(v => v.companyId))].join(',')})`)).map((o: any) => o.id)
    : [])
  for (const v of visits) {
    if (!v.companyId) continue
    // Only filled-in values: a blank visit field never wipes what the company already has.
    const co: Record<string, string> = { customer_type: v.customerType }
    if (v.contactName.trim()) co.contact_name = v.contactName.trim()
    if (v.designation.trim()) co.designation = v.designation.trim()
    if (v.consultant.trim()) co.consultant = v.consultant.trim()
    await req('PATCH', `/rest/v1/companies?id=eq.${v.companyId}`, co)
    const change = contactChange(v, people)
    if (change?.id) await req('PATCH', `/rest/v1/contacts?id=eq.${change.id}`, change.fields)
    else if (change && !withAc.has(v.companyId)) {
      await req('POST', '/rest/v1/contacts', change.fields)
      people.push({ id: '', companyId: v.companyId, name: v.contactName.trim(), designation: '', phone: '', email: '', department: '' })
    }
  }
}

export async function templates(): Promise<EmailTemplate[]> {
  return (await req('GET', '/rest/v1/email_templates?select=id,name,subject,body&order=created_at.asc'))
    .map((o: any) => ({ id: o.id, name: o.name ?? '', subject: o.subject ?? '', body: o.body ?? '' }))
}

export async function saveTemplate(t: EmailTemplate, isNew: boolean) {
  const o = { name: t.name.trim(), subject: t.subject.trim(), body: t.body }
  if (isNew) await req('POST', '/rest/v1/email_templates', o)
  else await req('PATCH', `/rest/v1/email_templates?id=eq.${t.id}`, o)
}

export async function deleteTemplate(id: string) { await req('DELETE', `/rest/v1/email_templates?id=eq.${id}`) }

// ---------------- Visit extras: check-in times, next actions, the account timeline ----------------

/** Saves the check-in or check-out time of one visit (null clears it). Not part of the plan save. */
export async function setCheck(visitId: string, field: 'checkin_at' | 'checkout_at', iso: string | null) {
  await req('PATCH', `/rest/v1/visits?id=eq.${visitId}`, { [field]: iso })
}

/** Marks a visit's next action as done (or open again). */
export async function setNextDone(visitId: string, done: boolean) {
  await req('PATCH', `/rest/v1/visits?id=eq.${visitId}`, { next_done: done })
}

/** Every visit to one company, newest first, with its day. */
export async function companyVisits(companyId: string): Promise<{ date: string; visit: Visit }[]> {
  return (await req('GET', `/rest/v1/visits?company_id=eq.${companyId}&order=plan_date.desc,seq.asc&select=*`))
    .map((o: any) => ({ date: o.plan_date as string, visit: visitFromJson(o) }))
}

// ---------------- Deals and quotes ----------------

export async function deals(companyId?: string): Promise<Opportunity[]> {
  const where = companyId ? `&company_id=eq.${companyId}` : ''
  return (await req('GET', `/rest/v1/opportunities?select=*${where}&order=created_at.desc`)).map(dealFromJson)
}

export async function saveDeal(d: Opportunity) {
  const o = { ...dealToJson(d), updated_at: new Date().toISOString() }
  if (!d.id) await req('POST', '/rest/v1/opportunities', o)
  else await req('PATCH', `/rest/v1/opportunities?id=eq.${d.id}`, o)
}

export async function deleteDeal(id: string) { await req('DELETE', `/rest/v1/opportunities?id=eq.${id}`) }

export async function quotes(companyId?: string): Promise<Quote[]> {
  const where = companyId ? `&company_id=eq.${companyId}` : ''
  return (await req('GET', `/rest/v1/quotes?select=*${where}&order=quote_date.desc,created_at.desc`)).map(quoteFromJson)
}

/** A quote typed in the app is 'manual' (the database default); edits never change where it came from. */
export async function saveQuote(q: Quote) {
  if (!q.id) await req('POST', '/rest/v1/quotes', { ...quoteToJson(q), source: 'manual', needs_review: false })
  else await req('PATCH', `/rest/v1/quotes?id=eq.${q.id}`, quoteToJson(q))
}

export async function deleteQuote(id: string) { await req('DELETE', `/rest/v1/quotes?id=eq.${id}`) }

// ---------------- System integrators (kept apart from customers; never in the CRM) ----------------

export async function integrators(): Promise<Integrator[]> {
  return (await req('GET', '/rest/v1/system_integrators?select=*&order=company.asc,contact_name.asc')).map(integratorFromJson)
}

export async function saveIntegrator(i: Integrator) {
  const o = { ...integratorToJson(i), updated_at: new Date().toISOString() }
  if (!i.id) await req('POST', '/rest/v1/system_integrators', o)
  else await req('PATCH', `/rest/v1/system_integrators?id=eq.${i.id}`, o)
}

export async function deleteIntegrator(id: string) { await req('DELETE', `/rest/v1/system_integrators?id=eq.${id}`) }

export async function siMeetings(): Promise<SiMeeting[]> {
  return (await req('GET', '/rest/v1/si_meetings?select=*&order=met_on.desc,created_at.desc')).map(meetingFromJson)
}

export async function saveSiMeeting(m: SiMeeting) {
  if (!m.id) await req('POST', '/rest/v1/si_meetings', meetingToJson(m))
  else await req('PATCH', `/rest/v1/si_meetings?id=eq.${m.id}`, meetingToJson(m))
}

export async function deleteSiMeeting(id: string) { await req('DELETE', `/rest/v1/si_meetings?id=eq.${id}`) }

// ---------------- Site photos (private Storage bucket "visit-photos") ----------------

const BUCKET = 'visit-photos'

/** The signed-in user's id: the "sub" of the access token. Photos go in a folder named after it. */
async function userId(): Promise<string> {
  const t = await token()
  const part = t.split('.')[1] ?? ''
  try {
    const json = JSON.parse(atob(part.replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(part.length / 4) * 4, '=')))
    if (json.sub) return json.sub as string
  } catch { /* ask the server below */ }
  return (await req('GET', '/auth/v1/user')).id as string
}

/** A Storage request with a file body (no JSON), retried once with a fresh token on 401. */
async function storageUpload(path: string, body: Blob) {
  const send = async (t: string) => fetch(`${BASE}/storage/v1/object/${path}`, {
    method: 'POST',
    headers: { apikey: KEY, Authorization: `Bearer ${t}`, 'Content-Type': 'image/jpeg', 'x-upsert': 'false' },
    body,
  })
  let res = await send(await token())
  if (res.status === 401) res = await send(await refresh())
  if (!res.ok) {
    let msg = ''
    try { const o = JSON.parse(await res.text()); msg = o.message || o.error || '' } catch { /* not json */ }
    throw new ApiError(msg || `Photo upload failed (${res.status})`)
  }
}

/** Photos of one visit, or of every visit to one company. */
export async function visitPhotos(by: { visitId: string } | { companyId: string }): Promise<Photo[]> {
  const where = 'visitId' in by ? `visit_id=eq.${by.visitId}` : `company_id=eq.${by.companyId}`
  return (await req('GET', `/rest/v1/visit_photos?select=*&${where}&order=created_at.asc`)).map(photoFromJson)
}

/** Uploads an already compressed JPEG (never the original file) and records it on the visit. */
export async function addVisitPhoto(visitId: string, companyId: string | null, jpeg: Blob): Promise<void> {
  const path = `${await userId()}/${visitId}/${crypto.randomUUID()}.jpg`
  await storageUpload(`${BUCKET}/${path}`, jpeg)
  await req('POST', '/rest/v1/visit_photos', { visit_id: visitId, company_id: companyId, path })
}

/** A link to view a photo for an hour. */
export async function photoUrl(path: string): Promise<string> {
  const o = await req('POST', `/storage/v1/object/sign/${BUCKET}/${path}`, { expiresIn: 3600 })
  return `${BASE}/storage/v1${o.signedURL}`
}

export async function deletePhoto(p: Photo) {
  await req('DELETE', `/storage/v1/object/${BUCKET}/${p.path}`)
  await req('DELETE', `/rest/v1/visit_photos?id=eq.${p.id}`)
}
