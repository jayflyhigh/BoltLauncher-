package app.olauncher.ui

import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatImageButton

/** XP resources use the same intrinsic dimensions as their Default counterparts.
 * Keep the control's original scale type and padding so every theme shares the same footprint.
 */
internal fun AppCompatImageButton.setXpIcon(@DrawableRes icon: Int) {
    val drawable = AppCompatResources.getDrawable(context, icon)?.mutate() ?: return
    imageTintList = null
    setImageDrawable(drawable)
}

internal fun AppCompatButton.setXpIcon(@DrawableRes icon: Int) {
    val drawable = AppCompatResources.getDrawable(context, icon)?.mutate() ?: return
    val (_, top, end, bottom) = compoundDrawablesRelative
    compoundDrawableTintList = null
    setCompoundDrawablesRelativeWithIntrinsicBounds(drawable, top, end, bottom)
}
