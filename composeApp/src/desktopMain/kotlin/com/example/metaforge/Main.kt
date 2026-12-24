package com.example.metaforge

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import com.example.metaforge.core.di.desktopModule
import com.example.metaforge.core.di.initKoin
import com.example.metaforge.core.util.Backs
import com.example.metaforge.core.util.WindowMemory
import com.example.metaforge.core.util.OneProgram
import com.example.metaforge.core.util.dataFolder
import com.example.metaforge.core.util.used
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import okio.Path.Companion.toOkioPath
import java.awt.Dimension
import java.awt.Frame
import java.io.File
import javax.imageio.ImageIO
import kotlin.system.exitProcess

/** Referenced by build.gradle.kts as com.example.metaforge.MainKt. */
fun main() {
    val folder = dataFolder()
    // Two of them would write to the same files. The one that is open steps in front instead.
    val program = OneProgram(folder)
    if (!program.isFirst) return

    System.setProperty("org.sqlite.tmpdir", folder.path)
    initKoin(platformModules = listOf(desktopModule(folder)))
    SingletonImageLoader.setSafe { pictures(it, folder) }
    application(exitProcessOnExit = false) { MainWindow(WindowMemory(File(folder, "window.properties")), program, ::exitApplication) }
    exitProcess(0)
}

private fun pictures(context: PlatformContext, folder: File) = ImageLoader.Builder(context)
    .memoryCache { MemoryCache.Builder().maxSizeBytes(64L * 1024 * 1024).build() }
    .diskCache { DiskCache.Builder().directory(File(folder, "pictures").toOkioPath()).maxSizeBytes(100L * 1024 * 1024).build() }
    .build()

/** A picture for every size Windows may ask for, made from docs/icon/metaforge.svg. */
private val icons by lazy {
    listOf(16, 24, 32, 48, 64, 128, 256).map { size -> WindowMemory::class.java.getResource("/icon/$size.png")!!.let(ImageIO::read) }
}

@OptIn(FlowPreview::class, ExperimentalComposeUiApi::class)
@Composable
private fun MainWindow(memory: WindowMemory, program: OneProgram, onClose: () -> Unit) {
    val state = remember { memory.state() }
    val icon = remember { BitmapPainter(icons.last().toComposeImageBitmap()) }
    Window(
        onCloseRequest = { memory.save(state); onClose() }, state, title = "MetaForge", icon = icon,
        onPreviewKeyEvent = { event -> used(event) { state.placement = if (state.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen } }
    ) {
        LaunchedEffect(Unit) {
            window.iconImages = icons
            window.minimumSize = Dimension(760, 480)
            snapshotFlow { listOf(state.size, state.position, state.placement) }.debounce(700).collect { memory.save(state) }
        }
        LaunchedEffect(Unit) {
            program.calls.collect {
                window.extendedState = window.extendedState and Frame.ICONIFIED.inv()
                // Windows does not let a program step in front by asking politely.
                window.isAlwaysOnTop = true
                window.toFront()
                window.requestFocus()
                window.isAlwaysOnTop = false
            }
        }
        // The thumb button of a mouse goes back, like in a browser.
        Box(Modifier.fillMaxSize().onPointerEvent(PointerEventType.Press) { if (it.buttons.isBackPressed) Backs.press() }) { App() }
    }
}
