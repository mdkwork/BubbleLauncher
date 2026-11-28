package com.example.bubblelauncher

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.bubblelauncher.databinding.ItemBubbleAppBinding

class BubblePanelAdapter(
    private val onClick: (AppInfo) -> Unit,
) : RecyclerView.Adapter<BubblePanelAdapter.VH>() {

    private val items = mutableListOf<AppInfo>()

    fun submitList(list: List<AppInfo>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemBubbleAppBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemBubbleAppBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AppInfo) {
            binding.tvName.text = item.label
            binding.ivIcon.setImageDrawable(item.icon)
            binding.root.setOnClickListener { onClick(item) }
        }
    }
}
