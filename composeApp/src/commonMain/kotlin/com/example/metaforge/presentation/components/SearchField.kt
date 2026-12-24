package com.example.metaforge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/**
 * A search that belongs to a screen. The field keeps its own text: letters that went to the view model
 * and back would arrive late and get mixed up when somebody types fast.
 */
class HeroSearch(private val onQuery: (String) -> Unit) {
    var isOpen by mutableStateOf(false)
        internal set
    fun open() { isOpen = true }

    var text by mutableStateOf("")
        private set

    fun type(text: String) {
        this.text = text
        onQuery(text)
    }

    /** A letter from the keys of a computer. */
    fun add(letter: Char) {
        isOpen = true
        type(text + letter)
    }

    /** Takes the last letter back. With the last one the search is over. */
    fun erase() = if (text.length > 1) type(text.dropLast(1)) else close()

    fun close() {
        isOpen = false
        type("")
    }
}

@Composable
fun rememberHeroSearch(onQuery: (String) -> Unit): HeroSearch = remember { HeroSearch(onQuery) }

/**
 * The field of a [HeroSearch], at the bottom of the screen where the thumb and the keyboard are. The search ends with
 * a hero, the cross or the back gesture. It doesn't end with the focus: a list that moved while it is being tapped would lose the tap.
 *
 * @param takesFocus for a field that is only there while the search is open
 * @param onEnter the key of the keyboard that finishes the search
 */
@Composable
fun SearchField(search: HeroSearch, modifier: Modifier = Modifier, takesFocus: Boolean = false, onEnter: () -> Unit = {}) {
    val focus = LocalFocusManager.current
    val field = remember { FocusRequester() }
    if (takesFocus) LaunchedEffect(Unit) { field.requestFocus() }
    LaunchedEffect(search.isOpen) { if (!search.isOpen) focus.clearFocus() }
    BackHandler(search.isOpen) { search.close() }
    val words = MFType.text(16.sp.capped(1.3f)).copy(color = MFColors.Text)
    var typed by remember { mutableStateOf(TextFieldValue()) }
    // Letters can also come from the keys of a computer without the field. The cursor stays behind the last one.
    val shown = if (typed.text == search.text) typed else TextFieldValue(search.text, TextRange(search.text.length))
    BasicTextField(
        value = shown,
        onValueChange = { typed = it; if (it.text != search.text) search.type(it.text) },
        singleLine = true,
        textStyle = words,
        cursorBrush = SolidColor(MFColors.Blue),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onEnter() }),
        modifier = modifier.height(52.dp).focusRequester(field).onFocusChanged { if (it.isFocused) search.isOpen = true }.semantics { contentDescription = "Find a hero" },
        decorationBox = { field ->
            Row(
                Modifier.fillMaxSize().background(MFColors.Ink).border(2.dp, if (search.isOpen) MFColors.Text else MFColors.Edge).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignIcon(Signs.Search, if (search.isOpen) MFColors.Text else MFColors.Dim, Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Box(Modifier.weight(1f).padding(end = 6.dp)) {
                    if (search.text.isEmpty()) Text("Find a hero", style = words, color = MFColors.Dim, maxLines = 1, softWrap = false)
                    field()
                }
                if (search.isOpen) Tool(Signs.Close, "Stop searching", search::close)
            }
        }
    )
}
