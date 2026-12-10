import { test } from 'node:test'
import assert from 'node:assert/strict'
import { assistantTodos, todoChanges } from './assistant.ts'
import { contactChange, emptyCompany, visitFromCompany, type Contact, type VisitRow } from './model.ts'

const withAc = { ...emptyCompany(), id: 'a', name: 'Alpha', crmAccountNo: 'ACC1' }
const noAc = { ...emptyCompany(), id: 'b', name: 'Beta' }
const sent = { ...emptyCompany(), id: 'c', name: 'Gamma', rawDataStatus: 'Sent', rawDataNo: 'RD9' }
const ready = { ...emptyCompany(), id: 'd', name: 'Delta', gstin: '30AAA', industry: 'IT', subIndustry: 'Software', ownership: 'PRIVATE', annualRevenue: 1000000, employees: 50, website: 'delta.in', city: 'Panaji', pincode: '403001' }
const people: Contact[] = [
  { id: 'p1', companyId: 'b', name: 'B', designation: '', phone: '1', email: 'b@gmail.com', department: '' },
  { id: 'p2', companyId: 'd', name: 'D', designation: 'IT HEAD', phone: '1', email: 'd@delta.in', department: '' },
]
const row = (date: string, companyId: string, status = 'Held', crmEventId = ''): VisitRow =>
  ({ date, companyId, companyName: companyId, stage: 'FOLLOWUP', contact: '', designation: '', status, feedback: '', phone: '', department: '', crmEventId })

test('to-dos: events, held events, raw data and approvals', () => {
  const todos = assistantTodos([withAc, noAc, sent, ready], [...people, { id: 'p3', companyId: 'a', name: 'New Guy', designation: '', phone: '', email: '', department: '' }, { id: 'p4', companyId: 'a', name: 'Old', designation: '', phone: '', email: 'o@alpha.in', department: '', crmContactId: '123' }], [
    row('2026-12-09', 'a'), row('2026-12-09', 'b'), row('2026-12-08', 'a', 'Held', 'EV1'),
    row('2026-12-09', 'a', 'Cancelled'), row('2026-12-10', 'a', ''), row('2026-12-11', 'a'),
    row('2026-12-07', 'a', ''), row('2026-11-20', 'a', ''), row('2026-11-21', 'a', 'Held'), row('2026-11-20', 'b', ''),
  ], '2026-12-10')
  // 20 Nov at Alpha: no status, before the Assistant started, so its event was made by hand. 21 Nov was reported Held.
  assert.deepEqual(todos.map(t => [t.kind, t.company]), [
    ['report', '07-12-26'], ['event', 'Alpha'], ['hold', 'Beta'], ['event', 'Alpha'], ['hold', 'Beta'], ['contact', 'Alpha'], ['missing', 'Beta'], ['approval', 'Gamma'], ['rawdata', 'Delta'],
  ])
  assert.equal(todos[3].detail, '21-11-26 · FOLLOWUP')
  assert.equal(todos[5].detail, 'New Guy · no email')
  assert.match(todos[6].detail, /company email/)
  assert.doesNotMatch(todos[6].detail, /annual revenue/)
  assert.equal(todos[8].detail, 'Ready to file')
})

test('changes: new to-dos, created events and approvals', () => {
  const prev = [{ key: 'event|a|2026-12-09', kind: 'event' as const, company: 'Alpha' }, { key: 'approval|c', kind: 'approval' as const, company: 'Gamma' }]
  const cos = [ready, { ...sent, crmAccountNo: 'ACC9' }]
  const visits = [row('2026-12-09', 'a', 'Held', 'EV1')]
  const now = assistantTodos(cos, people, visits, '2026-12-10')
  assert.deepEqual(todoChanges(prev, now, cos, visits), ['Event created: Alpha', 'Raw Data approved: Gamma', 'File Raw Data: Delta'])
  assert.deepEqual(todoChanges(now.map(t => ({ key: t.key, kind: t.kind, company: t.company })), now, cos, visits), [])
})

test('changes: a visit marked Not Held or a removed company is not "done"', () => {
  const prev = [{ key: 'event|a|2026-12-09', kind: 'event' as const, company: 'Alpha' }, { key: 'approval|c', kind: 'approval' as const, company: 'Gamma' }]
  const visits = [row('2026-12-09', 'a', 'Not Held')]
  assert.deepEqual(todoChanges(prev, assistantTodos([withAc], [], visits, '2026-12-10'), [withAc], visits), [])
})

test('contacts from a visit: add new people, fill in known ones', () => {
  const v = { ...visitFromCompany(noAc), contactName: 'Asha Naik', designation: 'IT HEAD', contactPhone: '98', contactEmail: 'asha@gmail.com' }
  assert.deepEqual(contactChange(v, []), { id: '', fields: { company_id: 'b', name: 'Asha Naik', designation: 'IT HEAD', phone: '98' } })
  const known: Contact = { id: 'k', companyId: 'b', name: 'asha naik', designation: 'IT HEAD', phone: '', email: '', department: '' }
  assert.deepEqual(contactChange(v, [known]), { id: 'k', fields: { phone: '98' } })
  assert.equal(contactChange({ ...v, contactPhone: '' }, [known]), null)
  assert.equal(contactChange({ ...v, contactName: ' ' }, []), null)
})

test('raw data: company details Claude can look up do not block filing', () => {
  const bare = { ...emptyCompany(), id: 'e', name: 'Echo', city: 'Verna' }
  const p: Contact[] = [{ id: 'p5', companyId: 'e', name: 'E', designation: 'IT HEAD', phone: '1', email: 'e@echo.in', department: '' }]
  const [t] = assistantTodos([bare], p, [], '2026-12-10')
  assert.equal(t.kind, 'rawdata')
  assert.match(t.detail, /^Ready · Claude fills CIN or GST, industry/)
  assert.doesNotMatch(t.detail, /city/)
})
