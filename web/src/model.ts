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
    rawDataSentAt: o.raw_data_sent_at ? todayIso(new Date(o.raw_data_sent_at)) : '',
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
