import { NOT_HELD, dmyLong, dmyShort, type Company, type Profile, type VisitRow } from './model.ts'
import { num, txt, type XCell, type XSheet } from './xlsx.ts'

const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December']

function visitsByCompany(visits: VisitRow[]): Map<string, VisitRow[]> {
  const m = new Map<string, VisitRow[]>()
  for (const v of visits) {
    if (NOT_HELD.has(v.status)) continue
    const k = v.companyId ?? 'name:' + v.companyName.toLowerCase()
    if (!m.has(k)) m.set(k, [])
    m.get(k)!.push(v)
  }
  for (const [k, list] of m) {
    const sorted = [...list].sort((a, b) => a.date.localeCompare(b.date))
    m.set(k, sorted.filter((v, i) => i === 0 || v.date !== sorted[i - 1].date))
  }
  return m
}

/** The key account ("vertical") sheet, same columns as Raj's quarter sheet. */
export function verticalSheet(profile: Profile, companies: Company[], visits: VisitRow[]): XSheet {
  const q = profile.quarter || 'Quarter'
  const rows: XCell[][] = []
  rows.push([
    'SR.NO', 'Emp ID', 'OWNER', q, 'A/C ID', 'CUST TYPE (Existing/New)',
    'Company Name As Per Account Identification Number', 'INDUSTRY', 'SUB-INDUSTRY',
    'Annual Revenue (INR) Only Digit Form', 'Employees Count', 'Account Identification Number - CIN', 'GSTIN',
    'MONTH PLAN', 'FIRST MEETING DATE', 'ACTION/STATUS', 'SECOND MEETING DATE', 'ACTION/STATUS',
    'THIRD MEETING DATE', 'ACTION/STATUS',
  ].map(h => txt(h, 1)))
  const byCo = visitsByCompany(visits)
  const sorted = [...companies].sort((a, b) =>
    (a.sr ?? Number.MAX_SAFE_INTEGER) - (b.sr ?? Number.MAX_SAFE_INTEGER) || a.name.toLowerCase().localeCompare(b.name.toLowerCase()))
  sorted.forEach((c, i) => {
    const v = byCo.get(c.id) ?? []
    const d = (k: number) => (v[k] ? dmyLong(v[k].date) : '')
    const st = (k: number) => {
      const r = v[k]
      if (!r) return ''
      return [r.stage, [r.contact, r.designation].filter(Boolean).join(', '), r.feedback].filter(Boolean).join(' - ')
    }
    const month = c.monthPlan || (v[0] ? MONTHS[Number(v[0].date.slice(5, 7)) - 1] : '')
    rows.push([
      num(i + 1), txt(profile.empId), txt(profile.ownerName), txt(q), txt(c.crmAccountNo),
      txt(c.customerType), txt(c.name), txt(c.industry), txt(c.subIndustry),
      num(c.annualRevenue), num(c.employees), txt(c.cin), txt(c.gstin),
      txt(month), txt(d(0)), txt(st(0)), txt(d(1)), txt(st(1)), txt(d(2)), txt(st(2)),
    ])
  })
  return { name: q, widths: [7, 8, 20, 15, 12, 14, 40, 16, 40, 18, 12, 24, 18, 12, 14, 24, 14, 24, 14, 24], rows }
}

/** The visit tracker: one row per visited account, up to three visits with contact & designation. */
export function trackerSheet(companies: Company[], visits: VisitRow[]): XSheet {
  const rows: XCell[][] = []
  rows.push([
    txt('', 1), txt('', 1), txt('', 1),
    txt('Visit 1 – Date of Visit (0-15 Days)', 1), txt('Visit 2 (15-30 days)– Date of Visit', 1),
    txt('Visit 3 (30-45 Days)– Date of Visit', 1), txt('Lead Status (If Received)', 1), txt('Lead Status (If Not Received)', 1),
  ])
  rows.push([
    txt('Sr No', 1), txt('Account ID', 1), txt('Customer Name', 1),
    txt('Contact Status – Name, Department, Designation & Contact No', 1), txt('Contact Status – Name, Department, Designation & Contact No', 1),
    txt('Contact Status – Name, Department, Designation & Contact No', 1),
    txt('Opportunity ID To be updated after the 3rd visit, if opp received', 1), txt('Reason', 1),
  ])
  const byId = new Map(companies.map(c => [c.id, c]))
  const groups = [...visitsByCompany(visits).values()].sort((a, b) => a[0].date.localeCompare(b[0].date))
  groups.forEach((v, i) => {
    const co = v[0].companyId ? byId.get(v[0].companyId) : undefined
    const cell = (k: number) => {
      const r = v[k]
      if (!r) return txt('')
      const who = [r.contact, r.department, r.designation, r.phone].filter(Boolean).join(' – ')
      return txt([dmyShort(r.date), who].filter(Boolean).join('\n'), 2)
    }
    rows.push([num(i + 1), txt(co?.crmAccountNo ?? ''), txt(co?.name ?? v[0].companyName), cell(0), cell(1), cell(2), txt(''), txt('')])
  })
  return { name: 'Visit Tracker', widths: [7, 12, 36, 30, 30, 30, 26, 26], rows }
}
