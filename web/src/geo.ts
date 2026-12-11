/** Map helpers: reading a place from a Google Maps link, directions links, photo sizes. Same as Geo.kt. */

export interface LatLng { lat: number; lng: number }

const NUM = '(-?\\d{1,3}(?:\\.\\d+)?)'

/** A point, or null when it is off the globe. */
function point(lat: string, lng: string): LatLng | null {
  const a = Number(lat), b = Number(lng)
  if (!Number.isFinite(a) || !Number.isFinite(b) || Math.abs(a) > 90 || Math.abs(b) > 180) return null
  return { lat: a, lng: b }
}

/** maps.app.goo.gl / goo.gl/maps links only redirect: the browser can't follow them (the phone app does). */
export const isShortMapLink = (text: string) => /(^|\/\/|\.)(maps\.app\.goo\.gl|goo\.gl\/maps)(\/|$)/i.test(text.trim())

/**
 * Coordinates from a pasted Google Maps link, a geo: link or plain "lat, lng". null when there are none
 * (short links are null too). "!3d…!4d…" is the place itself, so it wins over "@…" (where the map was looking).
 */
export function parseLatLng(text: string): LatLng | null {
  const t = text.trim()
  if (!t || isShortMapLink(t)) return null
  let d = t
  try { d = decodeURIComponent(t) } catch { /* keep as typed */ }
  const pin = d.match(new RegExp(`!3d${NUM}!4d${NUM}`))
  if (pin) return point(pin[1], pin[2])
  const at = d.match(new RegExp(`@${NUM},${NUM}`))
  if (at) return point(at[1], at[2])
  const q = d.match(new RegExp(`[?&](?:q|query|ll|destination|center)=${NUM}\\s*,\\s*${NUM}`))
  if (q) return point(q[1], q[2])
  const geo = d.match(new RegExp(`^geo:${NUM},${NUM}`, 'i'))
  if (geo) return point(geo[1], geo[2])
  const plain = d.match(new RegExp(`^${NUM}\\s*[,\\s]\\s*${NUM}$`))
  if (plain) return point(plain[1], plain[2])
  return null
}

/** "15.49120, 73.82710" */
export const latLngText = (p: LatLng) => `${p.lat.toFixed(5)}, ${p.lng.toFixed(5)}`

/** Google Maps directions to a point (opens the Maps app on a phone). */
export const directionsUrl = (lat: number, lng: number) => `https://www.google.com/maps/dir/?api=1&destination=${lat},${lng}`

/** Company pins must be in Goa (Raj's area). A box around the state; same as Geo.kt and the DB check. */
export const GOA_BOUNDS = { south: 14.85, north: 15.82, west: 73.65, east: 74.35 }

export const inGoa = (p: LatLng) =>
  p.lat >= GOA_BOUNDS.south && p.lat <= GOA_BOUNDS.north && p.lng >= GOA_BOUNDS.west && p.lng <= GOA_BOUNDS.east

export const OUTSIDE_GOA = "That place is outside Goa. Pins are for Goa only."

/** Where the map starts: Goa. */
export const GOA: LatLng = { lat: 15.4, lng: 73.95 }

/** Size to draw a photo at so its long side is at most `max` px (never enlarged). */
export function fitWithin(w: number, h: number, max: number): { w: number; h: number } {
  if (w <= 0 || h <= 0) return { w: 0, h: 0 }
  const long = Math.max(w, h)
  if (long <= max) return { w, h }
  const k = max / long
  return { w: Math.max(1, Math.round(w * k)), h: Math.max(1, Math.round(h * k)) }
}
