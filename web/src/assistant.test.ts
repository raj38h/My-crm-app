import { test } from 'node:test'
import assert from 'node:assert/strict'
import { assistantTodos, todoChanges } from './assistant.ts'
import { emptyCompany, type Contact, type VisitRow } from './model.ts'

const withAc = { ...emptyCompany(), id: 'a', name: 'Alpha', crmAccountNo: 'ACC1' }
const noAc = { ...emptyCompany(), id: 'b', name: 'Beta' }
const sent = { ...emptyCompany(), id: 'c', name: 'Gamma', rawDataStatus: 'Sent', rawDataNo: 'RD9' }
const ready = { ...emptyCompany(), id: 'd', name: 'Delta', gstin: '30AAA', industry: 'IT', employees: 50, city: 'Panaji', pincode: '403001' }
const people: Contact[] = [
  { id: 'p1', companyId: 'b', name: 'B', designation: '', phone: '1', email: 'b@gmail.com', department: '' },
  { id: 'p2', companyId: 'd', name: 'D', designation: '', phone: '1', email: 'd@delta.in', department: '' },
]
const row = (date: string, companyId: string, status = 'Held', crmEventId = ''): VisitRow =>
  ({ date, companyId, companyName: companyId, stage: 'FOLLOWUP', contact: '', designation: '', status, feedback: '', phone: '', department: '', crmEventId })

test('to-dos: events, held events, raw data and approvals', () => {
  const todos = assistantTodos([withAc, noAc, sent, ready], people, [
    row('2026-12-09', 'a'), row('2026-12-09', 'b'), row('2026-12-08', 'a', 'Held', 'EV1'),
    row('2026-12-09', 'a', 'Cancelled'), row('2026-12-10', 'a', ''), row('2026-12-11', 'a'),
  ], '2026-12-10')
  assert.deepEqual(todos.map(t => [t.kind, t.company]), [
    ['event', 'Alpha'], ['hold', 'Beta'], ['missing', 'Beta'], ['approval', 'Gamma'], ['rawdata', 'Delta'],
  ])
  assert.match(todos[2].detail, /CIN or GST/)
  assert.match(todos[2].detail, /company email/)
})

test('changes: new to-dos, created events and approvals', () => {
  const prev = [{ key: 'event|a|2026-12-09', kind: 'event' as const, company: 'Alpha' }, { key: 'approval|c', kind: 'approval' as const, company: 'Gamma' }]
  const now = assistantTodos([ready], people, [], '2026-12-10')
  assert.deepEqual(todoChanges(prev, now), ['Event created: Alpha', 'Raw Data approved: Gamma', 'File Raw Data: Delta'])
  assert.deepEqual(todoChanges(now.map(t => ({ key: t.key, kind: t.kind, company: t.company })), now), [])
})
