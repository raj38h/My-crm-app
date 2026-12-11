import { test } from 'node:test'
import assert from 'node:assert/strict'
import { assistantTodos, syncState, todoChanges, unreportedToday } from './assistant.ts'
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
    ['report', '07-12-26'], ['event', 'Alpha'], ['hold', 'Beta'], ['event', 'Alpha'], ['hold', 'Beta'], ['contact', 'Alpha'], ['approval', 'Gamma'], ['missing', 'Beta'], ['rawdata', 'Delta'],
  ])
  assert.equal(todos[3].detail, '21-11-26 · FOLLOWUP')
  assert.equal(todos[5].detail, 'New Guy · no email')
  assert.match(todos[7].detail, /^B · Needs/)
  assert.match(todos[7].detail, /CIN or GST/)
  assert.match(todos[7].detail, /company email/)
  assert.match(todos[7].detail, /annual revenue/)
  assert.equal(todos[8].detail, 'D · Ready to file')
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

test('raw data: one entry per new contact, newest first, late after 3 days', () => {
  const ppl: Contact[] = [
    { id: 'x1', companyId: 'd', name: 'Old one', designation: 'IT HEAD', phone: '1', email: 'x1@delta.in', department: '', createdAt: '2026-12-05' },
    { id: 'x2', companyId: 'd', name: 'New one', designation: '', phone: '1', email: 'x2@delta.in', department: '', createdAt: '2026-12-10' },
    { id: 'x3', companyId: 'd', name: 'Filed', designation: '', phone: '', email: '', department: '', createdAt: '2026-12-01', crmContactId: 'raw:RD1' },
    { id: 'x4', companyId: 'c', name: 'At sent company', designation: '', phone: '', email: '', department: '', createdAt: '2026-12-01' },
    { id: 'x5', companyId: 'a', name: 'Has account', designation: '', phone: '', email: '', department: '', createdAt: '2026-12-01', crmContactId: '9' },
  ]
  const raw = assistantTodos([withAc, sent, ready], ppl, [], '2026-12-11').filter(t => t.kind === 'rawdata' || t.kind === 'missing')
  assert.deepEqual(raw.map(t => [t.kind, t.detail, !!t.late]), [
    ['missing', 'New one · added 10-12-26, 1 day · Needs contact title', false],
    ['rawdata', 'Old one · added 05-12-26, 6 days · Ready to file', true],
  ])
  // A to-do that turns late is announced once.
  const prev = raw.map(t => ({ key: t.key, kind: t.kind, company: t.company, late: false }))
  assert.deepEqual(todoChanges(prev, raw, [ready], []), ['Raw Data over 3 days: Delta'])
  assert.deepEqual(todoChanges(raw.map(t => ({ key: t.key, kind: t.kind, company: t.company, late: t.late })), raw, [ready], []), [])
})

test('approvals are late 3 days after filing', () => {
  const t = assistantTodos([{ ...sent, rawDataSentAt: '2026-12-06' }, { ...emptyCompany(), id: 'e', name: 'Eps', rawDataStatus: 'Sent', rawDataSentAt: '2026-12-10' }], [], [], '2026-12-11')
  assert.deepEqual(t.map(x => [x.detail, !!x.late]), [['Raw Data RD9 · filed 06-12-26, 5 days', true], ['Raw Data sent · filed 10-12-26, 1 day', false]])
})

test('sync state of visits for History', () => {
  const t = '2026-12-11'
  assert.equal(syncState(row('2026-12-10', 'a', 'Held', 'EV1'), 'ACC1', t), 'In CRM')
  assert.equal(syncState(row('2026-12-10', 'a', 'Held'), 'ACC1', t), 'Waiting')
  assert.equal(syncState(row('2026-12-10', 'b', 'Held'), '', t), 'Needs A/C ID')
  assert.equal(syncState(row('2026-12-10', 'a', ''), 'ACC1', t), 'Report first')
  assert.equal(syncState(row('2026-12-10', 'a', 'Cancelled'), 'ACC1', t), '')
  assert.equal(syncState(row('2026-11-20', 'a', ''), 'ACC1', t), '')
  assert.equal(syncState(row('2026-12-12', 'a', ''), 'ACC1', t), '')
})

test('unreported today: visits saved for today with no status', () => {
  const rows = [row('2026-12-11', 'a', ''), row('2026-12-11', 'b', ''), row('2026-12-11', 'c'), row('2026-12-10', 'a', '')]
  assert.equal(unreportedToday(rows, '2026-12-11'), 2)
  assert.equal(unreportedToday(rows, '2026-12-12'), 0)
})
