package com.animo

import java.nio.ByteBuffer

object Native {
    init {
        System.loadLibrary("animo-core")
    }

    external fun createProject(width: Int, height: Int): Long
    external fun destroyProject(handle: Long)
    external fun width(handle: Long): Int
    external fun height(handle: Long): Int
    external fun buffer(handle: Long): ByteBuffer
    external fun render(handle: Long)

    external fun beginStroke(handle: Long, x: Float, y: Float, argb: Int, size: Float, eraser: Boolean)
    external fun moveStroke(handle: Long, x: Float, y: Float)
    external fun endStroke(handle: Long)
    external fun cancelStroke(handle: Long)

    external fun addFrame(handle: Long)
    external fun duplicateFrame(handle: Long)
    external fun deleteFrame(handle: Long)
    external fun setFrame(handle: Long, index: Int)
    external fun frameCount(handle: Long): Int
    external fun currentFrame(handle: Long): Int

    external fun addLayer(handle: Long)
    external fun deleteLayer(handle: Long)
    external fun setLayerVisible(handle: Long, index: Int, visible: Boolean)
    external fun setLayerOpacity(handle: Long, index: Int, opacity: Float)
    external fun setLayer(handle: Long, index: Int)
    external fun layerCount(handle: Long): Int
    external fun currentLayer(handle: Long): Int
    external fun layerVisible(handle: Long, index: Int): Boolean
    external fun layerOpacity(handle: Long, index: Int): Float

    external fun setOnion(handle: Long, enabled: Boolean, opacity: Float)
    external fun onionEnabled(handle: Long): Boolean
    external fun onionOpacity(handle: Long): Float
    external fun setFps(handle: Long, fps: Float)
    external fun fps(handle: Long): Float

    external fun undo(handle: Long)
    external fun redo(handle: Long)
    external fun canUndo(handle: Long): Boolean
    external fun canRedo(handle: Long): Boolean
    external fun clearLayer(handle: Long)

    external fun save(handle: Long, path: String): Boolean
    external fun load(handle: Long, path: String): Boolean
}
