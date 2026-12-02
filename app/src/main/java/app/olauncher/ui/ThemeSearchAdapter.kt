package app.olauncher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.databinding.RowThemePreviewBinding
import app.olauncher.helper.getColorFromAttr
import java.text.Collator

/** A dedicated bottom-anchored, keyboard-filtered theme list. */
internal class ThemeSearchAdapter(
    private val context: Context,
    private val apply: (Prefs.LauncherTheme) -> Unit,
) : RecyclerView.Adapter<ThemeSearchAdapter.Holder>() {
    private val options = Prefs.LauncherTheme.entries
        .filter { it != Prefs.LauncherTheme.WALLPAPER }
        .sortedWith(compareBy<Prefs.LauncherTheme> { it != Prefs.LauncherTheme.DEFAULT }
            .thenBy(Collator.getInstance(context.resources.configuration.locales[0])) { context.getString(it.label) })
    private var results = emptyList<Prefs.LauncherTheme>()
    val firstResult get() = results.firstOrNull()

    fun filter(query: String) {
        val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val matches = options.filter { theme ->
            val name = context.getString(theme.label)
            words.all { name.contains(it, ignoreCase = true) }
        }
        if (results == matches) return
        results = matches
        notifyDataSetChanged()
    }

    override fun getItemCount() = results.size
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(RowThemePreviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val theme = results[position]
        val row = holder.binding
        val current = theme == Prefs(context).launcherTheme
        val color = context.getColorFromAttr(R.attr.boltResultTextColor)
        row.themeName.text = context.getString(theme.label)
        row.themeName.isChecked = current
        row.themeName.setTextColor(color)
        row.themeName.checkMarkTintList = ColorStateList.valueOf(color)
        row.themePreview.setImageDrawable(ThemePreviewDrawable(context, theme))
        row.themePreview.layoutParams.height = (92 * context.resources.displayMetrics.density).toInt()
        row.root.setBackgroundResource(R.drawable.bolt_search_best_match)
        row.root.isSelected = position == 0
        row.root.isClickable = true
        row.root.setOnClickListener { apply(theme) }
    }

    class Holder(val binding: RowThemePreviewBinding) : RecyclerView.ViewHolder(binding.root)
}
