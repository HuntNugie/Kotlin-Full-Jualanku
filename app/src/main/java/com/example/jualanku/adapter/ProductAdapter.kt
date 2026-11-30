package com.example.jualanku.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.jualanku.databinding.ItemProductBinding
import com.example.jualanku.model.Product
import com.example.jualanku.utils.rupiah
import com.example.jualanku.utils.stockText

class ProductAdapter(private val select: (Product) -> Unit) : RecyclerView.Adapter<ProductAdapter.Row>() {
    private var items = emptyList<Product>()

    fun submit(items: List<Product>) {
        this.items = items
        notifyDataSetChanged()
    }

    class Row(val binding: ItemProductBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Row =
        Row(ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Row, position: Int) {
        val item = items[position]
        with(holder.binding) {
            name.text = item.name
            meta.text = "${item.category} · ${rupiah(item.sellingPrice)}"
            quantity.text = stockText(item.stock, item.unit)
            root.setOnClickListener { select(item) }
            root.isFocusable = true
        }
    }
}
