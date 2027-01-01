package com.jkos.app.icons

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.jkos.app.R
import com.jkos.app.databinding.ItemDoomIconBinding
import com.jkos.app.ui.UiMotion

data class IconUiItem(
    val entry: DoomIconEntry,
    val installedPackage: String?
)

class IconGalleryAdapter(
    private var items: List<IconUiItem>,
    private val onPinClick: (DoomIconEntry) -> Unit
) : RecyclerView.Adapter<IconGalleryAdapter.IconViewHolder>() {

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
        val isInstalled = item.installedPackage != null

        holder.binding.imgDoomIcon.setImageResource(item.entry.drawableRes)
        holder.binding.txtIconName.text = item.entry.displayName
        holder.binding.dotInstalled.visibility = if (isInstalled) View.VISIBLE else View.INVISIBLE
        holder.binding.btnPinShortcut.text = if (isInstalled) {
            ctx.getString(R.string.btn_pin_icon)
        } else {
            ctx.getString(R.string.icon_status_missing)
        }
        holder.binding.btnPinShortcut.setBackgroundResource(
            if (isInstalled) R.drawable.bg_liquid_cta else R.drawable.bg_liquid_pill_outline
        )
        holder.binding.btnPinShortcut.setTextColor(
            ContextCompat.getColor(
                ctx,
                if (isInstalled) R.color.doom_on_emerald else R.color.doom_emerald_vivid
            )
        )

        val clickAction = View.OnClickListener { onPinClick(item.entry) }
        holder.binding.btnPinShortcut.setOnClickListener(clickAction)
        holder.binding.root.setOnClickListener(clickAction)
    }

    override fun getItemCount(): Int = items.size

    fun submitList(newItems: List<IconUiItem>) {
        items = newItems
        notifyDataSetChanged()
    }
}
