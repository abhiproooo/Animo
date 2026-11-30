package com.animo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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

private val Bg = Color(0xFF101217)
private val Panel = Color(0xFF1C1F27)
private val Accent = Color(0xFF5B8CFF)
private val AccentWarm = Color(0xFFFFB74D)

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
fun AnimoScreen(handle: Long, context: Context) {
    var tool by remember { mutableIntStateOf(0) } // 0 = brush, 1 = eraser, 2 = eyedropper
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
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp)) {
            Text("Animo", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.padding(end = 8.dp))
            Button(onClick = { Native.undo(handle); refresh() }, enabled = canUndo) { Text("Undo") }
            Button(onClick = { Native.redo(handle); refresh() }, enabled = canRedo) { Text("Redo") }
            Button(onClick = { saveProject(handle, context) }) { Text("Save") }
            Button(onClick = { loadProject(handle, context); refresh() }) { Text("Load") }
            Button(onClick = { exportFrames(handle, context); refresh() }) { Text("Export") }
            Button(onClick = { shareFrames(handle, context); refresh() }) { Text("Share") }
        }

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
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(10.dp)
                .background(Color.White, RoundedCornerShape(12.dp))
        )

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp)) {
            Button(onClick = { tool = 0 }) { Text(if (tool == 0) "[Brush]" else "Brush") }
            Button(onClick = { tool = 1 }) { Text(if (tool == 1) "[Eraser]" else "Eraser") }
            Button(onClick = { tool = 2 }) { Text(if (tool == 2) "[Dropper]" else "Dropper") }
            val swatches = listOf(
                0xFF000000.toInt() to "K",
                0xFFFF0000.toInt() to "R",
                0xFF008800.toInt() to "G",
                0xFF1155FF.toInt() to "B",
                0xFFFFCC00.toInt() to "Y",
                0xFFFFFFFF.toInt() to "W"
            )
            swatches.forEach { (argb, label) ->
                Button(onClick = { colorArgb = argb }) { Text(label) }
            }
            Button(onClick = { Native.clearLayer(handle); refresh() }) { Text("Clear") }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Text("Size")
            Slider(
                value = brushSize,
                onValueChange = { brushSize = it },
                valueRange = 1f..60f,
                modifier = Modifier.weight(1f)
            )
            Text("${brushSize.toInt()}")
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp)) {
            Text("Layer ${currentLayer + 1}/$layerCount")
            Button(onClick = {
                if (currentLayer > 0) { Native.setLayer(handle, currentLayer - 1); refresh() }
            }) { Text("<") }
            Button(onClick = {
                if (currentLayer < layerCount - 1) { Native.setLayer(handle, currentLayer + 1); refresh() }
            }) { Text(">") }
            Button(onClick = { Native.addLayer(handle); refresh() }) { Text("+Layer") }
            Button(onClick = { Native.deleteLayer(handle); refresh() }) { Text("-Layer") }
            Button(onClick = {
                Native.setLayerVisible(handle, currentLayer, !layerVisible); refresh()
            }) { Text(if (layerVisible) "Hide" else "Show") }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Text("Alpha")
            Slider(
                value = layerOpacity,
                onValueChange = { Native.setLayerOpacity(handle, currentLayer, it); refresh() },
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f)
            )
            Text("${(layerOpacity * 100).toInt()}%")
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp)) {
            Button(onClick = { playing = !playing }) { Text(if (playing) "Pause" else "Play") }
            Button(onClick = {
                fps = (fps + 1f).coerceAtMost(30f)
                Native.setFps(handle, fps)
            }) { Text("FPS+") }
            Button(onClick = {
                fps = (fps - 1f).coerceAtLeast(1f)
                Native.setFps(handle, fps)
            }) { Text("FPS-") }
            Text("${fps.toInt()}fps")
            Switch(checked = onion, onCheckedChange = {
                onion = it
                Native.setOnion(handle, onion, onionOpacity)
                viewRef.value?.invalidate()
            })
            Text("Onion")
            Slider(
                value = onionOpacity,
                onValueChange = {
                    onionOpacity = it
                    Native.setOnion(handle, onion, onionOpacity)
                    viewRef.value?.invalidate()
                },
                valueRange = 0f..1f,
                modifier = Modifier.width(72.dp)
            )
            Button(onClick = { Native.addFrame(handle); refresh() }) { Text("+Frame") }
            Button(onClick = { Native.duplicateFrame(handle); refresh() }) { Text("Copy") }
            Button(onClick = { Native.deleteFrame(handle); refresh() }) { Text("-Frame") }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp)) {
            for (index in 0 until frameCount) {
                Button(
                    onClick = { Native.setFrame(handle, index); refresh() },
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(
                        "${index + 1}",
                        color = if (index == currentFrame) {
                            androidx.compose.ui.graphics.Color(0xFF008800)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}
