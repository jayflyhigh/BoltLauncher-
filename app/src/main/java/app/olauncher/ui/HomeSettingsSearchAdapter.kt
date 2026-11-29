package app.olauncher.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R

internal enum class HomeMenuAction(
    val rowId: Int,
    val title: Int,
    val isWallpaperScanOption: Boolean = false,
) {
    APPEARANCE(R.id.appearance, R.string.bolt_home_menu_appearance),
    THEME(R.id.launcherTheme, R.string.bolt_theme),
    SET_WALLPAPER(R.id.setWallpaper, R.string.bolt_set_wallpaper),
    SCAN_WALLPAPER(R.id.scanWallpaper, R.string.bolt_scan_wallpaper),
    LAUNCHER_SETTINGS(R.id.launcherSettings, R.string.bolt_launcher_settings),
    SYSTEM_SETTINGS(R.id.systemSettings, R.string.bolt_system_settings),
    POWER_MENU(R.id.powerMenu, R.string.bolt_power_menu),
    MATCH_WALLPAPER(R.id.matchWallpaper, R.string.bolt_scan_current_wallpaper, isWallpaperScanOption = true),
    MATCH_IMAGE(R.id.matchImage, R.string.bolt_scan_wallpaper_image, isWallpaperScanOption = true),
    APPLY_PALETTE(R.id.applyPalette, R.string.bolt_apply_wallpaper_palette, isWallpaperScanOption = true),
    RESET_WALLPAPER_COLORS(R.id.reset, R.string.bolt_reset_wallpaper_colors, isWallpaperScanOption = true);

    val requiresDefaultTheme get() = this == SCAN_WALLPAPER || isWallpaperScanOption
}

internal class HomeSettingsSearchAdapter(
    context: Context,
    private val createRow: (Context, HomeMenuAction) -> TextView,
    private val open: (HomeMenuAction) -> Unit,
) : RecyclerView.Adapter<HomeSettingsSearchAdapter.Holder>() {
    private val whitespace = Regex("\\s+")
    private val titleWords = HomeMenuAction.entries.associateWith {
        context.getString(it.title).split(whitespace)
    }
    private var results = emptyList<HomeMenuAction>()
    val firstResult get() = results.firstOrNull()

    fun filter(query: String, scanWallpaperAvailable: Boolean) {
        val words = query.trim().split(whitespace)
        val matches = if (query.isBlank()) emptyList() else HomeMenuAction.entries.filter { action ->
            (!action.requiresDefaultTheme || scanWallpaperAvailable) &&
                words.all { word -> titleWords.getValue(action).any { it.startsWith(word, ignoreCase = true) } }
        }
        if (results == matches) return
        val previous = results
        results = matches
        DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = previous.size
            override fun getNewListSize() = matches.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                previous[oldItemPosition] == matches[newItemPosition]
            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int) = true
        }, false).dispatchUpdatesTo(this)
    }

    override fun getItemCount() = results.size
    override fun getItemViewType(position: Int) = results[position].ordinal

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val action = HomeMenuAction.entries[viewType]
        val row = createRow(parent.context, action)
        (row.parent as ViewGroup).removeView(row)
        row.visibility = View.VISIBLE
        row.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        row.setOnClickListener { open(action) }
        return Holder(row)
    }

    // The action-specific view type binds the same menu row for the lifetime of the holder.
    override fun onBindViewHolder(holder: Holder, position: Int) = Unit

    class Holder(row: TextView) : RecyclerView.ViewHolder(row)
}
