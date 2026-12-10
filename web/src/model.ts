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
  }
}

export function contactFromJson(o: any): Contact {
  return { id: o.id, companyId: o.company_id ?? null, name: s(o.name), designation: s(o.designation), phone: s(o.phone), email: s(o.email), department: s(o.department), crmContactId: s(o.vtiger_contact_id) }
}

export function visitFromJson(o: any): Visit {
  return {
    id: s(o.id), companyId: o.company_id ?? null, companyName: s(o.company_name), customerType: s(o.customer_type) || 'Existing',
    visitStage: s(o.visit_stage), meetingTime: s(o.meeting_time), contactName: s(o.contact_name), designation: s(o.designation),
    consultant: s(o.consultant), status: s(o.status), feedback: s(o.feedback), nextAction: s(o.next_action),
    nextDate: s(o.next_date), contactPhone: s(o.contact_phone), contactEmail: s(o.contact_email),
    department: s(o.department), crmEventId: s(o.crm_event_id),
  }
}

export function visitToJson(v: Visit, planDate: string, seq: number) {
  return {
    plan_date: planDate, seq, company_id: v.companyId, company_name: v.companyName, customer_type: v.customerType,
    visit_stage: v.visitStage, meeting_time: v.meetingTime, contact_name: v.contactName, designation: v.designation,
    consultant: v.consultant, status: v.status, feedback: v.feedback, next_action: v.nextAction, next_date: v.nextDate,
    contact_phone: v.contactPhone, contact_email: v.contactEmail, department: v.department,
    // crm_event_id is never sent: only the CRM run sets it, so a save from an old copy can't wipe it.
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

/**
 * What only the rep can give before a Raw Data record can be created: the contact's company email, mobile and title.
 * Company details (rawDataLookup) don't block: the CRM run fills them from the app, the key account sheet or the web.
 */
export function rawDataMissing(_c: Company, contacts: Contact[]): string[] {
  const out: string[] = []
  const p = contacts.find(x => x.email.trim() && !emailProblem(x.email))
  if (!p) out.push('contact with company email')
  else {
    if (!p.phone.trim()) out.push('contact mobile')
    if (!p.designation.trim()) out.push('contact title')
  }
  return out
}

/** Company details the CRM needs that are not in the app yet. Claude looks them up when it files the Raw Data. */
export function rawDataLookup(c: Company): string[] {
  const out: string[] = []
  if (!c.cin.trim() && !c.gstin.trim()) out.push('CIN or GST')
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
