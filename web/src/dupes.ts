import type { Company, Contact } from './model.ts'

/** Duplicate checks for contacts and companies. Same rules as Dupes.kt. They only warn: nothing is merged. */

/** Digits only, last 10 (Indian numbers), so +91 98220 12345 and 098220-12345 match. */
export const normPhone = (s: string) => s.replace(/\D/g, '').slice(-10)

const normEmail = (s: string) => s.trim().toLowerCase()

/** Lowercase, no Mr/Ms/Mrs/Dr and no dots, single spaces. */
export function normPersonName(s: string): string {
  return s.toLowerCase().replace(/\./g, ' ').replace(/\s+/g, ' ').trim().replace(/^(mr|ms|mrs|dr)\s+/, '').trim()
}

export type DupeReason = 'phone' | 'email' | 'name'
export interface Duplicate { contact: Contact; reasons: DupeReason[] }

/** Other contacts with the same phone, email, or name at the same company. */
export function findDuplicateContacts(c: Contact, contacts: Contact[], _companies: Company[] = []): Duplicate[] {
  const phone = normPhone(c.phone)
  const email = normEmail(c.email)
  const name = normPersonName(c.name)
  const out: Duplicate[] = []
  for (const o of contacts) {
    if (c.id && o.id === c.id) continue
    const reasons: DupeReason[] = []
    const op = normPhone(o.phone)
    if (phone.length >= 8 && op.length >= 8 && phone === op) reasons.push('phone')
    if (email && email === normEmail(o.email)) reasons.push('email')
    if (name && c.companyId && o.companyId === c.companyId && name === normPersonName(o.name)) reasons.push('name')
    if (reasons.length) out.push({ contact: o, reasons })
  }
  return out
}

const COMPANY_NOISE = new Set(['pvt', 'private', 'ltd', 'limited', 'llp', 'inc', 'co', 'company', 'corp', 'corporation', 'india', 'the', 'group', 'i'])

/** A company name without case, punctuation and words like Pvt Ltd, so "Acme (I) Pvt. Ltd." ~ "ACME". */
export function normCompanyName(s: string): string {
  return s.toLowerCase().replace(/&/g, ' and ').replace(/[^a-z0-9\s]/g, ' ').split(/\s+/)
    .filter(w => w && !COMPANY_NOISE.has(w)).join(' ')
}

/** Edit distance (insert, delete, change one letter). */
export function levenshtein(a: string, b: string): number {
  let prev = Array.from({ length: b.length + 1 }, (_, j) => j)
  for (let i = 1; i <= a.length; i++) {
    const cur = [i]
    for (let j = 1; j <= b.length; j++) cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1))
    prev = cur
  }
  return prev[b.length]
}

/** Two company names that probably mean the same company. */
export function sameCompany(a: string, b: string): boolean {
  const x = normCompanyName(a), y = normCompanyName(b)
  if (!x || !y) return false
  if (x === y) return true
  const [short, long] = x.length <= y.length ? [x, y] : [y, x]
  if (short.length >= 4 && long.includes(short)) return true
  return x.length >= 6 && y.length >= 6 && levenshtein(x, y) <= 2
}

/** Companies in the app whose name looks like this one ("Looks like: …"). */
export function similarCompanies(name: string, companies: Company[], excludeId?: string): Company[] {
  if (!name.trim()) return []
  return companies.filter(c => c.id !== excludeId && sameCompany(name, c.name))
}
