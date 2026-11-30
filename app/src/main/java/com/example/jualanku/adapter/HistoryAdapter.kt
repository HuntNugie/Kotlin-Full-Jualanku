package com.example.jualanku.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.jualanku.databinding.ItemHistoryBinding
import com.example.jualanku.model.History
import com.example.jualanku.utils.dateText

class HistoryAdapter(private val select: (History) -> Unit) : RecyclerView.Adapter<HistoryAdapter.Row>() {
    private var items = emptyList<History>()

    fun submit(items: List<History>) {
        this.items = items
        notifyDataSetChanged()
    }

    class Row(val binding: ItemHistoryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Row =
        Row(ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Row, position: Int) {
        val item = items[position]
        with(holder.binding) {
            name.text = item.productName
            code.text = item.productCode
            date.text = dateText(item.createdAt)
            root.setOnClickListener { select(item) }
            root.isFocusable = true
        }
    }
}
