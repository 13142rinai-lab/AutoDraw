
package com.autodraw.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

data class Stroke(val color: Int, val points: List<Pair<Float, Float>>)

object Trajectory {
    // Produces short horizontal runs from an image. Coordinates are normalized to 0..1.
    // This deliberately favors a predictable, low-density trace over thousands of taps.
    fun fromBitmap(source: Bitmap, maxRows: Int = 80, maxRuns: Int = 1200): List<Stroke> {
        val w = source.width
        val h = source.height
        if (w < 2 || h < 2) return emptyList()
        val rows = min(maxRows, h)
        val stepY = max(1, h / rows)
        val result = mutableListOf<Stroke>()
        var runs = 0
        var y = 0
        while (y < h && runs < maxRuns) {
            var x = 0
            while (x < w && runs < maxRuns) {
                val c = source.getPixel(x, y)
                if (Color.alpha(c) < 40 || brightness(c) > 238) { x += max(2, w / 180); continue }
                val start = x
                val stride = max(1, w / 220)
                var last = c
                while (x < w && colorDistance(source.getPixel(x, y), c) < 95) {
                    last = source.getPixel(x, y)
                    x += stride
                }
                val end = min(w - 1, max(start + 1, x - stride))
                result.add(Stroke(average(c, last), listOf(
                    start.toFloat() / w to y.toFloat() / h,
                    end.toFloat() / w to y.toFloat() / h
                )))
                runs++
                x += stride * 2
            }
            y += stepY
        }
        return result
    }
    private fun brightness(c: Int) = (Color.red(c) + Color.green(c) + Color.blue(c)) / 3
    private fun colorDistance(a: Int, b: Int) =
        kotlin.math.abs(Color.red(a)-Color.red(b)) +
        kotlin.math.abs(Color.green(a)-Color.green(b)) +
        kotlin.math.abs(Color.blue(a)-Color.blue(b))
    private fun average(a: Int, b: Int) = Color.rgb(
        (Color.red(a)+Color.red(b))/2, (Color.green(a)+Color.green(b))/2, (Color.blue(a)+Color.blue(b))/2
    )
}
