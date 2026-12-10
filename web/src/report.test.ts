import { test } from 'node:test'
import assert from 'node:assert/strict'
import { planText, reportText } from './report.ts'
import { visitFromCompany, emptyCompany } from './model.ts'
import { verticalSheet, trackerSheet, quarterRange } from './sheets.ts'
import { buildXlsx } from './xlsx.ts'

const acme = { ...emptyCompany(), id: 'c1', name: 'Acme Ltd', crmAccountNo: 'ACC1', sr: 1 }

test('plan text matches the phone app format', () => {
  const v = { ...visitFromCompany(acme), visitStage: 'Demo', meetingTime: '11:00 AM', contactName: 'A Person', designation: 'Manager' }
  assert.equal(planText('2026-12-10', [v]), [
    "Today's Plan", 'Date: 10-12-26', '', '*01.Customer Name :*Acme Ltd', 'Type of Customer : New',
    'Type of Visit/Stage : Demo', 'Meeting time : 11:00 AM', 'Contact Person Name : A Person', 'Designation : Manager',
    'Consultant/Project Name:',
  ].join('\n'))
})

test('report text has status, contact details and feedback', () => {
  const v = { ...visitFromCompany(acme), feedback: 'Liked it', contactPhone: '999' }
  const t = reportText('2026-12-10', [v], id => (id === 'c1' ? 'ACC1' : ''))
  assert.match(t, /^Today's Report\nDate: 10-12-26/)
  assert.doesNotMatch(t, /A\/C ID|Meeting time|Next Action|Follow-up/)
  assert.match(t, /Visit Status : Held\n/)
  assert.match(t, /Contact No : 999\n/)
  assert.match(t, /Feedback : Liked it$/)
})

test('sheets skip visits that did not happen', () => {
  const rows = [
    { date: '2026-12-10', companyId: 'c1', companyName: 'Acme Ltd', stage: 'Demo', contact: 'A', designation: 'M', status: 'Visited', feedback: 'ok' },
    { date: '2026-12-11', companyId: 'c1', companyName: 'Acme Ltd', stage: 'Demo', contact: 'A', designation: 'M', status: 'Cancelled', feedback: '' },
  ]
  const v = verticalSheet({ empId: '1', ownerName: 'O', quarter: 'Q3' }, [acme], rows, '2026-12-31')
  assert.equal(v.rows.length, 2)
  assert.equal(v.rows[1][14].text, '10-12-2026')
  assert.equal(v.rows[1][16].text, '')
  const t = trackerSheet([acme], rows, '2026-12-31')
  assert.equal(t.rows.length, 3)
  const bytes = buildXlsx([v, t])
  assert.equal(bytes[0], 0x50) // "PK" zip header
})

test('vertical sheet: only this quarter and nothing still to come', () => {
  const rows = [
    { date: '2026-09-20', companyId: 'c1', companyName: 'Acme Ltd', stage: 'Demo', contact: 'A', designation: 'M', status: 'Held', feedback: '' },
    { date: '2026-10-05', companyId: 'c1', companyName: 'Acme Ltd', stage: 'Demo', contact: 'A', designation: 'M', status: 'Held', feedback: '' },
    { date: '2026-12-20', companyId: 'c1', companyName: 'Acme Ltd', stage: 'Demo', contact: 'A', designation: 'M', status: '', feedback: '' },
  ]
  const v = verticalSheet({ empId: '1', ownerName: 'O', quarter: 'Q3 OND (26-27)' }, [acme], rows, '2026-12-10')
  assert.equal(v.rows[1][14].text, '05-10-2026')
  assert.equal(v.rows[1][16].text, '')
  assert.deepEqual(quarterRange('Q4 JFM (26-27)'), ['2027-01-01', '2027-03-31'])
  assert.deepEqual(quarterRange('Q2 JAS (26-27)'), ['2026-07-01', '2026-09-30'])
  assert.equal(quarterRange('Q3'), null)
})

import { emailProblem } from './model.ts'
test('company email check', () => {
  assert.equal(emailProblem(''), null)
  assert.equal(emailProblem('a.b@acme.co.in'), null)
  assert.match(emailProblem('someone@gmail.com') ?? '', /company email/)
  assert.match(emailProblem('bad@') ?? '', /valid/)
})
