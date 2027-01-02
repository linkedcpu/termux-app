package com.termux.app.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

fun Modifier.textureOverlay(style: TextureStyle, color: Color): Modifier = when (style) {
    TextureStyle.None -> this
    else -> this.drawWithCache {
        onDrawWithContent {
            drawContent()
            when (style) {
                TextureStyle.Noise -> drawNoise(color)
                TextureStyle.Grid -> drawGrid(color)
                TextureStyle.Wave -> drawWave(color)
                TextureStyle.None -> {}
            }
        }
    }
}

private fun DrawScope.drawNoise(color: Color) {
    val random = Random(42)
    val c = color.copy(alpha = 0.1f)
    repeat(1200) {
        drawCircle(c, radius = 1.2f, center = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height))
    }
}

private fun DrawScope.drawGrid(color: Color) {
    val c = color.copy(alpha = 0.12f)
    var y = 0f
    while (y < size.height) { drawLine(c, Offset(0f, y), Offset(size.width, y), 1f); y += 28f }
    var x = 0f
    while (x < size.width) { drawLine(c, Offset(x, 0f), Offset(x, size.height), 1f); x += 28f }
}

private fun DrawScope.drawWave(color: Color) {
    val amplitude = size.height * 0.06f
    val wavelength = size.width / 2.5f
    repeat(3) { i ->
        val path = Path()
        val off = i * amplitude * 0.7f
        path.moveTo(0f, size.height / 2f + off)
        for (x in 0..size.width.toInt() step 4) {
            val y = size.height / 2f + off + amplitude * sin(x / wavelength * 2 * PI).toFloat()
            path.lineTo(x.toFloat(), y)
        }
        drawPath(path, color.copy(alpha = 0.12f - i * 0.03f))
    }
}
