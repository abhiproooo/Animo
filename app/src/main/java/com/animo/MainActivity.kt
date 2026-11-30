package com.animo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private val Bg = Color(0xFF0E1014)
private val Panel = Color(0xFF191C23)
private val Raised = Color(0xFF262A34)
private val Accent = Color(0xFF5B8CFF)
private val AccentWarm = Color(0xFFFFB74D)
private val Muted = Color(0xFF9AA3B2)

class MainActivity : ComponentActivity() {
    private var handle = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle = Native.createProject(720, 1280)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    secondary = AccentWarm,
                    background = Bg,
                    surface = Panel
                )
            ) {
                AnimoScreen(handle, this)
            }
        }
    }

    override fun onDestroy() {
        if (handle != 0L) Native.destroyProject(handle)
        super.onDestroy()
    }
}

private fun projectPath(context: Context) =
    File(context.filesDir, "animo-project.txt").absolutePath

private fun saveProject(handle: Long, context: Context) {
    Native.save(handle, projectPath(context))
}

private fun loadProject(handle: Long, context: Context) {
    Native.load(handle, projectPath(context))
}

/** Exports one PNG per frame into a ZIP so frames can be used by any editor. */
private fun exportFrames(handle: Long, context: Context): File {
    val width = Native.width(handle)
    val height = Native.height(handle)
    val frameCount = Native.frameCount(handle)
    val restore = Native.currentFrame(handle)
    val output = File(context.filesDir, "animo-frames.zip")
    ZipOutputStream(output.outputStream()).use { zip ->
        for (index in 0 until frameCount) {
            Native.setFrame(handle, index)
            Native.render(handle)
            val buffer = Native.buffer(handle)
            buffer.position(0)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.copyPixelsFromBuffer(buffer)
            val png = ByteArrayOutputStream().use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                stream.toByteArray()
            }
            zip.putNextEntry(ZipEntry("frame_${index + 1}.png"))
            zip.write(png)
            zip.closeEntry()
            bitmap.recycle()
        }
        Native.setFrame(handle, restore)
    }
    return output
}

private fun shareFrames(handle: Long, context: Context) {
    val file = exportFrames(handle, context)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/zip"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Animo frames"))
}

@Composable
private fun ToolButton(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(42.dp)
            .background(if (selected) Accent.copy(alpha = 0.22f) else Color.Transparent, RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) Accent else Color.Transparent, RoundedCornerShape(10.dp))
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Accent else Muted)
    }
}

@Composable
private fun SmallIcon(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(34.dp)) {
        Icon(icon, contentDescription = label, tint = if (enabled) Muted else Raised, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun AnimoScreen(handle: Long, context: Context) {
    var tool by remember { mutableIntStateOf(0) }
    var colorArgb by remember { mutableIntStateOf(0xFF000000.toInt()) }
    var brushSize by remember { mutableFloatStateOf(14f) }
    var fps by remember { mutableFloatStateOf(Native.fps(handle)) }
    var onion by remember { mutableStateOf(Native.onionEnabled(handle)) }
    var onionOpacity by remember { mutableFloatStateOf(Native.onionOpacity(handle)) }
    var playing by remember { mutableStateOf(false) }

    var frameCount by remember { mutableIntStateOf(Native.frameCount(handle)) }
    var currentFrame by remember { mutableIntStateOf(Native.currentFrame(handle)) }
    var layerCount by remember { mutableIntStateOf(Native.layerCount(handle)) }
    var currentLayer by remember { mutableIntStateOf(Native.currentLayer(handle)) }
    var layerVisible by remember { mutableStateOf(Native.layerVisible(handle, currentLayer)) }
    var layerOpacity by remember { mutableFloatStateOf(Native.layerOpacity(handle, currentLayer)) }
    var canUndo by remember { mutableStateOf(Native.canUndo(handle)) }
    var canRedo by remember { mutableStateOf(Native.canRedo(handle)) }

    val viewRef = remember { mutableStateOf<AnimoView?>(null) }
    val sliderColors = SliderDefaults.colors(
        thumbColor = Accent,
        activeTrackColor = Accent,
        inactiveTrackColor = Raised
    )

    fun refresh() {
        frameCount = Native.frameCount(handle)
        currentFrame = Native.currentFrame(handle)
        layerCount = Native.layerCount(handle)
        currentLayer = Native.currentLayer(handle)
        layerVisible = Native.layerVisible(handle, currentLayer)
        layerOpacity = Native.layerOpacity(handle, currentLayer)
        canUndo = Native.canUndo(handle)
        canRedo = Native.canRedo(handle)
        viewRef.value?.invalidate()
    }

    LaunchedEffect(playing, fps) {
        while (playing) {
            delay((1000f / fps).toLong().coerceAtLeast(16L))
            val count = Native.frameCount(handle)
            if (count > 0) {
                val next = (Native.currentFrame(handle) + 1) % count
                Native.setFrame(handle, next)
                currentFrame = next
                viewRef.value?.invalidate()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        // Top bar
        Surface(color = Panel) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ANIMO", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("frame animation", style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(start = 8.dp))
                Spacer(Modifier.weight(1f))
                SmallIcon("Undo", Icons.Default.Undo, { Native.undo(handle); refresh() }, canUndo)
                SmallIcon("Redo", Icons.Default.Redo, { Native.redo(handle); refresh() }, canRedo)
                SmallIcon("Save", Icons.Default.Save, { saveProject(handle, context) })
                SmallIcon("Load", Icons.Default.ContentCopy, { loadProject(handle, context); refresh() })
                SmallIcon("Share", Icons.Default.Share, { shareFrames(handle, context); refresh() })
            }
        }

        // Canvas
        Surface(
            color = Color.White,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(10.dp)
                .clip(RoundedCornerShape(12.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    AnimoView(ctx, handle, { colorArgb }, { brushSize }, { tool == 1 }) { refresh() }
                        .also { viewRef.value = it }
                }
            )
        }

        // Control deck
        Surface(color = Panel) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ToolButton(tool == 0, "Brush", Icons.Default.Edit) { tool = 0 }
                    ToolButton(tool == 1, "Eraser", Icons.Default.Delete) { tool = 1 }
                    Spacer(Modifier.width(10.dp))
                    val swatches = listOf(
                        0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFE53935.toInt(),
                        0xFF43A047.toInt(), 0xFF1E88E5.toInt(), 0xFFFDD835.toInt(),
                        0xFFFB8C00.toInt(), 0xFF8E24AA.toInt()
                    )
                    swatches.forEach { argb ->
                        Box(
                            Modifier
                                .size(26.dp)
                                .padding(2.dp)
                                .border(2.dp, if (colorArgb == argb) Accent else Color.Transparent, CircleShape)
                                .background(Color(argb), CircleShape)
                                .clickable { colorArgb = argb }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Size", color = Muted, style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = brushSize,
                        onValueChange = { brushSize = it },
                        valueRange = 1f..60f,
                        colors = sliderColors,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${brushSize.toInt()}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Layer ${currentLayer + 1}/$layerCount", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    SmallIcon("Previous layer", Icons.Default.ArrowBack) {
                        if (currentLayer > 0) { Native.setLayer(handle, currentLayer - 1); refresh() }
                    }
                    SmallIcon("Next layer", Icons.Default.ArrowForward) {
                        if (currentLayer < layerCount - 1) { Native.setLayer(handle, currentLayer + 1); refresh() }
                    }
                    SmallIcon("Add layer", Icons.Default.Add) { Native.addLayer(handle); refresh() }
                    SmallIcon("Delete layer", Icons.Default.Delete) { Native.deleteLayer(handle); refresh() }
                    SmallIcon("Toggle visibility", if (layerVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff) {
                        Native.setLayerVisible(handle, currentLayer, !layerVisible); refresh()
                    }
                    Text("Alpha", color = Muted, style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = layerOpacity,
                        onValueChange = { Native.setLayerOpacity(handle, currentLayer, it); refresh() },
                        valueRange = 0f..1f,
                        colors = sliderColors,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallIcon(if (playing) "Pause" else "Play", if (playing) Icons.Default.Pause else Icons.Default.PlayArrow) {
                        playing = !playing
                    }
                    SmallIcon("Increase fps", Icons.Default.Add) {
                        fps = (fps + 1f).coerceAtMost(30f); Native.setFps(handle, fps)
                    }
                    SmallIcon("Decrease fps", Icons.Default.Delete) {
                        fps = (fps - 1f).coerceAtLeast(1f); Native.setFps(handle, fps)
                    }
                    Text("${fps.toInt()} fps", color = Muted, style = MaterialTheme.typography.labelSmall)
                    Switch(checked = onion, onCheckedChange = {
                        onion = it
                        Native.setOnion(handle, onion, onionOpacity)
                        viewRef.value?.invalidate()
                    })
                    Text("Onion", color = Muted, style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = onionOpacity,
                        onValueChange = {
                            onionOpacity = it
                            Native.setOnion(handle, onion, onionOpacity)
                            viewRef.value?.invalidate()
                        },
                        valueRange = 0f..1f,
                        colors = sliderColors,
                        modifier = Modifier.width(64.dp)
                    )
                    SmallIcon("Add frame", Icons.Default.Add) { Native.addFrame(handle); refresh() }
                    SmallIcon("Duplicate frame", Icons.Default.ContentCopy) { Native.duplicateFrame(handle); refresh() }
                    SmallIcon("Delete frame", Icons.Default.Delete) { Native.deleteFrame(handle); refresh() }
                }

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (index in 0 until frameCount) {
                        Box(
                            Modifier
                                .padding(end = 6.dp)
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (index == currentFrame) Accent else Raised)
                                .clickable { Native.setFrame(handle, index); refresh() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${index + 1}",
                                color = if (index == currentFrame) Color.White else Muted,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
