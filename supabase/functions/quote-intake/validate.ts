// Pure checks for the quote-intake function. No Deno or network code here, so it can be tested with Node.

export type QuoteRow = {
  source_key: string
  company_name: string
  quote_no: string
  quote_date: string | null
  products: string
  value: number | null
  notes: string
}

export const MAX_ITEMS = 25

const KEY_RE = /^[A-Za-z0-9:._@-]{6,200}$/
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/

function text(v: unknown, max: number): string {
  if (v == null) return ''
  if (typeof v !== 'string' && typeof v !== 'number') throw new Error('bad text')
  // Drop control characters, keep line breaks out of one-line fields.
  return String(v).replace(/[\u0000-\u001f\u007f]+/g, ' ').replace(/\s+/g, ' ').trim().slice(0, max)
}

function validDate(s: string): boolean {
  if (!DATE_RE.test(s)) return false
  const d = new Date(s + 'T00:00:00Z')
  return !Number.isNaN(d.getTime()) && d.toISOString().slice(0, 10) === s
}

function money(v: unknown): number | null {
  if (v == null || v === '') return null
  let n: number
  if (typeof v === 'number') n = v
  else if (typeof v === 'string') {
    const cleaned = v.replace(/(rs\.?|inr|₹|,|\s)/gi, '')
    if (!/^\d+(\.\d+)?$/.test(cleaned)) throw new Error('value must be a number')
    n = Number(cleaned)
  } else throw new Error('value must be a number')
  if (!Number.isFinite(n) || n < 0 || n > 1e12) throw new Error('value out of range')
  return Math.round(n * 100) / 100
}

/** Turns one item from the request into a row, or throws with a short reason. */
export function toRow(item: unknown): QuoteRow {
  if (!item || typeof item !== 'object' || Array.isArray(item)) throw new Error('item must be an object')
  const o = item as Record<string, unknown>
  const source_key = typeof o.source_key === 'string' ? o.source_key.trim() : ''
  if (!KEY_RE.test(source_key)) throw new Error('source_key missing or invalid')
  const company_name = text(o.company_name, 200)
  const quote_no = text(o.quote_no, 80)
  const products = text(o.products, 1000)
  const notes = text(o.notes, 1000)
  if (!company_name && !quote_no) throw new Error('need company_name or quote_no')
  const dateText = text(o.quote_date, 10)
  if (dateText && !validDate(dateText)) throw new Error('quote_date must be YYYY-MM-DD')
  return { source_key, company_name, quote_no, quote_date: dateText || null, products, value: money(o.value), notes }
}

/** Accepts one quote object, an array, or { quotes: [...] }. */
export function itemsOf(body: unknown): unknown[] {
  const list = Array.isArray(body) ? body
    : body && typeof body === 'object' && Array.isArray((body as { quotes?: unknown }).quotes) ? (body as { quotes: unknown[] }).quotes
    : [body]
  if (list.length === 0) throw new Error('no quotes')
  if (list.length > MAX_ITEMS) throw new Error(`at most ${MAX_ITEMS} quotes per call`)
  return list
}

/** Constant-time comparison of two strings by their SHA-256 digests. */
export async function sameSecret(given: string, expected: string): Promise<boolean> {
  if (!given || !expected || expected.length < 32) return false
  const enc = new TextEncoder()
  const [a, b] = await Promise.all([
    crypto.subtle.digest('SHA-256', enc.encode(given)),
    crypto.subtle.digest('SHA-256', enc.encode(expected)),
  ])
  const x = new Uint8Array(a), y = new Uint8Array(b)
  let diff = 0
  for (let i = 0; i < x.length; i++) diff |= x[i] ^ y[i]
  return diff === 0
}
