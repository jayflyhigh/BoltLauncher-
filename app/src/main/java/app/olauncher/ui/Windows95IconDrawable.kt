package app.olauncher.ui

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.DrawableCompat

/** Original low-resolution artwork with the classic 16-color desktop palette. */
internal class Windows95IconDrawable(context: Context, icon: Int, private val size: Int) : Drawable() {
    private val name = context.resources.getResourceEntryName(icon)
    private val glyph = AppCompatResources.getDrawable(context, icon)?.mutate()
    private val paint = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
    private val art = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
    private val black = Color.BLACK
    private val white = Color.WHITE
    private val gray = 0xFFC0C0C0.toInt()
    private val dark = 0xFF808080.toInt()
    private val navy = 0xFF000080.toInt()
    private val teal = 0xFF008080.toInt()
    private val cyan = 0xFF00FFFF.toInt()
    private val yellow = 0xFFFFFF00.toInt()
    private val green = 0xFF008000.toInt()
    private val red = 0xFFFF0000.toInt()
    init {
        val c = Canvas(art)
        val p = Paint()
        fun rect(l: Int,t: Int,r: Int,b: Int,color: Int) {
            p.color = color; c.drawRect(l.toFloat(),t.toFloat(),r.toFloat(),b.toFloat(),p)
        }
        fun poly(color: Int, vararg xy: Int) {
            val path = Path().apply {
                moveTo(xy[0].toFloat(),xy[1].toFloat())
                for (i in 2 until xy.size step 2) lineTo(xy[i].toFloat(),xy[i+1].toFloat())
                close()
            }
            p.color = color; c.drawPath(path,p)
        }
        fun frame(l:Int,t:Int,r:Int,b:Int,fill:Int) {
            rect(l,t,r,b,black); rect(l+1,t+1,r-1,b-1,dark)
            rect(l+1,t+1,r-2,b-2,white); rect(l+3,t+3,r-3,b-3,fill)
        }
        when {
            name.contains("lightning") || name.contains("thunder") -> {
                poly(black,18,2,5,18,13,18,10,30,28,11,19,11,23,2)
                poly(yellow,18,5,9,16,16,16,14,24,24,13,16,13,20,5)
                rect(17,6,19,10,white)
            }
            name.contains("web") -> {
                // Classic desktop Internet globe: stepped sphere, blue seas,
                // green continents and a bright upper-left highlight.
                for (y in 1..30) for (x in 1..30) {
                    val dx = x - 15.5f
                    val dy = y - 15.5f
                    val rr = dx * dx + dy * dy
                    if (rr <= 225f) {
                        val shade = when {
                            rr > 190f -> navy
                            dx + dy < -11f -> 0xFF80C0FF.toInt()
                            dx + dy > 11f -> 0xFF0000A0.toInt()
                            else -> 0xFF0080E0.toInt()
                        }
                        rect(x,y,x+1,y+1,shade)
                    }
                }
                poly(green,7,7,11,5,17,5,17,8,14,9,15,12,11,14,10,18,7,16,5,12)
                poly(0xFF80D040.toInt(),7,7,11,5,15,5,14,8,10,9,10,12,7,12)
                poly(green,13,17,18,16,21,19,19,23,16,28,14,24,14,21)
                poly(0xFF80D040.toInt(),13,17,18,16,19,19,15,21)
                poly(green,21,7,25,8,28,12,27,16,24,15,23,12,19,11)
                poly(0xFF80D040.toInt(),21,7,25,8,27,11,23,11)
                rect(9,4,14,5,white)
                rect(6,6,9,7,white)
                rect(4,9,5,13,0xFF80C0FF.toInt())
            }
            name.contains("search") -> {
                poly(black,6,3,19,3,24,8,24,19,20,23,29,29,25,32,16,23,6,23,2,19,2,8)
                poly(gray,7,5,18,5,22,9,22,18,18,21,7,21,4,18,4,9)
                rect(7,8,19,18,cyan); rect(8,9,13,11,white)
                poly(navy,20,21,28,28,26,30,18,23)
            }
            name.contains("message") -> {
                frame(2,5,30,25,white)
                poly(black,4,8,16,18,28,8,27,6,16,15,5,6)
                poly(yellow,4,22,13,15,16,18,19,15,28,22)
            }
            name.contains("whatsapp") -> {
                poly(black,9,2,23,2,29,8,30,20,24,28,13,29,2,31,5,22,2,16,3,8)
                poly(white,9,4,22,4,27,9,28,19,23,26,13,27,5,29,7,22,4,16,5,9)
                poly(0xFF008000.toInt(),10,6,22,6,25,10,26,19,22,24,13,25,8,26,9,21,6,15,7,10)
                poly(0xFF40C040.toInt(),10,6,20,6,23,9,12,9,8,14,7,10)
                poly(white,11,10,15,10,17,15,14,17,18,21,21,18,25,20,23,24,19,24,13,20,9,14)
            }
            name.contains("call") || name.contains("phone") -> {
                poly(black,5,4,12,4,15,11,11,15,17,21,21,17,28,20,28,27,23,30,15,27,5,17,2,9)
                poly(green,5,6,10,6,12,11,8,15,17,24,22,20,26,22,26,26,22,28,15,25,7,17,4,9)
                rect(6,6,9,9,white)
            }
            name.contains("transparency") -> {
                frame(9,2,30,23,teal); frame(2,9,23,30,white)
                for (y in 12..25 step 4) for (x in 5..18 step 4) if ((x+y)%8==1) rect(x,y,x+4,y+4,gray)
                rect(11,12,20,20,cyan)
            }
            name.contains("theme") || name.contains("palette") || name.contains("frosted") -> {
                frame(2,4,30,28,gray)
                rect(5,7,15,14,red); rect(17,7,27,14,yellow)
                rect(5,16,15,25,green); rect(17,16,27,25,navy)
            }
            name.contains("wallpaper") -> {
                frame(2,4,30,28,cyan)
                poly(green,5,24,13,12,19,20,23,15,27,24)
                rect(21,8,26,13,yellow)
            }
            name.contains("delete") || name.contains("uninstall") -> {
                frame(7,9,25,29,gray); rect(5,6,27,9,black)
                rect(12,3,20,6,dark); rect(12,12,14,26,dark); rect(18,12,20,26,dark)
            }
            else -> {
                // Rasterize the remaining action symbols onto a classic two-tone document.
                frame(3,3,29,29,white)
                rect(5,5,27,9,navy)
                glyph?.let {
                    val tint = when {
                        name.contains("power") -> red
                        name.contains("store") || name.contains("alias") -> green
                        name.contains("settings") -> dark
                        else -> navy
                    }
                    DrawableCompat.setTint(it,tint)
                    it.setBounds(7,10,25,27); it.draw(c)
                }
            }
        }
    }
    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size
    override fun draw(canvas: Canvas) { if (!bounds.isEmpty) canvas.drawBitmap(art,null,bounds,paint) }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
