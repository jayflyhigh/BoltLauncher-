package app.olauncher.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.databinding.AdapterSearchDestinationBinding
import app.olauncher.helper.InAppSearch
import app.olauncher.helper.getColorFromAttr
import kotlin.math.roundToInt

internal class SearchDestinationAdapter(
    private val launch: (InAppSearch.Target) -> Unit,
    private val activate: (InAppSearch.Target) -> Unit,
    private val edit: (InAppSearch.Target) -> Unit,
) : ListAdapter<InAppSearch.Target, SearchDestinationAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(AdapterSearchDestinationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val target = getItem(position)
        with(holder.binding) {
            root.setTag(R.id.bolt_result_identity, "search:${target.packageName}")
            destinationTitle.text = root.context.getString(R.string.bolt_search_in_app, target.appLabel)
            destinationBadge.bindAliasBadge(target, R.string.bolt_activate_alias)
            root.setOnClickListener { launch(target) }
            destinationBadge.setOnClickListener { activate(target) }
            destinationBadge.setOnLongClickListener { edit(target); true }
        }
    }

    class Holder(val binding: AdapterSearchDestinationBinding) : RecyclerView.ViewHolder(binding.root) {
        init {
            WallpaperThemeColors.from(binding.root.context)?.let {
                binding.root.background = it.rowBackground(binding.root.context)
            }
            if (Prefs(binding.root.context).launcherTheme == Prefs.LauncherTheme.E_INK) {
                binding.destinationBadge.isDuplicateParentStateEnabled = true
                binding.destinationBadge.layoutParams.height =
                    binding.root.resources.getDimensionPixelSize(R.dimen.bolt_eink_chip_height)
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<InAppSearch.Target>() {
        override fun areItemsTheSame(oldItem: InAppSearch.Target, newItem: InAppSearch.Target): Boolean =
            oldItem.packageName == newItem.packageName

        override fun areContentsTheSame(oldItem: InAppSearch.Target, newItem: InAppSearch.Target): Boolean =
            oldItem == newItem
    }
}

internal fun TextView.bindAliasBadge(target: InAppSearch.Target, description: Int) {
    if (tag == target) return
    tag = target
    text = target.code
    contentDescription = context.getString(description, target.code)
    styleAliasBadge(target.color, target.usesPresetColor)
}

internal fun TextView.styleAliasBadge(color: Int, usesPresetColor: Boolean = false) {
    val density = resources.displayMetrics.density
    val stroke = density.roundToInt().coerceAtLeast(1)
    setTextColor(Color.WHITE)
    val theme = Prefs(context).launcherTheme
    when (theme) {
        Prefs.LauncherTheme.IOS_SPOTLIGHT -> {
            background = InAppSearch.background(0xFF36465C.toInt(), density).apply {
                cornerRadius = 18f * density
                setStroke(stroke, 0xFF648BC0.toInt())
            }
        }
        Prefs.LauncherTheme.NOTHING_UI -> {
            background = InAppSearch.background(0xFF252525.toInt(), density).apply {
                cornerRadius = 18f * density
                setStroke(stroke, 0xFF777777.toInt())
            }
        }
        Prefs.LauncherTheme.WINDOWS_95 -> {
            background = InAppSearch.background(0xFF000080.toInt(), density).apply {
                cornerRadius = 0f
                setStroke(stroke, 0xFF808080.toInt())
            }
        }
        Prefs.LauncherTheme.E_INK -> setBackgroundResource(R.drawable.bolt_eink_alias)
        Prefs.LauncherTheme.DEFAULT, Prefs.LauncherTheme.PAPER_NOTEBOOK, Prefs.LauncherTheme.COZY_QUEST -> {
            val opaqueColor = if (theme == Prefs.LauncherTheme.COZY_QUEST && usesPresetColor) {
                androidx.core.content.ContextCompat.getColor(context, R.color.bolt_cozy_chip)
            } else color or Color.BLACK
            val fill = if (ColorUtils.calculateContrast(Color.WHITE, opaqueColor) >= 4.5) {
                opaqueColor
            } else {
                ColorUtils.blendARGB(opaqueColor, Color.BLACK, 0.55f)
            }
            background = InAppSearch.background(fill, density)
        }
        Prefs.LauncherTheme.MATERIAL_EXPRESSIVE -> {
            setTextColor(0xFF302052.toInt())
            background = InAppSearch.background(0xFFDCCBFF.toInt(), density).apply {
                cornerRadius = 18f * density
                setStroke(0, 0)
            }
        }
        Prefs.LauncherTheme.NEO_BRUTALISM -> {
            setTextColor(0xFF171717.toInt())
            background = InAppSearch.background(0xFFC4AEFF.toInt(), density).apply {
                cornerRadius = 3f * density
                setStroke((2f * density).roundToInt().coerceAtLeast(1), 0xFF171717.toInt())
            }
        }
        Prefs.LauncherTheme.BLOCKBUSTER -> {
            background = InAppSearch.background(0xFF08266C.toInt(), density).apply {
                cornerRadius = 4f * density
                setStroke(stroke, 0xFFFFD526.toInt())
            }
        }
        Prefs.LauncherTheme.PALM_PILOT -> {
            background = InAppSearch.background(0xFF344A50.toInt(), density).apply {
                cornerRadius = 2f * density
                setStroke(stroke, 0xFF172B30.toInt())
            }
        }
        Prefs.LauncherTheme.WALLPAPER -> {
            val colors = WallpaperThemeColors.from(context)
            val fill = if (usesPresetColor && colors != null) colors.dock else color or Color.BLACK
            val readable = if (ColorUtils.calculateContrast(Color.WHITE, fill) >= 4.5) {
                fill
            } else {
                ColorUtils.blendARGB(fill, Color.BLACK, 0.55f)
            }
            background = InAppSearch.background(readable, density).apply {
                colors?.let { setStroke(stroke, it.outline) }
            }
        }
        Prefs.LauncherTheme.SMOKED_GLASS -> {
            val surface = context.getColorFromAttr(R.attr.boltSmokedControlColor)
            background = InAppSearch.background(surface, density).apply {
                setStroke(stroke, ColorUtils.blendARGB(color, Color.WHITE, 0.35f))
            }
        }
        Prefs.LauncherTheme.FROSTED_GLASS -> {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF364D68.toInt(), 0xFF1D314A.toInt()),
            ).apply {
                cornerRadius = 13f * density
                setStroke(stroke, ColorUtils.blendARGB(color, 0xFFB7DFFF.toInt(), 0.55f))
            }
        }
        Prefs.LauncherTheme.LIQUID_GLASS -> {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    context.getColorFromAttr(R.attr.boltSelectedRowColor),
                    context.getColorFromAttr(R.attr.boltDockColor),
                ),
            ).apply {
                cornerRadius = 10f * density
                val rim = context.getColorFromAttr(R.attr.boltSelectedRowOutlineColor)
                setStroke(stroke, ColorUtils.blendARGB(rim, color, 0.35f))
            }
        }
        Prefs.LauncherTheme.WINDOWS_XP -> {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    ColorUtils.blendARGB(color, 0xFF244C8A.toInt(), 0.86f),
                    ColorUtils.blendARGB(color, 0xFF101D33.toInt(), 0.86f),
                ),
            ).apply {
                cornerRadius = 5f * density
                setStroke(stroke, ColorUtils.blendARGB(color, 0xFF244C8A.toInt(), 0.55f))
            }
        }
        Prefs.LauncherTheme.WII_U -> {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    ColorUtils.blendARGB(color, 0xFF004B69.toInt(), 0.78f),
                    ColorUtils.blendARGB(color, 0xFF00344D.toInt(), 0.86f),
                ),
            ).apply {
                cornerRadius = 9f * density
                setStroke(stroke, ColorUtils.blendARGB(color, 0xFF75DDFF.toInt(), 0.58f))
            }
        }
        Prefs.LauncherTheme.OCARINA -> {
            val forest = 0xFF24483A.toInt()
            val deepForest = 0xFF18382E.toInt()
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(forest, deepForest),
            ).apply {
                cornerRadius = 8f * density
                setStroke(stroke, 0xFFD8B65A.toInt())
            }
            setTextColor(0xFFF2E8C9.toInt())
        }
        Prefs.LauncherTheme.SEATTLE_SEAHAWKS -> {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    0xFF002244.toInt(),
                    0xFF001532.toInt(),
                ),
            ).apply {
                cornerRadius = 6f * density
                setStroke(stroke, 0xFF69BE28.toInt())
            }
        }
    }
}
