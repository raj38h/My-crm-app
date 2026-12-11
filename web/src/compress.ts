import { fitWithin } from './geo.ts'

/** Long side of an uploaded photo, and its JPEG quality. */
export const PHOTO_MAX = 1600
export const PHOTO_QUALITY = 0.75

/** The picture upright (EXIF orientation applied), as something a canvas can draw. */
async function decode(file: Blob): Promise<{ img: CanvasImageSource; w: number; h: number; done: () => void }> {
  try {
    const bmp = await createImageBitmap(file, { imageOrientation: 'from-image' })
    return { img: bmp, w: bmp.width, h: bmp.height, done: () => bmp.close() }
  } catch {
    // Older browsers: an <img> is drawn upright too (CSS image-orientation is from-image by default).
    const url = URL.createObjectURL(file)
    const img = new Image()
    img.src = url
    await img.decode()
    return { img, w: img.naturalWidth, h: img.naturalHeight, done: () => URL.revokeObjectURL(url) }
  }
}

/**
 * Makes the photo to upload: long side at most 1600 px, JPEG quality 0.75, redrawn from pixels, so no
 * EXIF (GPS, camera, time) survives. The original file is never uploaded.
 */
export async function compressPhoto(file: Blob): Promise<Blob> {
  const { img, w, h, done } = await decode(file)
  try {
    const size = fitWithin(w, h, PHOTO_MAX)
    if (!size.w) throw new Error("Couldn't read that photo")
    const canvas = document.createElement('canvas')
    canvas.width = size.w; canvas.height = size.h
    const ctx = canvas.getContext('2d')
    if (!ctx) throw new Error("Couldn't read that photo")
    ctx.drawImage(img, 0, 0, size.w, size.h)
    const blob = await new Promise<Blob | null>(ok => canvas.toBlob(ok, 'image/jpeg', PHOTO_QUALITY))
    if (!blob) throw new Error("Couldn't compress that photo")
    return blob
  } finally { done() }
}
