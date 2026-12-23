package com.example.metaforge.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import metaforge.composeapp.generated.resources.Res
import metaforge.composeapp.generated.resources.forge
import metaforge.composeapp.generated.resources.forge_name
import metaforge.composeapp.generated.resources.text
import metaforge.composeapp.generated.resources.text_narrow
import metaforge.composeapp.generated.resources.text_strong
import org.jetbrains.compose.resources.Font

/**
 * Two typefaces. Grenze Gotisch, a blackletter that stays readable, carries headings, hero names
 * and large numbers; its gothic capitals are kept for the app's name and the name on a hero's page.
 * Saira carries everything one reads.
 */
class MFFonts(
    val head: FontFamily,
    val name: FontFamily,
    val text: FontFamily,
    val strong: FontFamily,
    val narrow: FontFamily
)

val LocalMFFonts = staticCompositionLocalOf<MFFonts> { error("MetaForgeTheme is missing") }

@Composable
fun rememberMFFonts(): MFFonts {
    val head = FontFamily(Font(Res.font.forge))
    val name = FontFamily(Font(Res.font.forge_name))
    val text = FontFamily(Font(Res.font.text))
    val strong = FontFamily(Font(Res.font.text_strong))
    val narrow = FontFamily(Font(Res.font.text_narrow))
    return remember { MFFonts(head, name, text, strong, narrow) }
}

object MFType {
    /** Headings, hero names, numbers one should see first. The line is as high as the letters. */
    @Composable @ReadOnlyComposable
    fun head(size: TextUnit) = TextStyle(fontFamily = LocalMFFonts.current.head, fontSize = size, lineHeight = 1.0.em, lineHeightStyle = tight)

    /** The same letters with their gothic capitals. */
    @Composable @ReadOnlyComposable
    fun name(size: TextUnit) = TextStyle(fontFamily = LocalMFFonts.current.name, fontSize = size, lineHeight = 1.0.em, lineHeightStyle = tight)

    @Composable @ReadOnlyComposable
    fun text(size: TextUnit = 15.sp) = TextStyle(fontFamily = LocalMFFonts.current.text, fontSize = size, lineHeight = 1.35.em, lineHeightStyle = even)

    @Composable @ReadOnlyComposable
    fun strong(size: TextUnit = 15.sp) = TextStyle(fontFamily = LocalMFFonts.current.strong, fontSize = size, lineHeight = 1.25.em, lineHeightStyle = even)

    /** Hero names below small portraits. */
    @Composable @ReadOnlyComposable
    fun narrow(size: TextUnit = 13.sp) = TextStyle(fontFamily = LocalMFFonts.current.narrow, fontSize = size, lineHeight = 1.15.em, lineHeightStyle = even)

    private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    private val even = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
}

/** For words inside a drawing (the map, the board), which has no room for the largest system font sizes. */
@Composable @ReadOnlyComposable
fun TextUnit.capped(limit: Float = 1.2f): TextUnit {
    val scale = LocalDensity.current.fontScale
    return if (scale > limit) this * (limit / scale) else this
}
