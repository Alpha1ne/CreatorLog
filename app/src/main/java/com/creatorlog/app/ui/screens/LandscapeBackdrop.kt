package com.creatorlog.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.creatorlog.app.ui.theme.referencePalette

/** Decorative, normalized vector layers. No input handlers or accessibility nodes. */
@Composable
fun LandscapeBackdrop(modifier: Modifier = Modifier) {
    val palette = referencePalette
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.linearGradient(listOf(Color(0xFF386B60), Color(0xFF103C35))))
        fun layer(start: Float, middle: Float, end: Float, color: Color) {
            val path = Path().apply {
                moveTo(0f, h * start)
                cubicTo(w * .25f, h * (start - .28f), w * .40f, h * (middle + .20f), w * .60f, h * middle)
                cubicTo(w * .80f, h * (middle - .18f), w * .83f, h * (end + .30f), w, h * end)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(path, Brush.verticalGradient(listOf(color, color.copy(alpha = .88f))))
        }
        layer(.52f, .65f, .46f, Color(0xFF557C60))
        layer(.69f, .77f, .59f, Color(0xFF9BA97B))
        layer(.78f, .88f, .77f, Color(0xFFC8CFAD))
        layer(.87f, .99f, 1.04f, palette.background)
    }
}
