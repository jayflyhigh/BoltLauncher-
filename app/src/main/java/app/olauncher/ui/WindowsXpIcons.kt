package app.olauncher.ui

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatImageButton
import kotlin.math.roundToInt

/** Keep the full-color XP-inspired artwork large without changing the touch target. */
internal fun AppCompatImageButton.setXpIcon(
    @DrawableRes icon: Int,
    compact: Boolean = false,
    startButton: Boolean = false,
) {
    val drawable = context.largeXpIcon(icon, if (startButton) 48 else if (compact) 36 else 42,
        if (startButton) 38 else if (compact) 36 else 42) ?: return
    val padding = (2 * resources.displayMetrics.density).roundToInt()
    imageTintList = null
    setPadding(padding, padding, padding, padding)
    scaleType = ImageView.ScaleType.CENTER_INSIDE
    setImageDrawable(drawable)
}

internal fun AppCompatButton.setXpIcon(@DrawableRes icon: Int) {
    val drawable = context.largeXpIcon(icon, 36) ?: return
    val (_, top, end, bottom) = compoundDrawablesRelative
    compoundDrawableTintList = null
    setCompoundDrawablesRelativeWithIntrinsicBounds(drawable, top, end, bottom)
}

private fun Context.largeXpIcon(@DrawableRes icon: Int, widthDp: Int, heightDp: Int = widthDp): Drawable? {
    val glyph = AppCompatResources.getDrawable(this, icon)?.mutate() ?: return null
    val density = resources.displayMetrics.density
    return LayerDrawable(arrayOf(glyph)).apply {
        setLayerSize(0, (widthDp * density).roundToInt(), (heightDp * density).roundToInt())
        setLayerGravity(0, Gravity.CENTER)
    }
}
