import { test } from 'node:test'
import assert from 'node:assert/strict'
import { searchAll } from './search.ts'
import { emptyCompany, emptyDeal, emptyQuote, type VisitRow } from './model.ts'

const row = (date: string, companyName: string, feedback: string, nextAction = ''): VisitRow =>
  ({ date, companyId: null, companyName, stage: 'FOLLOWUP', contact: 'Ravi Kumar', designation: '', status: 'Held', feedback, phone: '', department: '', nextAction })

const data = {
  companies: [
    { ...emptyCompany(), id: '1', name: 'Acme Systems', city: 'Margao', compCameras: 'Brand X' },
    { ...emptyCompany(), id: '2', name: 'Beta Hotels', city: 'Panaji', crmAccountNo: 'ACC123' },
  ],
  contacts: [{ id: 'p', companyId: '1', name: 'Ravi Kumar', designation: 'IT HEAD', phone: '9822012345', email: 'ravi@acme.in', department: 'IT' }],
  visits: [row('2026-12-01', 'Acme Systems', 'Wants cameras'), row('2026-12-09', 'Acme Systems', 'Asked for quote', 'Send camera quote'), row('2026-12-05', 'Beta Hotels', 'No need')],
  opportunities: [{ ...emptyDeal('1'), product: '32 camera NVR', category: 'Cameras' }],
  quotes: [{ ...emptyQuote('1', '2026-12-09'), quoteNo: 'Q-77', companyName: 'Acme Systems', products: 'IP cameras' }],
}

test('searchAll: every word must match, any case, grouped', () => {
  const r = searchAll('acme camera', data)
  assert.deepEqual(r.companies.map(c => c.id), [])
  assert.deepEqual(r.visits.map(v => v.date), ['2026-12-09', '2026-12-01'])
  assert.equal(r.quotes.length, 1)
  assert.equal(searchAll('brand x', data).companies[0].id, '1')
  assert.equal(searchAll('acc123', data).companies[0].id, '2')
  assert.equal(searchAll('9822012345', data).contacts.length, 1)
  assert.equal(searchAll('IT head', data).contacts.length, 1)
  assert.equal(searchAll('nvr', data).opportunities.length, 1)
  assert.equal(searchAll('q-77', data).quotes.length, 1)
  assert.deepEqual(searchAll('   ', data).companies, [])
})

test('searchAll keeps at most 50 per group', () => {
  const many = Array.from({ length: 80 }, (_, i) => ({ ...emptyCompany(), id: String(i), name: `Gamma ${i}` }))
  assert.equal(searchAll('gamma', { ...data, companies: many }).companies.length, 50)
})
