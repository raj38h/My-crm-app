import { test } from 'node:test'
import assert from 'node:assert/strict'
import { findDuplicateContacts, levenshtein, normCompanyName, normPersonName, normPhone, similarCompanies } from './dupes.ts'
import { emptyCompany, type Contact } from './model.ts'

const person = (o: Partial<Contact>): Contact => ({ id: '', companyId: null, name: '', designation: '', phone: '', email: '', department: '', ...o })

test('normPhone keeps the last 10 digits', () => {
  assert.equal(normPhone('+91 98220-12345'), '9822012345')
  assert.equal(normPhone('098220 12345'), '9822012345')
  assert.equal(normPhone(''), '')
  assert.equal(normPersonName('Mr.  Ravi   Kumar'), 'ravi kumar')
  assert.equal(normPersonName('DR RAVI KUMAR'), 'ravi kumar')
})

test('findDuplicateContacts: same phone, email, or name at the same company', () => {
  const list = [
    person({ id: 'a', companyId: 'c1', name: 'Ravi Kumar', phone: '+91 98220 12345' }),
    person({ id: 'b', companyId: 'c2', name: 'Asha Rao', email: 'Asha@Acme.in' }),
    person({ id: 'c', companyId: 'c1', name: 'Mr. Ravi  Kumar' }),
    person({ id: 'd', companyId: 'c2', name: 'Ravi Kumar', phone: '12345' }),
  ]
  const me = person({ id: 'x', companyId: 'c1', name: 'ravi kumar', phone: '09822012345', email: ' asha@acme.in ' })
  const found = findDuplicateContacts(me, list, [])
  assert.deepEqual(found.map(f => [f.contact.id, f.reasons]), [['a', ['phone', 'name']], ['b', ['email']], ['c', ['name']]])
  // Itself is never a duplicate; short numbers and blank emails don't match.
  assert.deepEqual(findDuplicateContacts(list[0], list, []).map(f => f.contact.id), ['c'])
  assert.deepEqual(findDuplicateContacts(person({ phone: '12345', name: 'Nobody' }), list, []), [])
})

test('similar company names', () => {
  const cos = [
    { ...emptyCompany(), id: '1', name: 'Zenith Labs India Ltd.' },
    { ...emptyCompany(), id: '2', name: 'Corvex' },
    { ...emptyCompany(), id: '3', name: 'Synthera' },
    { ...emptyCompany(), id: '4', name: 'Acme Systems (I) Pvt. Ltd.' },
  ]
  assert.equal(normCompanyName('Zenith Labs India Pvt Ltd'), 'zenith labs')
  assert.equal(normCompanyName('M & M Co.'), 'm and m')
  assert.deepEqual(similarCompanies('Zenith Labs India Pvt Ltd', cos).map(c => c.id), ['1'])
  assert.deepEqual(similarCompanies('Corvex Limited', cos).map(c => c.id), ['2'])
  assert.deepEqual(similarCompanies('Solvane', cos), [])
  assert.deepEqual(similarCompanies('ACME SYSTEM', cos).map(c => c.id), ['4'])
  assert.deepEqual(similarCompanies('Acme Systems', cos, '4'), [])
  assert.deepEqual(similarCompanies('', cos), [])
  assert.equal(levenshtein('kitten', 'sitting'), 3)
})
