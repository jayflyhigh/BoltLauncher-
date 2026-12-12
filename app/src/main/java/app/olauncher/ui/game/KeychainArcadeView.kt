package app.olauncher.ui.game

import android.content.Context
import android.graphics.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.*
import kotlin.random.Random

/** Free-play recreation of the 2005 single-button fishing arcade. */
@Suppress("UNUSED_PARAMETER")
internal class KeychainArcadeView(
    context: Context,
    restoredState: ThunderBlocks.State?,
    restoredFour: BoltFour.State?,
    private val exit: () -> Unit,
) : View(context) {
    private enum class Screen { TITLE, RULES, PLAY, PAUSE, RESULT }
    private enum class Kind { FISH, BLOWFISH, CHEST, CLOCK, TIRE, BOOT, PLATE, CAN }
    private data class Catch(val kind: Kind, val lane: Int, var x: Float,
        val speed: Float, val variant: Int, val phase: Float)
    private data class Player(val x: Float, var depth: Float = 0f, var held: Boolean = false,
        var descending: Boolean = false, var returning: Boolean = false,
        var score: Int = 0, var double: Boolean = false, var caught: Catch? = null,
        var pointer: Int = -1, var flash: Float = 0f, var message: String = "", var hoverRequested: Boolean = false)
    private val prefs = context.getSharedPreferences("fishin_time", Context.MODE_PRIVATE)
    private var sound = prefs.getBoolean("sound", true)
    private var high = prefs.getInt("high", 0)
    private var totalTickets = prefs.getInt("tickets", 0)
    private var screen = Screen.TITLE
    private var players = listOf(Player(125f))
    private val fish = mutableListOf<Catch>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixelBuffer = Bitmap.createBitmap(240, 400, Bitmap.Config.ARGB_8888)
    private val pixelCanvas = Canvas(pixelBuffer)
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val pixelDestination = RectF()
    private val rng = Random.Default
    private var last = 0L
    private var elapsed = 0f
    private var remaining = 30f
    private var spawn = 0f
    private var scale = 1f
    private var ox = 0f
    private var oy = 0f
    private var tone: ToneGenerator? = null
    private val palette = intArrayOf(0xffff63bc.toInt(), 0xffffd33d.toInt(), 0xffff8443.toInt(), 0xff79e75d.toInt())
    private val points = intArrayOf(5,8,15,30)
    private fun c(hex: Long) = hex.toInt()
    init { isClickable = true; isFocusableInTouchMode = true; contentDescription = "Fishin’ Time arcade" }
    fun snapshot(): ThunderBlocks.State? = null
    fun snapshotFour(): BoltFour.State? = null
    fun pauseGame() { if (screen == Screen.PLAY) { releaseAll(); screen = Screen.PAUSE; invalidate() } }
    fun handleBack() { when(screen) {
        Screen.PLAY -> pauseGame()
        Screen.PAUSE -> { screen = Screen.PLAY; last = 0; invalidate() }
        Screen.RULES, Screen.RESULT -> { screen = Screen.TITLE; invalidate() }
        Screen.TITLE -> exit()
    } }
    override fun onDetachedFromWindow() { tone?.release(); tone = null; super.onDetachedFromWindow() }
    private fun beep(id: Int, ms: Int = 110) {
        if (!sound) return
        try { if (tone == null) tone = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            tone?.startTone(id, ms) } catch (_: RuntimeException) { }
    }
    private fun start(two: Boolean) {
        players = if (two) listOf(Player(125f), Player(405f)) else listOf(Player(125f))
        fish.clear(); remaining = 30f; spawn = 0f; elapsed = 0f; last = 0
        repeat(4) { lane -> repeat(3) { addFish(lane, true) } }
        screen = Screen.PLAY; beep(ToneGenerator.TONE_PROP_ACK); invalidate()
    }
    private fun addFish(lane: Int, initial: Boolean = false) {
        val roll = rng.nextInt(100)
        val kind = when { initial -> Kind.FISH; roll < 3 -> Kind.BLOWFISH
            roll < 5 -> Kind.CHEST; roll < 7 -> Kind.CLOCK
            roll < 15 -> listOf(Kind.TIRE,Kind.BOOT,Kind.PLATE,Kind.CAN).random()
            else -> Kind.FISH }
        val speed = (45f + lane * 16f + rng.nextFloat()*40f) * (if(rng.nextBoolean()) 1 else -1)
        val x = if(initial) rng.nextFloat()*560f+20f else if(speed>0) -65f else 665f
        fish.add(Catch(kind,lane,x,speed,rng.nextInt(3),rng.nextFloat()*6.28f))
    }
    private fun y(f: Catch) = 300f + f.lane * 110f + sin(elapsed*3f+f.phase)*5f
    private fun hookY(a: Player) = 235f + a.depth
    private fun releaseAll() { players.forEach { it.held=false; it.pointer=-1; it.hoverRequested=false } }
    private fun step(dt: Float) {
        elapsed += dt
        if(screen != Screen.PLAY) return
        remaining -= dt
        spawn += dt
        if(spawn >= .58f) { spawn = 0f; addFish(rng.nextInt(4)) }
        fish.forEach { it.x += it.speed*dt }
        fish.removeAll { it.x < -100f || it.x > 700f }
        for(a in players) {
            a.flash = (a.flash-dt).coerceAtLeast(0f)
            if(a.descending) {
                a.depth += 280f*dt
                if(a.depth >= 425f || (!a.held && a.depth >= 65f)) { a.descending=false; a.returning=true }
            } else if(a.returning) {
                if(a.hoverRequested && a.held && a.caught == null && a.depth > 65f && a.depth < 410f) {
                    // Hover mode allows bobbing the hook by pressing again.
                    a.hoverRequested=false; a.descending=true; a.returning=false
                } else {
                    a.depth = (a.depth-350f*dt).coerceAtLeast(0f)
                    if(a.depth == 0f) {
                        a.returning=false; a.hoverRequested=false
                        a.caught?.let { award(a,it) }; a.caught=null
                        if(a.held) a.descending=true
                    }
                }
            } else if(a.held) a.descending=true
            if(a.caught == null && a.depth > 15f && (a.descending || a.returning)) {
                val hit = fish.firstOrNull { abs(it.x-a.x)<32f && abs(y(it)-hookY(a))<22f }
                if(hit != null) { fish.remove(hit); a.caught=hit; a.descending=false; a.returning=true
                    beep(ToneGenerator.TONE_PROP_BEEP) }
            }
        }
        if(remaining <= 0f) {
            remaining=0f; releaseAll(); screen=Screen.RESULT
            val best=players.maxOf { it.score }; high=max(high,best)
            totalTickets += players.sumOf { tickets(it.score) }
            prefs.edit().putInt("high",high).putInt("tickets",totalTickets).apply()
            beep(ToneGenerator.TONE_PROP_ACK, 300)
        }
    }
    private fun tickets(score: Int) = (score/15).coerceIn(0,50)
    private fun award(a: Player,f: Catch) {
        val value=when(f.kind) {
            Kind.FISH -> points[f.lane]*(if(a.double) 2 else 1)
            Kind.CHEST -> 200
            else -> 0
        }
        a.score += value
        a.message=when(f.kind) {
            Kind.FISH -> "+$value"; Kind.CHEST -> "JACKPOT +200"
            Kind.BLOWFISH -> { a.double=true; "2X POINTS!" }
            Kind.CLOCK -> { remaining+=10f; "+10 SECONDS!" }
            else -> "JUNK!"
        }
        a.flash=1.4f
        beep(if(f.kind==Kind.FISH) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP2,180)
    }
    private fun rect(cv:Canvas,x:Float,y:Float,w:Float,h:Float,color:Int,r:Float=0f) {
        p.shader=null; p.style=Paint.Style.FILL; p.color=color
        cv.drawRoundRect(x,y,x+w,y+h,r,r,p)
    }
    private fun oval(cv:Canvas,x:Float,y:Float,w:Float,h:Float,color:Int) {
        p.shader=null; p.style=Paint.Style.FILL; p.color=color; cv.drawOval(x,y,x+w,y+h,p)
    }
    private fun line(cv:Canvas,x:Float,y:Float,xx:Float,yy:Float,color:Int,w:Float=3f) {
        p.shader=null;p.color=color;p.style=Paint.Style.STROKE;p.strokeWidth=w
        cv.drawLine(x,y,xx,yy,p);p.style=Paint.Style.FILL
    }
    private fun text(cv:Canvas,s:String,x:Float,y:Float,size:Float=24f,color:Int=Color.WHITE) {
        p.shader=null;p.style=Paint.Style.FILL;p.color=color;p.textSize=size
        p.typeface=Typeface.create("sans-serif-black",Typeface.BOLD);p.textAlign=Paint.Align.CENTER
        p.setShadowLayer(2f,1f,2f,c(0xff073052)); cv.drawText(s,x,y,p);p.clearShadowLayer()
    }
    private fun gradient(cv:Canvas,x:Float,y:Float,w:Float,h:Float,colors:IntArray,r:Float=0f) {
        p.style=Paint.Style.FILL;p.shader=LinearGradient(x,y,x,y+h,colors,null,Shader.TileMode.CLAMP)
        cv.drawRoundRect(x,y,x+w,y+h,r,r,p);p.shader=null
    }
    private fun outline(cv:Canvas,shape:Path,color:Int,edge:Int=c(0xff12334c),width:Float=2.5f) {
        p.shader=null;p.style=Paint.Style.FILL;p.color=color;cv.drawPath(shape,p)
        p.style=Paint.Style.STROKE;p.strokeJoin=Paint.Join.ROUND;p.strokeWidth=width;p.color=edge
        cv.drawPath(shape,p);p.style=Paint.Style.FILL
    }
    private fun glossyOval(cv:Canvas,x:Float,y:Float,w:Float,h:Float,bright:Int,dark:Int) {
        p.style=Paint.Style.FILL;p.shader=LinearGradient(x,y,x,y+h,bright,dark,Shader.TileMode.CLAMP)
        cv.drawOval(x,y,x+w,y+h,p);p.shader=null
        p.style=Paint.Style.STROKE;p.strokeWidth=2.5f;p.color=c(0xff173d55)
        cv.drawOval(x,y,x+w,y+h,p);p.style=Paint.Style.FILL
    }
    private fun marquee(cv:Canvas,s:String,x:Float,y:Float,size:Float) {
        p.shader=null;p.typeface=Typeface.create("sans-serif-black",Typeface.BOLD_ITALIC)
        p.textAlign=Paint.Align.CENTER;p.textSize=size;p.strokeJoin=Paint.Join.ROUND
        p.style=Paint.Style.STROKE;p.strokeWidth=10f;p.color=c(0xff083762);cv.drawText(s,x,y+3f,p)
        p.strokeWidth=5f;p.color=Color.WHITE;cv.drawText(s,x,y,p)
        p.style=Paint.Style.FILL;p.shader=LinearGradient(x,y-size,x,y,c(0xfffff78a),c(0xffffa400),Shader.TileMode.CLAMP)
        cv.drawText(s,x,y,p);p.shader=null
    }
    private fun panel(cv:Canvas,x:Float,y:Float,w:Float,h:Float) {
        rect(cv,x+3,y+7,w,h,c(0x8803234e),26f)
        gradient(cv,x,y,w,h,intArrayOf(c(0xfff9e573),c(0xffd68b13)),26f)
        rect(cv,x+5,y+5,w-10,h-10,c(0xff082f69),22f)
        gradient(cv,x+10,y+10,w-20,h-20,intArrayOf(c(0xff167cba),c(0xff06346b)),18f)
        rect(cv,x+18,y+17,w-36,5f,c(0x66ffffff),3f)
    }
    private fun button(cv:Canvas,s:String,x:Float,y:Float,w:Float,h:Float) {
        rect(cv,x,y+7,w,h,c(0xff53380c),25f)
        rect(cv,x-2,y-2,w+4,h+4,c(0xfff9f7d7),25f)
        gradient(cv,x,y,w,h,intArrayOf(c(0xfffff68c),c(0xffffcf21),c(0xffe98a06)),23f)
        gradient(cv,x+6,y+5,w-12,h/3,intArrayOf(c(0xaaffffff),c(0x00ffffff)),18f)
        text(cv,s,x+w/2,y+h/2+9,25f,c(0xff08315b))
    }
    private fun creature(cv:Canvas,f:Catch,x:Float=f.x, yy:Float=y(f)) {
        cv.save();cv.translate(x,yy)
        if(f.speed<0) cv.scale(-1f,1f)
        val ink=c(0xff15374c)
        when(f.kind) {
            Kind.FISH -> {
                val col=palette[f.lane]
                val h=29f+f.lane*5f
                val w=if(f.variant==1) 66f else if(f.variant==2) 49f else 57f
                val tailSwing=sin(elapsed*12f+f.phase)*7f
                val tail=Path().apply { moveTo(-w*.32f,0f); cubicTo(-w*.55f,-8f,-w*.72f,-h*.63f+tailSwing,-w*.81f,-h*.48f+tailSwing)
                    quadTo(-w*.66f,0f,-w*.81f,h*.48f+tailSwing);quadTo(-w*.56f,h*.44f,-w*.32f,0f);close() }
                outline(cv,tail,col)
                val dorsal=Path().apply { moveTo(-w*.24f,-h*.38f);quadTo(-8f,-h*.95f,12f,-h*.49f);lineTo(18f,-h*.23f);close() }
                outline(cv,dorsal,col)
                val belly=Path().apply { moveTo(-12f,h*.29f);quadTo(2f,h*.88f,18f,h*.28f);close() }
                outline(cv,belly,col)
                glossyOval(cv,-w/2,-h/2,w,h,androidx.core.graphics.ColorUtils.blendARGB(col,Color.WHITE,.42f),androidx.core.graphics.ColorUtils.blendARGB(col,ink,.25f))
                cv.save()
                val bodyClip=Path().apply { addOval(-w/2+2,-h/2+2,w/2-2,h/2-2,Path.Direction.CW) }
                cv.clipPath(bodyClip)
                if(f.variant==1) repeat(3) { i ->
                    val xx=-w*.28f+i*11f
                    val stripe=Path().apply {moveTo(xx,-h/2);quadTo(xx+12f,0f,xx-2f,h/2);lineTo(xx+5f,h/2);quadTo(xx+19f,0f,xx+7f,-h/2);close()}
                    p.color=c(0xaafff0ad);cv.drawPath(stripe,p)
                } else if(f.variant==2) repeat(6) { i -> oval(cv,-w*.32f+(i%3)*10f,-h*.23f+(i/3)*12f,5f,5f,c(0x99533c82)) }
                oval(cv,-w*.32f,-h*.38f,w*.45f,h*.18f,c(0x88ffffff))
                oval(cv,-w*.3f,h*.14f,w*.6f,h*.28f,c(0x44fff2b7))
                cv.restore()
                val fin=Path().apply {moveTo(-3f,0f);quadTo(-17f,-8f,-19f,9f);quadTo(-7f,14f,3f,3f);close()}
                outline(cv,fin,androidx.core.graphics.ColorUtils.blendARGB(col,Color.WHITE,.25f),ink,1.5f)
                oval(cv,w*.17f,-h*.36f,15f,18f,ink);oval(cv,w*.17f+1,-h*.36f+1,13f,16f,Color.WHITE)
                oval(cv,w*.17f+7,-h*.36f+5,6f,9f,ink);oval(cv,w*.17f+9,-h*.36f+6,2f,3f,Color.WHITE)
                p.color=ink;p.style=Paint.Style.STROKE;p.strokeWidth=2f
                cv.drawArc(w*.19f,0f,w*.48f,h*.32f,8f,125f,false,p);p.style=Paint.Style.FILL
            }
            Kind.BLOWFISH -> {
                val radius=25f+sin(elapsed*4f+f.phase)*2f
                repeat(12) { i ->
                    val angle=i*PI.toFloat()/6f
                    val spike=Path().apply {moveTo(cos(angle-.13f)*radius*.8f,sin(angle-.13f)*radius*.8f)
                        lineTo(cos(angle)*radius*1.35f,sin(angle)*radius*1.35f)
                        lineTo(cos(angle+.13f)*radius*.8f,sin(angle+.13f)*radius*.8f);close()}
                    outline(cv,spike,c(0xffffca48),ink,1.7f)
                }
                glossyOval(cv,-radius,-radius,radius*2,radius*2,c(0xffffe887),c(0xffdd8d29))
                oval(cv,-radius*.7f,0f,radius*1.4f,radius*.85f,c(0xffffeec3))
                repeat(6) { i -> oval(cv,-17f+(i%3)*11f,-17f+(i/3)*8f,4f,4f,c(0xffae7329)) }
                oval(cv,5f,-13f,17f,20f,ink);oval(cv,6f,-12f,15f,18f,Color.WHITE)
                oval(cv,14f,-7f,6f,9f,ink);oval(cv,16f,-6f,2f,3f,Color.WHITE)
                oval(cv,18f,6f,10f,7f,c(0xffa85929))
            }
            Kind.CHEST -> {
                rect(cv,-30f,-18f,60f,39f,ink,8f)
                gradient(cv,-27f,-4f,54f,22f,intArrayOf(c(0xffc17c32),c(0xff613318)),4f)
                gradient(cv,-27f,-16f,54f,15f,intArrayOf(c(0xffffd564),c(0xff8a4c19)),8f)
                for(i in listOf(-20f,16f)) gradient(cv,i,-15f,6f,32f,intArrayOf(c(0xfffff5ac),c(0xffb97710)),2f)
                rect(cv,-7f,-5f,14f,13f,c(0xffffd457),3f);oval(cv,-2f,-2f,4f,6f,ink)
                val sparkle=Path().apply {moveTo(20f,-30f);lineTo(23f,-22f);lineTo(31f,-19f);lineTo(23f,-16f);lineTo(20f,-8f);lineTo(17f,-16f);lineTo(9f,-19f);lineTo(17f,-22f);close()}
                cv.save();cv.scale(.9f+.1f*sin(elapsed*5),.9f+.1f*sin(elapsed*5));outline(cv,sparkle,c(0xfffffbc7),c(0xffffd445),1f);cv.restore()
            }
            Kind.CLOCK -> {
                glossyOval(cv,-23f,-23f,46f,46f,c(0xfffff0a0),c(0xffd68e12))
                oval(cv,-17f,-17f,34f,34f,c(0xfffffff0))
                repeat(12) { i -> val a=i*PI.toFloat()/6;line(cv,cos(a)*12,sin(a)*12,cos(a)*15,sin(a)*15,ink,1.5f) }
                line(cv,0f,0f,0f,-12f,ink);line(cv,0f,0f,10f,5f,ink);oval(cv,-2f,-2f,4f,4f,ink)
                rect(cv,-8f,-29f,16f,7f,c(0xffe0a22c),3f)
            }
            Kind.TIRE -> {
                p.shader=null;p.style=Paint.Style.STROKE;p.strokeWidth=12f;p.color=c(0xff26323b);cv.drawOval(-18f,-20f,18f,20f,p)
                p.strokeWidth=2f;p.color=c(0xff667989);cv.drawOval(-23f,-25f,23f,25f,p)
                repeat(9) { i -> val a=i*2f*PI.toFloat()/9f;line(cv,cos(a)*17,sin(a)*19,cos(a)*23,sin(a)*25,c(0xff77808b),2f) };p.style=Paint.Style.FILL
            }
            Kind.BOOT -> {
                val boot=Path().apply {moveTo(-18f,-24f);lineTo(5f,-24f);lineTo(3f,3f);quadTo(29f,0f,30f,15f);quadTo(24f,23f,-19f,19f);close()}
                outline(cv,boot,c(0xffa76d36));line(cv,-16f,16f,25f,16f,ink,4f)
                line(cv,-17f,-18f,4f,-18f,c(0xffe0aa63),3f)
                repeat(3) { i -> line(cv,-4f,-12f+i*5f,4f,-12f+i*5f,c(0xfff1c18a),2f) }
            }
            Kind.PLATE -> { rect(cv,-28f,-13f,56f,26f,c(0xffdedbc6),3f);text(cv,"JUNK",0f,5f,12f,ink) }
            Kind.CAN -> { cv.rotate(-18f);rect(cv,-14f,-20f,28f,40f,ink,5f);gradient(cv,-12f,-18f,24f,36f,intArrayOf(c(0xfff5fbff),c(0xff8b9ca7)),4f);rect(cv,-12f,-10f,24f,22f,c(0xffcd4534),3f);oval(cv,-12f,-21f,24f,8f,c(0xffdce6ec));oval(cv,-4f,-19f,8f,3f,ink);line(cv,-8f,-7f,-8f,9f,c(0x99ffffff),3f) }
        }
        cv.restore()
        if(f.kind==Kind.BLOWFISH) arcadeRed(cv,"2X",x,yy+9f,28f)
        if(f.kind==Kind.CLOCK) { arcadeRed(cv,"10",x,yy+2f,24f); text(cv,"SECONDS",x,yy+17f,10f,c(0xffc32625)) }
    }
    private fun arcadeRed(cv:Canvas,s:String,x:Float,y:Float,size:Float) {
        p.shader=null;p.typeface=Typeface.create("sans-serif-black",Typeface.BOLD_ITALIC)
        p.textAlign=Paint.Align.CENTER;p.textSize=size;p.strokeJoin=Paint.Join.ROUND
        p.style=Paint.Style.STROKE;p.strokeWidth=6f;p.color=Color.WHITE;cv.drawText(s,x,y,p)
        p.style=Paint.Style.FILL;p.color=c(0xffdc302e);cv.drawText(s,x,y,p)
    }
    private fun boat(cv:Canvas,x:Float) {
        cv.save();cv.translate(x,0f)
        val hull=Path().apply { moveTo(-69f,191f);lineTo(68f,191f);quadTo(54f,214f,24f,216f);lineTo(-36f,216f);quadTo(-62f,212f,-69f,191f);close() }
        outline(cv,hull,c(0xffffd33b),c(0xffa76b19),2f)
        rect(cv,-65f,189f,130f,7f,c(0xfffff3a0),3f)
        for(xx in listOf(-42f,17f)) {
            oval(cv,xx-8f,157f,25f,36f,c(0xffed522b))
            oval(cv,xx-9f,137f,24f,27f,c(0xffffce78))
            oval(cv,xx-13f,133f,31f,9f,c(0xffffdd40))
            oval(cv,xx-7f,124f,20f,15f,c(0xffffe75c))
            oval(cv,xx+8f,146f,4f,5f,c(0xff40291c))
            line(cv,xx+9f,170f,xx+28f,177f,c(0xffffce78),7f)
        }
        line(cv,43f,176f,78f,160f,c(0xff80501e),3f)
        line(cv,78f,160f,0f,211f,c(0xff80501e),2f)
        cv.restore()
    }
    private fun sea(cv:Canvas) {
        rect(cv,0f,0f,600f,220f,c(0xff419bdd))
        for(i in 0..5) rect(cv,0f,65f+i*24,600f,24f,intArrayOf(0xff419bdd.toInt(),0xff50b0ec.toInt(),0xff62c6f3.toInt(),0xff7ed8fa.toInt(),0xffa1e6fa.toInt(),0xffbceefa.toInt())[i])
        for(i in 0..3) {
            val x=((i*173f+elapsed*3f)%760)-100
            rect(cv,x,99f,96f,12f,c(0xffd0eaff));rect(cv,x+12,87f,64f,12f,Color.WHITE)
            rect(cv,x+28,75f,36f,16f,Color.WHITE);rect(cv,x-12,111f,120f,8f,c(0xffa3d8ed))
        }
        for(i in 0..3) {
            val x=395f+i*50;val top=174f-(i%3)*12
            rect(cv,x,top,62f,218f-top,c(0xff475d91))
            rect(cv,x,top,62f,8f,c(0xff3c9565))
            rect(cv,x+8,top+8,12f,218f-top-8,c(0xff6c81ac))
        }
        rect(cv,505f,112f,24f,74f,c(0xfff8e8cd))
        for(i in 0..2)rect(cv,505f,124f+i*22,24f,10f,c(0xffbc414c))
        rect(cv,499f,101f,36f,11f,c(0xff683b56));rect(cv,509f,91f,16f,10f,c(0xffffd265))
        val water=intArrayOf(0xff16b9d9.toInt(),0xff159fd1.toInt(),0xff1187c7.toInt(),0xff126bb7.toInt(),0xff1852a0.toInt(),0xff193e83.toInt(),0xff202e69.toInt())
        for(i in water.indices)rect(cv,0f,210f+i*79,600f,80f,water[i])
        cv.save();cv.clipRect(0f,210f,600f,764f)
        for(i in 0..6) {
            val x=i*100f-60f
            for(j in 0..25)rect(cv,x+j*4,210f+j*20,20f,20f,c(0x0cafffff))
        }
        for(i in 0..19){
            val x=i*34f+((elapsed*12)%34)
            rect(cv,x,211f,20f,4f,c(0xffb3f6fc));rect(cv,x+8,219f,28f,4f,c(0xff68dff3))
        }
        for(i in 0..15){
            val yy=240f+i*32
            val w=12f+(i%4)*12
            rect(cv,600-w,yy,w,32f,c(0xff39477e));rect(cv,600-w,yy,w,5f,c(0xff7273ad))
            if(i%3==0)rect(cv,0f,yy,w*.7f,32f,c(0xff35487d))
        }
        for(i in 0..9){
            val x=i*65f-15;val yy=690f+(i%3)*12
            rect(cv,x,yy+18,72f,60f,c(0xff354b86));rect(cv,x+12,yy,44f,20f,c(0xff4c6098))
            rect(cv,x+18,yy+4,20f,5f,c(0xff7589bb))
        }
        rect(cv,0f,742f,600f,22f,c(0xffac906c));rect(cv,0f,742f,600f,5f,c(0xffe4c58e))
        for(i in 0..70)rect(cv,(i*83f)%600,750f+(i%3)*4,4f,3f,c(0xff806e68))
        for(i in 0..18){
            val x=(i*97f)%600;val h=5+i%6
            for(j in 0..h){
                val xx=x+round(sin(elapsed*1.6f+i+j*.32f)*j)*3
                rect(cv,xx,742f-j*5,6f,6f,if(i%3==0)c(0xffca6aaf) else c(0xff298b76))
                if(j%2==0)rect(cv,xx+5,742f-j*5,7f,4f,if(i%3==0)c(0xffed92cc) else c(0xff6ed2a0))
            }
        }
        for(i in 0..35){
            val x=(i*83f+sin(elapsed+i)*10)%600;val yy=235f+((i*47f-elapsed*(13+i%4*4))%480+480)%480
            val d=4f+(i%3)*3
            rect(cv,x,yy,d,3f,c(0x7798e9ff));rect(cv,x-3,yy+3,3f,d,c(0x7798e9ff));rect(cv,x+d,yy+3,3f,d,c(0x4498e9ff));rect(cv,x,yy+d+3,d,3f,c(0x4498e9ff))
        }
        cv.restore()
        for(i in 0..3) {
            val yy=280f+i*110
            rect(cv,530f,yy,70f,48f,c(0xff382f45));rect(cv,534f,yy+4,66f,40f,c(0xff89502e))
            rect(cv,538f,yy+8,62f,4f,c(0xffc58a4b))
            text(cv,points[i].toString(),565f,yy+25,24f,c(0xffffdb72));text(cv,"POINTS",565f,yy+40,12f,c(0xffffe3a9))
        }
    }
    override fun onDraw(output: Canvas) {
        super.onDraw(output)
        val cv = pixelCanvas
        val now=SystemClock.uptimeMillis();val dt=if(last==0L) 0f else ((now-last)/1000f).coerceIn(0f,.05f);last=now
        step(dt)
        output.drawColor(c(0xff082c5b))
        cv.drawColor(c(0xff082c5b))
        scale=min(width/600f,height/1000f);if(scale<=0f)return
        ox=(width-600*scale)/2;oy=(height-1000*scale)/2
        cv.save();cv.scale(.4f,.4f);cv.clipRect(0f,0f,600f,1000f)
        sea(cv)
        gradient(cv,0f,0f,600f,65f,intArrayOf(c(0xff1988c7),c(0xff073c76)),0f)
        rect(cv,0f,60f,600f,5f,c(0xffffc83b))
        marquee(cv,"FISHIN’ TIME",300f,47f,41f)
        if(screen==Screen.PLAY || screen==Screen.PAUSE || screen==Screen.RESULT) {
            gradient(cv,218f,72f,164f,39f,intArrayOf(c(0xff176fa8),c(0xff093e75)),15f)
            text(cv,"TIME ${ceil(remaining).toInt()}",300f,101f,27f,c(0xffffe35b))
            players.forEachIndexed { i,a ->
                rect(cv,a.x-77,117f,154f,55f,c(0xfff6f1ce),12f)
                text(cv,"P${i+1}  ${a.score}",a.x,140f,27f,c(0xff153b61))
                text(cv,if(a.double)"2X POINTS" else "${tickets(a.score)} TICKETS",a.x,169f,18f,c(0xff153b61))
                boat(cv,a.x)
                line(cv,a.x,211f,a.x,hookY(a),c(0xffe2f7ff),2f)
                p.color=c(0xffdbe8ee);p.style=Paint.Style.STROKE;p.strokeWidth=5f
                cv.drawArc(a.x-11,hookY(a)-3,a.x+11,hookY(a)+21,0f,180f,false,p);p.style=Paint.Style.FILL
                a.caught?.let { creature(cv,it,a.x,hookY(a)+10f) }
                if(a.flash>0)text(cv,a.message,a.x,265f,23f,c(0xffffe558))
            }
            fish.forEach { creature(cv,it) }
        } else {
            repeat(12) { i -> creature(cv,Catch(Kind.FISH,i%4,((i*113f+elapsed*(35+i%3*12))%680)-40,1f,i%3,i.toFloat())) }
        }
        gradient(cv,0f,764f,600f,236f,intArrayOf(c(0xff167bbb),c(0xff073566)),0f)
        rect(cv,0f,764f,600f,5f,c(0xffffd045))
        rect(cv,12f,775f,576f,195f,c(0x22102153),26f)
        when(screen) {
            Screen.TITLE -> {
                panel(cv,45f,290f,510f,325f)
                marquee(cv,"PRESS BUTTON",300f,350f,39f);marquee(cv,"TO START!",300f,397f,40f)
                text(cv,"HIGH SCORE  $high",300f,460f,27f)
                text(cv,"FREE PLAY  •  $totalTickets TICKETS",300f,505f,22f)
                button(cv,"1 PLAYER",35f,784f,250f,76f);button(cv,"2 PLAYERS",315f,784f,250f,76f)
                button(cv,"HOW TO PLAY",35f,880f,250f,68f);button(cv,if(sound)"SOUND ON" else "SOUND OFF",315f,880f,250f,68f)
                text(cv,"BACK TO LAUNCHER",300f,985f,17f)
            }
            Screen.RULES -> {
                panel(cv,30f,265f,540f,430f)
                text(cv,"INSTRUCTIONS",300f,315f,35f,c(0xffffdc43))
                listOf("Hold FISH to lower the hook.","Release to reel it back.","Catch deeper fish for more points.","5  /  8  /  15  /  30 points","Blowfish: double points","Chest: 200 point jackpot","Clock: 10 extra seconds","Avoid junk!").forEachIndexed { i,s -> text(cv,s,300f,360f+i*40f,22f) }
                button(cv,"BACK",150f,840f,300f,80f)
            }
            Screen.PLAY -> {
                players.forEachIndexed { i,a -> val x=if(players.size==1) 130f else 20f+i*300f
                    button(cv,if(a.held)"FISHING..." else "FISH",x,800f,if(players.size==1)340f else 260f,105f) }
                text(cv,"HOLD TO DROP  •  RELEASE TO REEL",300f,946f,19f)
                text(cv,"15 POINTS = 1 TICKET",300f,982f,17f)
            }
            Screen.PAUSE, Screen.RESULT -> {
                panel(cv,35f,300f,530f,320f)
                if(screen==Screen.PAUSE) text(cv,"PAUSED",300f,363f,40f) else arcadeRed(cv,"TIME’S UP!",300f,363f,46f)
                players.forEachIndexed { i,a -> text(cv,"P${i+1}: ${a.score} POINTS  •  ${tickets(a.score)} TICKETS",300f,425f+i*42,23f) }
                text(cv,"HIGH SCORE  $high",300f,550f,25f)
                button(cv,if(screen==Screen.PAUSE)"RESUME" else "PLAY AGAIN",35f,810f,250f,85f)
                button(cv,"MAIN MENU",315f,810f,250f,85f)
            }
        }
        cv.restore()
        pixelDestination.set(ox,oy,ox+600*scale,oy+1000*scale)
        output.drawBitmap(pixelBuffer,null,pixelDestination,pixelPaint)
        if(screen==Screen.PLAY || screen==Screen.TITLE) postInvalidateOnAnimation()
    }
    override fun performClick(): Boolean { super.performClick(); return true }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        val idx=e.actionIndex;val x=(e.getX(idx)-ox)/scale;val y=(e.getY(idx)-oy)/scale
        when(e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if(screen==Screen.PLAY && y in 764f..950f && x in 0f..600f) {
                    val a=players[if(players.size==2 && x>=300f)1 else 0]
                    if(a.pointer<0){a.pointer=e.getPointerId(idx);a.held=true
                        if(!a.returning && a.caught==null)a.descending=true
                        else if(a.caught==null)a.hoverRequested=true
                        beep(ToneGenerator.TONE_PROP_BEEP,70)}
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                players.filter { it.pointer==e.getPointerId(idx) }.forEach { it.held=false;it.pointer=-1;it.hoverRequested=false }
                if(e.actionMasked==MotionEvent.ACTION_UP) {
                    performClick()
                    when(screen) {
                        Screen.TITLE -> when { y in 780f..865f -> start(x>=300f)
                            y in 875f..953f -> if(x<300f)screen=Screen.RULES else {sound=!sound;prefs.edit().putBoolean("sound",sound).apply()}
                            y>960f -> exit() }
                        Screen.RULES -> if(y>800f)screen=Screen.TITLE
                        Screen.PAUSE -> if(y in 800f..910f) {screen=if(x<300f)Screen.PLAY else Screen.TITLE;last=0}
                        Screen.RESULT -> if(y in 800f..910f) {if(x<300f)start(players.size==2) else screen=Screen.TITLE}
                        Screen.PLAY -> if(y>960f)pauseGame()
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        invalidate();return true
    }
}

// Retained for the legacy ThunderGameView source, no longer exposed by the launcher.
internal val ARCADE_LCD_COLOR = 0xFFB1B7A6.toInt()
