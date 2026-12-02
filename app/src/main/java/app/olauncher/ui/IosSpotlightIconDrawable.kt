package app.olauncher.ui

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources

/** Original rounded, SF-style symbols sized for the launcher dock. */
internal class IosSpotlightIconDrawable(context: Context, icon: Int, private val size: Int) : Drawable() {
    private val name = context.resources.getResourceEntryName(icon)
    private val glyph = AppCompatResources.getDrawable(context, icon)?.mutate()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var opacity = 255
    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val save = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width()/32f, bounds.height()/32f)
        val thunder = name.contains("thunder") || name.contains("lightning")
        val green = name.contains("call") || name.contains("phone") || name.contains("whatsapp") || name.contains("message")
        // Soft glass controls, with dedicated semantic colors instead of identical tiles.
        val top = when {
            thunder -> 0xFF434052.toInt()
            name.contains("web") -> 0xFFF6FBFF.toInt()
            green -> 0xFF53E489.toInt()
            name.contains("search") -> 0xFF838B9D.toInt()
            name.contains("theme") || name.contains("palette") -> 0xFFB59BFF.toInt()
            else -> 0xFF929BAC.toInt()
        }
        val bottom = when {
            thunder -> 0xFF171821.toInt()
            name.contains("web") -> 0xFFC0D7EF.toInt()
            green -> 0xFF168B40.toInt()
            name.contains("search") -> 0xFF424958.toInt()
            name.contains("theme") || name.contains("palette") -> 0xFF6552A6.toInt()
            else -> 0xFF444B5A.toInt()
        }
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        p.alpha = opacity
        p.shader = LinearGradient(0f, 1f, 0f, 31f, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(1f,1f,31f,31f,9f,9f,p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.9f
        p.color = if (thunder) 0xFFE7C66C.toInt() else 0x99FFFFFF.toInt()
        p.alpha = if (thunder) opacity else opacity * 55 / 100
        canvas.drawRoundRect(1.5f,1.5f,30.5f,30.5f,8.5f,8.5f,p)
        p.color = Color.WHITE
        p.alpha = opacity
        p.strokeWidth = 2.1f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.style = Paint.Style.STROKE
        fun line(x:Float,y:Float,xx:Float,yy:Float) = canvas.drawLine(x,y,xx,yy,p)
        when {
            thunder -> {
                p.style = Paint.Style.FILL
                p.color = 0xFFFFE47A.toInt()
                p.alpha = opacity
                val bolt = Path().apply {
                    moveTo(18.5f, 3.5f); lineTo(6.5f, 17.8f); lineTo(14.3f, 17.8f)
                    lineTo(12.6f, 28.5f); lineTo(25.5f, 12.7f); lineTo(17.8f, 12.7f); close()
                }
                canvas.drawPath(bolt, p)
            }
            name == "dock_search" || name.contains("search") -> { canvas.drawCircle(13.5f,13.5f,6f,p); line(18f,18f,24f,24f) }
            name.contains("web") -> {
                p.color=0xFF1476D4.toInt(); p.style=Paint.Style.FILL; canvas.drawCircle(16f,16f,11f,p)
                p.color=Color.WHITE; p.style=Paint.Style.STROKE; p.strokeWidth=0.9f; canvas.drawCircle(16f,16f,9.5f,p)
                p.style=Paint.Style.FILL
                p.color=0xFFFF453A.toInt()
                canvas.drawPath(Path().apply { moveTo(22f,9f); lineTo(17.5f,17.5f); lineTo(14.5f,14.5f); close() },p)
                p.color=Color.WHITE
                canvas.drawPath(Path().apply { moveTo(10f,23f); lineTo(14.5f,14.5f); lineTo(17.5f,17.5f); close() },p)
            }
            name.contains("whatsapp") -> { canvas.drawCircle(16f,15f,9f,p); line(9f,21f,7f,26f); line(7f,26f,14f,23f); line(12f,11f,11f,15f); line(11f,15f,17f,20f); line(17f,20f,21f,18f) }
            name.contains("call") || name.contains("phone") -> { p.style=Paint.Style.FILL; val handset=Path().apply { moveTo(8f,6f); quadTo(10f,5f,12f,7f); lineTo(15f,11f); quadTo(16f,13f,12f,15f); quadTo(14f,20f,19f,21f); quadTo(21f,17f,23f,19f); lineTo(26f,23f); quadTo(27f,27f,22f,27f); quadTo(10f,24f,6f,12f); quadTo(5f,8f,8f,6f); close() }; canvas.drawPath(handset,p) }
            name.contains("transparency") -> { canvas.drawRoundRect(6f,6f,20f,20f,3f,3f,p); canvas.drawRoundRect(12f,12f,26f,26f,3f,3f,p) }
            name.contains("theme") || name.contains("palette") -> { canvas.drawCircle(16f,16f,10f,p); p.style=Paint.Style.FILL; for ((x,y) in listOf(12f to 12f,20f to 12f,12f to 20f,20f to 20f)) canvas.drawCircle(x,y,2f,p) }
            name.contains("settings") -> { canvas.drawCircle(16f,16f,7f,p); canvas.drawCircle(16f,16f,2.5f,p); for (i in 0..7) { val a=i*Math.PI/4; line(16f+8f*kotlin.math.cos(a).toFloat(),16f+8f*kotlin.math.sin(a).toFloat(),16f+11f*kotlin.math.cos(a).toFloat(),16f+11f*kotlin.math.sin(a).toFloat()) } }
            name.contains("power") -> { canvas.drawArc(7f,7f,25f,25f,-45f,270f,false,p); line(16f,5f,16f,15f) }
            name.contains("message") -> { p.style=Paint.Style.FILL; canvas.drawRoundRect(6f,7f,26f,22f,7f,7f,p); val tail=Path().apply { moveTo(10f,20f); lineTo(9f,26f); lineTo(17f,21f); close() }; canvas.drawPath(tail,p) }
            else -> glyph?.let { it.setTint(Color.WHITE); it.alpha=opacity; it.setBounds(6,6,26,26); it.draw(canvas) }
        }
        canvas.restoreToCount(save)
    }
    override fun setAlpha(alpha: Int) { opacity=alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { p.colorFilter=colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Preserve recognizable app artwork while applying the iOS rounded-square silhouette. */
internal class IosAppIconDrawable(private val source: Drawable) : Drawable() {
    private val mask = Path()
    override fun getIntrinsicWidth() = source.intrinsicWidth
    override fun getIntrinsicHeight() = source.intrinsicHeight
    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val save = canvas.save()
        val rect = RectF(bounds)
        val radius = minOf(rect.width(), rect.height()) * 0.23f
        mask.reset()
        mask.addRoundRect(rect, radius, radius, Path.Direction.CW)
        canvas.clipPath(mask)
        canvas.drawColor(0xFF363C47.toInt())
        source.bounds = bounds
        source.draw(canvas)
        canvas.restoreToCount(save)
    }
    override fun setAlpha(alpha: Int) { source.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { source.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
