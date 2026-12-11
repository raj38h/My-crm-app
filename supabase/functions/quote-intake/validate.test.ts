import { test } from 'node:test'
import assert from 'node:assert/strict'
import { itemsOf, sameSecret, toRow } from './validate.ts'

test('a good quote becomes a row', () => {
  const r = toRow({ source_key: 'gmail:18c2f0a9b1:1', company_name: 'Zentrix Labs', quote_no: 'Q-101',
    quote_date: '2026-12-10', products: 'IP cameras x8', value: '1,25,000' })
  assert.equal(r.value, 125000)
  assert.equal(r.quote_date, '2026-12-10')
})

test('value with rupee sign and spaces', () => assert.equal(toRow({ source_key: 'gmail:abcdef', quote_no: 'Q1', value: '₹ 4,500.50' }).value, 4500.5))

test('rejects bad key, date and value', () => {
  assert.throws(() => toRow({ source_key: 'x', quote_no: 'Q1' }))
  assert.throws(() => toRow({ source_key: 'gmail:abc def', quote_no: 'Q1' }))
  assert.throws(() => toRow({ source_key: 'gmail:abcdef', quote_no: 'Q1', quote_date: '2026-02-30' }))
  assert.throws(() => toRow({ source_key: 'gmail:abcdef', quote_no: 'Q1', value: 'ten' }))
  assert.throws(() => toRow({ source_key: 'gmail:abcdef' }))
})

test('extra fields cannot set status, company or review', () => {
  const r = toRow({ source_key: 'gmail:abcdef', quote_no: 'Q1', needs_review: false, company_id: 'x', status: 'Won', user_id: 'y' }) as Record<string, unknown>
  assert.deepEqual(Object.keys(r).sort(), ['company_name', 'notes', 'products', 'quote_date', 'quote_no', 'source_key', 'value'])
})

test('text is trimmed and control characters removed', () => {
  assert.equal(toRow({ source_key: 'gmail:abcdef', company_name: '  Corvana\n\tLtd \u0000' }).company_name, 'Corvana Ltd')
})

test('items accepts one, array or wrapper, with a limit', () => {
  assert.equal(itemsOf({ source_key: 'a' }).length, 1)
  assert.equal(itemsOf([{}, {}]).length, 2)
  assert.equal(itemsOf({ quotes: [{}, {}, {}] }).length, 3)
  assert.throws(() => itemsOf([]))
  assert.throws(() => itemsOf(new Array(26).fill({})))
})

test('secret check', async () => {
  const k = 'k'.repeat(40)
  assert.equal(await sameSecret(k, k), true)
  assert.equal(await sameSecret('k'.repeat(39), k), false)
  assert.equal(await sameSecret('', k), false)
  assert.equal(await sameSecret('short', 'short'), false)
})
