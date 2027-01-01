package com.jkos.app.icons

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.jkos.app.R
import com.jkos.app.databinding.ItemDoomIconBinding
import com.jkos.app.theme.ThemeEngine
import com.jkos.app.theme.ThemePack
import com.jkos.app.ui.UiMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class IconUiItem(
    val entry: DoomIconEntry,
    val installedPackage: String?
)

class IconGalleryAdapter(
    private var items: List<IconUiItem>,
    private val renderScope: CoroutineScope,
    private var useFaithfulStyle: Boolean,
    private var activeTheme: ThemePack = ThemeEngine.defaultTheme,
    private val onPinClick: (DoomIconEntry) -> Unit
) : RecyclerView.Adapter<IconGalleryAdapter.IconViewHolder>() {

    companion object {
        private const val GALLERY_ICON_SIZE_PX = 160
    }

    class IconViewHolder(val binding: ItemDoomIconBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): IconViewHolder {
        val binding = ItemDoomIconBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        UiMotion.attachSpringPress(binding.root, 0.96f)
        UiMotion.attachSpringPress(binding.btnPinShortcut, 0.92f)
        return IconViewHolder(binding)
    }

    override fun onBindViewHolder(holder: IconViewHolder, position: Int) {
        val item = items[position]
        val ctx = holder.binding.root.context
        val pkg = item.installedPackage
        val isInstalled = pkg != null
        val isViolet = ThemeEngine.isVioletTheme(activeTheme)
        val imgView = holder.binding.imgDoomIcon
        val bindTag = "${item.entry.id}|$useFaithfulStyle|${activeTheme.id}|$pkg"
        imgView.tag = bindTag

        if (useFaithfulStyle && pkg != null) {
            val cached = FaithfulIconRenderer.getCached(pkg, GALLERY_ICON_SIZE_PX, isViolet)
            if (cached != null) {
                imgView.setImageBitmap(cached)
            } else {
                val cachedFallback = FaithfulIconRenderer.getCachedClassic(item.entry.drawableRes, GALLERY_ICON_SIZE_PX, isViolet)
                if (cachedFallback != null) {
                    imgView.setImageBitmap(cachedFallback)
                } else {
                    imgView.setImageDrawable(null)
                }
                val appContext = ctx.applicationContext
                renderScope.launch {
                    val rendered = withContext(Dispatchers.Default) {
                        FaithfulIconRenderer.renderInstalledAppIcon(appContext, pkg, GALLERY_ICON_SIZE_PX, isViolet)
                            ?: FaithfulIconRenderer.renderClassicFrostedIcon(appContext, item.entry.drawableRes, GALLERY_ICON_SIZE_PX, isViolet)
                    }
                    if (imgView.tag == bindTag) {
                        imgView.setImageBitmap(rendered)
                    }
                }
            }
        } else {
            val cachedClassic = FaithfulIconRenderer.getCachedClassic(item.entry.drawableRes, GALLERY_ICON_SIZE_PX, isViolet)
            if (cachedClassic != null) {
                imgView.setImageBitmap(cachedClassic)
            } else {
                imgView.setImageDrawable(null)
                val appContext = ctx.applicationContext
                renderScope.launch {
                    val rendered = withContext(Dispatchers.Default) {
                        FaithfulIconRenderer.renderClassicFrostedIcon(appContext, item.entry.drawableRes, GALLERY_ICON_SIZE_PX, isViolet)
                    }
                    if (imgView.tag == bindTag) {
                        imgView.setImageBitmap(rendered)
                    }
                }
            }
        }

        val accentVivid = ThemeEngine.parseColorSafe(
            activeTheme.accentVividHex,
            ContextCompat.getColor(ctx, R.color.doom_emerald_vivid)
        )
        val onAccent = ThemeEngine.parseColorSafe(
            activeTheme.onAccentHex,
            ContextCompat.getColor(ctx, R.color.doom_on_emerald)
        )

        holder.binding.root.setBackgroundResource(
            if (isViolet) R.drawable.bg_liquid_icon_preview_tile_violet else R.drawable.bg_liquid_icon_preview_tile
        )
        holder.binding.txtIconName.text = item.entry.displayName
        holder.binding.dotInstalled.visibility = if (isInstalled) View.VISIBLE else View.INVISIBLE
        holder.binding.dotInstalled.setBackgroundResource(
            if (isViolet) R.drawable.bg_violet_cta else R.drawable.bg_liquid_step_badge
        )
        holder.binding.btnPinShortcut.text = if (isInstalled) {
            ctx.getString(R.string.btn_pin_icon)
        } else {
            ctx.getString(R.string.icon_status_missing)
        }
        holder.binding.btnPinShortcut.setBackgroundResource(
            if (isInstalled) activeTheme.ctaBgRes else activeTheme.pillOutlineRes
        )
        holder.binding.btnPinShortcut.setTextColor(if (isInstalled) onAccent else accentVivid)

        val clickAction = View.OnClickListener { onPinClick(item.entry) }
        holder.binding.btnPinShortcut.setOnClickListener(clickAction)
        holder.binding.root.setOnClickListener(clickAction)
    }

    override fun getItemCount(): Int = items.size

    fun setUseFaithfulStyle(enabled: Boolean) {
        if (useFaithfulStyle == enabled) return
        useFaithfulStyle = enabled
        notifyDataSetChanged()
    }

    fun setActiveTheme(theme: ThemePack) {
        if (activeTheme.id != theme.id) {
            activeTheme = theme
            notifyDataSetChanged()
        }
    }

    fun submitList(newItems: List<IconUiItem>) {
        items = newItems
        notifyDataSetChanged()
    }
}
