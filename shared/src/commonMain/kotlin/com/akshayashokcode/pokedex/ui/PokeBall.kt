package com.akshayashokcode.pokedex.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** Fills the canvas with a Poké Ball. */
fun DrawScope.pokeBall() {
    val radius = size.minDimension / 2
    val box = Size(radius * 2, radius * 2)
    val corner = center - Offset(radius, radius)
    val ink = Color(0xFF22232A)
    drawArc(Color(0xFFE3344A), 180f, 180f, true, corner, box)
    drawArc(Color(0xFFF7F7F5), 0f, 180f, true, corner, box)
    drawRect(ink, Offset(corner.x, center.y - radius * 0.08f), Size(radius * 2, radius * 0.16f))
    drawCircle(ink, radius * 0.32f)
    drawCircle(Color.White, radius * 0.2f)
    // Shading, lit from the top left.
    drawCircle(
        Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.28f)),
            center = center - Offset(radius * 0.4f, radius * 0.45f),
            radius = radius * 1.6f,
        ),
        radius,
    )
}
