import { fillFromPhone, type Company, type Contact } from './model.ts'

/** Business card reading: turns the text read from a card photo into contact fields. Same rules as Card.kt. */

export interface CardFields { name: string; phones: string[]; emails: string[]; title: string; company: string; website: string }

/**
 * Words on a card -> the Vtiger Title. Checked in this order, so the more specific one wins
 * ("Senior Manager" is SR. MANAGER, not MANAGER). Matched on the line in lowercase with punctuation as spaces.
 */
const TITLE_RULES: [RegExp, string][] = [
  [/\bmanaging director\b/, 'MANAGING DIRECTOR'],
  [/\b(executive|exec) director\b/, 'EXEC. DIRECTOR'],
  [/\bsales director\b/, 'SALES DIRECTOR'],
  [/\b(chief executive officer|ceo)\b/, 'CEO'],
  [/\b(assistant|asst) general manager\b|\bagm\b/, 'ASSISTANT GENERAL MANAGER'],
  [/\b(deputy|dy) general manager\b|\bdgm\b/, 'DY. GENERAL MANAGER'],
  [/\bgeneral manager\b|\bgm\b/, 'GENERAL MANAGER'],
  [/\b(senior|sr) vice president\b|\bsvp\b/, 'SR. VICE PRESIDENT'],
  [/\b(assistant|asst) vice president\b|\bavp\b/, 'ASST. VICE PRESIDENT'],
  [/\bvice president\b|\bvp\b/, 'VICE PRESIDENT'],
  [/\bit head\b|\bhead (of )?it\b/, 'IT HEAD'],
  [/\b(hr|human resources?)\b.*\bmanager\b|\bmanager\b.*\b(hr|human resources?)\b/, 'HR MANAGER'],
  [/\bpurchase manager\b|\bmanager\b.*\bpurchase\b/, 'PURCHASE MANAGER'],
  [/\bpurchase officer\b/, 'PURCHASE OFFICER'],
  [/\badmin(istration|istrative)? manager\b|\bmanager\b.*\badmin(istration)?\b/, 'ADMIN MANAGER'],
  [/\bbusiness development manager\b|\bbdm\b/, 'BUSINESS DEVELOPMENT MANAGER'],
  [/\bstore manager\b/, 'STORE MANAGER'],
  [/\barea manager\b/, 'AREA MANAGER'],
  [/\bsales manager\b/, 'Sales Manager'],
  [/\b(senior|sr) manager\b/, 'SR. MANAGER'],
  [/\b(assistant|asst) manager\b/, 'ASST. MANAGER'],
  [/\b(deputy|dy) manager\b/, 'DY. MANAGER'],
  [/\b(senior|sr) engineer\b/, 'SR. ENGINEER'],
  [/\b(senior|sr) executive\b/, 'SR. EXECUTIVE'],
  [/\bchairman\b/, 'CHAIRMAN'],
  [/\b(owner|proprietor)\b/, 'OWNER/PROPRIETOR'],
  [/\b(principal|dean)\b/, 'PRINCIPAL/DEAN'],
  [/\bprofessor\b/, 'PROFESSOR'],
  [/\bconsultant\b/, 'CONSULTANT'],
  [/\bdirector\b/, 'Director'],
  [/\bmanager\b/, 'MANAGER'],
  [/\b(engineer|executive)\b/, 'ENGINEER/EXECUTIVE'],
]

/** Every title the rules can give is a real Vtiger option (checked by the tests). */
export const CARD_TITLES = [...new Set(TITLE_RULES.map(r => r[1]))]

const LEGAL = /\b(ltd|limited|pvt|private|llp|inc)\b/i
const COMPANY_WORDS = /\b(ltd|limited|pvt|private|llp|inc|industries|technologies|pharma|pharmaceuticals|hospital|hotel|resorts?|university|college)\b/i
const EMAIL = /[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}/gi
const WEB_TLD = /\.(com|in|co\.in|net|org|biz|info|io|co|org\.in|net\.in|gov\.in|ac\.in|edu)(\/\S*)?$/i

const normLine = (s: string) => s.toLowerCase().replace(/[^a-z&]+/g, ' ').replace(/\s+/g, ' ').trim()

/** The Vtiger title a line names, or '' when none does. */
export function titleOf(line: string): string {
  const l = normLine(line)
  return TITLE_RULES.find(([re]) => re.test(l))?.[1] ?? ''
}

/** "RAVI KUMAR" -> "Ravi Kumar"; mixed case is kept as printed. */
const nameCase = (s: string) => (s === s.toUpperCase() ? s.toLowerCase().replace(/\b[a-z]/g, ch => ch.toUpperCase()) : s)

/** Reads a business card's text: name, phones, emails, title, company, website. Blank when unsure. */
export function parseCard(text: string): CardFields {
  const lines = text.split(/\r?\n/).map(l => l.replace(/\s+/g, ' ').trim()).filter(Boolean)
  const emails = [...new Set((text.match(EMAIL) ?? []).map(e => e.replace(/^[.]+|[.]+$/g, '')))]

  const noMail = text.replace(EMAIL, ' ')
  const website = noMail.split(/[\s,;|]+/).map(w => w.replace(/^[^a-z0-9]+|[^a-z0-9/]+$/gi, ''))
    .find(w => /^(https?:\/\/)?[a-z0-9-]+(\.[a-z0-9-]+)+(\/\S*)?$/i.test(w) && (/^(https?:\/\/)?www\./i.test(w) || WEB_TLD.test(w)))?.toLowerCase() ?? ''

  const phones: string[] = []
  for (const l of lines) {
    if (l.includes('@')) continue
    for (const part of l.split(/[/,;|]|\s{2,}/)) {
      for (const m of part.match(/\+?\(?\d[\d\s\-()]{7,}\d/g) ?? []) {
        const digits = m.replace(/\D/g, '')
        if (digits.length < 10 || digits.length > 13) continue
        const p = (m.trim().startsWith('+') ? '+' : '') + digits
        if (!phones.includes(p)) phones.push(p)
      }
    }
  }

  // Title: the first rule (most specific) that any line matches; lines with mail, links or numbers are skipped.
  const plain = lines.map((l, i) => ({ l, i })).filter(({ l }) => !l.includes('@') && !/\d/.test(l) && !/www\.|https?:/i.test(l))
  let title = '', titleLine = -1
  for (const [re, t] of TITLE_RULES) {
    const hit = plain.find(({ l }) => re.test(normLine(l)))
    if (hit) { title = t; titleLine = hit.i; break }
  }

  const companyLines = lines.map((l, i) => ({ l, i })).filter(({ l }) => COMPANY_WORDS.test(l) && !l.includes('@') && !/www\./i.test(l))
  const co = companyLines.find(({ l }) => LEGAL.test(l)) ?? companyLines[0]
  const company = co?.l.replace(/[,;]+$/, '') ?? ''

  const name = lines.find((l, i) => {
    if (i === co?.i || i === titleLine || l.includes('@') || /\d/.test(l) || titleOf(l)) return false
    const words = l.split(' ')
    return words.length >= 2 && words.length <= 4 && words.every(w => /^[a-z][a-z'.-]*$/i.test(w))
  }) ?? ''

  return { name: nameCase(name), phones, emails, title, company, website }
}

/** Fills a contact form from a card (empty fields only), the same way as Import from phone. */
export function fillFromCard(c: Contact, card: CardFields, companies: Company[]) {
  return fillFromPhone(c, { name: card.name, phones: card.phones, emails: card.emails, company: card.company, title: card.title }, companies)
}
