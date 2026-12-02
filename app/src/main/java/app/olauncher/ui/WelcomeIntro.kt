package app.olauncher.ui

import android.Manifest
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.olauncher.MainActivity
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.helper.isAccessServiceEnabled
import app.olauncher.helper.isDefaultLauncher
import app.olauncher.helper.showLauncherSelector
import app.olauncher.data.Constants
import java.text.Collator

/** First-run, self-contained onboarding. Permissions remain voluntary. */
internal class WelcomeIntro(
    private val activity: MainActivity,
    private val host: FrameLayout,
    private val prefs: Prefs,
    private val finish: () -> Unit,
) {
    private val gold = 0xFFFFD75E.toInt()
    private val muted = 0xFFADB0BD.toInt()
    private val white = Color.WHITE
    private val curve = PathInterpolator(0.18f, 0.8f, 0.22f, 1f)
    private val motion = LauncherMotion.isEnabled(activity)
    private val overlay = FrameLayout(activity).apply {
        setBackgroundColor(Color.BLACK)
        isClickable = true
        isFocusable = true
    }
    private var introAnimation: ValueAnimator? = null
    private val soundtrack = WelcomeSoundtrack(activity)
    private var contactsStatus: TextView? = null
    private var powerStatus: TextView? = null
    private var powerRow: View? = null
    private var restrictedStatus: TextView? = null
    private var returningFromAppInfo = false
    private var permissionObserverRegistered = false
    private val permissionObserver = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { if (!ending) refreshPermissions() }
    }
    private fun powerGranted(): Boolean {
        val component = android.content.ComponentName(activity, app.olauncher.helper.MyAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(activity.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        return enabled?.split(':')?.any { android.content.ComponentName.unflattenFromString(it) == component } == true ||
            activity.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { android.content.ComponentName(it.resolveInfo.serviceInfo.packageName, it.resolveInfo.serviceInfo.name) == component }
    }
    private fun openPowerSettings() {
        if (powerGranted()) { refreshPermissions(); return }
        AlertDialog.Builder(activity)
            .setTitle(R.string.bolt_power_menu).setMessage(R.string.bolt_accessibility_disclosure)
            .setNegativeButton(R.string.not_now,null)
            .setPositiveButton(R.string.accept) { _,_ ->
                try { activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                catch (_: android.content.ActivityNotFoundException) { }
            }.show()
    }
    private var defaultStatus: TextView? = null
    private var lastProgress = 0f
    private var audioWasClock = false
    private var selecting = false
    private var ending = false
    var isSetup = false
        private set

    private fun dp(n: Int) = (n * activity.resources.displayMetrics.density).toInt()
    private fun surface(color: Int, radius: Int = 22, stroke: Int = 0xFF30333D.toInt()) =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke) }
    private fun label(value: String, size: Float, color: Int = white, bold: Boolean = false) =
        TextView(activity).apply {
            text = value; textSize = size; setTextColor(color)
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
    private fun logo(size: Int) = ImageView(activity).apply {
        setImageResource(R.mipmap.ic_launcher)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    fun start(resumeSetup: Boolean) {
        host.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        activity.contentResolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, permissionObserver)
        activity.contentResolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED), false, permissionObserver)
        permissionObserverRegistered = true
        ViewCompat.setOnApplyWindowInsetsListener(overlay) { v, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(overlay)
        if (resumeSetup || prefs.welcomeIntroSeen || !motion) { showSetup(); return }
        val storm = StormView(activity)
        overlay.addView(storm, FrameLayout.LayoutParams(-1,-1))
        val stack = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val icon = logo(104)
        val name = label("Bolt Launcher", 36f, white, true).apply {
            letterSpacing = -0.035f
            gravity = Gravity.CENTER
        }
        val tagline = label("SEARCH. STRIKE. LAUNCH.", 11f, gold, true).apply {
            letterSpacing = 0.18f; gravity = Gravity.CENTER
        }
        stack.addView(icon)
        stack.addView(name, LinearLayout.LayoutParams(-2,-2).apply { topMargin=dp(22) })
        stack.addView(tagline, LinearLayout.LayoutParams(-2,-2).apply { topMargin=dp(12) })
        overlay.addView(stack, FrameLayout.LayoutParams(-1,-2,Gravity.CENTER))
        val skip = label("Tap anywhere to skip", 13f, muted).apply { gravity=Gravity.CENTER }
        overlay.addView(skip, FrameLayout.LayoutParams(-1,dp(48),Gravity.BOTTOM).apply { bottomMargin=dp(18) })
        overlay.setOnClickListener { showSetup() }
        icon.alpha = 0f; name.alpha = 0f; tagline.alpha = 0f; skip.alpha = 0.65f
        soundtrack.start(canPlay = { !isSetup && !ending && overlay.isAttachedToWindow && !activity.isFinishing && !activity.isDestroyed }) {
            if (isSetup || ending) return@start
            introAnimation = ValueAnimator.ofFloat(0f,1f).apply {
            duration=11000L
            interpolator=android.view.animation.LinearInterpolator()
            addUpdateListener {
                val audio = soundtrack.playbackProgress()
                val elapsed = it.currentPlayTime / 9000f
                if (audio != null) audioWasClock = true
                val t = maxOf(lastProgress, if (audio != null && elapsed < 1.18f) audio else if (audioWasClock) lastProgress + 0.002f else elapsed).coerceIn(0f,1f)
                lastProgress = t
                storm.progress=t
                fun phase(begin:Float,end:Float)=curve.getInterpolation(((t-begin)/(end-begin)).coerceIn(0f,1f))
                val i=phase(0.145f,0.31f)
                icon.alpha=i; icon.scaleX=0.78f+0.22f*i; icon.scaleY=icon.scaleX
                val n=phase(0.23f,0.52f)
                name.alpha=n; name.translationY=dp(28)*(1f-n)
                tagline.alpha=phase(0.43f,0.67f)
                skip.alpha=0.65f + 0.35f*phase(0.18f,0.4f)
                if (t >= 1f) showSetup()
            }
            addListener(object: android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) { if (!isSetup && !ending) showSetup() }
            })
            start()
            }
        }
    }
    private fun page(): LinearLayout {
        val scroll=ScrollView(activity).apply { isFillViewport=true; clipToPadding=false }
        val content=LinearLayout(activity).apply {
            orientation=LinearLayout.VERTICAL
            gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(26),dp(24),dp(26),dp(24))
        }
        scroll.addView(content, FrameLayout.LayoutParams(-1,-2))
        overlay.removeAllViews()
        overlay.addView(scroll,FrameLayout.LayoutParams(-1,-1))
        return content
    }
    private fun header(content: LinearLayout, subtitle: String) {
        val row=LinearLayout(activity).apply { gravity=Gravity.CENTER_VERTICAL }
        row.addView(logo(52))
        row.addView(label("Bolt Launcher",28f,white,true), LinearLayout.LayoutParams(-2,-2).apply { marginStart=dp(14) })
        content.addView(row)
        content.addView(label(subtitle,15f,muted),LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(14); bottomMargin=dp(26) })
    }
    private fun option(content: LinearLayout, title:String, detail:String, action:()->Unit):TextView {
        val row=LinearLayout(activity).apply {
            orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_VERTICAL
            background=surface(0xFF15171E.toInt())
            setPadding(dp(18),dp(15),dp(18),dp(15))
            isClickable=true; isFocusable=true
            setOnClickListener { action() }
        }
        row.addView(label(title,18f,white,true))
        val status=label(detail,14f,muted)
        row.addView(status,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(6) })
        content.addView(row,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(12) })
        return status
    }
    private fun primary(content:LinearLayout,title:String,action:()->Unit) {
        val button=label(title,17f,Color.BLACK,true).apply {
            gravity=Gravity.CENTER; background=surface(gold,22,gold)
            isClickable=true; isFocusable=true; setOnClickListener { action() }
        }
        content.addView(button,LinearLayout.LayoutParams(-1,dp(56)).apply { topMargin=dp(12) })
    }
    private fun animatePage(content:LinearLayout) {
        if (!motion) return
        content.alpha=0f; content.translationY=dp(24).toFloat()
        content.animate().alpha(1f).translationY(0f).setDuration(460L).setInterpolator(curve).start()
        for(i in 0 until content.childCount) {
            val child=content.getChildAt(i)
            child.alpha=0f; child.translationY=dp(12).toFloat()
            child.animate().alpha(1f).translationY(0f).setStartDelay(i*65L).setDuration(360L).setInterpolator(curve).start()
        }
    }
    private fun showSetup() {
        if (ending) return
        isSetup=true; selecting=false
        soundtrack.stop()
        prefs.welcomeIntroSeen = true
        introAnimation?.cancel(); introAnimation=null
        overlay.setOnClickListener(null); overlay.isClickable=true
        val content=page()
        header(content,"Make Bolt yours.")
        option(content,"Choose Theme",activity.getString(prefs.launcherTheme.label)) { showThemes() }
        contactsStatus=option(content,"Contacts","Enable contact search") {
            if (!contactsGranted()) activity.requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS),731)
        }
        powerStatus=option(content,"Power Menu","Enable Android power menu access") { openPowerSettings() }
        powerRow = powerStatus?.parent as? View
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            restrictedStatus=option(content,"Restricted Settings","If Power Menu access is blocked, open Bolt's App info") {
                AlertDialog.Builder(activity)
                    .setTitle("Allow restricted settings")
                    .setMessage("Only if Android blocks Power Menu access and you trust this app: open App info, tap the three-dot menu, choose Allow restricted settings if available, and confirm. Return here and enable Power Menu. Accessibility access is optional and can interact with your screen.")
                    .setNegativeButton(android.R.string.cancel,null)
                    .setPositiveButton("Open App info") { _,_ ->
                        try {
                            returningFromAppInfo = true
                            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package",activity.packageName,null)))
                        } catch (_: android.content.ActivityNotFoundException) {
                            returningFromAppInfo = false
                            Toast.makeText(activity,"Open Settings > Apps > Bolt Launcher",Toast.LENGTH_LONG).show()
                        }
                    }.show()
            }
        }
        defaultStatus=option(content,"Set as Default Launcher","Choose Bolt as your Android home app") {
            if (!activity.isDefaultLauncher()) {
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 29)
                        activity.showLauncherSelector(Constants.REQUEST_CODE_LAUNCHER_SELECTOR)
                    else activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                } catch (_: android.content.ActivityNotFoundException) {
                    activity.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                }
            }
        }
        content.addView(label("Permissions are optional. You can enable them later.",13f,muted))
        primary(content,"Enter Bolt") { complete() }
        refreshPermissions()
        animatePage(content)
    }
    private fun showThemes() {
        selecting=true
        val content=page().apply { gravity=Gravity.TOP }
        header(content,"Choose your theme.")
        option(content,"‹  Back to setup","Keep your current selection") { showSetup() }
        val collator=Collator.getInstance(activity.resources.configuration.locales[0])
        val choices=Prefs.LauncherTheme.entries.filter { it != Prefs.LauncherTheme.WALLPAPER }
            .sortedWith(compareBy<Prefs.LauncherTheme> { it != Prefs.LauncherTheme.DEFAULT }
                .thenBy(collator) { activity.getString(it.label) })
        choices.forEach { theme ->
            val tile=LinearLayout(activity).apply {
                orientation=LinearLayout.VERTICAL; setPadding(dp(14),dp(12),dp(14),dp(12))
                background=surface(0xFF15171E.toInt(),22,if(theme==prefs.launcherTheme) gold else 0xFF30333D.toInt())
                isClickable=true; isFocusable=true
                setOnClickListener { prefs.launcherTheme=theme; showSetup() }
            }
            tile.addView(label(activity.getString(theme.label)+(if(theme==prefs.launcherTheme) "  ✓" else ""),17f,white,true))
            tile.addView(ImageView(activity).apply {
                setImageDrawable(ThemePreviewDrawable(activity,theme)); scaleType=ImageView.ScaleType.FIT_CENTER
                importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },LinearLayout.LayoutParams(-1,dp(110)).apply { topMargin=dp(8) })
            content.addView(tile,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(12) })
        }
        animatePage(content)
    }
    private fun contactsGranted() = ContextCompat.checkSelfPermission(activity,Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED
    fun refreshPermissions() {
        val isDefault = activity.isDefaultLauncher()
        defaultStatus?.text = if (isDefault) "✓  Bolt is your default launcher" else "Choose Bolt as your Android home app"
        defaultStatus?.setTextColor(if (isDefault) gold else muted)
        contactsStatus?.text=if(contactsGranted()) "✓  Allowed" else "Allow contact search"
        contactsStatus?.setTextColor(if(contactsGranted()) gold else muted)
        val powerEnabled = powerGranted()
        restrictedStatus?.text = if (powerEnabled) "✓  Power Menu access is enabled" else "If blocked, allow restricted settings in App info"
        restrictedStatus?.setTextColor(if (powerEnabled) gold else muted)
        powerStatus?.text=if(powerEnabled) "✓  Enabled" else "Enable in Android accessibility settings"
        powerStatus?.setTextColor(if(powerEnabled) gold else muted)
        (powerRow as? LinearLayout)?.let { row ->
            (row.getChildAt(0) as? TextView)?.text = if (powerEnabled) "Power Menu  ✓" else "Power Menu"
            row.background = surface(0xFF15171E.toInt(), 22, if (powerEnabled) gold else 0xFF30333D.toInt())
        }
    }
    fun handleBack():Boolean {
        if(ending) return true
        if(!isSetup || selecting) showSetup()
        return true
    }
    private fun complete() {
        if(ending) return
        ending=true
        soundtrack.stop()
        introAnimation?.cancel(); introAnimation=null
        if(motion) {
            // Fade the menu content, not the opaque background. The old theme must never peek through.
            val content = overlay.getChildAt(0)
            if (content != null) content.animate().alpha(0f).setDuration(350L)
                .setInterpolator(curve).withEndAction { finish() }.start()
            else finish()
        } else finish()
    }
    fun pauseAudio() {
        soundtrack.stop()
        if (!isSetup && !ending) showSetup()
    }
    fun refreshAfterResume() {
        refreshPermissions()
        if (returningFromAppInfo && isSetup && !ending) {
            returningFromAppInfo = false
            if (!powerGranted()) AlertDialog.Builder(activity)
                .setTitle("Continue Power Menu setup")
                .setMessage("If you allowed restricted settings in App info, you can now enable Bolt Launcher in Accessibility settings. If the option was not needed, you can continue normally.")
                .setNegativeButton("Later", null)
                .setPositiveButton("Continue") { _,_ -> openPowerSettings() }.show()
        }
        overlay.postDelayed({ if (!ending && overlay.isAttachedToWindow) refreshPermissions() }, 350L)
        overlay.postDelayed({ if (!ending && overlay.isAttachedToWindow) refreshPermissions() }, 1000L)
    }
    fun dispose() {
        ending=true
        if (permissionObserverRegistered) {
            activity.contentResolver.unregisterContentObserver(permissionObserver)
            permissionObserverRegistered = false
        }
        soundtrack.stop()
        introAnimation?.cancel()
        overlay.animate().cancel()
        host.removeView(overlay)
    }

    private class StormView(context:android.content.Context):View(context) {
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        private val path=Path()
        var progress=0f
            set(value){field=value;invalidate()}
        override fun onDraw(canvas:Canvas) {
            val cx=width/2f; val cy=height*0.42f
            val pulse=(1f-kotlin.math.abs(progress-0.18f)*5f).coerceIn(0f,1f)
            paint.shader=RadialGradient(cx,cy,width.coerceAtLeast(1)*0.65f,
                intArrayOf(Color.argb((pulse*65).toInt(),90,112,175),Color.TRANSPARENT),
                null,Shader.TileMode.CLAMP)
            canvas.drawRect(0f,0f,width.toFloat(),height.toFloat(),paint)
            paint.shader=null
            val strike=(1f-kotlin.math.abs(progress-0.16f)*24f).coerceIn(0f,1f)
            if(strike>0f) {
                path.reset();path.moveTo(cx+width*0.10f,0f)
                path.lineTo(cx-width*0.04f,height*0.16f);path.lineTo(cx+width*0.03f,height*0.18f)
                path.lineTo(cx-width*0.06f,height*0.34f);path.lineTo(cx,cy)
                paint.style=Paint.Style.STROKE;paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND
                paint.color=Color.argb((strike*55).toInt(),255,215,94);paint.strokeWidth=width*0.035f
                canvas.drawPath(path,paint)
                paint.color=Color.argb((strike*215).toInt(),255,235,175);paint.strokeWidth=width*0.004f
                canvas.drawPath(path,paint);paint.style=Paint.Style.FILL
            }
            val ring=((progress-0.15f)*2f).coerceIn(0f,1f)
            if(ring>0f && ring<1f) {
                paint.style=Paint.Style.STROKE;paint.strokeWidth=1.5f
                paint.color=Color.argb(((1f-ring)*65f).toInt(),255,215,94)
                canvas.drawCircle(cx,cy,width*(0.10f+ring*0.45f),paint)
                paint.style=Paint.Style.FILL
            }
        }
    }
}
