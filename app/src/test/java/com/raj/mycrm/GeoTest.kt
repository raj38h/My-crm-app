package com.raj.mycrm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {
    private fun check(text: String, lat: Double, lng: Double) {
        val p = parseLatLng(text)
        requireNotNull(p) { "no location in $text" }
        assertEquals(lat, p.lat, 1e-9)
        assertEquals(lng, p.lng, 1e-9)
    }

    @Test
    fun readsGoogleMapsLinks() {
        // The place (!3d/!4d) wins over the map view (@).
        check("https://www.google.com/maps/place/X/@15.49,73.82,17z/data=!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d15.4912!4d73.8271", 15.4912, 73.8271)
        check("https://maps.google.com/?q=15.5,73.9", 15.5, 73.9)
        check("https://www.google.com/maps/search/?api=1&query=15.5%2C73.9", 15.5, 73.9)
        check("https://www.google.com/maps/@15.3,73.95,12z", 15.3, 73.95)
        check("https://www.google.com/maps/dir/?api=1&destination=15.2,74.1", 15.2, 74.1)
    }

    @Test
    fun readsPlainAndGeo() {
        check("15.4989, 73.8278", 15.4989, 73.8278)
        check("15.4989 73.8278", 15.4989, 73.8278)
        check("geo:15.1,73.2?q=x", 15.1, 73.2)
        check("-33.86,151.2", -33.86, 151.2)
    }

    @Test
    fun rejectsOthers() {
        assertNull(parseLatLng("https://maps.app.goo.gl/abc"))
        assertNull(parseLatLng("https://goo.gl/maps/abc"))
        assertNull(parseLatLng("hello"))
        assertNull(parseLatLng("95,10"))
        assertNull(parseLatLng("10,190"))
        assertNull(parseLatLng(""))
    }

    @Test
    fun shortLinks() {
        assertTrue(isShortMapsLink("https://maps.app.goo.gl/abc"))
        assertTrue(isShortMapsLink("goo.gl/maps/xyz"))
        assertFalse(isShortMapsLink("https://www.google.com/maps/@1,2,3z"))
    }

    @Test
    fun fitWithinKeepsShape() {
        assertEquals(1600 to 1200, fitWithin(4000, 3000, 1600))
        assertEquals(900 to 1600, fitWithin(1800, 3200, 1600))
        assertEquals(800 to 600, fitWithin(800, 600, 1600))
        assertEquals(1600 to 1600, fitWithin(1600, 1600, 1600))
        assertEquals(1600 to 1, fitWithin(10000, 2, 1600))
    }

    @Test
    fun directionsLink() {
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=15.491200,73.827100", directionsUrl(15.4912, 73.8271))
        assertEquals("15.49120, 73.82710", formatLatLng(15.4912, 73.8271))
    }

    @Test
    fun keepsPinsToGoa() {
        assertTrue(inGoa(15.364466, 73.939253)) // Verna
        assertTrue(inGoa(15.6841, 73.796153)) // Tuem
        assertFalse(inGoa(17.03, 73.4)) // Lote, Maharashtra
        assertFalse(inGoa(19.07, 72.88)) // Mumbai
        assertFalse(inGoa(15.85, 74.5)) // Belagavi
        assertFalse(inGoa(14.8, 74.13)) // Karwar
    }
}
