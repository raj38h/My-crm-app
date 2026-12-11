import type { Company, Contact, Opportunity, Quote, VisitRow } from './model.ts'

/** Search over everything loaded in the app. Same rules as Search.kt. */

export interface SearchData { companies: Company[]; contacts: Contact[]; visits: VisitRow[]; opportunities: Opportunity[]; quotes: Quote[] }

export interface SearchResults { companies: Company[]; contacts: Contact[]; visits: VisitRow[]; opportunities: Opportunity[]; quotes: Quote[] }

export const SEARCH_LIMIT = 50

/** True when every word of the query is somewhere in the fields (any case). */
function hits(words: string[], fields: (string | null | undefined)[]): boolean {
  const text = fields.filter(Boolean).join(' \u0001 ').toLowerCase()
  return words.every(w => text.includes(w))
}

/** Records where every word of the query matches: at most 50 per group, visits newest first. */
export function searchAll(q: string, d: SearchData): SearchResults {
  const words = q.toLowerCase().split(/\s+/).filter(Boolean)
  if (!words.length) return { companies: [], contacts: [], visits: [], opportunities: [], quotes: [] }
  const take = <T>(list: T[], fields: (x: T) => (string | null | undefined)[]) =>
    list.filter(x => hits(words, fields(x))).slice(0, SEARCH_LIMIT)
  return {
    companies: take(d.companies, c => [c.name, c.city, c.compCameras, c.compTelecom, c.compAccess, c.crmAccountNo]),
    contacts: take(d.contacts, c => [c.name, c.phone, c.email, c.designation, c.department]),
    visits: take([...d.visits].sort((a, b) => b.date.localeCompare(a.date)), v => [v.companyName, v.contact, v.stage, v.feedback, v.nextAction]),
    opportunities: take(d.opportunities, o => [o.product, o.notes, o.category]),
    quotes: take(d.quotes, x => [x.quoteNo, x.products, x.notes, x.companyName]),
  }
}
