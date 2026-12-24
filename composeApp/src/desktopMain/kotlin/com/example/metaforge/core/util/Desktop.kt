package com.example.metaforge.core.util

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.Properties
import kotlin.math.roundToInt

/** Everything the app keeps on this computer: %LOCALAPPDATA%\MetaForge. */
fun dataFolder(): File =
    File(System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() } ?: System.getProperty("user.home"), "MetaForge").apply { mkdirs() }

/** Makes sure the program runs once. A second start only leaves a [calls] for the first one. */
class OneProgram(folder: File) {
    private val call = File(folder, "open")
    // Windows gives the lock back when the program ends, in whatever way it does.
    private val lock = try { RandomAccessFile(File(folder, "lock"), "rw").channel.tryLock() } catch (_: IOException) { null }

    val isFirst: Boolean = lock != null

    init { if (isFirst) call.delete() else call.createNewFile() }

    /** Somebody started the program again. */
    val calls: Flow<Unit> = flow {
        while (true) {
            if (call.delete()) emit(Unit)
            delay(400)
        }
    }.flowOn(Dispatchers.IO)
}

/** Size and place of the window, as it was left. */
class WindowMemory(private val file: File) {
    private val kept = Properties().apply { try { if (file.exists()) file.inputStream().use(::load) } catch (_: Exception) { clear() } }

    fun state(): WindowState {
        val room = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
        val wide = number("width") ?: minOf(1240, (room.width * 0.92f).roundToInt())
        val high = number("height") ?: minOf(740, (room.height * 0.92f).roundToInt())
        val x = number("x")
        val y = number("y")
        // The screen it was on may be gone.
        val isSeen = x != null && y != null && GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any { screen ->
            screen.defaultConfiguration.bounds.intersection(Rectangle(x, y, wide, 40)).let { it.width >= 80 && it.height >= 20 }
        }
        return WindowState(
            placement = if (kept["maximized"] == "true") WindowPlacement.Maximized else WindowPlacement.Floating,
            position = if (isSeen) WindowPosition(x!!.dp, y!!.dp) else WindowPosition.PlatformDefault,
            size = DpSize(wide.dp, high.dp)
        )
    }

    fun save(state: WindowState) {
        if (state.placement == WindowPlacement.Floating && state.size.width.value > 0) {
            kept["width"] = "${state.size.width.value.roundToInt()}"
            kept["height"] = "${state.size.height.value.roundToInt()}"
            if (state.position.isSpecified) {
                kept["x"] = "${state.position.x.value.roundToInt()}"
                kept["y"] = "${state.position.y.value.roundToInt()}"
            }
        }
        if (state.placement != WindowPlacement.Fullscreen) kept["maximized"] = "${state.placement == WindowPlacement.Maximized}"
        try { file.outputStream().use { kept.store(it, null) } } catch (_: IOException) { /* Then it opens in the middle next time. */ }
    }

    private fun number(name: String): Int? = kept.getProperty(name)?.toIntOrNull()
}

/** Hands a key to the screen that is open. Esc goes back, F11 fills the screen. */
fun used(event: KeyEvent, onFullScreen: () -> Unit): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val stroke = when (event.key) {
        Key.Escape -> return Backs.press()
        Key.F11 -> { onFullScreen(); return true }
        Key.Enter, Key.NumPadEnter -> Stroke.Enter
        Key.Backspace -> Stroke.Erase
        Key.DirectionLeft -> Stroke.Move(-1, 0)
        Key.DirectionRight -> Stroke.Move(1, 0)
        Key.DirectionUp -> Stroke.Move(0, -1)
        Key.DirectionDown -> Stroke.Move(0, 1)
        else -> {
            if (event.isCtrlPressed && event.key == Key.Z) Stroke.Undo
            else if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return false
            else event.utf16CodePoint.toChar().takeIf { it.isLetterOrDigit() || it in " -'." }?.let { Stroke.Letter(it) } ?: return false
        }
    }
    return Strokes.send(stroke)
}
