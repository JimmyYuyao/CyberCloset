package com.wardrobe.shared.catalog

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** 在小图上抑制边缘背景，按中心颜色的覆盖量生成主辅色和可靠性。 */
fun analyzeColors(pixels: IntArray, width: Int, height: Int): ColorSuggestion {
    if (width < 4 || height < 4 || width.toLong() * height != pixels.size.toLong()) return ColorSuggestion(emptyList(), false)
    val inner = IntArray(ClothingColor.entries.size)
    val border = IntArray(inner.size)
    var centerTotal = 0
    var borderTotal = 0
    var brightness = 0
    for (y in 0 until height) for (x in 0 until width) {
        val pixel = pixels[y * width + x]
        if ((pixel ushr 24) < 128) continue
        val rgb = classifyColor(pixel)
        if (x in width / 5 until width - width / 5 && y in height / 5 until height - height / 5) {
            inner[rgb.ordinal]++
            centerTotal++
            brightness += max((pixel shr 16) and 255, max((pixel shr 8) and 255, pixel and 255))
        } else {
            border[rgb.ordinal]++
            borderTotal++
        }
    }
    if (centerTotal == 0) return ColorSuggestion(emptyList(), false)
    val scores = inner.indices.map { index ->
        val proportion = inner[index].toDouble() / centerTotal
        val edgeProportion = if (borderTotal == 0) 0.0 else border[index].toDouble() / borderTotal
        proportion * (1.0 - 0.55 * edgeProportion)
    }
    val ordered = scores.indices.sortedByDescending { scores[it] }
    val first = ordered.first()
    val share = inner[first].toDouble() / centerTotal
    val reliable = brightness / centerTotal >= 23 && share >= 0.37 && scores[first] >= 0.27
    val selected = ordered.filter { scores[it] >= 0.12 }.take(3).map { ClothingColor.entries[it] }
    return ColorSuggestion(selected, reliable)
}

private fun classifyColor(pixel: Int): ClothingColor {
    val red = ((pixel shr 16) and 255) / 255.0
    val green = ((pixel shr 8) and 255) / 255.0
    val blue = (pixel and 255) / 255.0
    val max = max(red, max(green, blue))
    val min = min(red, min(green, blue))
    val spread = max - min
    if (max < 0.18) return ClothingColor.BLACK
    if (spread < 0.11) return if (min > 0.79) ClothingColor.WHITE else ClothingColor.GRAY
    val angle = 60 * when (max) {
        red -> ((green - blue) / spread) % 6
        green -> (blue - red) / spread + 2
        else -> (red - green) / spread + 4
    }
    val hue = (angle + 360) % 360
    return when {
        hue in 20.0..64.0 && max < 0.57 -> ClothingColor.BROWN
        hue in 20.0..65.0 && spread < 0.34 && max > 0.62 -> ClothingColor.BEIGE
        hue >= 340 || hue < 14 -> if (max > 0.68 && abs(red - green) < 0.46) ClothingColor.PINK else ClothingColor.RED
        hue < 42 -> ClothingColor.ORANGE
        hue < 68 -> ClothingColor.YELLOW
        hue < 166 -> ClothingColor.GREEN
        hue < 255 -> ClothingColor.BLUE
        hue < 309 -> ClothingColor.PURPLE
        else -> ClothingColor.PINK
    }
}
