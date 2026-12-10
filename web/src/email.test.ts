import { test } from 'node:test'
import assert from 'node:assert/strict'
import { fillTemplate, firstName, gmailUrl, mailtoUrl } from './email.ts'

const ctx = { name: 'Mr. Amit Kumar', company: 'ACME LTD', designation: 'IT HEAD', date: '2026-12-10', stage: 'FOLLOWUP' }

test('fills every blank', () => {
  assert.equal(fillTemplate('Dear {first name}, {name} {company} {designation} {date} {stage}', ctx),
    'Dear Amit, Mr. Amit Kumar ACME LTD IT HEAD 10-12-2026 FOLLOWUP')
})

test('ignores case and spaces in blanks, keeps unknown ones', () => {
  assert.equal(fillTemplate('{First Name} { COMPANY } {other}', ctx), 'Amit ACME LTD {other}')
})

test('first name drops a title', () => {
  assert.equal(firstName('Dr Priya Naik'), 'Priya')
  assert.equal(firstName('Ravi'), 'Ravi')
  assert.equal(firstName(''), '')
})

test('Gmail and mailto links carry To, subject and body', () => {
  const g = new URL(gmailUrl('a@b.com', 'Hi & bye', 'Line 1\nLine 2'))
  assert.equal(g.searchParams.get('to'), 'a@b.com')
  assert.equal(g.searchParams.get('su'), 'Hi & bye')
  assert.equal(g.searchParams.get('body'), 'Line 1\nLine 2')
  assert.equal(mailtoUrl('a@b.com', 'Hi & bye', 'L1\nL2'), 'mailto:a@b.com?subject=Hi%20%26%20bye&body=L1%0D%0AL2')
})
