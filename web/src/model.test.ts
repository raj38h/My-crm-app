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
