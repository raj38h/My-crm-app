import { useState } from 'react'
import * as api from './api.ts'
import { clockTime, firstName, thankYouText, waNumber } from './model.ts'
import { Modal, type Run } from './ui.tsx'

/** "Thank you on WhatsApp": an editable message that opens WhatsApp for Raj to send. Nothing is sent by the app. */
export function ThankYouButton({ contactName, phone, company, ownerName }: { contactName: string; phone: string; company: string; ownerName: string }) {
  const [text, setText] = useState<string | null>(null)
  const no = waNumber(phone)
  return (
    <>
      <button type="button" className="btn soft small" disabled={!no} title={no ? '' : 'Add the contact number first'}
        onClick={() => setText(thankYouText(firstName(contactName), company, ownerName))}>💬 Thank you on WhatsApp</button>
      {!no && <span className="sub"> Needs a contact number</span>}
      {text !== null && (
        <Modal title="Thank you on WhatsApp" onClose={() => setText(null)}>
          <p className="muted">To {contactName || 'the contact'} · +{no}. Edit it, then send it in WhatsApp.</p>
          <textarea className="input area tall" value={text} onChange={e => setText(e.target.value)} />
          <div className="row gap end">
            <button className="btn soft" onClick={() => setText(null)}>Cancel</button>
            <a className="btn wa" target="_blank" rel="noopener" href={`https://wa.me/${no}?text=${encodeURIComponent(text)}`}
              onClick={() => setText(null)}>Open WhatsApp</a>
          </div>
        </Modal>
      )}
    </>
  )
}

export interface CheckTimes { id?: string; checkinAt?: string | null; checkoutAt?: string | null }

/** "In 10:42 · Out 11:30"; '' when neither is set. */
export const checkText = (v: CheckTimes) =>
  [v.checkinAt && `In ${clockTime(v.checkinAt)}`, v.checkoutAt && `Out ${clockTime(v.checkoutAt)}`].filter(Boolean).join(' · ')

/** Check in / Check out buttons: save the time now on the saved visit row (no location is kept). */
export function CheckInOut({ v, run, onChange }: { v: CheckTimes; run: Run; onChange: (field: 'checkinAt' | 'checkoutAt', iso: string | null) => void }) {
  if (!v.id) return <span className="sub">Check in/out: save the plan first</span>
  const set = (field: 'checkin_at' | 'checkout_at', iso: string | null) => run(async () => {
    await api.setCheck(v.id!, field, iso)
    onChange(field === 'checkin_at' ? 'checkinAt' : 'checkoutAt', iso)
  })
  return (
    <span className="row gap">
      {!v.checkinAt && <button type="button" className="btn soft small" onClick={() => set('checkin_at', new Date().toISOString())}>⏱ Check in</button>}
      {v.checkinAt && !v.checkoutAt && <button type="button" className="btn soft small" onClick={() => set('checkout_at', new Date().toISOString())}>⏱ Check out</button>}
      {checkText(v) && <span className="strong">{checkText(v)}</span>}
      {(v.checkinAt || v.checkoutAt) && (
        <button type="button" className="link small-link" onClick={() => set(v.checkoutAt ? 'checkout_at' : 'checkin_at', null)}>
          clear {v.checkoutAt ? 'out' : 'in'}
        </button>
      )}
    </span>
  )
}
