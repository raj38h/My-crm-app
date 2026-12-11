package com.raj.mycrm

import android.Manifest
import android.content.Context
import android.graphics.drawable.GradientDrawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

private val GOA = GeoPoint(15.40, 73.95)
private val PIN_GREEN = 0xFF2F7D4F.toInt()
private val PIN_ORANGE = 0xFFF28C28.toInt()
private val PIN_BLUE = 0xFF1E6FD9.toInt()

/** osmdroid needs a user agent before the first map is made (OpenStreetMap's tile rules); tiles are cached in the app's cache. */
private fun setUpOsmdroid(context: Context) {
    val conf = Configuration.getInstance()
    conf.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
    conf.userAgentValue = context.packageName
    val base = File(context.cacheDir, "osmdroid")
    conf.osmdroidBasePath = base
    conf.osmdroidTileCache = File(base, "tiles")
}

/** A round pin: green for a company with an A/C ID, orange without. */
private fun pin(context: Context, color: Int): GradientDrawable {
    val px = (22 * context.resources.displayMetrics.density).toInt()
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke((2 * context.resources.displayMetrics.density).toInt(), android.graphics.Color.WHITE)
        setSize(px, px)
    }
}

/** Draws the companies' pins (and "you are here"); on the first draw with pins, zooms to fit them all. */
private fun showPins(map: MapView, companies: List<Company>, here: GeoPoint?, fit: Boolean, onPick: (Company) -> Unit) {
    map.overlays.filterIsInstance<Marker>().forEach { map.overlays.remove(it) }
    val points = mutableListOf<GeoPoint>()
    companies.forEach { c ->
        val lat = c.lat ?: return@forEach
        val lng = c.lng ?: return@forEach
        val p = GeoPoint(lat, lng)
        points += p
        map.overlays.add(Marker(map).apply {
            position = p
            title = c.name
            icon = pin(map.context, if (c.crmAccountNo.isNotBlank()) PIN_GREEN else PIN_ORANGE)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            setOnMarkerClickListener { _, _ -> onPick(c); true }
        })
    }
    if (here != null) map.overlays.add(Marker(map).apply {
        position = here
        title = "You are here"
        icon = pin(map.context, PIN_BLUE)
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        setOnMarkerClickListener { _, _ -> true }
    })
    map.invalidate()
    if (!fit) return
    val zoomToPins = {
        when {
            points.size == 1 -> { map.controller.setZoom(15.0); map.controller.setCenter(points[0]) }
            points.size > 1 -> map.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(points), false, 80)
            else -> Unit
        }
    }
    if (map.isLayoutOccurred) zoomToPins() else map.addOnFirstLayoutListener { _, _, _, _, _ -> zoomToPins() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapScreen(state: AppState) {
    val x = LocalExtra.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<Company?>(null) }
    var notOnMap by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf<Company?>(null) }
    var here by remember { mutableStateOf<GeoPoint?>(null) }
    var fitted by remember { mutableStateOf(false) }
    val onMap = state.companies.filter { it.hasLocation }
    val missing = state.companies.filter { !it.hasLocation }
    val map = remember {
        setUpOsmdroid(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(10.0)
            controller.setCenter(GOA)
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onDetach() }
    }

    fun findMe() {
        scope.launch {
            val loc = runCatching { Locations.current(context) }.getOrNull()
            if (loc == null) { state.toast("Couldn't get your location. Turn on location and try again."); return@launch }
            val p = GeoPoint(loc.latitude, loc.longitude)
            here = p
            map.controller.setZoom(14.0)
            map.controller.animateTo(p)
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) findMe() else state.toast("Location permission was not given")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            InnerBar("Map", "${onMap.size} of ${state.companies.size} companies on the map", onBack = { state.back() })
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (Locations.hasPermission(context)) findMe()
                    else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = if (selected != null) 200.dp else 0.dp),
            ) { Icon(Icons.Filled.MyLocation, "My location") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Busy(state)
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Legend(Color(PIN_GREEN), "Has A/C ID")
                Spacer(Modifier.width(12.dp))
                Legend(Color(PIN_ORANGE), "No A/C ID")
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { notOnMap = true }) { Text("Not on map (${missing.size})") }
            }
            Box(Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { map },
                    update = { m ->
                        showPins(m, onMap, here, fit = !fitted && onMap.isNotEmpty()) { selected = it }
                        if (onMap.isNotEmpty()) fitted = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    "© OpenStreetMap contributors",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF333333),
                    modifier = Modifier.align(Alignment.BottomStart).background(Color.White.copy(alpha = 0.8f)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
                selected?.let { c ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp).padding(bottom = 16.dp),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(onClick = { selected = null }) { Icon(Icons.Filled.Close, "Close") }
                            }
                            Text(
                                if (c.crmAccountNo.isNotBlank()) "A/C ID ${c.crmAccountNo}" else "No A/C ID",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (c.crmAccountNo.isNotBlank()) x.success else x.sunset,
                            )
                            if (c.hasCompetitorInfo) Text("Uses " + c.competitorSummary(), style = MaterialTheme.typography.bodySmall, color = x.muted)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = { selected = null; state.addToPlan(c) }, shape = pill) { Text("Add to plan") }
                                OutlinedButton(onClick = {
                                    val la = c.lat; val ln = c.lng
                                    if (la != null && ln != null) state.openUrl(directionsUrl(la, ln))
                                }, shape = pill) { Text("Directions") }
                                TextButton(onClick = { locating = c }) { Text("Edit location") }
                                TextButton(onClick = { state.openTimeline(c.id) }) { Text("Timeline") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (notOnMap) AlertDialog(
        onDismissRequest = { notOnMap = false },
        title = { Text("Not on the map (${missing.size})") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                if (missing.isEmpty()) item { Text("Every company has a location.", color = x.muted) }
                items(missing, key = { it.id }) { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        TextButton(onClick = { locating = c }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Set location") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { notOnMap = false }) { Text("Close") } },
    )

    locating?.let { c -> SetLocationDialog(state, c) { saved -> locating = null; if (saved != null && selected?.id == c.id) selected = saved } }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, androidx.compose.foundation.shape.CircleShape))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = LocalExtra.current.muted)
    }
}

/** Sets one company's location (paste a link or use the phone's location) and saves only lat/lng. */
@Composable
fun SetLocationDialog(state: AppState, c: Company, onDone: (Company?) -> Unit) {
    var lat by remember(c.id) { mutableStateOf(c.lat) }
    var lng by remember(c.id) { mutableStateOf(c.lng) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text(c.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = { LocationEditor(lat, lng) { la, ln -> lat = la; lng = ln } },
        confirmButton = {
            TextButton(onClick = {
                val saved = c.copy(lat = lat, lng = lng)
                onDone(saved)
                state.task {
                    state.api.setLocation(c.id, lat, lng)
                    state.reloadCompaniesNow()
                    state.toast(if (lat != null) "Location saved" else "Location cleared")
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } },
    )
}
