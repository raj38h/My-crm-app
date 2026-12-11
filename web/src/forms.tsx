import { useState } from 'react'
import * as api from './api.ts'
import { fillFromCard, parseCard } from './card.ts'
import { findDuplicateContacts, similarCompanies, type Duplicate } from './dupes.ts'
import { inGoa, isShortMapLink, latLngText, OUTSIDE_GOA, parseLatLng } from './geo.ts'
import {
  CONTACT_DEPARTMENTS, CONTACT_TITLES, OWNERSHIP_TYPES, companyByName, emailProblem, emptyCompany, fillFromPhone, rawDataMissing,
  type Company, type Contact, type PhoneContact,
} from './model.ts'
import { Field, OptionSelect } from './ui.tsx'

// ---------------- Company ----------------

/** "Looks like: X, Y" for a new company name that is close to ones already in the app. */
export function SimilarHint({ name, companies, excludeId, action, onPick }: {
  name: string; companies: Company[]; excludeId?: string; action?: string; onPick?: (c: Company) => void
}) {
  const exact = companyByName(companies, name)
  const list = similarCompanies(name, companies, excludeId).filter(c => c.id !== exact?.id).slice(0, 4)
  if (!list.length) return null
  return (
    <div className="note warn-note">
      <span>Looks like: {list.map(c => c.name).join(', ')}</span>
      {onPick && <span className="row gap">{list.map(c =>
        <button key={c.id} type="button" className="link" onClick={() => onPick(c)}>{action ?? 'Use'} {c.name}</button>)}</span>}
    </div>
  )
}

/** Where the company is: a pasted Google Maps link or "lat, lng", or this device's location. */
function LocationField({ c, setC }: { c: Company; setC: (f: (c: Company) => Company) => void }) {
  const has = c.lat != null && c.lng != null
  const [text, setText] = useState(has ? latLngText({ lat: c.lat!, lng: c.lng! }) : '')
  const [msg, setMsg] = useState('')
  const read = (t: string) => {
    setText(t)
    if (!t.trim()) { setMsg(''); return }
    if (isShortMapLink(t)) { setMsg("Short links can't be read in the browser: open it, then copy the long link from the address bar (or use the phone app)."); return }
    const p = parseLatLng(t)
    if (!p) { setMsg('No location found in that. Paste a Google Maps link or "lat, lng".'); return }
    if (!inGoa(p)) { setMsg(OUTSIDE_GOA); return }
    setMsg('')
    setC(x => ({ ...x, lat: p.lat, lng: p.lng }))
  }
  const here = () => {
    if (!navigator.geolocation) { setMsg("This browser can't share your location."); return }
    setMsg('Finding your location…')
    navigator.geolocation.getCurrentPosition(
      pos => {
        const p = { lat: pos.coords.latitude, lng: pos.coords.longitude }
        if (!inGoa(p)) { setMsg("You're outside Goa right now. Pins are for Goa only."); return }
        setText(latLngText(p)); setMsg(''); setC(x => ({ ...x, ...p }))
      },
      e => setMsg(`Couldn't get your location. ${e.message}`.trim()),
      { enableHighAccuracy: true, timeout: 15000 },
    )
  }
  return (
    <Field label="Location">
      <input className="input" placeholder="Paste a Google Maps link or lat, lng" value={text} onChange={e => read(e.target.value)} />
      {msg ? <span className="error-text">{msg}</span>
        : has && <span className="muted">📍 {latLngText({ lat: c.lat!, lng: c.lng! })}</span>}
      <span className="row gap">
        <button type="button" className="btn soft small" onClick={here}>Use my current location</button>
        {has && <button type="button" className="btn soft small" onClick={() => { setText(''); setMsg(''); setC(x => ({ ...x, lat: null, lng: null })) }}>Clear</button>}
      </span>
    </Field>
  )
}

export function CompanyForm({ initial, contacts, companies, onSave, onCancel, onDelete, onTimeline, onOpenOther }: {
  initial: Company; contacts: Contact[]; companies: Company[]; onSave: (c: Company) => void; onCancel: () => void
  onDelete?: () => void; onTimeline?: () => void; onOpenOther?: (c: Company) => void
}) {
  const [c, setC] = useState(initial)
  const f = (k: keyof Company, label: string) => (
    <Field label={label}><input className="input" value={String(c[k] ?? '')} onChange={e => setC({ ...c, [k]: e.target.value })} /></Field>
  )
  return (
    <>
      {onTimeline && <div className="row gap"><button className="btn soft small" onClick={onTimeline}>🕑 Timeline</button></div>}
      {f('name', 'Company name')}
      {!initial.id && <SimilarHint name={c.name} companies={companies} action="Open" onPick={onOpenOther} />}
      <Field label="Type of customer">
        <div className="chips">{['New', 'Existing'].map(t =>
          <button key={t} className={'chip' + (c.customerType === t ? ' sel' : '')} onClick={() => setC({ ...c, customerType: t })}>{t}</button>)}
        </div>
      </Field>
      <div className="grid2">
        {f('crmAccountNo', 'A/C ID')}{f('industry', 'Industry')}
        {f('contactName', 'Default contact')}
        <Field label="Designation"><OptionSelect options={CONTACT_TITLES} value={c.designation} onChange={s => setC({ ...c, designation: s })} /></Field>
        {f('cin', 'CIN')}{f('gstin', 'GSTIN')}
      </div>
      {f('subIndustry', 'Sub-industry')}
      {f('consultant', 'Consultant / project')}
      <Field label="Ownership">
        <div className="chips">{OWNERSHIP_TYPES.map(t =>
          <button key={t} className={'chip' + (c.ownership === t ? ' sel' : '')} onClick={() => setC({ ...c, ownership: c.ownership === t ? '' : t })}>{t[0] + t.slice(1).toLowerCase()}</button>)}
        </div>
      </Field>
      <Field label="Annual revenue (INR)"><input className="input" inputMode="numeric" value={c.annualRevenue ?? ''} onChange={e => { const d = e.target.value.replace(/\D/g, '').slice(0, 15); setC({ ...c, annualRevenue: d ? Number(d) : null }) }} /></Field>
      <Field label="Number of employees"><input className="input" inputMode="numeric" value={c.employees ?? ''} onChange={e => { const d = e.target.value.replace(/\D/g, '').slice(0, 7); setC({ ...c, employees: d ? Number(d) : null }) }} /></Field>
      {f('website', 'Website')}
      <div className="grid2">
        {f('city', 'City')}
        <Field label="PIN code"><input className="input" inputMode="numeric" value={c.pincode} onChange={e => setC({ ...c, pincode: e.target.value.replace(/\D/g, '').slice(0, 6) })} /></Field>
      </div>
      <LocationField c={c} setC={setC} />
      <p className="muted small-gap">What they use today (only for you: never in the CRM or the sheets).</p>
      {f('compCameras', 'Competitor – Cameras')}
      {f('compTelecom', 'Competitor – Telecom')}
      {f('compAccess', 'Competitor – Access control')}
      {!c.crmAccountNo.trim() && (() => {
        const missing = rawDataMissing(c, contacts)
        return <p className="muted">{c.rawDataStatus ? `CRM Raw Data: ${c.rawDataStatus}${c.rawDataNo ? ` (${c.rawDataNo})` : ''}`
          : missing.length ? `For CRM Raw Data, still needed: ${missing.join(', ')}` : 'Ready for CRM Raw Data'}</p>
      })()}
      <div className="row gap end">
        {onDelete && <button className="btn danger" onClick={onDelete}>Delete</button>}
        <span className="grow" />
        <button className="btn soft" onClick={onCancel}>Cancel</button>
        <button className="btn primary" disabled={!c.name.trim()} onClick={() => onSave(c)}>Save</button>
      </div>
    </>
  )
}

// ---------------- Contact ----------------

/**
 * Saves a contact, adding its company first when it was typed in as new (or reusing one with that name).
 * A website read from a business card goes on that new company. Returns the line to show:
 * Raw Data goes on the list when the company has no A/C ID.
 */
export async function saveContactAndCompany(c: Contact, isNew: boolean, newCompany: string, companies: Company[], website = ''): Promise<string> {
  let co = c.companyId ? companies.find(x => x.id === c.companyId) : undefined
  let added = false
  if (newCompany.trim()) {
    co = companyByName(companies, newCompany)
    if (!co) {
      const id = await api.addCompany(newCompany)
      co = { ...emptyCompany(), id, name: newCompany.trim() }
      added = true
      if (website.trim()) await api.setCompanyWebsite(id, website)
    }
    c = { ...c, companyId: co.id }
  }
  await api.saveContact(c, isNew)
  const who = c.name.trim()
  if (!isNew) return `${who} saved`
  if (co && !co.crmAccountNo.trim()) return `${who} added${added ? ` with new company ${co.name}` : ''}. Raw Data is now on the list for ${co.name}.`
  return `${who} added`
}

/** The browser's contact picker (Chrome on Android); undefined where the browser has none. */
type ContactsManager = { select: (props: string[], opts: { multiple: boolean }) => Promise<{ name?: string[]; tel?: string[]; email?: string[] }[]> }
const phoneContacts = (): ContactsManager | undefined => (navigator as unknown as { contacts?: ContactsManager }).contacts

const NEW_COMPANY = '__new'
const REASON: Record<string, string> = { phone: 'Same phone as', email: 'Same email as', name: 'Same name at this company:' }

/** Text read from a photo of a business card, on this device (the photo isn't uploaded). */
async function readCard(file: File): Promise<string> {
  const { createWorker } = await import('tesseract.js')
  const worker = await createWorker('eng')
  try { return (await worker.recognize(file)).data.text } finally { await worker.terminate() }
}

/** Warning for possible duplicates. It never blocks saving and never merges. */
function DuplicateWarning({ dupes, companies, onOpen }: { dupes: Duplicate[]; companies: Company[]; onOpen?: (c: Contact) => void }) {
  if (!dupes.length) return null
  const coName = (id: string | null) => companies.find(x => x.id === id)?.name ?? ''
  return (
    <div className="card warn-card">
      <div className="strong">Possible duplicate</div>
      {dupes.slice(0, 5).map(d => (
        <div className="row gap" key={d.contact.id}>
          <span className="grow">{d.reasons.map(r => REASON[r]).join(' · ')} <b>{d.contact.name}</b>{coName(d.contact.companyId) ? ` (${coName(d.contact.companyId)})` : ''}</span>
          {onOpen && <button type="button" className="link" onClick={() => onOpen(d.contact)}>Open</button>}
        </div>
      ))}
    </div>
  )
}

/**
 * A new or edited contact. A company can be typed in when it isn't in the app yet; it is added on Save,
 * so the contact's Raw Data goes on the list like any other.
 */
export function ContactForm({ initial, companies, contacts, onSave, onCancel, onDelete, onOpenContact }: {
  initial: Contact; companies: Company[]; contacts: Contact[]
  onSave: (c: Contact, newCompany: string, website: string) => void; onCancel: () => void; onDelete?: () => void
  onOpenContact?: (c: Contact) => void
}) {
  const [c, setC] = useState(initial)
  const [newCo, setNewCo] = useState<string | null>(null)
  const [website, setWebsite] = useState('')
  const [pickError, setPickError] = useState('')
  const [scanning, setScanning] = useState(false)
  const picker = phoneContacts()
  const fill = (filled: { contact: Contact; newCompany: string }) => {
    setC(filled.contact)
    if (filled.newCompany && newCo === null) setNewCo(filled.newCompany)
  }
  const importFromPhone = async () => {
    setPickError('')
    try {
      const [p] = await picker!.select(['name', 'tel', 'email'], { multiple: false })
      if (!p) return
      const picked: PhoneContact = { name: p.name?.[0] ?? '', phones: p.tel ?? [], emails: p.email ?? [], company: '', title: '' }
      fill(fillFromPhone(c, picked, companies))
    } catch (e) { setPickError(`Couldn't open your phone's contacts. ${e instanceof Error ? e.message : ''}`.trim()) }
  }
  const scan = async (file: File) => {
    setPickError(''); setScanning(true)
    try {
      const card = parseCard(await readCard(file))
      const filled = fillFromCard(c, card, companies)
      fill(filled)
      if (filled.newCompany && card.website) setWebsite(card.website)
      if (!card.name && !card.phones.length && !card.emails.length) setPickError("Couldn't read much from that card. Try a sharper, straight photo.")
    } catch (e) { setPickError(`Couldn't read the card. ${e instanceof Error ? e.message : ''}`.trim()) } finally { setScanning(false) }
  }
  const typedCo = newCo?.trim() ?? ''
  const noCompany = newCo === null ? !c.companyId : !typedCo
  const dupes = findDuplicateContacts(newCo !== null ? { ...c, companyId: null } : c, contacts, companies)
  return (
    <>
      {initial.id === '' && (
        <div className="row gap">
          {picker && <button className="btn soft" onClick={importFromPhone}>📇 Import from phone</button>}
          <label className={'btn soft' + (scanning ? ' disabled' : '')}>
            {scanning ? 'Reading card…' : '🪪 Scan card'}
            <input type="file" accept="image/*" capture="environment" hidden disabled={scanning} onChange={e => {
              const f = e.target.files?.[0]
              e.target.value = ''
              if (f) scan(f)
            }} />
          </label>
          <span className="muted">Fills the form. Check it before saving.</span>
        </div>
      )}
      {pickError && <p className="error-text">{pickError}</p>}
      <DuplicateWarning dupes={dupes} companies={companies} onOpen={onOpenContact} />
      <Field label="Name"><input className="input" value={c.name} onChange={e => setC({ ...c, name: e.target.value })} /></Field>
      <Field label="Company">
        <select className="input" value={newCo !== null ? NEW_COMPANY : c.companyId ?? ''}
          onChange={e => {
            if (e.target.value === NEW_COMPANY) { setNewCo(''); return }
            setNewCo(null); setC({ ...c, companyId: e.target.value || null })
          }}>
          <option value="">— Choose company —</option>
          <option value={NEW_COMPANY}>+ New company (not in my list)</option>
          {[...companies].sort((a, b) => a.name.localeCompare(b.name)).map(co => <option key={co.id} value={co.id}>{co.name}</option>)}
        </select>
      </Field>
      {newCo !== null && (
        <Field label="New company name">
          <input className="input" autoFocus value={newCo} onChange={e => setNewCo(e.target.value)} placeholder="As in the CRM, e.g. ACME PRIVATE LIMITED" />
        </Field>
      )}
      {newCo !== null && typedCo && companyByName(companies, typedCo) && <p className="muted">{typedCo} is already in your list, so the contact goes there.</p>}
      {newCo !== null && typedCo && <SimilarHint name={typedCo} companies={companies} onPick={co => { setNewCo(null); setWebsite(''); setC({ ...c, companyId: co.id }) }} />}
      {newCo !== null && website && <p className="muted">Website from the card ({website}) goes on the new company.</p>}
      {noCompany && <p className="muted">Pick or add a company so Raw Data can be created for this contact.</p>}
      <div className="grid2">
        <Field label="Department"><OptionSelect options={CONTACT_DEPARTMENTS} value={c.department} onChange={s => setC({ ...c, department: s })} /></Field>
        <Field label="Designation"><OptionSelect options={CONTACT_TITLES} value={c.designation} onChange={s => setC({ ...c, designation: s })} /></Field>
      </div>
      <div className="grid2">
        <Field label="Phone"><input className="input" type="tel" value={c.phone} onChange={e => setC({ ...c, phone: e.target.value })} /></Field>
        <Field label="Company email"><input className="input" type="email" value={c.email} onChange={e => setC({ ...c, email: e.target.value.trim() })} /></Field>
      </div>
      {emailProblem(c.email) && <p className="error-text">{emailProblem(c.email)}</p>}
      <div className="row gap end">
        {onDelete && <button className="btn danger" onClick={onDelete}>Delete</button>}
        <span className="grow" />
        <button className="btn soft" onClick={onCancel}>Cancel</button>
        <button className="btn primary" disabled={!c.name.trim() || !!emailProblem(c.email) || (initial.id === '' && noCompany)}
          onClick={() => onSave(newCo !== null ? { ...c, companyId: null } : c, typedCo, newCo !== null ? website : '')}>{dupes.length ? 'Save anyway' : 'Save'}</button>
      </div>
    </>
  )
}
