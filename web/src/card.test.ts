import { test } from 'node:test'
import assert from 'node:assert/strict'
import { CARD_TITLES, fillFromCard, parseCard, titleOf } from './card.ts'
import { CONTACT_TITLES, emptyCompany } from './model.ts'

const blank = { id: '', companyId: null, name: '', designation: '', phone: '', email: '', department: '' }

test('every title a card can give is on the Vtiger list', () => {
  assert.ok(CARD_TITLES.length > 20)
  for (const t of CARD_TITLES) assert.ok(CONTACT_TITLES.includes(t), t)
  for (const t of ['MANAGER', 'GENERAL MANAGER', 'IT HEAD', 'Director', 'MANAGING DIRECTOR', 'CEO', 'HR MANAGER', 'PURCHASE MANAGER', 'ADMIN MANAGER', 'SR. MANAGER', 'VICE PRESIDENT', 'ENGINEER/EXECUTIVE']) {
    assert.ok(CONTACT_TITLES.includes(t), t)
  }
})

test('titleOf picks the most specific title', () => {
  assert.equal(titleOf('Senior Manager - Projects'), 'SR. MANAGER')
  assert.equal(titleOf('Sr. Manager'), 'SR. MANAGER')
  assert.equal(titleOf('Head - IT'), 'IT HEAD')
  assert.equal(titleOf('IT Head'), 'IT HEAD')
  assert.equal(titleOf('Managing Director'), 'MANAGING DIRECTOR')
  assert.equal(titleOf('Director'), 'Director')
  assert.equal(titleOf('Chief Executive Officer'), 'CEO')
  assert.equal(titleOf('Manager - HR'), 'HR MANAGER')
  assert.equal(titleOf('General Manager (Operations)'), 'GENERAL MANAGER')
  assert.equal(titleOf('VP Sales'), 'VICE PRESIDENT')
  assert.equal(titleOf('Service Engineer'), 'ENGINEER/EXECUTIVE')
  assert.equal(titleOf('Security in-charge'), '')
})

test('parseCard reads a typical card', () => {
  const card = parseCard(`ACME SYSTEMS PVT LTD
Ravi Kumar
Senior Manager - IT
Mob: +91 98220 12345 / 0832-2412345
ravi.kumar@acmesystems.in
www.acmesystems.in
Plot 4, Verna Industrial Estate, Goa 403722`)
  assert.equal(card.name, 'Ravi Kumar')
  assert.equal(card.title, 'SR. MANAGER')
  assert.equal(card.company, 'ACME SYSTEMS PVT LTD')
  assert.deepEqual(card.emails, ['ravi.kumar@acmesystems.in'])
  assert.equal(card.website, 'www.acmesystems.in')
  assert.deepEqual(card.phones, ['+919822012345', '08322412345'])
})

test('parseCard: capitals, no title, company by keyword', () => {
  const card = parseCard(`ASHA NAIK
Sunrise Beach Resort
asha@gmail.com  |  bookings@sunrisebeach.co.in
Tel (0832) 227 1234 · 98220-54321`)
  assert.equal(card.name, 'Asha Naik')
  assert.equal(card.title, '')
  assert.equal(card.company, 'Sunrise Beach Resort')
  assert.deepEqual(card.emails, ['asha@gmail.com', 'bookings@sunrisebeach.co.in'])
  assert.equal(card.website, '')
  assert.deepEqual(card.phones, ['08322271234', '9822054321'])
})

test('fillFromCard fills empty fields, matches the company and skips a personal email', () => {
  const acme = { ...emptyCompany(), id: 'c1', name: 'Acme Systems Pvt Ltd' }
  const card = parseCard('Neha Desai\nPurchase Manager\nAcme Systems Pvt Ltd\nneha@gmail.com\nneha.desai@acme.in\n+91-98500 11122')
  const { contact, newCompany } = fillFromCard(blank, card, [acme])
  assert.equal(contact.name, 'Neha Desai')
  assert.equal(contact.designation, 'PURCHASE MANAGER')
  assert.equal(contact.email, 'neha.desai@acme.in')
  assert.equal(contact.phone, '+919850011122')
  assert.equal(contact.companyId, 'c1')
  assert.equal(newCompany, '')
  assert.equal(fillFromCard(blank, { ...card, company: 'Beta Technologies Ltd' }, [acme]).newCompany, 'Beta Technologies Ltd')
})
