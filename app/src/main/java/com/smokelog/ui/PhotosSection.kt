package com.smokelog.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.smokelog.data.CookPhoto
import com.smokelog.data.Fmt
import com.smokelog.data.PhotoStore

/** Take or add pictures of the cook, shown as a strip of thumbnails; tap one to view, caption or delete it. */
@Composable
fun PhotosSection(
    photos: List<CookPhoto>,
    store: PhotoStore,
    startTime: Long?,
    error: String?,
    newCaptureTarget: () -> Pair<String, android.net.Uri>,
    onCaptured: (Boolean, String?) -> Unit,
    onPicked: (List<android.net.Uri>) -> Unit,
    onCaption: (CookPhoto, String) -> Unit,
    onDelete: (CookPhoto) -> Unit,
) {
    var capturePath by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var viewing by remember { mutableStateOf<Long?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        onCaptured(ok, capturePath); capturePath = null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)) { uris ->
        if (uris.isNotEmpty()) onPicked(uris)
    }

    Section("Photos") {
        if (photos.isEmpty()) {
            Text("Bark, smoke ring, the slice… snap them as you go.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(photos, key = { it.id }) { p ->
                    Column(Modifier.size(width = 112.dp, height = 140.dp).clickable { viewing = p.id }) {
                        AsyncImage(
                            model = store.file(p.fileName), contentDescription = p.caption.ifBlank { "Cook photo" },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(112.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Text(
                            p.caption.ifBlank { elapsed(p.time, startTime) }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val (path, uri) = newCaptureTarget()
                capturePath = path
                try { camera.launch(uri); cameraError = null }
                catch (e: ActivityNotFoundException) { cameraError = "No camera app found on this phone." }
            }) { Icon(Icons.Default.PhotoCamera, null); Text(" Take photo") }
            OutlinedButton(onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Icon(Icons.Default.AddPhotoAlternate, null); Text(" Add photos") }
        }
        (cameraError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }

    viewing?.let { id ->
        if (photos.isEmpty()) LaunchedEffect(Unit) { viewing = null }
        else PhotoViewer(
            photos = photos, startId = id, store = store, startTime = startTime,
            onDismiss = { viewing = null }, onCaption = onCaption, onDelete = onDelete,
        )
    }
}

/** "5h 10m in" for photos taken during the cook; otherwise the date (or time, if today). */
private fun elapsed(time: Long, start: Long?): String = when {
    start != null && time >= start && time - start < 24 * 3_600_000L -> "${Fmt.duration((time - start) / 60_000)} in"
    Fmt.date(time) == Fmt.date(System.currentTimeMillis()) -> Fmt.time(time)
    else -> Fmt.date(time)
}

/** Full-screen photos: swipe left and right between them, caption or delete the one showing. */
@Composable
private fun PhotoViewer(
    photos: List<CookPhoto>, startId: Long, store: PhotoStore, startTime: Long?,
    onDismiss: () -> Unit, onCaption: (CookPhoto, String) -> Unit, onDelete: (CookPhoto) -> Unit,
) {
    val pager = rememberPagerState(initialPage = photos.indexOfFirst { it.id == startId }.coerceAtLeast(0)) { photos.size }
    // Captions being edited, by photo id; saved when the viewer closes.
    val edits = remember { mutableStateMapOf<Long, String>() }
    var confirmDelete by remember { mutableStateOf(false) }
    val current = photos.getOrNull(pager.currentPage.coerceAtMost(photos.lastIndex)) ?: return
    LaunchedEffect(pager.currentPage) { confirmDelete = false }
    fun close() {
        photos.forEach { p -> edits[p.id]?.let { if (it.trim() != p.caption) onCaption(p, it) } }
        onDismiss()
    }

    Dialog(
        onDismissRequest = ::close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().imePadding().padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Actions on top so they never sit under the navigation bar or keyboard.
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (confirmDelete) {
                    TextButton(onClick = { confirmDelete = false; onDelete(current) }) { Text("Delete photo", color = MaterialTheme.colorScheme.error) }
                } else {
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = Color.White) }
                }
                if (photos.size > 1) Text("${pager.currentPage + 1} of ${photos.size}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
                Button(onClick = ::close) { Text("Done") }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), key = { photos[it].id }, pageSpacing = 16.dp) { page ->
                val p = photos[page]
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AsyncImage(model = store.file(p.fileName), contentDescription = (edits[p.id] ?: p.caption).ifBlank { "Cook photo" },
                        contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${Fmt.dateTime(current.time)}${startTime?.takeIf { current.time >= it && current.time - it < 24 * 3_600_000L }?.let { " · ${Fmt.duration((current.time - it) / 60_000)} in" } ?: ""}",
                    color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = edits[current.id] ?: current.caption, onValueChange = { edits[current.id] = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Add a caption (e.g. bark after 6 h)") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                )
            }
            Spacer(Modifier.height(48.dp))
        }
    }
}
