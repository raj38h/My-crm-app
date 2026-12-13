import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  emptyIntegrator, integratorFromJson, integratorProblem, integratorToJson, siFollowUpDue, siMatches, statusAfterLog,
} from './si.ts'

const si = { ...emptyIntegrator(), id: 'a', company: 'Sample Systems', contactName: 'Asha Rao', city: 'Margao', focus: 'CCTV for hotels' }

test('round-trips through json', () => {
  const j = integratorToJson({ ...si, email: ' Asha@Sample.IN ', nextFollowUp: '' })
  assert.equal(j.email, 'asha@sample.in')
  assert.equal(j.next_follow_up, null)
  const back = integratorFromJson({ ...j, id: 'a', created_at: '2026-12-14T05:00:00Z' })
  assert.equal(back.company, 'Sample Systems')
  assert.equal(back.status, 'New')
  assert.equal(back.createdAt, '2026-12-14')
})

test('follow-up is due on or after its day, not for a no', () => {
  assert.equal(siFollowUpDue({ ...si, nextFollowUp: '2026-12-14' }, '2026-12-14'), true)
  assert.equal(siFollowUpDue({ ...si, nextFollowUp: '2026-12-15' }, '2026-12-14'), false)
  assert.equal(siFollowUpDue({ ...si, nextFollowUp: '2026-12-01', status: 'Not interested' }, '2026-12-14'), false)
  assert.equal(siFollowUpDue(si, '2026-12-14'), false)
})

test('moves the status forward when a contact is logged', () => {
  assert.equal(statusAfterLog('New', 'Call'), 'Contacted')
  assert.equal(statusAfterLog('New', 'Meeting'), 'Met')
  assert.equal(statusAfterLog('Contacted', 'Email'), 'Contacted')
  assert.equal(statusAfterLog('Met', 'Call'), 'Met')
  assert.equal(statusAfterLog('Working together', 'Meeting'), 'Working together')
  assert.equal(statusAfterLog('Not interested', 'Meeting'), 'Not interested')
})

test('searches every field', () => {
  assert.equal(siMatches(si, 'margao'), true)
  assert.equal(siMatches(si, 'hotels'), true)
  assert.equal(siMatches(si, 'asha'), true)
  assert.equal(siMatches(si, 'panaji'), false)
  assert.equal(siMatches(si, '  '), true)
})

test('needs a company and a sane email', () => {
  assert.equal(integratorProblem(emptyIntegrator()), 'Add the SI company name')
  assert.equal(integratorProblem({ ...si, email: 'not-an-email' }), 'Check the email address')
  assert.equal(integratorProblem({ ...si, email: 'asha@sample.in' }), '')
})
