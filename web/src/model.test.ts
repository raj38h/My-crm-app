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
