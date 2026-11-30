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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private val Raised = Color(0xFF272B35)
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
private fun ToolChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(vertical = 4.dp)
            .size(48.dp)
            .background(if (selected) Accent else Raised, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label.take(1), style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}

@Composable
private fun MiniButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.padding(end = 4.dp)
    ) { Text(label) }
}

@Composable
fun AnimoScreen(handle: Long, context: Context) {
    var tool by remember { mutableIntStateOf(0) } // 0 brush, 1 eraser, 2 eyedropper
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
        Row(
            Modifier.fillMaxWidth().background(Panel).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ANIMO", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text("studio", style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(start = 8.dp))
            Spacer(Modifier.weight(1f))
            MiniButton("Undo", { Native.undo(handle); refresh() }, canUndo)
            MiniButton("Redo", { Native.redo(handle); refresh() }, canRedo)
            MiniButton("Save", { saveProject(handle, context) })
            MiniButton("Load", { loadProject(handle, context); refresh() })
            MiniButton("Share", { shareFrames(handle, context); refresh() })
        }

        Row(Modifier.weight(1f)) {
            Column(
                Modifier.width(60.dp).background(Panel),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ToolChip("Brush", tool == 0) { tool = 0 }
                ToolChip("Eraser", tool == 1) { tool = 1 }
                ToolChip("Dropper", tool == 2) { tool = 2 }
            }

            Column(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(8.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            AnimoView(
                                ctx,
                                handle,
                                { colorArgb },
                                { brushSize },
                                { tool == 1 },
                                { tool == 2 },
                                { argb -> colorArgb = argb },
                                { refresh() }
                            ).also { viewRef.value = it }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(Modifier.background(Panel).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val swatches = listOf(
                            0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFE53935.toInt(),
                            0xFF43A047.toInt(), 0xFF1E88E5.toInt(), 0xFFFDD835.toInt(),
                            0xFFFB8C00.toInt(), 0xFF8E24AA.toInt()
                        )
                        swatches.forEach { argb ->
                            Box(
                                Modifier
                                    .padding(end = 6.dp)
                                    .size(28.dp)
                                    .border(2.dp, if (colorArgb == argb) Accent else Color.Transparent, CircleShape)
                                    .background(Color(argb), CircleShape)
                                    .clickable { colorArgb = argb }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size", color = Muted, style = MaterialTheme.typography.labelSmall)
                        Slider(value = brushSize, onValueChange = { brushSize = it }, valueRange = 1f..60f, modifier = Modifier.weight(1f))
                        Text("${brushSize.toInt()}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Layer ${currentLayer + 1}/$layerCount", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        MiniButton("<") { if (currentLayer > 0) { Native.setLayer(handle, currentLayer - 1); refresh() } }
                        MiniButton(">") { if (currentLayer < layerCount - 1) { Native.setLayer(handle, currentLayer + 1); refresh() } }
                        MiniButton("+L") { Native.addLayer(handle); refresh() }
                        MiniButton("-L") { Native.deleteLayer(handle); refresh() }
                        MiniButton(if (layerVisible) "Hide" else "Show") {
                            Native.setLayerVisible(handle, currentLayer, !layerVisible); refresh()
                        }
                        Text("Alpha", color = Muted, style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = layerOpacity,
                            onValueChange = { Native.setLayerOpacity(handle, currentLayer, it); refresh() },
                            valueRange = 0f..1f,
                            modifier = Modifier.width(90.dp)
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniButton(if (playing) "Pause" else "Play") { playing = !playing }
                        MiniButton("FPS+") { fps = (fps + 1f).coerceAtMost(30f); Native.setFps(handle, fps) }
                        MiniButton("FPS-") { fps = (fps - 1f).coerceAtLeast(1f); Native.setFps(handle, fps) }
                        Text("${fps.toInt()}fps", color = Muted, style = MaterialTheme.typography.labelSmall)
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
                            modifier = Modifier.width(64.dp)
                        )
                        MiniButton("+F") { Native.addFrame(handle); refresh() }
                        MiniButton("Dup") { Native.duplicateFrame(handle); refresh() }
                        MiniButton("-F") { Native.deleteFrame(handle); refresh() }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (index in 0 until frameCount) {
                            Box(
                                Modifier
                                    .padding(end = 6.dp)
                                    .size(38.dp)
                                    .background(if (index == currentFrame) Accent else Raised, RoundedCornerShape(10.dp))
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
}
