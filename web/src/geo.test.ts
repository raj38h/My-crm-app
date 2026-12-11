import { test } from 'node:test'
import assert from 'node:assert/strict'
import { directionsUrl, fitWithin, inGoa, isShortMapLink, parseLatLng } from './geo.ts'

test('parseLatLng reads Google Maps links, geo: and plain coordinates', () => {
  assert.deepEqual(parseLatLng('https://www.google.com/maps/place/X/@15.49,73.82,17z/data=!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d15.4912!4d73.8271'), { lat: 15.4912, lng: 73.8271 })
  assert.deepEqual(parseLatLng('https://maps.google.com/?q=15.5,73.9'), { lat: 15.5, lng: 73.9 })
  assert.deepEqual(parseLatLng('https://www.google.com/maps/search/?api=1&query=15.5%2C73.9'), { lat: 15.5, lng: 73.9 })
  assert.deepEqual(parseLatLng('15.4989, 73.8278'), { lat: 15.4989, lng: 73.8278 })
  assert.deepEqual(parseLatLng('15.4989 73.8278'), { lat: 15.4989, lng: 73.8278 })
  assert.deepEqual(parseLatLng('geo:15.1,73.2?q=x'), { lat: 15.1, lng: 73.2 })
  assert.deepEqual(parseLatLng('https://www.google.com/maps/@15.3,74.1,12z'), { lat: 15.3, lng: 74.1 })
  assert.deepEqual(parseLatLng('https://www.google.com/maps/dir/?api=1&destination=15.2,73.95'), { lat: 15.2, lng: 73.95 })
  assert.deepEqual(parseLatLng('https://www.google.com/maps?ll=-15.2,-73.95&z=10'), { lat: -15.2, lng: -73.95 })
})

test('parseLatLng rejects short links, text and points off the globe', () => {
  assert.equal(parseLatLng('https://maps.app.goo.gl/abc'), null)
  assert.equal(parseLatLng('https://goo.gl/maps/abc'), null)
  assert.equal(parseLatLng('hello'), null)
  assert.equal(parseLatLng('95,10'), null)
  assert.equal(parseLatLng('10,190'), null)
  assert.equal(parseLatLng(''), null)
  assert.ok(isShortMapLink('https://maps.app.goo.gl/abc'))
  assert.ok(!isShortMapLink('https://www.google.com/maps/@15.3,74.1,12z'))
})

test('directions link and photo size', () => {
  assert.equal(directionsUrl(15.5, 73.9), 'https://www.google.com/maps/dir/?api=1&destination=15.5,73.9')
  assert.deepEqual(fitWithin(4000, 3000, 1600), { w: 1600, h: 1200 })
  assert.deepEqual(fitWithin(3000, 4000, 1600), { w: 1200, h: 1600 })
  assert.deepEqual(fitWithin(800, 600, 1600), { w: 800, h: 600 })
  assert.deepEqual(fitWithin(1600, 1600, 1600), { w: 1600, h: 1600 })
  assert.deepEqual(fitWithin(4032, 1, 1600), { w: 1600, h: 1 })
})

test('inGoa keeps pins to Goa', () => {
  assert.ok(inGoa({ lat: 15.364466, lng: 73.939253 })) // Verna
  assert.ok(inGoa({ lat: 15.6841, lng: 73.796153 })) // Tuem
  assert.ok(inGoa({ lat: 15.0, lng: 74.1 })) // Canacona side
  assert.ok(!inGoa({ lat: 17.03, lng: 73.4 })) // Lote, Maharashtra
  assert.ok(!inGoa({ lat: 19.07, lng: 72.88 })) // Mumbai
  assert.ok(!inGoa({ lat: 15.85, lng: 74.5 })) // Belagavi
  assert.ok(!inGoa({ lat: 14.8, lng: 74.13 })) // Karwar
})
