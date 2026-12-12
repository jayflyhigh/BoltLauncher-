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
    private var players = listOf(Player(300f))
    private val fish = mutableListOf<Catch>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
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
        players = if (two) listOf(Player(175f), Player(425f)) else listOf(Player(300f))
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
    private fun tickets(score: Int) = (score/15).coerceIn(1,50)
    private fun award(a: Player,f: Catch) {
        val value=when(f.kind) {
            Kind.FISH -> points[f.lane]*(if(a.double) 2 else 1)
            Kind.CHEST -> 200
            else -> 0
        }
        a.score += value
        a.message=when(f.kind) {
            Kind.FISH -> "+$value"; Kind.CHEST -> "JACKPOT +200"
            Kind.BLOWFISH -> { a.double=true; "DOUBLE POINTS!" }
            Kind.CLOCK -> { remaining+=30f; "+30 SECONDS!" }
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
    private fun button(cv:Canvas,s:String,x:Float,y:Float,w:Float,h:Float) {
        rect(cv,x,y+5,w,h,c(0xff8b6504),20f);rect(cv,x,y,w,h,c(0xffffca28),20f)
        rect(cv,x+5,y+5,w-10,h/3,c(0xffffe991),14f)
        text(cv,s,x+w/2,y+h/2+9,25f,c(0xff08315b))
    }
    private fun creature(cv:Canvas,f:Catch,x:Float=f.x, yy:Float=y(f)) {
        cv.save();cv.translate(x,yy)
        if(f.speed<0) cv.scale(-1f,1f)
        val ink=c(0xff15374c)
        when(f.kind) {
            Kind.FISH, Kind.BLOWFISH -> {
                val col=if(f.kind==Kind.BLOWFISH)c(0xffe7bf68) else palette[f.lane]
                val tail=Path().apply { moveTo(-18f,0f);lineTo(-39f,-14f+sin(elapsed*13+f.phase)*5);lineTo(-39f,14f);close() }
                p.color=ink;cv.drawPath(tail,p);cv.save();cv.scale(.88f,.85f);p.color=col;cv.drawPath(tail,p);cv.restore()
                val h=if(f.kind==Kind.BLOWFISH) 45f else 25f+f.lane*3f
                oval(cv,-25f,-h/2,53f,h,ink);oval(cv,-23f,-h/2+2,49f,h-4,col)
                oval(cv,-12f,-h/2+4,22f,7f,c(0x88ffffff))
                if(f.variant==1) { line(cv,-10f,-h/2+3,-10f,h/2-3,Color.WHITE,5f);line(cv,3f,-h/2+3,3f,h/2-3,Color.WHITE,5f) }
                if(f.variant==2 || f.kind==Kind.BLOWFISH) repeat(5) { i -> oval(cv,-16f+i*7,-6f+(i%2)*10,4f,4f,ink) }
                oval(cv,12f,-11f,13f,15f,Color.WHITE);oval(cv,19f,-7f,5f,7f,ink)
                line(cv,20f,8f,26f,6f,ink,2f)
            }
            Kind.CHEST -> { rect(cv,-24f,-14f,48f,32f,c(0xff8b4b18),5f);rect(cv,-24f,-14f,48f,13f,c(0xffffbf31),5f);rect(cv,-5f,-4f,10f,13f,c(0xffffeb7a),2f) }
            Kind.CLOCK -> { oval(cv,-22f,-22f,44f,44f,c(0xffffdf63));oval(cv,-17f,-17f,34f,34f,Color.WHITE);line(cv,0f,0f,0f,-12f,ink);line(cv,0f,0f,10f,5f,ink) }
            Kind.TIRE -> { oval(cv,-22f,-22f,44f,44f,c(0xff26323b));oval(cv,-11f,-11f,22f,22f,c(0xff167caa)) }
            Kind.BOOT -> { rect(cv,-17f,-25f,22f,40f,c(0xff795433),5f);rect(cv,-17f,2f,45f,18f,c(0xff795433),5f) }
            Kind.PLATE -> { rect(cv,-28f,-13f,56f,26f,c(0xffdedbc6),3f);text(cv,"JUNK",0f,5f,12f,ink) }
            Kind.CAN -> { rect(cv,-12f,-19f,24f,38f,c(0xffc2d0d4),5f);rect(cv,-12f,-7f,24f,14f,c(0xffc4473b)) }
        }
        cv.restore()
    }
    private fun sea(cv:Canvas) {
        p.shader=LinearGradient(0f,0f,0f,210f,intArrayOf(c(0xff36bcf2),c(0xffe2faff)),null,Shader.TileMode.CLAMP)
        cv.drawRect(0f,0f,600f,220f,p)
        p.shader=null
        oval(cv,470f,34f,74f,74f,c(0xffffe66c))
        for(i in 0..2) { val x=35f+i*190;oval(cv,x,105f,92f,27f,Color.WHITE);oval(cv,x+23,88f,55f,42f,Color.WHITE) }
        p.shader=LinearGradient(0f,210f,0f,750f,intArrayOf(c(0xff13c8ed),c(0xff086fae),c(0xff073e81)),null,Shader.TileMode.CLAMP)
        cv.drawRect(0f,210f,600f,760f,p);p.shader=null
        for(i in 0..12) { val x=(i*83f)%600;val yy=235f+((i*47f-elapsed*13)%460+460)%460
            oval(cv,x,yy,8f+(i%3)*4,8f+(i%3)*4,c(0x55b9f6ff)) }
        for(i in 0..10) { val x=i*61f;oval(cv,x-30,695f+(i%3)*9,100f,75f,c(0xff145b68))
            for(j in 0..2) line(cv,x,740f,x+(j-1)*15+sin(elapsed*2+i)*8,675f-j*12,c(0xff359b62),7f) }
        rect(cv,0f,745f,600f,19f,c(0xffc2a66c))
        for(i in 0..3) text(cv,points[i].toString(),24f,306f+i*110,20f,palette[i])
    }
    override fun onDraw(cv: Canvas) {
        super.onDraw(cv)
        val now=SystemClock.uptimeMillis();val dt=if(last==0L) 0f else ((now-last)/1000f).coerceIn(0f,.05f);last=now
        step(dt)
        cv.drawColor(c(0xff082c5b))
        scale=min(width/600f,height/1000f);if(scale<=0f)return
        ox=(width-600*scale)/2;oy=(height-1000*scale)/2
        cv.save();cv.translate(ox,oy);cv.scale(scale,scale);cv.clipRect(0f,0f,600f,1000f)
        sea(cv)
        rect(cv,0f,0f,600f,65f,c(0xff073c76))
        text(cv,"FISHIN’ TIME",300f,46f,38f,c(0xffffd33d))
        if(screen==Screen.PLAY || screen==Screen.PAUSE || screen==Screen.RESULT) {
            text(cv,"TIME ${ceil(remaining).toInt()}",300f,102f,30f,c(0xff153b61))
            players.forEachIndexed { i,a ->
                text(cv,"P${i+1}  ${a.score}",a.x,140f,27f,c(0xff153b61))
                text(cv,if(a.double)"2X POINTS" else "${tickets(a.score)} TICKETS",a.x,169f,18f,c(0xff153b61))
                rect(cv,a.x-46,187f,92f,25f,c(0xffa35a24),10f)
                rect(cv,a.x-32,177f,64f,14f,c(0xffffd050),5f)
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
        rect(cv,0f,764f,600f,236f,c(0xff084786))
        when(screen) {
            Screen.TITLE -> {
                rect(cv,45f,290f,510f,325f,c(0xee073b76),25f)
                text(cv,"CATCH FISH!",300f,350f,42f,c(0xffffdc43));text(cv,"WIN TICKETS!",300f,397f,35f)
                text(cv,"HIGH SCORE  $high",300f,460f,27f)
                text(cv,"FREE PLAY  •  $totalTickets TICKETS",300f,505f,22f)
                button(cv,"1 PLAYER",35f,784f,250f,76f);button(cv,"2 PLAYERS",315f,784f,250f,76f)
                button(cv,"HOW TO PLAY",35f,880f,250f,68f);button(cv,if(sound)"SOUND ON" else "SOUND OFF",315f,880f,250f,68f)
                text(cv,"BACK TO LAUNCHER",300f,985f,17f)
            }
            Screen.RULES -> {
                rect(cv,30f,265f,540f,430f,c(0xf2073b76),20f)
                text(cv,"INSTRUCTIONS",300f,315f,35f,c(0xffffdc43))
                listOf("Hold FISH to lower the hook.","Release to reel it back.","Catch deeper fish for more points.","5  /  8  /  15  /  30 points","Blowfish: double points","Chest: 200 point jackpot","Clock: 30 extra seconds","Avoid junk!").forEachIndexed { i,s -> text(cv,s,300f,360f+i*40f,22f) }
                button(cv,"BACK",150f,840f,300f,80f)
            }
            Screen.PLAY -> {
                players.forEachIndexed { i,a -> val x=if(players.size==1) 130f else 20f+i*300f
                    button(cv,if(a.held)"FISHING..." else "FISH",x,800f,if(players.size==1)340f else 260f,105f) }
                text(cv,"HOLD TO DROP  •  RELEASE TO REEL",300f,946f,19f)
                text(cv,"BACK TO PAUSE",300f,982f,17f)
            }
            Screen.PAUSE, Screen.RESULT -> {
                rect(cv,35f,300f,530f,320f,c(0xf2073b76),24f)
                text(cv,if(screen==Screen.PAUSE)"PAUSED" else "TIME’S UP!",300f,363f,40f,c(0xffffdc43))
                players.forEachIndexed { i,a -> text(cv,"P${i+1}: ${a.score} POINTS  •  ${tickets(a.score)} TICKETS",300f,425f+i*42,23f) }
                text(cv,"HIGH SCORE  $high",300f,550f,25f)
                button(cv,if(screen==Screen.PAUSE)"RESUME" else "PLAY AGAIN",35f,810f,250f,85f)
                button(cv,"MAIN MENU",315f,810f,250f,85f)
            }
        }
        cv.restore()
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
