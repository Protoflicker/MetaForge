package com.example.metaforge.presentation.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** How far a cut rises over the width it runs across; the angle of the logo. */
const val SLANT = 0.27f

/** A tile whose lower ([top] = false) or upper edge is cut on a slant, rising to the right. */
class CutShape(private val top: Boolean = false, private val inset: Dp = 0.dp, private val slant: Float = SLANT) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val rise = size.width * slant
        val gap = with(density) { inset.toPx() }
        return Outline.Generic(Path().apply {
            if (top) {
                moveTo(0f, rise + gap); lineTo(size.width, gap); lineTo(size.width, size.height); lineTo(0f, size.height)
            } else {
                moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height - rise - gap); lineTo(0f, size.height - gap)
            }
            close()
        })
    }

    override fun equals(other: Any?) = other is CutShape && other.top == top && other.inset == inset && other.slant == slant
    override fun hashCode() = (top.hashCode() * 31 + inset.hashCode()) * 31 + slant.hashCode()
}

/** A plate at the edge of the screen: straight outside, cut on a slant towards the middle. */
class SideShape(private val isLeft: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cut = minOf(size.height * SLANT, size.width / 4)
        return Outline.Generic(Path().apply {
            if (isLeft) {
                moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width - cut, size.height); lineTo(0f, size.height)
            } else {
                moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(cut, size.height)
            }
            close()
        })
    }

    override fun equals(other: Any?) = other is SideShape && other.isLeft == isLeft
    override fun hashCode() = isLeft.hashCode()
}

/** A bar whose right ([left] = false) or left end is cut like the tip of a blade. */
class TipShape(private val left: Boolean = false) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cut = tip(size.height)
        return Outline.Generic(Path().apply {
            if (left) {
                moveTo(cut, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height)
            } else {
                moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width - cut, size.height); lineTo(0f, size.height)
            }
            close()
        })
    }

    override fun equals(other: Any?) = other is TipShape && other.left == left
    override fun hashCode() = left.hashCode()

    companion object {
        /** Length of the cut end of a bar this high. */
        fun tip(height: Float) = height * 0.62f
        fun tip(height: Dp) = height * 0.62f
    }
}
