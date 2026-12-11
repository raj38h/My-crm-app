import { useEffect, useMemo, useRef, useState } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { GOA, directionsUrl } from './geo.ts'
import { competitorText, type Company } from './model.ts'

const GREEN = '#1fa855'
const ORANGE = '#f28c28'

/**
 * Companies on an OpenStreetMap map: green = has an A/C ID, orange = not yet.
 * Tap a pin for Add to plan, Directions and Edit location.
 */
export function MapView({ companies, onAddToPlan, onEditCompany }: {
  companies: Company[]; onAddToPlan: (c: Company) => void; onEditCompany: (c: Company) => void
}) {
  const box = useRef<HTMLDivElement>(null)
  const map = useRef<L.Map | null>(null)
  const pins = useRef<L.LayerGroup | null>(null)
  const me = useRef<L.CircleMarker | null>(null)
  const fitted = useRef(false)
  const [picked, setPicked] = useState<Company | null>(null)
  const [showMissing, setShowMissing] = useState(false)
  const [msg, setMsg] = useState('')
  const placed = useMemo(() => companies.filter(c => c.lat != null && c.lng != null), [companies])
  const missing = useMemo(() => companies.filter(c => c.lat == null || c.lng == null).sort((a, b) => a.name.localeCompare(b.name)), [companies])

  // The map is made once and removed when the tab closes.
  useEffect(() => {
    if (!box.current) return
    const m = L.map(box.current, { zoomControl: true }).setView([GOA.lat, GOA.lng], 10)
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19, attribution: '© <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors',
    }).addTo(m)
    pins.current = L.layerGroup().addTo(m)
    map.current = m
    return () => { m.remove(); map.current = null; pins.current = null; me.current = null; fitted.current = false }
  }, [])

  // Pins follow the company list; the view fits them the first time.
  useEffect(() => {
    const m = map.current, layer = pins.current
    if (!m || !layer) return
    layer.clearLayers()
    for (const c of placed) {
      const color = c.crmAccountNo.trim() ? GREEN : ORANGE
      L.circleMarker([c.lat!, c.lng!], { radius: 9, color: '#fff', weight: 2, fillColor: color, fillOpacity: 0.95 })
        .bindTooltip(c.name).on('click', () => setPicked(c)).addTo(layer)
    }
    if (!fitted.current && placed.length) {
      fitted.current = true
      if (placed.length === 1) m.setView([placed[0].lat!, placed[0].lng!], 14)
      else m.fitBounds(L.latLngBounds(placed.map(c => [c.lat!, c.lng!] as [number, number])), { padding: [30, 30], maxZoom: 15 })
    }
    setPicked(p => (p ? companies.find(c => c.id === p.id) ?? null : null))
  }, [placed, companies])

  const myLocation = () => {
    if (!navigator.geolocation) { setMsg("This browser can't share your location."); return }
    setMsg('Finding your location…')
    navigator.geolocation.getCurrentPosition(pos => {
      setMsg('')
      const at: [number, number] = [pos.coords.latitude, pos.coords.longitude]
      const m = map.current
      if (!m) return
      me.current?.remove()
      me.current = L.circleMarker(at, { radius: 8, color: '#fff', weight: 3, fillColor: '#2b6fd6', fillOpacity: 1 }).bindTooltip('You are here').addTo(m)
      m.setView(at, Math.max(m.getZoom(), 13))
    }, e => setMsg(`Couldn't get your location. ${e.message}`.trim()), { enableHighAccuracy: true, timeout: 15000 })
  }

  const comp = picked ? competitorText(picked) : ''
  return (
    <section className="panel">
      <div className="panel-head wrap">
        <h2>Map <span className="muted">· {placed.length} of {companies.length} companies on the map</span></h2>
        <div className="row gap">
          <span className="legend"><i style={{ background: GREEN }} /> A/C ID <i style={{ background: ORANGE }} /> No A/C ID</span>
          <button className="btn soft" onClick={myLocation}>📍 My location</button>
          <button className={'btn soft' + (showMissing ? ' on' : '')} onClick={() => setShowMissing(!showMissing)}>Not on map ({missing.length})</button>
        </div>
      </div>
      {msg && <p className="muted">{msg}</p>}
      <div ref={box} className="map" />
      {picked && (
        <div className="card map-card">
          <div className="card-head">
            <div className="grow">
              <div className="name">{picked.name}</div>
              <div className="sub">{picked.crmAccountNo ? `A/C ${picked.crmAccountNo}` : 'No A/C ID'}{picked.city ? ` · ${picked.city}` : ''}</div>
            </div>
            <button className="icon" title="Close" onClick={() => setPicked(null)}>✕</button>
          </div>
          {comp && <div className="sub">Competitors · {comp}</div>}
          <div className="row gap top-gap">
            <button className="btn primary small" onClick={() => onAddToPlan(picked)}>+ Add to plan</button>
            <a className="btn soft small" target="_blank" rel="noopener" href={directionsUrl(picked.lat!, picked.lng!)}>Directions</a>
            <button className="btn soft small" onClick={() => onEditCompany(picked)}>Edit location</button>
          </div>
        </div>
      )}
      {showMissing && (
        <div className="top-gap">
          <h3 className="todo-head">Not on the map <span className="chip">{missing.length}</span></h3>
          {!missing.length && <div className="empty">Every company has a location.</div>}
          <div className="cards two">
            {missing.map(c => (
              <div className="card row gap" key={c.id}>
                <div className="grow">
                  <div className="name">{c.name}</div>
                  <div className="sub">{c.crmAccountNo ? `A/C ${c.crmAccountNo}` : 'No A/C ID'}</div>
                </div>
                <button className="btn soft small" onClick={() => onEditCompany(c)}>Set location</button>
              </div>
            ))}
          </div>
        </div>
      )}
    </section>
  )
}
