package com.raj.mycrm

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Site photos: shrink and clean before upload, then show, save and share them. */
object Photos {
    const val MAX_SIDE = 1600

    /**
     * Reads a taken or picked photo, turns it upright (EXIF orientation), shrinks the long side to 1600 px and
     * re-encodes it as JPEG 75 from the pixels, so no EXIF, GPS, camera or time data is left. The original is never sent.
     */
    suspend fun compress(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        (cr.openInputStream(uri) ?: throw IOException("Couldn't read the photo")).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("That file isn't a photo")
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: throw IOException("Couldn't read the photo")
        val orientation = try {
            cr.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        } catch (e: Exception) { null } ?: ExifInterface.ORIENTATION_NORMAL
        val upright = upright(decoded, orientation)
        val (w, h) = fitWithin(upright.width, upright.height, MAX_SIDE)
        val scaled = if (w != upright.width || h != upright.height) Bitmap.createScaledBitmap(upright, w, h, true) else upright
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
        out.toByteArray()
    }

    private fun upright(b: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(-90f); m.postScale(-1f, 1f) }
            else -> return b
        }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }

    /** A new empty file in the cache for the camera to write into, and its content:// address. */
    fun cameraFile(context: Context, name: String): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val f = File(dir, "$name-${System.currentTimeMillis()}.jpg")
        return f to FileProvider.getUriForFile(context, "${context.packageName}.files", f)
    }

    // Signed links (valid an hour; reused for 50 minutes), photo bytes and thumbnails, kept while the app runs.
    private val links = HashMap<String, Pair<String, Long>>()
    private val bytes = object : LruCache<String, ByteArray>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray) = value.size
    }
    private val thumbs = LruCache<String, Bitmap>(80)

    suspend fun load(api: SupabaseApi, path: String): ByteArray {
        bytes.get(path)?.let { return it }
        val cached = synchronized(links) { links[path]?.takeIf { it.second > System.currentTimeMillis() }?.first }
        val url = cached ?: api.signedPhotoUrl(path).also { u ->
            synchronized(links) { links[path] = u to System.currentTimeMillis() + 50 * 60 * 1000 }
        }
        val data = download(url)
        bytes.put(path, data)
        return data
    }

    private suspend fun download(url: String): ByteArray = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            if (conn.responseCode !in 200..299) throw IOException("Photo not found (${conn.responseCode})")
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun thumb(api: SupabaseApi, path: String): ImageBitmap {
        thumbs.get(path)?.let { return it.asImageBitmap() }
        val data = load(api, path)
        val b = withContext(Dispatchers.Default) {
            BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = 4 })
        } ?: throw IOException("Couldn't show the photo")
        thumbs.put(path, b)
        return b.asImageBitmap()
    }

    suspend fun full(api: SupabaseApi, path: String): ImageBitmap {
        val data = load(api, path)
        return withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(data, 0, data.size) }?.asImageBitmap()
            ?: throw IOException("Couldn't show the photo")
    }

    /** Saves a photo to Pictures/VisitPlan. Needs Android 10 or newer (no storage permission then). */
    fun saveToPictures(context: Context, data: ByteArray, name: String): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/VisitPlan")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { it.write(data) } ?: return false
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Opens the share sheet with a copy of the photo; Raj picks WhatsApp or another app and sends it there. */
    fun share(context: Context, data: ByteArray) {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "site-photo-${System.currentTimeMillis()}.jpg")
        f.writeBytes(data)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(
            Intent.createChooser(send, "Share photo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }
}

/** One photo thumbnail; tap to open it. */
@Composable
fun PhotoThumb(state: AppState, path: String, size: Dp = 72.dp, onClick: () -> Unit) {
    val img by produceState<ImageBitmap?>(null, path) {
        value = try { Photos.thumb(state.api, path) } catch (e: Exception) { null }
    }
    Box(
        Modifier.size(size).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val i = img
        if (i != null) Image(i, "Site photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

/**
 * Site photos of one saved visit: thumbnails and "Add photo" (camera or gallery).
 * With [photos] given, the caller loads the list and reloads it in [onChanged]; otherwise this loads its own.
 */
@Composable
fun VisitPhotos(state: AppState, visitId: String, companyId: String?, photos: List<VisitPhoto>? = null, onChanged: () -> Unit = {}) {
    val context = LocalContext.current
    var own by remember(visitId) { mutableStateOf<List<VisitPhoto>>(emptyList()) }
    var version by remember(visitId) { mutableIntStateOf(0) }
    LaunchedEffect(visitId, version, photos == null) {
        if (photos == null) own = try { state.api.visitPhotos("visit_id", visitId) } catch (e: Exception) { own }
    }
    val list = photos ?: own
    var uploading by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<VisitPhoto?>(null) }
    var cameraFile by remember { mutableStateOf<File?>(null) }

    fun changed() {
        if (photos == null) version++ else onChanged()
    }

    fun upload(uris: List<Uri>, temp: File?) {
        if (uris.isEmpty()) { temp?.delete(); return }
        uploading = true
        state.task {
            try {
                for (u in uris) {
                    val jpeg = Photos.compress(context, u)
                    state.api.addVisitPhoto(visitId, companyId, jpeg)
                }
                state.toast(if (uris.size == 1) "Photo added" else "${uris.size} photos added")
            } finally {
                temp?.delete()
                uploading = false
                changed()
            }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = cameraFile
        cameraFile = null
        if (ok && f != null && f.length() > 0) upload(listOf(Uri.fromFile(f)), f) else f?.delete()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris -> upload(uris, null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (list.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            list.forEach { p -> PhotoThumb(state, p.path) { viewing = p } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                OutlinedButton(onClick = { menu = true }, enabled = !uploading, shape = pill) {
                    Icon(Icons.Filled.AddAPhoto, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (uploading) "Uploading…" else "Add photo")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Take photo") }, onClick = {
                        menu = false
                        val (f, uri) = Photos.cameraFile(context, "site")
                        cameraFile = f
                        try { camera.launch(uri) } catch (e: Exception) { f.delete(); cameraFile = null; state.toast("No camera app on this phone") }
                    })
                    DropdownMenuItem(text = { Text("From gallery") }, onClick = {
                        menu = false
                        try { gallery.launch("image/*") } catch (e: Exception) { state.toast("No gallery app on this phone") }
                    })
                }
            }
            if (uploading) {
                Spacer(Modifier.width(10.dp))
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        }
    }

    viewing?.let { p -> PhotoViewer(state, p, onClose = { viewing = null }, onDeleted = { viewing = null; changed() }) }
}

/** A photo full size, with Download, Share and Delete. */
@Composable
fun PhotoViewer(state: AppState, p: VisitPhoto, onClose: () -> Unit, onDeleted: () -> Unit) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    val img by produceState<ImageBitmap?>(null, p.path) {
        value = try { Photos.full(state.api, p.path) } catch (e: Exception) { null }
    }
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 520.dp), contentAlignment = Alignment.Center) {
                    val i = img
                    if (i != null) Image(i, "Site photo", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth())
                    else CircularProgressIndicator()
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = {
                        state.task {
                            val data = Photos.load(state.api, p.path)
                            val ok = Photos.saveToPictures(context, data, "visit-${p.id.take(8)}.jpg")
                            state.toast(if (ok) "Saved to Pictures/VisitPlan" else "Saving needs Android 10 or newer. Use Share instead.")
                        }
                    }) { Text("Download") }
                    TextButton(onClick = {
                        state.task { Photos.share(context, Photos.load(state.api, p.path)) }
                    }) { Text("Share") }
                    TextButton(onClick = { confirm = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = onClose) { Text("Close") }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete this photo?") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                state.task {
                    state.api.deletePhoto(p)
                    onDeleted()
                }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}
