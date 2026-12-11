package com.raj.mycrm

import java.net.URLDecoder
import kotlin.math.max
import kotlin.math.roundToInt

/** A point on the map (WGS84 degrees). */
data class LatLng(val lat: Double, val lng: Double)

private const val NUM = "(-?\\d{1,3}(?:\\.\\d+)?)"

/** Google Maps short links can't be read without opening them; the phone app follows their redirects. */
fun isShortMapsLink(text: String): Boolean {
    val t = text.trim().lowercase().removePrefix("https://").removePrefix("http://")
    return t.startsWith("maps.app.goo.gl/") || t.startsWith("goo.gl/maps")
}

private fun inRange(lat: Double, lng: Double) = kotlin.math.abs(lat) <= 90 && kotlin.math.abs(lng) <= 180

private fun firstValid(text: String, pattern: Regex): LatLng? =
    pattern.findAll(text).firstNotNullOfOrNull { m ->
        val lat = m.groupValues[1].toDoubleOrNull()
        val lng = m.groupValues[2].toDoubleOrNull()
        if (lat != null && lng != null && inRange(lat, lng)) LatLng(lat, lng) else null
    }

/**
 * Reads a location from a Google Maps link, a geo: link or plain "lat, lng".
 * The place marker (!3d…!4d…) wins over the map view (@lat,lng). Short links give null (resolve them first).
 */
fun parseLatLng(text: String): LatLng? {
    val raw = text.trim()
    if (raw.isEmpty() || isShortMapsLink(raw)) return null
    val t = try { URLDecoder.decode(raw, "UTF-8") } catch (e: Exception) { raw }
    return firstValid(t, Regex("!3d$NUM!4d$NUM"))
        ?: firstValid(t, Regex("[?&](?:q|query|ll|destination|center)=\\s*$NUM\\s*,\\s*$NUM"))
        ?: firstValid(t, Regex("@$NUM,$NUM"))
        ?: firstValid(t, Regex("^geo:$NUM,$NUM", RegexOption.IGNORE_CASE))
        ?: firstValid(t, Regex("^$NUM\\s*(?:,|\\s)\\s*$NUM$"))
}

/** Company pins must be in Goa (Raj's area). A box around the state; same as geo.ts and the DB check. */
object GoaBounds {
    const val SOUTH = 14.85
    const val NORTH = 15.82
    const val WEST = 73.65
    const val EAST = 74.35
}

fun inGoa(lat: Double, lng: Double): Boolean =
    lat in GoaBounds.SOUTH..GoaBounds.NORTH && lng in GoaBounds.WEST..GoaBounds.EAST

const val OUTSIDE_GOA = "That place is outside Goa. Pins are for Goa only."

/** "15.49120, 73.82710" for showing a saved location. */
fun formatLatLng(lat: Double, lng: Double): String = "%.5f, %.5f".format(java.util.Locale.ROOT, lat, lng)

/** Google Maps directions to a point (opens the Maps app when it is installed). */
fun directionsUrl(lat: Double, lng: Double): String =
    "https://www.google.com/maps/dir/?api=1&destination=" + "%.6f,%.6f".format(java.util.Locale.ROOT, lat, lng)

/** The size an image is scaled to so its long side is at most [maxSide]; smaller images keep their size. */
fun fitWithin(w: Int, h: Int, maxSide: Int): Pair<Int, Int> {
    val long = max(w, h)
    if (long <= maxSide || long <= 0) return w to h
    val scale = maxSide.toDouble() / long
    return max(1, (w * scale).roundToInt()) to max(1, (h * scale).roundToInt())
}
