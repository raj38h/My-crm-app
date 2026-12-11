// quote-intake: lets a scheduled mail check add quotes to Raj's quote tracker.
// It can only INSERT into public.quotes, always as source 'email' with needs_review true,
// for the one owner set in QUOTE_OWNER_ID. It never reads, updates or deletes anything.
// Calls must carry the header x-intake-key matching the QUOTE_INTAKE_KEY secret.
// Deploy with JWT verification off; this key is the check.
import { createClient } from 'npm:@supabase/supabase-js@2'
import { itemsOf, sameSecret, toRow } from './validate.ts'

// Server-side key that can write the table. Prefers the new secret keys, falls back to the legacy one.
function serverKey(): string {
  try {
    const keys = JSON.parse(Deno.env.get('SUPABASE_SECRET_KEYS') ?? '{}') as Record<string, string>
    const first = Object.values(keys)[0]
    if (first) return first
  } catch { /* fall back */ }
  return Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? ''
}

const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

Deno.serve(async (req: Request) => {
  if (req.method !== 'POST') return json(405, { error: 'POST only' })
  const expected = Deno.env.get('QUOTE_INTAKE_KEY') ?? ''
  const owner = Deno.env.get('QUOTE_OWNER_ID') ?? ''
  if (!expected || !owner) return json(503, { error: 'not set up' })
  if (!(await sameSecret(req.headers.get('x-intake-key') ?? '', expected))) return json(401, { error: 'unauthorized' })

  const raw = await req.text()
  if (raw.length > 64_000) return json(413, { error: 'too large' })
  let items: unknown[]
  try { items = itemsOf(JSON.parse(raw)) } catch (e) { return json(400, { error: (e as Error).message }) }

  const rows: Record<string, unknown>[] = []
  const rejected: { index: number; error: string }[] = []
  items.forEach((item, index) => {
    try {
      const r = toRow(item)
      rows.push({
        user_id: owner, company_id: null, company_name: r.company_name, quote_no: r.quote_no,
        ...(r.quote_date ? { quote_date: r.quote_date } : {}), products: r.products, value: r.value,
        notes: r.notes, status: 'Sent', source: 'email', source_key: r.source_key, needs_review: true,
      })
    } catch (e) { rejected.push({ index, error: (e as Error).message }) }
  })

  let inserted: string[] = []
  if (rows.length) {
    const db = createClient(Deno.env.get('SUPABASE_URL')!, serverKey(), {
      auth: { persistSession: false },
    })
    // Insert only; rows whose source_key is already saved are skipped, never changed.
    const { data, error } = await db.from('quotes')
      .upsert(rows, { onConflict: 'user_id,source_key', ignoreDuplicates: true })
      .select('source_key')
    if (error) return json(500, { error: 'insert failed' })
    inserted = (data ?? []).map((d: { source_key: string }) => d.source_key)
  }
  const skipped = rows.map(r => r.source_key as string).filter(k => !inserted.includes(k))
  return json(200, { inserted: inserted.length, already_saved: skipped, rejected })
})
