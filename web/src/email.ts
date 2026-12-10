import { dmyLong } from './model.ts'

export interface EmailTemplate { id: string; name: string; subject: string; body: string }

/** What a template's blanks are filled with. */
export interface EmailContext { name: string; company: string; designation: string; date: string; stage: string }

/** Blanks a template can use; the same list is shown on the Templates screen. */
export const PLACEHOLDERS = ['{name}', '{first name}', '{company}', '{designation}', '{date}', '{stage}']

/** "Mr. Rajesh Naik" -> "Rajesh". */
export function firstName(full: string): string {
  const words = full.trim().split(/\s+/).filter(Boolean)
  const rest = words.length > 1 && /^(mr|mrs|ms|miss|dr|shri|smt)\.?$/i.test(words[0]) ? words.slice(1) : words
  return rest[0] ?? ''
}

/** Fills {name}, {first name}, {company}, {designation}, {date} (dd-mm-yyyy) and {stage}. Unknown blanks stay as typed. */
export function fillTemplate(text: string, c: EmailContext): string {
  const values: Record<string, string> = {
    'name': c.name.trim(),
    'first name': firstName(c.name),
    'company': c.company.trim(),
    'designation': c.designation.trim(),
    'date': /^\d{4}-\d{2}-\d{2}$/.test(c.date) ? dmyLong(c.date) : c.date,
    'stage': c.stage.trim(),
  }
  return text.replace(/\{\s*(first\s*name|name|company|designation|date|stage)\s*\}/gi,
    (_, k: string) => values[k.toLowerCase().replace(/\s+/g, ' ')] ?? '')
}

/** Gmail compose in the browser, with everything filled in. */
export function gmailUrl(to: string, subject: string, body: string): string {
  const q = new URLSearchParams({ view: 'cm', fs: '1', to: to.trim(), su: subject, body })
  return `https://mail.google.com/mail/?${q.toString()}`
}

/** mailto: link; on a phone it opens the Gmail app (or the default mail app). */
export function mailtoUrl(to: string, subject: string, body: string): string {
  const enc = (s: string) => encodeURIComponent(s.replace(/\r?\n/g, '\r\n'))
  return `mailto:${encodeURIComponent(to.trim()).replace(/%40/g, '@')}?subject=${enc(subject)}&body=${enc(body)}`
}
