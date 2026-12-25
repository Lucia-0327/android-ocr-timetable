package io.github.lucia0327.timetable

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 为逐格文字识别生成多路输入，调用方负责回收返回的位图。 */
object OcrBitmapEnhancer {
    private const val MAX_OUTPUT_EDGE = 4096
    private const val MAX_OUTPUT_PIXELS = 4_000_000.0
    private const val LIGHT_CONTRAST = 1.12f

    /**
     * 依次返回彩色平滑放大 2 倍、彩色平滑放大 3 倍、灰度轻对比增强 2.5 倍。
     * 输入应当是已经去除表格线的课程单元格；原图尺寸异常大时会等比限制输出，避免内存暴涨。
     * 本函数不会回收 [source]。
     */
    fun createVariants(source: Bitmap): List<Bitmap> {
        require(!source.isRecycled) { "不能处理已经回收的位图" }
        require(source.width > 0 && source.height > 0) { "位图尺寸必须大于零" }

        val created = ArrayList<Bitmap>(3)
        try {
            created += renderVariant(source, scale = 2.0, grayscaleContrast = false)
            created += renderVariant(source, scale = 3.0, grayscaleContrast = false)
            created += renderVariant(source, scale = 2.5, grayscaleContrast = true)
            return created
        } catch (error: Throwable) {
            created.forEach { bitmap ->
                if (!bitmap.isRecycled) bitmap.recycle()
            }
            throw error
        }
    }

    private fun renderVariant(source: Bitmap, scale: Double, grayscaleContrast: Boolean): Bitmap {
        val (targetWidth, targetHeight) = calculateTargetSize(source, scale)
        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        return try {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            if (grayscaleContrast) {
                paint.colorFilter = ColorMatrixColorFilter(grayscaleContrastMatrix(LIGHT_CONTRAST))
            }
            Canvas(output).apply {
                drawColor(Color.WHITE)
                drawBitmap(source, null, Rect(0, 0, targetWidth, targetHeight), paint)
            }
            output
        } catch (error: Throwable) {
            output.recycle()
            throw error
        }
    }

    private fun calculateTargetSize(source: Bitmap, scale: Double): Pair<Int, Int> {
        val requestedWidth = source.width * scale
        val requestedHeight = source.height * scale
        val edgeLimit = minOf(
            1.0,
            MAX_OUTPUT_EDGE / requestedWidth,
            MAX_OUTPUT_EDGE / requestedHeight
        )
        val pixelLimit = minOf(
            1.0,
            sqrt(MAX_OUTPUT_PIXELS / (requestedWidth * requestedHeight))
        )
        val safeRatio = minOf(edgeLimit, pixelLimit)
        val width = (requestedWidth * safeRatio).roundToInt().coerceAtLeast(1)
        val height = (requestedHeight * safeRatio).roundToInt().coerceAtLeast(1)
        return width to height
    }

    private fun grayscaleContrastMatrix(contrast: Float): ColorMatrix {
        val offset = (1f - contrast) * 127.5f
        val red = 0.213f * contrast
        val green = 0.715f * contrast
        val blue = 0.072f * contrast
        return ColorMatrix(
            floatArrayOf(
                red, green, blue, 0f, offset,
                red, green, blue, 0f, offset,
                red, green, blue, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
}
