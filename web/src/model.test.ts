import { test } from 'node:test'
import assert from 'node:assert/strict'
import { CONTACT_DEPARTMENTS, CONTACT_TITLES, matchOption } from './model.ts'

test('contact picklists match Vtiger', () => {
  assert.equal(CONTACT_TITLES.length, 49)
  assert.equal(CONTACT_DEPARTMENTS.length, 28)
  assert.equal(new Set(CONTACT_TITLES).size, CONTACT_TITLES.length)
  assert.ok(CONTACT_TITLES.includes('IT HEAD') && CONTACT_TITLES.includes('ADMIN MANAGER') && CONTACT_TITLES.includes('HR MANAGER'))
  assert.ok(CONTACT_DEPARTMENTS.includes('IT') && CONTACT_DEPARTMENTS.includes('HR') && CONTACT_DEPARTMENTS.includes('ADMIN'))
})

test('matchOption ignores case and keeps unknown values out', () => {
  assert.equal(matchOption(CONTACT_TITLES, 'it head'), 'IT HEAD')
  assert.equal(matchOption(CONTACT_TITLES, ' director '), 'Director')
  assert.equal(matchOption(CONTACT_TITLES, 'Head of Security'), null)
  assert.equal(matchOption(CONTACT_DEPARTMENTS, ''), null)
})

import { cleanPhone, companyByName, contactsWithoutCompany, emptyCompany, fillFromPhone } from './model.ts'

const acme = { ...emptyCompany(), id: 'c1', name: 'Acme  Pvt Ltd' }
const blank = { id: '', companyId: null, name: '', designation: '', phone: '', email: '', department: '' }

test('contacts with no company, or a deleted one, are found', () => {
  const people = [{ ...blank, id: 'a', companyId: 'c1' }, { ...blank, id: 'b' }, { ...blank, id: 'c', companyId: 'gone' }]
  assert.deepEqual(contactsWithoutCompany(people, [acme]).map(p => p.id), ['b', 'c'])
})

test('companyByName ignores case and extra spaces', () => {
  assert.equal(companyByName([acme], ' acme pvt ltd ')?.id, 'c1')
  assert.equal(companyByName([acme], 'Acme Industries'), undefined)
  assert.equal(companyByName([acme], ''), undefined)
})

test('fillFromPhone fills empty fields only and skips personal email', () => {
  const p = { name: 'Asha Rao', phones: ['+91 98220-12345'], emails: ['asha@gmail.com', 'asha@acme.in'], company: 'ACME PVT LTD', title: 'it head' }
  const { contact, newCompany } = fillFromPhone(blank, p, [acme])
  assert.equal(contact.name, 'Asha Rao')
  assert.equal(contact.phone, '+919822012345')
  assert.equal(contact.email, 'asha@acme.in')
  assert.equal(contact.designation, 'IT HEAD')
  assert.equal(contact.companyId, 'c1')
  assert.equal(newCompany, '')
  const typed = fillFromPhone({ ...blank, name: 'Typed', companyId: 'c1' }, { ...p, company: 'Other Co' }, [acme])
  assert.equal(typed.contact.name, 'Typed')
  assert.equal(typed.newCompany, '')
  assert.equal(fillFromPhone(blank, { ...p, company: 'Beta Ltd', title: 'Boss' }, [acme]).newCompany, 'Beta Ltd')
  assert.equal(fillFromPhone(blank, { ...p, title: 'Boss' }, [acme]).contact.designation, '')
  assert.equal(cleanPhone('098220 12345'), '09822012345')
})

import { competitorText, dealToJson, emptyDeal, emptyQuote, firstName, followUpDue, openDealsValue, openNextActions, quoteToJson, rupees, thankYouText, visitFromJson, visitToJson, waNumber } from './model.ts'

test('thank-you text and WhatsApp numbers', () => {
  assert.equal(thankYouText('Ravi', 'Acme Systems', 'Sam Owner'),
    "Hi Ravi, thank you for your time today. It was good to meet you at Acme Systems. I'll stay in touch on the next steps.\n\nRegards,\nSam Owner")
  assert.equal(thankYouText('', 'Acme', ''), "Hi, thank you for your time today. It was good to meet you at Acme. I'll stay in touch on the next steps.")
  assert.equal(waNumber('98220 12345'), '919822012345')
  assert.equal(waNumber('098220-12345'), '919822012345')
  assert.equal(waNumber('+91 98220 12345'), '919822012345')
  assert.equal(waNumber('+44 7700 900123'), '447700900123')
  assert.equal(waNumber('12345'), '')
  assert.equal(firstName('Mr. Ravi Kumar'), 'Ravi')
  assert.equal(firstName(''), '')
})

test('open next actions: not done, soonest first, undated last, overdue flagged', () => {
  const list = openNextActions([
    { id: '1', nextAction: 'Send quote', nextDate: '2026-12-20' },
    { id: '2', nextAction: 'Call back', nextDate: '' },
    { id: '3', nextAction: 'Demo', nextDate: '2026-12-05' },
    { id: '4', nextAction: 'Done one', nextDate: '2026-12-01', nextDone: true },
    { id: '5', nextAction: '  ', nextDate: '2026-12-01' },
  ], '2026-12-11')
  assert.deepEqual(list.map(x => [x.visit.id, x.overdue]), [['3', true], ['1', false], ['2', false]])
})

test('visitToJson never sends check-in times or next_done; visitFromJson reads them', () => {
  const v = visitFromJson({ id: 'v1', company_name: 'Acme', next_action: 'Call', next_date: '2026-12-15', next_done: true, checkin_at: '2026-12-11T05:12:00Z', checkout_at: null })
  assert.equal(v.nextDone, true)
  assert.equal(v.checkinAt, '2026-12-11T05:12:00Z')
  const o = visitToJson(v, '2026-12-11', 1) as Record<string, unknown>
  assert.equal(o.next_action, 'Call')
  assert.equal(o.next_date, '2026-12-15')
  for (const k of ['checkin_at', 'checkout_at', 'next_done', 'crm_event_id']) assert.ok(!(k in o), k)
})

test('competitors, deals and quotes', () => {
  const c = { ...acme, compCameras: 'Brand X NVRs', compAccess: ' ' }
  assert.equal(competitorText(c), 'Cameras: Brand X NVRs')
  assert.equal(competitorText(acme), '')
  const deals = [{ ...emptyDeal('c1'), value: 100000 }, { ...emptyDeal('c1'), value: 50000, stage: 'Won' }, { ...emptyDeal('c1'), value: 25000, stage: 'Demo' }]
  assert.equal(openDealsValue(deals), 125000)
  assert.equal(rupees(1250000), '₹12,50,000')
  assert.equal(dealToJson(emptyDeal('c1')).expected_close, null)
  const q = { ...emptyQuote('c1', '2026-12-01'), followUp: '2026-12-10' }
  assert.ok(followUpDue(q, '2026-12-11'))
  assert.ok(!followUpDue({ ...q, status: 'Won' }, '2026-12-11'))
  assert.ok(!followUpDue({ ...q, followUp: '2026-12-12' }, '2026-12-11'))
  const json = quoteToJson(q) as Record<string, unknown>
  assert.equal(json.follow_up, '2026-12-10')
  assert.ok(!('source_key' in json))
})
