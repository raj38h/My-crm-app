package com.raj.mycrm

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

object Locations {
    /**
     * Follows a Google Maps short link (maps.app.goo.gl) to the long link, one redirect at a time
     * (at most 6, 8 s in all), so its coordinates can be read. null when it can't be opened.
     */
    suspend fun resolveShortLink(link: String): String? = withTimeoutOrNull(8000) {
        withContext(Dispatchers.IO) {
            var url = link.trim().let { if (it.startsWith("http")) it else "https://$it" }
            val deadline = System.currentTimeMillis() + 8000
            repeat(6) {
                val left = (deadline - System.currentTimeMillis()).toInt()
                if (left < 500) return@withContext url
                val conn = URL(url).openConnection() as HttpURLConnection
                val next = try {
                    conn.instanceFollowRedirects = false
                    conn.connectTimeout = left
                    conn.readTimeout = left
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) VisitPlan")
                    val code = conn.responseCode
                    val loc = conn.getHeaderField("Location")
                    if (code in 300..399 && !loc.isNullOrBlank()) URL(URL(url), loc).toString() else null
                } catch (e: Exception) {
                    null
                } finally {
                    conn.disconnect()
                }
                if (next == null) return@withContext url
                url = next
                if (parseLatLng(url) != null) return@withContext url
            }
            url
        }
    }

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** The phone's current location (one fix, up to 20 s), or the last known one. Needs the permission first. */
    @SuppressLint("MissingPermission")
    suspend fun current(context: Context): Location? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter {
            try { lm.isProviderEnabled(it) } catch (e: Exception) { false }
        }
        val last = providers.mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (e: Exception) { null } }
            .maxByOrNull { it.time }
        val provider = providers.firstOrNull { it == LocationManager.NETWORK_PROVIDER } ?: providers.firstOrNull() ?: return last
        val fresh = withTimeoutOrNull(20000) {
            suspendCancellableCoroutine<Location?> { cont ->
                if (Build.VERSION.SDK_INT >= 30) {
                    lm.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(context)) { loc -> if (cont.isActive) cont.resume(loc) }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) { if (cont.isActive) cont.resume(location) }
                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    }
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    cont.invokeOnCancellation { lm.removeUpdates(listener) }
                }
            }
        }
        return fresh ?: last
    }
}

/**
 * The company's location: paste a Google Maps link or "lat, lng", use the phone's location, or clear it.
 * Location permission is asked only when "Use my current location" is tapped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocationEditor(lat: Double?, lng: Double?, onChange: (Double?, Double?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    fun useHere() {
        working = true
        note = "Finding your location…"
        scope.launch {
            val loc = try { Locations.current(context) } catch (e: Exception) { null }
            working = false
            if (loc == null) note = "Couldn't get your location. Turn on location and try again."
            else if (!inGoa(loc.latitude, loc.longitude)) note = "You're outside Goa right now. Pins are for Goa only."
            else { onChange(loc.latitude, loc.longitude); note = null; text = "" }
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) useHere() else note = "Location permission was not given."
    }

    fun read(t: String) {
        text = t
        if (t.isBlank()) { note = null; return }
        val p = parseLatLng(t)
        when {
            p != null && !inGoa(p.lat, p.lng) -> note = OUTSIDE_GOA
            p != null -> { onChange(p.lat, p.lng); note = null }
            isShortMapsLink(t) -> {
                working = true
                note = "Opening the short link…"
                scope.launch {
                    val long = Locations.resolveShortLink(t)
                    val q = long?.let { parseLatLng(it) }
                    working = false
                    if (text != t) return@launch
                    if (q != null && !inGoa(q.lat, q.lng)) note = OUTSIDE_GOA
                    else if (q != null) { onChange(q.lat, q.lng); note = null }
                    else note = "Couldn't read a location from that link. Open it in Maps, drop a pin, and share or copy that."
                }
            }
            else -> note = "Couldn't read a location. Paste a Google Maps link or \"lat, lng\"."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Location", style = MaterialTheme.typography.labelMedium, color = LocalExtra.current.muted)
        Text(
            if (lat != null && lng != null) "On the map at ${formatLatLng(lat, lng)}" else "Not on the map yet",
            style = MaterialTheme.typography.bodySmall,
            color = if (lat != null) MaterialTheme.colorScheme.primary else LocalExtra.current.muted,
        )
        AppField(text, { read(it) }, "Paste Google Maps link or lat, lng", keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri), singleLine = false)
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (working) LocalExtra.current.muted else MaterialTheme.colorScheme.error) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = {
                if (Locations.hasPermission(context)) useHere()
                else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }, enabled = !working, shape = pill) {
                Icon(Icons.Filled.MyLocation, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Use my current location")
            }
            if (lat != null) TextButton(onClick = { onChange(null, null); text = ""; note = null }) { Text("Clear") }
        }
    }
}
