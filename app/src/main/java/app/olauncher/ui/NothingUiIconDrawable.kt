package app.olauncher.ui

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.DrawableCompat

/** Monochrome circular launcher symbols with an original dot-matrix signal glyph. */
internal class NothingUiIconDrawable(context: Context, icon: Int, private val size: Int) : Drawable() {
    private val name = context.resources.getResourceEntryName(icon)
    private val glyph = AppCompatResources.getDrawable(context, icon)?.mutate()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var opacity = 255
    private val red = 0xFFFF5050.toInt()
    private val white = 0xFFF5F5F5.toInt()
    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val saved = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 32f, bounds.height() / 32f)
        fun ink(color: Int, stroke: Float = 0f) {
            paint.color = color
            paint.alpha = opacity
            paint.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
            paint.strokeWidth = stroke
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
        }
        fun line(x: Float,y: Float,xx: Float,yy: Float) = canvas.drawLine(x,y,xx,yy,paint)
        fun dots(pattern: List<String>, color: Int) {
            ink(color)
            pattern.forEachIndexed { y, row -> row.forEachIndexed { x, bit ->
                if (bit == '1') canvas.drawCircle(8f + x * 2.7f, 6.5f + y * 2.7f, 1.04f, paint)
            } }
        }
        ink(0xFF202020.toInt())
        canvas.drawCircle(16f,16f,15f,paint)
        ink(0xFF666666.toInt(),1f)
        canvas.drawCircle(16f,16f,14.4f,paint)
        when {
            name.contains("lightning") || name.contains("thunder") -> dots(listOf(
                "0001100","0011000","0110000","1111110","0001100","0011000","0110000","0100000"
            ),red)
            name == "dock_search" -> {
                ink(white,2.3f); canvas.drawCircle(13f,13f,6f,paint); line(17.5f,17.5f,23f,23f)
                ink(red); canvas.drawCircle(23f,8f,1.4f,paint)
            }
            name.contains("web") -> {
                ink(white,1.65f); canvas.drawCircle(16f,16f,9f,paint)
                canvas.drawOval(12f,7f,20f,25f,paint)
                line(7f,16f,25f,16f)
                ink(red); canvas.drawCircle(23f,9f,1.8f,paint)
            }
            name.contains("whatsapp") -> {
                ink(white,1.65f); canvas.drawCircle(16f,15f,8.5f,paint)
                line(9f,20f,7f,25f); line(7f,25f,13f,23f)
                ink(white,2.4f); line(12f,11f,11f,14f); line(11f,14f,16f,19f); line(16f,19f,20f,18f)
            }
            name.contains("call") || name.contains("phone") -> {
                ink(white,3.2f); line(10f,8f,8f,12f); line(8f,12f,13f,20f)
                line(13f,20f,20f,24f); line(20f,24f,24f,21f)
                line(10f,8f,13f,12f); line(24f,21f,20f,18f)
            }
            name.contains("message") -> {
                ink(white,1.8f); canvas.drawRoundRect(7f,8f,25f,21f,4f,4f,paint)
                line(11f,21f,10f,25f); line(10f,25f,16f,21f)
                ink(white); for (x in 11..21 step 5) canvas.drawCircle(x.toFloat(),14.5f,1.25f,paint)
            }
            name.contains("transparency") -> {
                ink(white,1.7f); canvas.drawRoundRect(8f,7f,20f,19f,2f,2f,paint)
                canvas.drawRoundRect(12f,12f,24f,25f,2f,2f,paint)
                ink(red); canvas.drawCircle(20f,21f,1.3f,paint)
            }
            name.contains("theme") || name.contains("palette") || name.contains("frosted") -> {
                dots(listOf("0111100","1100110","1100110","0111100","0011000","0011000","0011000"),white)
                ink(red); canvas.drawCircle(22f,22f,2f,paint)
            }
            else -> {
                // Rasterize the source silhouette as a real dot-matrix glyph rather than tinting it.
                glyph?.let { g ->
                    val mask = Bitmap.createBitmap(21,21,Bitmap.Config.ARGB_8888)
                    DrawableCompat.setTint(g,Color.WHITE)
                    g.setBounds(0,0,21,21)
                    g.draw(Canvas(mask))
                    ink(if (name.contains("delete") || name.contains("power")) red else white)
                    for (y in 1..19 step 2) for (x in 1..19 step 2) {
                        if (Color.alpha(mask.getPixel(x,y)) > 80)
                            canvas.drawCircle(6f + x,6f + y,0.82f,paint)
                    }
                    mask.recycle()
                }
            }
        }
        canvas.restoreToCount(saved)
    }
    override fun setAlpha(alpha: Int) { opacity = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
