import { useEffect, useRef, useState } from 'react'
import * as api from './api.ts'
import type { Photo } from './model.ts'
import { compressPhoto } from './compress.ts'
import { Modal, download, type Run, type Say } from './ui.tsx'

/** Signed links for photos (they last an hour), fetched once per path. */
function usePhotoUrls(photos: Photo[]) {
  const [urls, setUrls] = useState<Record<string, string>>({})
  useEffect(() => {
    let alive = true
    for (const p of photos) {
      if (urls[p.path]) continue
      api.photoUrl(p.path).then(u => alive && setUrls(m => ({ ...m, [p.path]: u })), () => {})
    }
    return () => { alive = false }
  }, [photos]) // eslint-disable-line react-hooks/exhaustive-deps
  return urls
}

const fileName = (p: Photo) => `visit-photo-${(p.createdAt || '').slice(0, 10) || 'site'}-${p.id.slice(0, 6)}.jpg`

async function photoBlob(url: string) {
  const res = await fetch(url)
  if (!res.ok) throw new Error(`Couldn't load the photo (${res.status})`)
  return res.blob()
}

/** Thumbnails of photos; tap one to open it full size with Download, Share and Delete. */
export function PhotoGrid({ photos, run, say, onDeleted }: { photos: Photo[]; run: Run; say: Say; onDeleted: () => void }) {
  const urls = usePhotoUrls(photos)
  const [open, setOpen] = useState<Photo | null>(null)
  if (!photos.length) return null
  const url = open ? urls[open.path] : ''
  return (
    <>
      <div className="thumbs">
        {photos.map(p => (
          <button key={p.id} className="thumb" onClick={() => setOpen(p)} title="Open photo">
            {urls[p.path] ? <img src={urls[p.path]} alt="Site photo" loading="lazy" /> : <span className="muted">…</span>}
          </button>
        ))}
      </div>
      {open && (
        <Modal title="Site photo" onClose={() => setOpen(null)} wide>
          {url ? <img className="photo-full" src={url} alt="Site photo" /> : <div className="empty">Loading…</div>}
          <div className="row gap end">
            <button className="btn danger" onClick={() => {
              if (!confirm('Delete this photo?')) return
              run(async () => { await api.deletePhoto(open); setOpen(null); onDeleted(); say('Photo deleted') })
            }}>Delete</button>
            <span className="grow" />
            <button className="btn soft" disabled={!url} onClick={() => run(async () => download(fileName(open), await photoBlob(url)))}>Download</button>
            <button className="btn wa" disabled={!url} onClick={() => run(async () => {
              const file = new File([await photoBlob(url)], fileName(open), { type: 'image/jpeg' })
              // The share sheet (pick WhatsApp there); where a browser can't share files, it downloads instead.
              if (navigator.canShare?.({ files: [file] })) {
                try { await navigator.share({ files: [file] }) } catch (e) { if ((e as Error).name !== 'AbortError') throw e }
              } else { download(file.name, file); say('Downloaded: share it from your files') }
            })}>Share</button>
          </div>
        </Modal>
      )}
    </>
  )
}

/** Photos of one saved visit, with Add photo (camera or gallery, several at once). */
export function VisitPhotos({ visitId, companyId, run, say }: { visitId: string; companyId: string | null; run: Run; say: Say }) {
  const [photos, setPhotos] = useState<Photo[]>([])
  const input = useRef<HTMLInputElement>(null)
  const load = () => run(async () => setPhotos(await api.visitPhotos({ visitId })))
  useEffect(() => { load() }, [visitId]) // eslint-disable-line react-hooks/exhaustive-deps
  const add = (files: File[]) => run(async () => {
    for (const f of files) await api.addVisitPhoto(visitId, companyId, await compressPhoto(f))
    setPhotos(await api.visitPhotos({ visitId }))
    say(files.length === 1 ? 'Photo added' : `${files.length} photos added`)
  })
  return (
    <div className="field">
      <span className="label">Site photos</span>
      <PhotoGrid photos={photos} run={run} say={say} onDeleted={load} />
      <div>
        <button type="button" className="btn soft small" onClick={() => input.current?.click()}>📷 Add photo</button>
        {/* No capture attribute: the phone asks camera or gallery. */}
        <input ref={input} type="file" accept="image/*" multiple hidden onChange={e => {
          const files = [...(e.target.files ?? [])]
          e.target.value = ''
          if (files.length) add(files)
        }} />
      </div>
    </div>
  )
}
