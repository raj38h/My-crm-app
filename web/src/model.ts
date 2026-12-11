export interface Company {
  id: string
  name: string
  customerType: string
  contactName: string
  designation: string
  consultant: string
  crmAccountNo: string
  industry: string
  subIndustry: string
  annualRevenue: number | null
  employees: number | null
  cin: string
  gstin: string
  monthPlan: string
  sr: number | null
  website: string
  ownership: string
  city: string
  pincode: string
  rawDataStatus: string
  rawDataNo: string
  /** Day the Raw Data was filed (yyyy-mm-dd, local); filled by the database when the status becomes Sent. */
  rawDataSentAt?: string
  /** Where the company is (for the map); null when not set. */
  lat?: number | null
  lng?: number | null
  /** What the account uses today from competitors (free text). Never in the CRM, exports or Raw Data. */
  compCameras?: string
  compTelecom?: string
  compAccess?: string
}

export interface Contact {
  id: string
  companyId: string | null
  name: string
  designation: string
  phone: string
  email: string
  department: string
  /** Vtiger contact id; 'raw:<no>' once its Raw Data is sent; blank = not in the CRM yet. */
  crmContactId?: string
  /** Day the contact was added to the app (yyyy-mm-dd, local time); '' when unknown. */
  createdAt?: string
}

export interface Visit {
  /** Database row id; '' for a visit not saved yet. */
  id?: string
  companyId: string | null
  companyName: string
  customerType: string
  visitStage: string
  meetingTime: string
  contactName: string
  designation: string
  consultant: string
  status: string
  feedback: string
  nextAction: string
  nextDate: string
  contactPhone: string
  contactEmail: string
  department: string
  /** Set when the visit is in the CRM as an Event. */
  crmEventId: string
  /** When Raj tapped Check in / Check out (ISO time). Saved on their own (setCheck), never with the plan. */
  checkinAt?: string | null
  checkoutAt?: string | null
  /** The next action is done. Saved on its own (setNextDone), never with the plan. */
  nextDone?: boolean
}

export interface Profile { empId: string; ownerName: string; quarter: string; claudeUrl?: string }

export interface VisitRow {
  date: string // yyyy-mm-dd
  companyId: string | null
  companyName: string
  stage: string
  contact: string
  designation: string
  status: string
  feedback: string
  phone: string
  department: string
  crmEventId?: string
  // Read for the timeline, next actions and search; the sheets and the CRM to-dos don't use them.
  id?: string
  nextAction?: string
  nextDate?: string
  nextDone?: boolean
  checkinAt?: string | null
  checkoutAt?: string | null
}

/** Same options, same order, as "Activity Types" on CRM Events, so each visit maps 1:1. */
export const VISIT_STAGES = [
  'SEGMENT PRESENTATION/CUST. REQ.',
  'MATRIX ADVANTAGE PRESENTATION',
  'FOLLOWUP',
  'SALES PRESENTATION',
  'POC WITH END CUSTOMER',
  'SOLUTION PRESENTATION',
  'PRODUCT DEMONSTRATION',
  'TECHNICAL PRESENTATION',
]
/** Same as the CRM Event "Status" options used for visits. */
export const VISIT_STATUSES = ['Held', 'Not Held', 'Rescheduled', 'Cancelled']
/** Older reports said "Visited" / "Not Visited". */
export const crmStatus = (s: string) => (s === '' || s === 'Visited' ? 'Held' : s === 'Not Visited' ? 'Not Held' : s)
/** Visits with these statuses did not happen, so they stay out of the sheets. */
export const NOT_HELD = new Set(['Not Held', 'Not Visited', 'Rescheduled', 'Cancelled'])

export function emptyCompany(): Company {
  return {
    id: '', name: '', customerType: 'New', contactName: '', designation: '', consultant: '', crmAccountNo: '',
    industry: '', subIndustry: '', annualRevenue: null, employees: null, cin: '', gstin: '', monthPlan: '', sr: null,
    website: '', ownership: '', city: '', pincode: '', rawDataStatus: '', rawDataNo: '',
    lat: null, lng: null, compCameras: '', compTelecom: '', compAccess: '',
  }
}

export function visitFromCompany(c: Company): Visit {
  return {
    companyId: c.id, companyName: c.name, customerType: c.customerType || 'Existing', visitStage: '', meetingTime: '',
    contactName: c.contactName, designation: c.designation, consultant: c.consultant,
    status: '', feedback: '', nextAction: '', nextDate: '', contactPhone: '', contactEmail: '', department: '', crmEventId: '',
  }
}

const s = (v: unknown) => (v === null || v === undefined ? '' : String(v))
const n = (v: unknown) => (v === null || v === undefined || v === '' ? null : Number(v))

export function companyFromJson(o: any): Company {
  return {
    id: o.id, name: s(o.name), customerType: s(o.customer_type) || 'Existing', contactName: s(o.contact_name),
    designation: s(o.designation), consultant: s(o.consultant), crmAccountNo: s(o.crm_account_no), industry: s(o.industry),
    subIndustry: s(o.sub_industry), annualRevenue: n(o.annual_revenue), employees: n(o.employees), cin: s(o.cin),
    gstin: s(o.gstin), monthPlan: s(o.month_plan), sr: n(o.sr), website: s(o.website), ownership: s(o.ownership),
    city: s(o.city), pincode: s(o.pincode), rawDataStatus: s(o.raw_data_status), rawDataNo: s(o.raw_data_no),
    rawDataSentAt: o.raw_data_sent_at ? todayIso(new Date(o.raw_data_sent_at)) : '',
    lat: n(o.lat), lng: n(o.lng), compCameras: s(o.comp_cameras), compTelecom: s(o.comp_telecom), compAccess: s(o.comp_access),
  }
}

export function contactFromJson(o: any): Contact {
  return { id: o.id, companyId: o.company_id ?? null, name: s(o.name), designation: s(o.designation), phone: s(o.phone), email: s(o.email), department: s(o.department), crmContactId: s(o.vtiger_contact_id), createdAt: o.created_at ? todayIso(new Date(o.created_at)) : '' }
}

export function visitFromJson(o: any): Visit {
  return {
    id: s(o.id), companyId: o.company_id ?? null, companyName: s(o.company_name), customerType: s(o.customer_type) || 'Existing',
    visitStage: s(o.visit_stage), meetingTime: s(o.meeting_time), contactName: s(o.contact_name), designation: s(o.designation),
    consultant: s(o.consultant), status: s(o.status), feedback: s(o.feedback), nextAction: s(o.next_action),
    nextDate: s(o.next_date), contactPhone: s(o.contact_phone), contactEmail: s(o.contact_email),
    department: s(o.department), crmEventId: s(o.crm_event_id),
    checkinAt: o.checkin_at ?? null, checkoutAt: o.checkout_at ?? null, nextDone: o.next_done === true,
  }
}

export function visitToJson(v: Visit, planDate: string, seq: number) {
  return {
    plan_date: planDate, seq, company_id: v.companyId, company_name: v.companyName, customer_type: v.customerType,
    visit_stage: v.visitStage, meeting_time: v.meetingTime, contact_name: v.contactName, designation: v.designation,
    consultant: v.consultant, status: v.status, feedback: v.feedback, next_action: v.nextAction, next_date: v.nextDate,
    contact_phone: v.contactPhone, contact_email: v.contactEmail, department: v.department,
    // crm_event_id is never sent: only the CRM run sets it, so a save from an old copy can't wipe it.
    // checkin_at, checkout_at and next_done aren't sent either: they are saved on their own, so a plan save can't wipe them.
  }
}

/** yyyy-mm-dd -> dd-MM-yy */
export function dmyShort(iso: string) {
  const [y, m, d] = iso.split('-')
  return `${d}-${m}-${y.slice(2)}`
}
export function dmyLong(iso: string) {
  const [y, m, d] = iso.split('-')
  return `${d}-${m}-${y}`
}
export function todayIso(d = new Date()) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** Shown on chips: "Department · Name · Designation". */
export const contactLabel = (c: Contact) => [c.department, c.name, c.designation].filter(Boolean).join(' · ')

export const OWNERSHIP_TYPES = ['PRIVATE', 'PUBLIC', 'GOVERNMENT', 'OTHER']

/** Contact "Title" options, same list and order as Vtiger's Contacts form. */
export const CONTACT_TITLES = [
  'CEO', 'SUPPORT MANAGER', 'SALES REPRESENTATIVE', 'SUPPORT AGENT', 'ADMIN MANAGER', 'AREA MANAGER',
  'ASSISTANT GENERAL MANAGER', 'ASST. MANAGER', 'ASST. VICE PRESIDENT', 'BUSINESS DEVELOPMENT MANAGER',
  'CHAIRMAN', 'CHIEF EXECUTIVE', 'CHIEF M.D', 'CO-ORDINATOR', 'CONSULTANT', 'DY. GENERAL MANAGER',
  'DY. MANAGER', 'ENGINEER/EXECUTIVE', 'EXEC. DIRECTOR', 'GENERAL MANAGER', 'HOD', 'HR MANAGER', 'IT HEAD',
  'JT. SECRETARY', 'MANAGER', 'MANAGING DIRECTOR', 'MKTG. ENGINEER', 'OFFICE ASST.', 'OTHERS',
  'OWNER/PROPRIETOR', 'PRESIDENT', 'PRINCIPAL/DEAN', 'PROFESSOR', 'PURCHASE MANAGER', 'PURCHASE OFFICER',
  'REAL ESTATE MANAGER', 'SALES DIRECTOR', 'SCIENTIST', 'SECRETARY', 'SR. ENGINEER', 'SR. EXECUTIVE',
  'SR. MANAGER', 'SR. VICE PRESIDENT', 'STORE MANAGER', 'VICE PRESIDENT', 'Director', 'Sales Manager',
  'VICE MANAGER', 'VICE DIRECTOR',
]

/** Contact "Department" options, same list and order as Vtiger's Contacts form. */
export const CONTACT_DEPARTMENTS = [
  'PURCHASE', 'PRODUCTION', 'PROCUREMENT', 'WORKS / SITE', 'RESEARCH & DEVELOPMENT', 'DESIGN', 'MAINTENANCE',
  'PLANNING', 'SALES & MARKETING', 'ADMIN', 'IT', 'QUALITY CONTROL', 'MECHANICAL', 'ELECTRICAL', 'EXPORTS',
  'HR', 'TECHNICAL', 'FINANCE', 'ACCOUNTS', 'MATERIAL', 'PROJECTS', 'OUTSOURCING', 'OPERATIONS', 'SERVICE',
  'BUSINESS DEVELOPMENT', 'WELDING', 'BUSINESS SUPPORT', 'OTHERS',
]

/** The Vtiger option that matches a saved value (any case), or null when the value is not on the list. */
export const matchOption = (options: string[], value: string): string | null =>
  options.find(o => o.toLowerCase() === value.trim().toLowerCase()) ?? null

const PUBLIC_MAIL = new Set([
  'gmail.com', 'googlemail.com', 'yahoo.com', 'yahoo.co.in', 'yahoo.in', 'hotmail.com', 'outlook.com',
  'live.com', 'msn.com', 'rediffmail.com', 'rediff.com', 'icloud.com', 'me.com', 'aol.com',
  'protonmail.com', 'proton.me', 'zoho.com', 'ymail.com', 'mail.com', 'gmx.com', 'yandex.com',
])

/** Problem with a contact email for CRM Raw Data, or null when it is fine (blank is allowed). */
export function emailProblem(email: string): string | null {
  const e = email.trim().toLowerCase()
  if (!e) return null
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(e)) return 'Not a valid email'
  if (PUBLIC_MAIL.has(e.split('@')[1])) return 'Use the company email, not a personal one'
  return null
}

/** What is still missing before a Raw Data record can be created in the CRM (the CRM's required fields). */
export function rawDataMissing(c: Company, contacts: Contact[]): string[] {
  const p = contacts.find(x => x.email.trim() && !emailProblem(x.email))
  return [...(c.cin.trim() || c.gstin.trim() ? [] : ['CIN or GST']), ...contactMissing(p), ...companyMissing(c)]
}

/** The same, for one contact's Raw Data: that person's details and the company's. */
export function rawDataMissingFor(c: Company, p: Contact): string[] {
  return [...(c.cin.trim() || c.gstin.trim() ? [] : ['CIN or GST']), ...contactMissing(p.email.trim() && !emailProblem(p.email) ? p : undefined), ...companyMissing(c)]
}

function contactMissing(p: Contact | undefined): string[] {
  if (!p) return ['contact with company email']
  const out: string[] = []
  if (!p.phone.trim()) out.push('contact mobile')
  if (!p.designation.trim()) out.push('contact title')
  return out
}

function companyMissing(c: Company): string[] {
  const out: string[] = []
  if (!c.industry.trim()) out.push('industry')
  if (!c.subIndustry.trim()) out.push('sub-industry')
  if (!c.ownership.trim()) out.push('ownership')
  if (!c.annualRevenue || c.annualRevenue <= 0) out.push('annual revenue')
  if (!c.employees || c.employees <= 0) out.push('number of employees')
  if (!c.website.trim()) out.push('website')
  if (!c.city.trim()) out.push('city')
  if (!c.pincode.trim()) out.push('PIN code')
  return out
}

/**
 * The day the Assistant started. Visits before it with no report status are taken to be in the CRM
 * already (events were made by hand then), so they never turn into "Create CRM event" to-dos.
 */
export const ASSISTANT_START = '2026-12-10'

/** Where a company stands for the CRM: '' when it has an account. */
export function rawDataState(c: Company, contacts: Contact[]): string {
  if (c.crmAccountNo.trim()) return ''
  if (c.rawDataStatus.toLowerCase() === 'sent') return 'Awaiting approval'
  return contacts.length ? 'Raw Data pending' : 'No A/C ID'
}

export const COMPANY_FILTERS = ['All', 'Raw Data pending', 'Awaiting approval', 'No A/C ID']

/** Raw Data approval takes 1-3 days, so anything waiting longer than this is late. */
export const RAW_DATA_LATE_DAYS = 3

/** A contact whose Raw Data still has to be created: their company has no A/C ID and nothing was filed yet. */
export function needsRawData(p: Contact, c: Company | undefined): c is Company {
  return !!c && !c.crmAccountNo.trim() && !p.crmContactId && c.rawDataStatus.toLowerCase() !== 'sent'
}

/** Whole days from one yyyy-mm-dd to another; null when the first is unknown. */
export function daysSince(from: string | undefined, today: string): number | null {
  if (!from) return null
  const t = (iso: string) => { const [y, m, d] = iso.split('-').map(Number); return Date.UTC(y, m - 1, d) }
  return Math.max(0, Math.round((t(today) - t(from)) / 86_400_000))
}

export const daysText = (n: number) => `${n} day${n === 1 ? '' : 's'}`

/** Contacts waiting for Raw Data, newest first, with how long each has waited. */
export function rawDataQueue(companies: Company[], contacts: Contact[], today: string) {
  const byId = new Map(companies.map(c => [c.id, c]))
  return contacts.flatMap(p => {
    const c = p.companyId ? byId.get(p.companyId) : undefined
    if (!needsRawData(p, c)) return []
    const days = daysSince(p.createdAt, today)
    return [{ contact: p, company: c, days, late: days !== null && days > RAW_DATA_LATE_DAYS, missing: rawDataMissingFor(c, p) }]
  }).sort((a, b) => (b.contact.createdAt ?? '').localeCompare(a.contact.createdAt ?? '') || a.company.name.localeCompare(b.company.name))
}

/** The contact to add or update from a visit: its person, with the details typed on the plan or report. */
export function contactChange(v: Visit, people: Contact[]): { id: string; fields: Record<string, string> } | null {
  const name = v.contactName.trim()
  if (!v.companyId || !name) return null
  const fields: Record<string, string> = {}
  const set = (k: string, val: string) => { if (val.trim()) fields[k] = val.trim() }
  set('designation', v.designation)
  set('phone', v.contactPhone)
  if (!emailProblem(v.contactEmail)) set('email', v.contactEmail)
  set('department', v.department)
  const p = people.find(x => x.companyId === v.companyId && x.name.trim().toLowerCase() === name.toLowerCase())
  if (!p) return { id: '', fields: { company_id: v.companyId, name, ...fields } }
  const cur: Record<string, string> = { designation: p.designation, phone: p.phone, email: p.email, department: p.department }
  for (const k of Object.keys(fields)) if (fields[k] === cur[k]) delete fields[k]
  return Object.keys(fields).length && p.id ? { id: p.id, fields } : null
}

/** Contacts with no company: Raw Data can't be filed for them until a company is picked. */
export const contactsWithoutCompany = (contacts: Contact[], companies: Company[]) =>
  contacts.filter(p => !p.companyId || !companies.some(c => c.id === p.companyId))

/** The company in the app with this name (any case, extra spaces ignored), if there is one. */
export const companyByName = (companies: Company[], name: string): Company | undefined => {
  const n = name.trim().replace(/\s+/g, ' ').toLowerCase()
  return n ? companies.find(c => c.name.trim().replace(/\s+/g, ' ').toLowerCase() === n) : undefined
}

/** One contact picked from the phone: what the phone gave for it. */
export interface PhoneContact { name: string; phones: string[]; emails: string[]; company: string; title: string }

/** A phone number as the app keeps it: digits, with a leading + kept. */
export const cleanPhone = (s: string) => s.trim().replace(/(?!^\+)[^\d]/g, '')

/**
 * Fills a contact form from a phone contact. Empty fields only, so nothing typed is lost.
 * A personal email (gmail etc.) is left out, since Raw Data needs the company email.
 * The phone's company is matched to one in the app; otherwise it is offered as a new company.
 */
export function fillFromPhone(c: Contact, p: PhoneContact, companies: Company[]): { contact: Contact; newCompany: string } {
  const out = { ...c }
  if (!out.name.trim() && p.name.trim()) out.name = p.name.trim()
  const phone = p.phones.map(cleanPhone).find(Boolean)
  if (!out.phone.trim() && phone) out.phone = phone
  const email = p.emails.map(e => e.trim()).find(e => e && !emailProblem(e))
  if (!out.email.trim() && email) out.email = email
  const title = matchOption(CONTACT_TITLES, p.title)
  if (!out.designation.trim() && title) out.designation = title
  let newCompany = ''
  if (!out.companyId && p.company.trim()) {
    const co = companyByName(companies, p.company)
    if (co) out.companyId = co.id
    else newCompany = p.company.trim()
  }
  return { contact: out, newCompany }
}

/** Competitor notes on a company, as "Cameras: X · Telecom: Y"; '' when none. */
export function competitorText(c: Company): string {
  return [['Cameras', c.compCameras], ['Telecom', c.compTelecom], ['Access control', c.compAccess]]
    .filter(([, v]) => v?.trim()).map(([k, v]) => `${k}: ${v!.trim()}`).join(' · ')
}

export const hasCompetitorInfo = (c: Company) => competitorText(c) !== ''

/** The WhatsApp thank-you after a visit. Always editable before it opens. */
export function thankYouText(firstName: string, company: string, ownerName: string): string {
  const hi = firstName.trim() ? `Hi ${firstName.trim()},` : 'Hi,'
  const at = company.trim() ? ` at ${company.trim()}` : ''
  const out = `${hi} thank you for your time today. It was good to meet you${at}. I'll stay in touch on the next steps.`
  return ownerName.trim() ? `${out}\n\nRegards,\n${ownerName.trim()}` : out
}

/** A phone number for wa.me: digits, with 91 in front of a 10-digit Indian number; '' when too short. */
export function waNumber(phone: string): string {
  const d = phone.replace(/\D/g, '')
  if (d.length < 10) return ''
  if (d.length === 10) return '91' + d
  if (d.length === 11 && d.startsWith('0')) return '91' + d.slice(1)
  return d
}

/** "Mr. Ravi Kumar" -> "Ravi" */
export const firstName = (name: string) => name.trim().replace(/^(mr|ms|mrs|dr)\.?\s+/i, '').split(/\s+/)[0] ?? ''

export interface NextAction<V> { visit: V; overdue: boolean }

/** Promises still open (next action typed, not done), soonest first, undated last. */
export function openNextActions<V extends { nextAction?: string; nextDate?: string; nextDone?: boolean }>(visits: V[], today: string): NextAction<V>[] {
  return visits.filter(v => (v.nextAction ?? '').trim() && !v.nextDone)
    .map(v => ({ visit: v, overdue: !!v.nextDate && v.nextDate < today }))
    .sort((a, b) => {
      const x = a.visit.nextDate ?? '', y = b.visit.nextDate ?? ''
      return x && y ? x.localeCompare(y) : x ? -1 : y ? 1 : 0
    })
}

// ---------------- Deals and quotes (Raj's own tracking; never in the CRM) ----------------

export const DEAL_CATEGORIES = ['Cameras', 'Telecom', 'Access control', 'Other']
export const DEAL_STAGES = ['Interested', 'Demo', 'Quote', 'Won', 'Lost']
export const QUOTE_STATUSES = ['Sent', 'Revised', 'Won', 'Lost']
const CLOSED = new Set(['Won', 'Lost'])

export interface Opportunity {
  id: string; companyId: string; category: string; product: string; value: number | null
  stage: string; expectedClose: string; notes: string
}

export interface Quote {
  id: string; companyId: string | null; companyName: string; opportunityId: string | null
  quoteDate: string; quoteNo: string; products: string; value: number | null; status: string
  followUp: string; notes: string; source: string; needsReview: boolean
}

export const emptyDeal = (companyId: string): Opportunity =>
  ({ id: '', companyId, category: '', product: '', value: null, stage: 'Interested', expectedClose: '', notes: '' })

export const emptyQuote = (companyId: string | null, today: string): Quote => ({
  id: '', companyId, companyName: '', opportunityId: null, quoteDate: today, quoteNo: '', products: '', value: null,
  status: 'Sent', followUp: '', notes: '', source: 'manual', needsReview: false,
})

export function dealFromJson(o: any): Opportunity {
  return {
    id: o.id, companyId: o.company_id, category: s(o.category), product: s(o.product), value: n(o.value),
    stage: s(o.stage) || 'Interested', expectedClose: s(o.expected_close), notes: s(o.notes),
  }
}

export function dealToJson(d: Opportunity) {
  return {
    company_id: d.companyId, category: d.category, product: d.product.trim(), value: d.value, stage: d.stage,
    expected_close: d.expectedClose || null, notes: d.notes.trim(),
  }
}

export function quoteFromJson(o: any): Quote {
  return {
    id: o.id, companyId: o.company_id ?? null, companyName: s(o.company_name), opportunityId: o.opportunity_id ?? null,
    quoteDate: s(o.quote_date), quoteNo: s(o.quote_no), products: s(o.products), value: n(o.value), status: s(o.status) || 'Sent',
    followUp: s(o.follow_up), notes: s(o.notes), source: s(o.source) || 'manual', needsReview: o.needs_review === true,
  }
}

/** What the app writes for a quote. source/source_key are left alone on edits, so a mail-added quote stays matched. */
export function quoteToJson(q: Quote) {
  return {
    company_id: q.companyId, company_name: q.companyName.trim(), opportunity_id: q.opportunityId, quote_date: q.quoteDate,
    quote_no: q.quoteNo.trim(), products: q.products.trim(), value: q.value, status: q.status, follow_up: q.followUp || null,
    notes: q.notes.trim(), needs_review: q.needsReview,
  }
}

export const isOpenDeal = (d: Opportunity) => !CLOSED.has(d.stage)

/** Total value of deals still open (not Won or Lost). */
export const openDealsValue = (deals: Opportunity[]) => deals.filter(isOpenDeal).reduce((t, d) => t + (d.value ?? 0), 0)

/** A sent quote whose follow-up day has come. */
export const followUpDue = (q: Quote, today: string) => !!q.followUp && q.followUp <= today && (q.status === 'Sent' || q.status === 'Revised')

/** ₹ amount in Indian grouping: 1250000 -> "₹12,50,000". */
export const rupees = (v: number | null) => (v === null ? '' : '₹' + Math.round(v).toLocaleString('en-IN'))

export interface Photo { id: string; visitId: string; companyId: string | null; path: string; createdAt: string }

export const photoFromJson = (o: any): Photo =>
  ({ id: o.id, visitId: o.visit_id, companyId: o.company_id ?? null, path: s(o.path), createdAt: s(o.created_at) })

/** "10:42" from an ISO time, in this device's time zone. */
export function clockTime(iso: string | null | undefined): string {
  if (!iso) return ''
  const d = new Date(iso)
  return Number.isNaN(d.getTime()) ? '' : `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}
