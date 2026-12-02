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
        val green = name.contains("call") || name.contains("phone") || name.contains("whatsapp") || name.contains("message")
        val blue = name.contains("web") || name.contains("search")
        p.color = if (green) 0xFF30B85A.toInt() else if (blue) 0xFF287CE0.toInt() else 0x665D6371
        p.alpha = opacity
        p.style = Paint.Style.FILL
        canvas.drawRoundRect(1f,1f,31f,31f,8f,8f,p)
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
