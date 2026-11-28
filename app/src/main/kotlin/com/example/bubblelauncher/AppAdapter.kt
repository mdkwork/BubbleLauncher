package com.example.bubblelauncher

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.bubblelauncher.databinding.ItemAppBinding

class AppAdapter(
    private val onToggle: (AppInfo, Boolean) -> Unit,
    private val onLaunch: (AppInfo) -> Unit,
) : RecyclerView.Adapter<AppAdapter.VH>() {

    private val items = mutableListOf<AppInfo>()

    fun submitList(list: List<AppInfo>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAppBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemAppBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AppInfo) {
            binding.tvName.text = item.label
            binding.ivIcon.setImageDrawable(item.icon)
            binding.cbSelected.setOnCheckedChangeListener(null)
            binding.cbSelected.isChecked = item.selected
            binding.root.setOnClickListener { onLaunch(item) }
            binding.cbSelected.setOnClickListener {
                onToggle(item, binding.cbSelected.isChecked)
            }
        }
    }
}
