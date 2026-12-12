package app.olauncher.ui.game

import android.content.Context
import android.graphics.*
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
    private val p = Paint()
    private val pixelBuffer = Bitmap.createBitmap(240, 400, Bitmap.Config.ARGB_8888)
    private val pixelCanvas = Canvas(pixelBuffer)
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val pixelDestination = RectF()
    private val rng = Random.Default
    private var last = 0L
    private var elapsed = 0f
    private var remaining = 30f
    private var spawn = 0f
    private var lastWarning = 31
    private var newRecord = false
    private var scale = 1f
    private var ox = 0f
    private var oy = 0f
    private val audio = FishinAudio()
    private val palette = intArrayOf(0xffff63bc.toInt(), 0xffffd33d.toInt(), 0xffff8443.toInt(), 0xff79e75d.toInt())
    private val points = intArrayOf(5,8,15,30)
    private fun c(hex: Long) = hex.toInt()
    init { isClickable = true; isFocusableInTouchMode = true; contentDescription = "Fishin’ Time arcade" }
    fun snapshot(): ThunderBlocks.State? = null
    fun snapshotFour(): BoltFour.State? = null
    fun pauseGame() { if (screen == Screen.PLAY) { releaseAll(); screen = Screen.PAUSE; audio.stop(); invalidate() } }
    fun handleBack() { when(screen) {
        Screen.PLAY -> pauseGame()
        Screen.PAUSE -> { screen = Screen.PLAY; last = 0; invalidate() }
        Screen.RULES, Screen.RESULT -> { screen = Screen.TITLE; invalidate() }
        Screen.TITLE -> exit()
    } }
    override fun onDetachedFromWindow() { audio.close(); super.onDetachedFromWindow() }
    override fun onWindowVisibilityChanged(visibility:Int) {
        super.onWindowVisibilityChanged(visibility)
        if(visibility!=VISIBLE) audio.stop() else invalidate()
    }
    private fun beep(id: Int, ms: Int = 110) {
        if(sound) audio.effect(if(id==ToneGenerator.TONE_PROP_ACK) 4 else if(id==ToneGenerator.TONE_PROP_BEEP2) 5 else 0)
    }
    private fun start(two: Boolean) {
        players = if (two) listOf(Player(125f), Player(405f)) else listOf(Player(125f))
        fish.clear(); lastWarning=31; newRecord=false; remaining = 30f; spawn = 0f; elapsed = 0f; last = 0
        repeat(4) { lane -> repeat(3) { addFish(lane, true) } }
        screen = Screen.PLAY; if(sound) audio.effect(12); invalidate()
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
        val seconds=ceil(remaining).toInt()
        if(seconds != lastWarning) {
            if(sound && seconds in 1..10) audio.effect(if(seconds<=3) 11 else 10)
            lastWarning=seconds
        }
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
            val best=players.maxOf { it.score }; newRecord=best>high; high=max(high,best)
            totalTickets += players.sumOf { tickets(it.score) }
            prefs.edit().putInt("high",high).putInt("tickets",totalTickets).apply()
            if(sound) audio.effect(if(newRecord) 14 else 13)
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
        if(sound) audio.effect(when(f.kind){ Kind.FISH -> 1+f.lane; Kind.CHEST -> 7; Kind.CLOCK -> 6; Kind.BLOWFISH -> 5; Kind.TIRE -> 8; Kind.BOOT -> 15; Kind.PLATE -> 16; Kind.CAN -> 17 })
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
    // Original bitmap alphabet; text is drawn on the same pixel grid as the sprites.
    private val glyphs = mapOf(
        "0" to intArrayOf(14,17,19,21,25,17,14),
        "1" to intArrayOf(2,6,2,2,2,2,7),
        "2" to intArrayOf(14,17,1,2,4,8,31),
        "3" to intArrayOf(30,1,1,14,1,1,30),
        "4" to intArrayOf(2,6,10,18,31,2,2),
        "5" to intArrayOf(31,16,16,30,1,1,30),
        "6" to intArrayOf(14,16,16,30,17,17,14),
        "7" to intArrayOf(31,1,2,4,8,8,8),
        "8" to intArrayOf(14,17,17,14,17,17,14),
        "9" to intArrayOf(14,17,17,15,1,1,14),
        "A" to intArrayOf(14,17,17,31,17,17,17),
        "B" to intArrayOf(30,17,17,30,17,17,30),
        "C" to intArrayOf(15,16,16,16,16,16,15),
        "D" to intArrayOf(30,17,17,17,17,17,30),
        "E" to intArrayOf(31,16,16,30,16,16,31),
        "F" to intArrayOf(31,16,16,30,16,16,16),
        "G" to intArrayOf(15,16,16,23,17,17,15),
        "H" to intArrayOf(17,17,17,31,17,17,17),
        "I" to intArrayOf(7,2,2,2,2,2,7),
        "J" to intArrayOf(7,2,2,2,18,18,12),
        "K" to intArrayOf(17,18,20,24,20,18,17),
        "L" to intArrayOf(16,16,16,16,16,16,31),
        "M" to intArrayOf(17,27,21,21,17,17,17),
        "N" to intArrayOf(17,25,21,19,17,17,17),
        "O" to intArrayOf(14,17,17,17,17,17,14),
        "P" to intArrayOf(30,17,17,30,16,16,16),
        "Q" to intArrayOf(14,17,17,17,21,18,13),
        "R" to intArrayOf(30,17,17,30,20,18,17),
        "S" to intArrayOf(15,16,16,14,1,1,30),
        "T" to intArrayOf(31,4,4,4,4,4,4),
        "U" to intArrayOf(17,17,17,17,17,17,14),
        "V" to intArrayOf(17,17,17,17,17,10,4),
        "W" to intArrayOf(17,17,17,21,21,27,17),
        "X" to intArrayOf(17,17,10,4,10,17,17),
        "Y" to intArrayOf(17,17,10,4,4,4,4),
        "Z" to intArrayOf(31,1,2,4,8,16,31),
        "!" to intArrayOf(1,1,1,1,1,0,1),
        "+" to intArrayOf(0,2,2,7,2,2,0),
        ":" to intArrayOf(0,1,1,0,1,1,0),
        "." to intArrayOf(0,0,0,0,0,1,1),
        "'" to intArrayOf(1,1,0,0,0,0,0),
        "-" to intArrayOf(0,0,0,7,0,0,0),
        "/" to intArrayOf(1,1,2,4,8,16,16),
        "•" to intArrayOf(0,0,2,7,2,0,0),
        "=" to intArrayOf(0,0,7,0,7,0,0),
    )
    private val glyphWidths = mapOf("0" to 5,"1" to 3,"2" to 5,"3" to 5,"4" to 5,"5" to 5,"6" to 5,"7" to 5,"8" to 5,"9" to 5,"A" to 5,"B" to 5,"C" to 5,"D" to 5,"E" to 5,"F" to 5,"G" to 5,"H" to 5,"I" to 3,"J" to 5,"K" to 5,"L" to 5,"M" to 5,"N" to 5,"O" to 5,"P" to 5,"Q" to 5,"R" to 5,"S" to 5,"T" to 5,"U" to 5,"V" to 5,"W" to 5,"X" to 5,"Y" to 5,"Z" to 5,"!" to 1,"+" to 3,":" to 1,"." to 1,"'" to 1,"-" to 3,"/" to 5,"•" to 3,"=" to 3)
    private fun text(cv:Canvas,s:String,x:Float,y:Float,size:Float=24f,color:Int=Color.WHITE) {
        val label=s.uppercase(java.util.Locale.ROOT).replace('’','\'')
        val cell=(size/8f).coerceAtLeast(1.5f)
        val units=label.sumOf { (glyphWidths[it.toString()] ?: 3)+1 }
        val fit=min(cell, (570f/units.coerceAtLeast(1)))
        val start=x-units*fit/2f
        for(pass in 0..1) {
            var xx=start+if(pass==0)fit else 0f
            val yy=y-7*fit+if(pass==0)fit else 0f
            val ink=if(pass==0)c(0xff14243e) else color
            for(ch in label) {
                val key=ch.toString()
                val w=glyphWidths[key] ?: 3
                val rows=glyphs[key]
                if(rows!=null) for(j in rows.indices) for(i in 0 until w) {
                    if((rows[j] and (1 shl (w-i-1)))!=0) rect(cv,xx+i*fit,yy+j*fit,fit,fit,ink)
                }
                xx+=(w+1)*fit
            }
        }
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
        text(cv,s,x,y+5f,size,c(0xffb65b30))
        text(cv,s,x,y,size,c(0xffffe074))
    }
    private fun panel(cv:Canvas,x:Float,y:Float,w:Float,h:Float) {
        rect(cv,x+5,y+8,w,h,c(0xaa152344))
        rect(cv,x,y,w,h,c(0xff392e42))
        rect(cv,x+5,y+5,w-10,h-10,c(0xffaa6637))
        rect(cv,x+10,y+10,w-20,h-20,c(0xffe8ac56))
        rect(cv,x+15,y+15,w-30,h-30,c(0xff172f62))
        rect(cv,x+20,y+20,w-40,5f,c(0xff427aa3))
        for(i in 0..1)for(j in 0..1) {
            val xx=x+7+i*(w-20);val yy=y+7+j*(h-20)
            rect(cv,xx,yy,6f,6f,c(0xfff6d988))
        }
    }
    private fun button(cv:Canvas,s:String,x:Float,y:Float,w:Float,h:Float) {
        val pressed=s=="FISHING..."
        val dy=if(pressed)5f else 0f
        rect(cv,x,y+7,w,h,c(0xff392f42))
        rect(cv,x,y+dy,w,h-5,c(0xff9c542d))
        rect(cv,x+5,y+5+dy,w-10,h-15,c(0xffef9c37))
        rect(cv,x+10,y+10+dy,w-20,h-25,c(0xffffd55e))
        rect(cv,x+10,y+10+dy,w-20,5f,c(0xfffff1a0))
        text(cv,s,x+w/2,y+h/2+9+dy,25f,c(0xff20304d))
    }
    // Original indexed pixel sprites. Animation frames are composed from discrete pixel layers.
    private val spritePaint = Paint().apply { isAntiAlias=false; isFilterBitmap=false }
    private val spriteCache = HashMap<String,Bitmap>()
    private val spriteDestination = RectF()
    private fun sprite(key:String, rows:List<String>, colors:Map<Char,Int>):Bitmap =
        spriteCache.getOrPut(key) {
            Bitmap.createBitmap(rows.maxOf { it.length },rows.size,Bitmap.Config.ARGB_8888).apply {
                rows.forEachIndexed { y,row -> row.forEachIndexed { x,ch -> colors[ch]?.let { setPixel(x,y,it) } } }
            }
        }
    private fun blit(cv:Canvas,bm:Bitmap,x:Float,y:Float,w:Float,h:Float) {
        spriteDestination.set(x,y,x+w,y+h)
        cv.drawBitmap(bm,null,spriteDestination,spritePaint)
    }
    private val fishColors = arrayOf(
        intArrayOf(0xff4bd36b.toInt(),0xfff6d84f.toInt(),0xfff29142.toInt(),0xff54bcf2.toInt(),0xffb0cfdd.toInt(),0xffef82c9.toInt()),
        intArrayOf(0xff3569e9.toInt(),0xffe5c846.toInt(),0xfff17a39.toInt(),0xffa778ed.toInt(),0xffeedf98.toInt(),0xffdf545a.toInt()),
        intArrayOf(0xffdc4c52.toInt(),0xfff19b51.toInt(),0xff68c7ae.toInt(),0xff9b66bc.toInt(),0xffe6b64b.toInt(),0xff7dbaae.toInt()),
        intArrayOf(0xff83ae55.toInt(),0xff4d91c6.toInt(),0xffdbb94a.toInt(),0xff75c6bb.toInt(),0xffc8505b.toInt(),0xff6292e0.toInt())
    )
    private fun fishSprite(f:Catch, frame:Int):Bitmap {
        val species=(f.variant*2+(if(f.phase>3.14f)1 else 0)).coerceIn(0,5)
        val col=fishColors[f.lane][species]
        val key="fish-${f.lane}-$species-$frame"
        val tail=if(frame in 2..5) arrayOf("....","K...","KM..","KMM.","KMMM","KMMM","KMM.","KM..","K...","....","....","....") else arrayOf("K...","KM..","KMM.","KMMM",".KMM","..KM",".KMM","KMMM","KMM.","KM..","K...","....")
        val body=when {
            f.lane==3 && species==5 -> listOf(".........KK........","........KHHK.......",".......KHHHHK......","....KKKHHHMMMKK....","..KKHHMMMMMMMWWK...","KKMMMMMMMMMMMWBKKKK","KMMMMMMMMMMMMWWMMMM",".KKSSMMMMMMMMMMKK..","...KKKSSSSSSKKK....","......KKKKKK.......","...................","...................")
            species==0 -> listOf(".......KKKK........",".....KKHHHHKK......","...KKHHHHMMMMKK....","..KHHMMMMMMMMMMKK..",".KMMMMMMMMMMMWWMK..","KMMMMMMMMMMMMWBMMK.","KMMMMMMMMMMMMWWMMMK","KMMMMMMMMMMMMMMMMMK",".KSSMMMMMMMMMMMKK..","..KKSSSSSSSSSKK....","....KKKKKKKK.......",".......KSK.........")
            species==1 -> listOf(".......KK..........","......KHHK.........",".....KHHHMKK.......","...KKHMMMMMMKK.....","..KHHMMMMMMMWWK....",".KMMMMMMMMMMWBKK...","KMMMMMMMMMMMWWMMK..",".KMMMMMMMMMMMMKK...","..KSSMMMMMMKK......","....KSSSSSK........",".....KKSSK.........","......KKK..........")
            species==2 -> listOf("...................","......KKKKK........","....KKHHHHHKK......","..KKHHMMMMMMMKK....",".KHHMMMMMMMMWWMK...","KMMMMMMMMMMMWBMMKK.","KMMMMMMMMMMMWWMMMMK",".KMMMMMMMMMMMMMMKK.","..KSSMMMMMMMMMKK...","....KKSSSSSSKK.....","......KKKKKK.......","...................")
            species==3 -> listOf("......K.K.K........",".....KHKHKHK.......","....KHHHHHHKK......","..KKHHMMMMMMKK.....",".KMMMMMMMMMMWWMK...","KMMMMMMMMMMMWBMMK..","KMMMMMMMMMMMWWMMMK.",".KMMMMMMMMMMMMMMK..","..KSSMMMMMMMMMKK...","....KSKSKSKKK......",".....K.K.K.........","...................")
            species==4 -> listOf("...................","...................",".......KKKKKK......","...KKKKHHHHHHKKK...","..KHHMMMMMMMMWWKK..","KKMMMMMMMMMMMWBMMKK","KMMMMMMMMMMMMWWMMMK",".KKSSMMMMMMMMMMKK..","...KKKSSSSSSKKK....","......KKKKKK.......","...................","...................")
            species==5 -> listOf(".......KKKK........","....KKKHHHHKK......","..KKHHHHMMMMMKK....",".KHHMMMMMMMMMMMK...","KMMMMMMMMMMMMWWMK..","KMMMMMMMMMMMMWBMMKK","KMMMMMMMMMMMMWWMMMK",".KMMMMMMMMMMMMMMKK.","..KSSMMMMMMMMMKK...","...KKSSSSSSSKK.....",".....KSKKKKK.......","......KK...........")
            else -> emptyList()
        }
        val rows=body.mapIndexed { y,row ->
            tail[y]+row.mapIndexed { x,ch ->
                if(ch=='M' && x in 4..12 && ((species==1||species==2||species==4)&& (x+y/3)%5==0)) 'A'
                else if(ch=='M' && species==3 && x%4==0 && y%3==0) 'H'
                else if(ch=='W' && frame==7) 'S' else ch
            }.joinToString("")
        }
        val dark=androidx.core.graphics.ColorUtils.blendARGB(col,0xff142447.toInt(),.46f)
        val light=androidx.core.graphics.ColorUtils.blendARGB(col,Color.WHITE,.43f)
        return sprite(key,rows,mapOf('K' to 0xff142447.toInt(),'M' to col,'H' to light,'S' to dark,'A' to 0xffffe4ab.toInt(),'W' to Color.WHITE,'B' to 0xff101d32.toInt()))
    }
    private fun itemSprite(kind:Kind,frame:Int):Bitmap {
        val rows=when(kind) {
            Kind.BLOWFISH -> listOf(".......R.......","...R..RRR..R...","..RRRRRRRRRRR..",".RRHHHHRHHHRRR.","RRHHWWRRWWRRRRR","RHHHWBRRWBRRRRR","RRRRRRRRRRRRRRR",".RWWWWKWWWWWWR.","RRWWWWWWWWWWWRR",".RWWWWWWWWWWR..","..RRWWWWWRRR...","....RRRRRR.....","...R.....R.....")
            Kind.CHEST -> listOf("..GGGGGGGGGGG..",".GHHHHHHHHHHHG.","GGBBBGBBBGBBBGG","GGBBBGBBBGBBBGG","GGGGGGGGGGGGGGG","KBBBBGGGGBBBBBK","KBBBBGKKGBBBBBK","KBBBBGGGGBBBBBK","KBBBBBBBBBBBBBK","KGGGGGGGGGGGGGK","KKKKKKKKKKKKKKK")
            Kind.CLOCK -> listOf("..GG..GGG..GG..",".GHHG.GHG.GHHG.","..GGGGGGGGGGG..","..GWWWWWWWWWG..",".GWWWWKWWWWWWG.",".GWWWWKWWWWWWG.",".GWWWWKKKWWWWG.",".GWWWWWWWWWWWG.","..GWWWWWWWWWG..","...GGGGGGGGG...","..GG.......GG..")
            Kind.TIRE -> listOf("....KKKKKK.....","..KKSSSSSSKK...","..KSKKKKKKSK...","..KS......SK...","..KS......SK...","..KS......SK...","..KS......SK...","..KSKKKKKKSK...","..KKSSSSSSKK...","....KKKKKK.....")
            Kind.BOOT -> listOf("..BBBBBB.......","..BHHHHB.......","..BHGGHB.......","..BHGGHB.......","..BHHHHB.......","..BBBBBB.......","..BBBBBBGGGG...","..BBBBBBBBBBG..","..BBBBBBBBBBBG.","..KKKKKKKKKKKK.")
            Kind.PLATE -> listOf("....KKKKKKK....","..KKWWWWWWWKK..",".KWWWHHHWWWWWK.","KWWWWBBWWWWWWWK","KWWWWWWWWBBWWWK",".KWWWWWWWWWWK..","..KKKKKKKKKK...")
            Kind.CAN -> listOf("....SSSSSS.....","...SWWKWWSS....","...SRRRRRS.....","...SRWWRRS.....","....SRRRRS.....","...SRRWWRS.....","...SRRRRRS.....","...SWWWWWS.....","....SSSSS......")
            else -> listOf("K")
        }
        val animated=rows.mapIndexed { y,row -> row.mapIndexed { x,ch ->
            when {
                kind==Kind.CLOCK && y in 4..7 && x in 4..10 && ch=='K' -> 'W'
                kind==Kind.CLOCK && ch=='W' && ((x==7 && y in 4..6)||(y==6+(frame%2) && x in 7..9)) -> 'K'
                kind==Kind.CHEST && ch=='G' && (x+y+frame)%9==0 -> 'H'
                kind==Kind.BLOWFISH && frame==7 && ch=='W' && y in 4..5 -> 'R'
                kind==Kind.TIRE && ch=='S' && (x+y+frame)%4==0 -> 'K'
                else -> ch
            }
        }.joinToString("") }
        return sprite("item-${kind.name}-$frame",animated,mapOf('K' to 0xff172843.toInt(),'R' to 0xffcf354c.toInt(),'H' to 0xffffc36d.toInt(),'W' to 0xfffff1dc.toInt(),'B' to 0xff8e4c30.toInt(),'G' to 0xffffc44b.toInt(),'S' to 0xff687c92.toInt()))
    }
    private fun creature(cv:Canvas,f:Catch,x:Float=f.x, yy:Float=y(f)) {
        val attached=players.any { it.caught === f }
        val frame=((elapsed*(if(attached)18 else 10)+f.phase*2).toInt()%8+8)%8
        cv.save();cv.translate(x,yy)
        if(attached) cv.rotate(sin(elapsed*16f+f.phase)*7f)
        else if(f.kind in listOf(Kind.TIRE,Kind.BOOT,Kind.CAN,Kind.PLATE))cv.rotate(sin(elapsed*2f+f.phase)*9f)
        if(f.speed<0)cv.scale(-1f,1f)
        if(f.kind==Kind.FISH) {
            val w=70f+f.lane*3f
            val h=30f+f.lane*5f
            blit(cv,fishSprite(f,frame),-w/2,-h/2,w,h)
        } else {
            val bm=itemSprite(f.kind,frame)
            val w=if(f.kind==Kind.CHEST)62f else 52f
            val h=w*bm.height/bm.width
            blit(cv,bm,-w/2,-h/2,w,h)
        }
        cv.restore()
        if(f.kind==Kind.BLOWFISH)arcadeRed(cv,"2X",x,yy+9f,25f)
        if(f.kind==Kind.CLOCK)arcadeRed(cv,"+10",x,yy+7f,22f)
    }
    private fun arcadeRed(cv:Canvas,s:String,x:Float,y:Float,size:Float) {
        text(cv,s,x,y+2.5f,size,c(0xff6d3048))
        text(cv,s,x,y,size,c(0xffff645b))
    }
    private val boatColors = mapOf('K' to 0xff342a42.toInt(),'Y' to 0xffffd65b.toInt(),'O' to 0xffe38c30.toInt(),'B' to 0xff986039.toInt(),'W' to 0xfffff4d7.toInt(),'R' to 0xffcf414d.toInt(),'S' to 0xfff2ae72.toInt(),'G' to 0xff419a60.toInt(),'D' to 0xff256071.toInt(),'H' to 0xffffe7a1.toInt())
    private fun boat(cv:Canvas,x:Float) {
        val a=players.firstOrNull { it.x==x }
        val frame=(elapsed*8).toInt()%8
        val bob=round(sin(elapsed*2f)*1.2f)*2.5f
        val hull=sprite("hull",listOf(
            "....KKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKK....",
            "..KKHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHKK..",
            ".KYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYK.",
            "KYYOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOYYYK",
            "KYYOYHHHHHHYOOOOOOOOOOOOOOOOOOOOOOOOOOOYYYK.",
            ".KYOYHHRRHHYOOOOOOOOOOOOOOOOOOOOOOOOOOYYYK..",
            "..KYYHRWWRHYOOOOOOOOOOOOOOOOOOOOOOOOOYYYK...",
            "...KYYRWWRHYOOOOOOOOOOOOOOOOOOOOOOOOYYYK....",
            "....KYYHRRHYOOOOOOOOOOOOOOOOOOOOOOOYYYK.....",
            ".....KKOOOOOOOOOOOOOOOOOOOOOOOOOOOOKK.......",
            ".......KKBBBBBBBBBBBBBBBBBBBBBBBBKK.........",
            ".........KKKKKKKKKKKKKKKKKKKKKKKK..........."),boatColors)
        val cabin=sprite("cabin",listOf("..KKKKKKKKKKKKKK..",".KYYYYYYYYYYYYYYK.","KHHHHHHHHHHHHHHHHK","KKKKKKKKKKKKKKKKKK","..B..........B....","..B.KKKKKKKK.B....","..B.KDDDDDDK.B....","..B.KDWWDDDK.B....","..B.KDDDDDDK.B....","..B.KKKKKKKK.B....","..BBBBBBBBBBBB...."),boatColors)
        cv.save();cv.translate(x,bob)
        blit(cv,cabin,-66f,117f,60f,57f)
        for(i in 0..1) {
            val cap=if(i==0)'R' else 'G'
            val blink=frame==7
            val happy=a != null && a.flash>0f && a.message!="JUNK!"
            val eyes=if(blink)"SS" else if(i==0)"WK" else "KK"
            val mouth=if(happy)"KWWK" else if(a != null && a.message=="JUNK!" && a.flash>0f)"SSKK" else "SKKS"
            val rows=listOf("...KKKKKK.....","..K${cap}${cap}${cap}${cap}${cap}${cap}K....",".K${cap}${cap}${cap}${cap}${cap}${cap}${cap}${cap}KK..","..KSSSSSSSK...","..KSS${eyes}SSK...","..KSS${mouth}SK...","...KSSSSSK....","....KKKKK.....","...K${cap}${cap}${cap}${cap}${cap}K....","..K${cap}${cap}${cap}${cap}${cap}${cap}${cap}K...","..K${cap}${cap}${cap}${cap}${cap}${cap}${cap}K...","..KKKKKKKKK...")
            val man=sprite("man-$i-$blink-$happy-${a?.message=="JUNK!" && a.flash>0f}",rows,boatColors)
            val lift=if(happy) (frame%3)*2f else 0f
            blit(cv,man,-41f+i*39f,139f-lift,43f,53f)
            val arm=if(a?.held==true||a?.returning==true) (frame%4)*2.5f else 0f
            line(cv,-13f+i*39f,172f-lift,4f+i*39f,178f-arm-lift,c(0xfff2ae72),7.5f)
        }
        blit(cv,hull,-73f,188f,146f,31f)
        line(cv,42f,176f,70f,151f+(if(a?.caught!=null)8f else 0f),c(0xff342a42),5f)
        line(cv,42f,174f,70f,149f+(if(a?.caught!=null)8f else 0f),c(0xffe7b85e),2.5f)
        rect(cv,35f,173f,10f,10f,c(0xff7a8c9b));rect(cv,37f,175f,5f,5f,c(0xfff2e5b0))
        if(a?.held==true||a?.returning==true)rect(cv,37f+cos(elapsed*15f)*6f,176f+sin(elapsed*15f)*6f,4f,4f,c(0xfff9e2a0))
        for(i in 0..4)rect(cv,-70f+i*30f,218f+(frame+i)%3*2.5f,15f,2.5f,c(0xffb9f4f6))
        cv.restore()
    }
    private fun catchEffect(cv:Canvas,a:Player) {
        if(a.flash<=0f)return
        val age=1.4f-a.flash
        val bonus=a.message.startsWith("JACKPOT")||a.message.startsWith("+10")||a.message.startsWith("2X")
        val tint=if(a.message.startsWith("2X"))c(0xff91eaff) else c(0xffffdf68)
        for(i in 0 until if(bonus)20 else 7) {
            val angle=i*2.39996f
            val radius=age*(if(bonus)68f else 38f)
            val xx=a.x+cos(angle)*radius
            val yy=211f+sin(angle)*radius*.55f-age*20f
            rect(cv,xx,yy,if(i%3==0)5f else 2.5f,5f,tint)
        }
        if(a.message.startsWith("JACKPOT")) {
            val open=(age*12).toInt().coerceIn(0,7)
            val chest=itemSprite(Kind.CHEST,0)
            blit(cv,chest,a.x-27f,205f,54f,36f)
            if(open>0){
                rect(cv,a.x-26f,205f-open*2f,52f,10f,c(0xffe5a341))
                rect(cv,a.x-23f,208f-open*2f,46f,5f,c(0xff92542b))
                for(i in 0..8)rect(cv,a.x-19f+(i%5)*8f,215f-(i/5)*5f,6f,5f,c(0xffffde67))
            }
        }
        if(a.message.startsWith("+10")) {
            val t=(age/.65f).coerceIn(0f,1f)
            rect(cv,a.x+(300f-a.x)*t,210f-120f*t,8f,8f,tint)
        }
        text(cv,a.message,a.x.coerceIn(95f,505f),265f-age*16f,if(bonus)23f else 21f,tint)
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
        audio.music(if(!sound || !isShown) -1 else when(screen){ Screen.TITLE -> 0; Screen.PLAY -> 1; Screen.RESULT -> 2; else -> -1 })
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
                catchEffect(cv,a)
            }
            fish.forEach { creature(cv,it) }
        } else {
            boat(cv,125f)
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
                text(cv,if(screen==Screen.RESULT && newRecord)"NEW HIGH SCORE  $high" else "HIGH SCORE  $high",300f,550f,25f,c(0xffffdf68))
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
                players.filter { it.pointer==e.getPointerId(idx) }.forEach { it.held=false;it.pointer=-1;it.hoverRequested=false; if(sound)audio.effect(9) }
                if(e.actionMasked==MotionEvent.ACTION_UP) {
                    performClick()
                    when(screen) {
                        Screen.TITLE -> when { y in 780f..865f -> start(x>=300f)
                            y in 875f..953f -> if(x<300f)screen=Screen.RULES else {sound=!sound;if(!sound)audio.stop();prefs.edit().putBoolean("sound",sound).apply()}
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

/** Original synthesized arcade cues and looping music, no platform notification tones. */
private class FishinAudio {
    private val rate=22050
    private val effects=ArrayList<android.media.AudioTrack>()
    private var backing:android.media.AudioTrack?=null
    private var mode=-1
    private val tunes=arrayOf(
        intArrayOf(60,64,67,69,67,64,62,65,69,72,69,65,67,71,74,71),
        intArrayOf(72,76,79,76,74,77,81,77,71,74,77,74,69,72,76,72),
        intArrayOf(72,69,67,64,65,67,60,60)
    )
    private fun hz(n:Int)=440.0*2.0.pow((n-69)/12.0)
    private fun track(data:ShortArray,loop:Boolean):android.media.AudioTrack? {
        return try {
            val t=android.media.AudioTrack.Builder()
                .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_GAME).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(android.media.AudioFormat.Builder().setSampleRate(rate).setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(data.size*2).setTransferMode(android.media.AudioTrack.MODE_STATIC).build()
            if(t.write(data,0,data.size)!=data.size){t.release();null}
            else {if(loop)t.setLoopPoints(0,data.size,-1);t.play();t}
        } catch(_:RuntimeException){null}
    }
    private val cueNotes=arrayOf(intArrayOf(76),intArrayOf(72,79),intArrayOf(72,76,81),intArrayOf(74,78,81),intArrayOf(72,76,79,84),intArrayOf(67,72,79,84),intArrayOf(84,81,84,88),intArrayOf(60,64,67,72,76,79,84,88),intArrayOf(48,43),intArrayOf(62,65),intArrayOf(68),intArrayOf(81,81),intArrayOf(60,67),intArrayOf(72,67,64,60),intArrayOf(60,64,67,72,79,84),intArrayOf(43,39),intArrayOf(83,76,55),intArrayOf(92,66,47))
    private val cueData by lazy {cueNotes.map { notes ->
        val samples=rate/12
        ShortArray(samples*notes.size){i->
            val t=(i%samples).toDouble()/rate
            val envelope=(1.0-i%samples.toDouble()/samples).pow(1.8)
            val phase=2*PI*hz(notes[i/samples])*t
            ((sin(phase)*.65+sin(phase*2)*.22+sin(phase*3)*.13)*envelope*7500).toInt().toShort()
        }
    }}
    private val musicData by lazy {tunes.map { notes ->
        val beat=rate/4
        ShortArray(beat*notes.size*2){i->
            val n=(i/beat)%notes.size
            val t=(i%beat).toDouble()/rate
            val env=min(1.0,t*70)*min(1.0,(.25-t)*18)
            val phase=2*PI*hz(notes[n])*t
            val bass=2*PI*hz(notes[n/4*4]-24)*t
            val harmony=2*PI*hz(notes[n/4*4]+if(n%2==0)7 else 4)*t
            val kick=sin(2*PI*(65*t+25*(1-kotlin.math.exp(-t*30))))*kotlin.math.exp(-t*27)
            val hat=sin(t*73119)*sin(t*17311)*kotlin.math.exp(-t*75)
            ((sin(phase)*.50+sin(phase*3)*.10+sin(bass)*.28+sin(harmony)*.13)*env*2100+kick*550+hat*230).toInt().toShort()
        }
    }}
    fun effect(id:Int){
        val iterator=effects.iterator()
        while(iterator.hasNext()){
            val t=iterator.next()
            if(t.playbackHeadPosition>=t.bufferSizeInFrames){t.release();iterator.remove()}
        }
        if(effects.size>=6){effects.removeAt(0).release()}
        track(cueData[id.coerceIn(cueData.indices)],false)?.let{effects.add(it)}
    }
    fun music(next:Int){
        if(next==mode)return
        backing?.release();backing=null;mode=next
        if(next>=0)backing=track(musicData[next],next!=2)
    }
    fun stop(){music(-1);effects.forEach{it.release()};effects.clear()}
    fun close(){stop()}
}
