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
        val blue = name.contains("web") || name.contains("search")
        p.color = if (thunder) 0xFF171A24.toInt() else if (green) 0xFF219B46.toInt() else if (blue) 0xFF1767C3.toInt() else 0xFF525A68.toInt()
        p.alpha = opacity
        p.style = Paint.Style.FILL
        canvas.drawRoundRect(1f,1f,31f,31f,8f,8f,p)
        if (thunder) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.4f
            p.color = 0xFF8ABEFF.toInt()
            p.alpha = opacity
            canvas.drawRoundRect(1.7f,1.7f,30.3f,30.3f,7.4f,7.4f,p)
        }
        p.color = Color.WHITE
        p.alpha = opacity
        p.strokeWidth = 2.1f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.style = Paint.Style.STROKE
        fun line(x:Float,y:Float,xx:Float,yy:Float) = canvas.drawLine(x,y,xx,yy,p)
        when {
            name.contains("search") -> { canvas.drawCircle(13.5f,13.5f,6f,p); line(18f,18f,24f,24f) }
            name.contains("web") -> { canvas.drawCircle(16f,16f,10f,p); val needle=Path().apply { moveTo(21f,10f); lineTo(18f,18f); lineTo(11f,22f); lineTo(14f,14f); close() }; p.style=Paint.Style.FILL; canvas.drawPath(needle,p) }
            name.contains("whatsapp") -> { canvas.drawCircle(16f,15f,9f,p); line(9f,21f,7f,26f); line(7f,26f,14f,23f); line(12f,11f,11f,15f); line(11f,15f,17f,20f); line(17f,20f,21f,18f) }
            name.contains("call") || name.contains("phone") -> { p.style=Paint.Style.FILL; val handset=Path().apply { moveTo(8f,6f); quadTo(10f,5f,12f,7f); lineTo(15f,11f); quadTo(16f,13f,12f,15f); quadTo(14f,20f,19f,21f); quadTo(21f,17f,23f,19f); lineTo(26f,23f); quadTo(27f,27f,22f,27f); quadTo(10f,24f,6f,12f); quadTo(5f,8f,8f,6f); close() }; canvas.drawPath(handset,p) }
            name.contains("transparency") -> { canvas.drawRoundRect(6f,6f,20f,20f,3f,3f,p); canvas.drawRoundRect(12f,12f,26f,26f,3f,3f,p) }
            name.contains("theme") || name.contains("palette") -> { canvas.drawCircle(16f,16f,10f,p); p.style=Paint.Style.FILL; for ((x,y) in listOf(12f to 12f,20f to 12f,12f to 20f,20f to 20f)) canvas.drawCircle(x,y,2f,p) }
            name.contains("settings") -> { canvas.drawCircle(16f,16f,7f,p); canvas.drawCircle(16f,16f,2.5f,p); for (i in 0..7) { val a=i*Math.PI/4; line(16f+8f*kotlin.math.cos(a).toFloat(),16f+8f*kotlin.math.sin(a).toFloat(),16f+11f*kotlin.math.cos(a).toFloat(),16f+11f*kotlin.math.sin(a).toFloat()) } }
            name.contains("power") -> { canvas.drawArc(7f,7f,25f,25f,-45f,270f,false,p); line(16f,5f,16f,15f) }
            name.contains("message") -> { p.style=Paint.Style.FILL; canvas.drawRoundRect(6f,7f,26f,22f,7f,7f,p); val tail=Path().apply { moveTo(10f,20f); lineTo(9f,26f); lineTo(17f,21f); close() }; canvas.drawPath(tail,p) }
            name.contains("thunder") || name.contains("lightning") -> { p.style=Paint.Style.FILL; p.color=0xFFFFD60A.toInt(); p.alpha=opacity; val bolt=Path().apply { moveTo(18f,4f); lineTo(8f,18f); lineTo(15f,18f); lineTo(13f,28f); lineTo(25f,12f); lineTo(18f,12f); close() }; canvas.drawPath(bolt,p) }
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
