package app.olauncher.ui

import android.view.View
import android.view.animation.*
import app.olauncher.data.Prefs.LauncherTheme
import kotlin.math.*

/** Original synthesized sonic identities, not recordings or melodies from existing products.
 * Every visual onset shares the same clock as its corresponding musical attack.
 */
internal object ThemeStartup {
    const val STAGGER_MS = 480L
    const val DURATION_MS = 850L
    private data class Profile(val notes: IntArray, val voice: Int, val x: Float = 0f,
        val y: Float = 14f, val sx: Float = 1f, val sy: Float = 1f, val rotation: Float = 0f,
        val spring: Float = 0f)
    private fun profile(theme: LauncherTheme): Profile = when (theme) {
        LauncherTheme.DEFAULT -> Profile(intArrayOf(62,66,69,74),0)
        LauncherTheme.WALLPAPER -> Profile(intArrayOf(55,62,69,76),1, y=0f,sx=1.06f,sy=1.06f)
        LauncherTheme.FROSTED_GLASS -> Profile(intArrayOf(72,79,83,86),2,y=0f,sx=.76f)
        LauncherTheme.LIQUID_GLASS -> Profile(intArrayOf(65,72,74,81),3,y=0f,sx=1.10f,sy=.65f,spring=1.5f)
        LauncherTheme.COZY_QUEST -> Profile(intArrayOf(60,64,67,76),4,y=22f,rotation=-5f,spring=1.1f)
        LauncherTheme.E_INK -> Profile(intArrayOf(48,55,52,60),5,y=0f)
        LauncherTheme.PALM_PILOT -> Profile(intArrayOf(67,64,72,76),6,y=0f)
        LauncherTheme.MATERIAL_EXPRESSIVE -> Profile(intArrayOf(57,64,71,76),7,y=18f,sx=.9f,sy=.68f,spring=1.4f)
        LauncherTheme.NEO_BRUTALISM -> Profile(intArrayOf(45,48,52,57),8,x=12f,y=14f,rotation=-2.5f)
        LauncherTheme.BLOCKBUSTER -> Profile(intArrayOf(48,55,58,65),9,y=24f,sy=.38f)
        LauncherTheme.OCARINA -> Profile(intArrayOf(69,72,76,81),10,y=12f,sx=.78f,sy=.55f,rotation=-5f)
        LauncherTheme.PAPER_NOTEBOOK -> Profile(intArrayOf(60,67,69,74),11,y=0f,sx=.32f)
        LauncherTheme.SMOKED_GLASS -> Profile(intArrayOf(43,50,58,62),12,y=-28f)
        LauncherTheme.IOS_SPOTLIGHT -> Profile(intArrayOf(72,76,81,84),13,y=12f,sx=.96f,sy=.86f,spring=.65f)
        LauncherTheme.NOTHING_UI -> Profile(intArrayOf(60,72,67,79),14,y=10f,sx=.96f,sy=.92f)
        LauncherTheme.WINDOWS_95 -> Profile(intArrayOf(55,62,66,71),15,y=0f,sy=.2f)
        LauncherTheme.WINDOWS_XP -> Profile(intArrayOf(65,69,72,77),16,y=24f,sy=.45f)
        LauncherTheme.WII_U -> Profile(intArrayOf(67,71,74,79),17,y=0f,sx=.75f,sy=.75f,spring=2f)
        LauncherTheme.SEATTLE_SEAHAWKS -> Profile(intArrayOf(46,46,53,58),18,x=-44f,y=0f,spring=1.1f)
    }
    fun prepare(view: View, theme: LauncherTheme) {
        val p=profile(theme)
        val density=view.resources.displayMetrics.density
        view.translationX=p.x*density
        view.translationY=p.y*density
        view.scaleX=p.sx
        view.scaleY=p.sy
        view.rotation=p.rotation
    }
    fun curve(theme: LauncherTheme): Interpolator {
        val p=profile(theme)
        return when {
            p.spring > 0f -> OvershootInterpolator(p.spring)
            theme == LauncherTheme.E_INK || theme == LauncherTheme.PALM_PILOT || theme == LauncherTheme.WINDOWS_95 -> LinearInterpolator()
            else -> PathInterpolator(.18f,.8f,.22f,1f)
        }
    }
    fun render(theme: LauncherTheme, rate: Int): ShortArray {
        val p=profile(theme)
        val random=java.util.Random(8041L + p.voice)
        var lowNoise=0.0
        val frequencies=p.notes.map { 440.0 * 2.0.pow((it-69)/12.0) }
        fun sinAt(f:Double,t:Double)=sin(2*PI*f*t)
        return ShortArray((rate*2.4).toInt()) { i ->
            val t=i.toDouble()/rate
            val noise=random.nextDouble()*2-1
            lowNoise += .06*(noise-lowNoise)
            var mix=0.0
            for(n in frequencies.indices) {
                val age=t-n*STAGGER_MS/1000.0
                if(age<0) continue
                val f=frequencies[n]
                val w=sinAt(f,age)
                val attack=min(1.0,age/0.035)
                val short=exp(-age*13)
                val tail=exp(-age*3.5)
                val tone=when(p.voice) {
                    0 -> (w+.25*sinAt(f*2,age))*tail + lowNoise*short*.6
                    1 -> (w+.4*sinAt(f*1.5,age))*tail
                    2 -> (w+.32*sinAt(f*2.76,age)+.15*sinAt(f*5.4,age))*tail
                    3 -> sin(2*PI*f*age+.9*sinAt(3.8,age))*tail
                    4 -> (w+.5*sinAt(f*2,age)+.2*sinAt(f*3,age))*exp(-age*6)
                    5 -> lowNoise*short*2 + w*short*.45
                    6 -> (if(w>=0) 1.0 else -1.0)*short*.65
                    7 -> sin(2*PI*f*age+.55*sinAt(f*2,age))*tail
                    8 -> (w+.33*sinAt(f*3,age))*short + noise*short*.3
                    9 -> lowNoise*short*1.4 + (w+.4*sinAt(f*2.01,age))*tail
                    10 -> sin(2*PI*f*age+.12*sinAt(5.2,age))*tail + noise*short*.08
                    11 -> (noise-lowNoise)*short*.6 + w*exp(-age*8)
                    12 -> (w+.4*sinAt(f*.5,age))*tail
                    13 -> (w+.13*sinAt(f*2,age))*exp(-age*5)
                    14 -> (w+.5*sinAt(f*2,age))*short
                    15 -> (w+.45*sinAt(f*1.5,age)+.2*sinAt(f*2,age))*tail
                    16 -> (w+.3*sinAt(f*1.25,age)+.2*sinAt(f*2,age))*tail
                    17 -> (w+.28*sinAt(f*2.01,age))*tail*(.9+.1*sinAt(4.0,age))
                    else -> (w+.5*sinAt(f*2,age)+.3*sinAt(f*3,age))*tail+lowNoise*short*2
                }
                mix += tone*attack*.21
            }
            val fade=((2.35-t)/.35).coerceIn(0.0,1.0)
            (tanh(mix)*fade*28000).toInt().toShort()
        }
    }
}
