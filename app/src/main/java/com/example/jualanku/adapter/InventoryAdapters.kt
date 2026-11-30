package com.example.jualanku.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.jualanku.model.Category
import com.example.jualanku.model.Movement
import com.example.jualanku.model.Product
import com.example.jualanku.databinding.ItemCategoryBinding
import com.example.jualanku.databinding.ItemDateBinding
import com.example.jualanku.databinding.ItemMovementBinding
import com.example.jualanku.databinding.ItemProductBinding
import com.example.jualanku.utils.dateText
import com.example.jualanku.utils.dayLabel
import com.example.jualanku.utils.dayStart
import com.example.jualanku.utils.quantity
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
        val product = items[position]
        holder.binding.bind(product)
        holder.itemView.setOnClickListener { select(product) }
        holder.itemView.isFocusable = true
    }
}

fun ItemProductBinding.bind(product: Product, detail: String? = null) {
    name.text = product.fields.name
    meta.text = detail ?: "${product.category} · ${rupiah(product.fields.sellingPrice)}"
    quantity.text = stockText(product.stock, product.fields.unit)
}

class CategoryAdapter(
    private val edit: (Category) -> Unit,
    private val delete: (Category, View) -> Unit,
) : RecyclerView.Adapter<CategoryAdapter.Row>() {
    private var items = emptyList<Category>()

    fun submit(items: List<Category>) {
        this.items = items
        notifyDataSetChanged()
    }

    class Row(val binding: ItemCategoryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Row =
        Row(ItemCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Row, position: Int) {
        val category = items[position]
        with(holder.binding) {
            name.text = category.name
            count.text = "${category.productCount} jenis barang"
            edit.setOnClickListener { this@CategoryAdapter.edit(category) }
            delete.setOnClickListener { this@CategoryAdapter.delete(category, it) }
        }
    }
}

class MovementAdapter(private val grouped: Boolean, private val select: (Movement) -> Unit) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private sealed interface Entry {
        data class Day(val timestamp: Long) : Entry
        data class Item(val movement: Movement) : Entry
    }

    private var entries = emptyList<Entry>()

    fun submit(movements: List<Movement>) {
        entries = if (grouped) {
            movements.groupBy { dayStart(it.date) }.flatMap { (day, items) ->
                listOf(Entry.Day(day)) + items.map(Entry::Item)
            }
        } else {
            movements.map(Entry::Item)
        }
        notifyDataSetChanged()
    }

    private class DayRow(val binding: ItemDateBinding) : RecyclerView.ViewHolder(binding.root)
    private class MovementRow(val binding: ItemMovementBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemCount(): Int = entries.size
    override fun getItemViewType(position: Int): Int = if (entries[position] is Entry.Day) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == 0) DayRow(ItemDateBinding.inflate(inflater, parent, false))
        else MovementRow(ItemMovementBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val entry = entries[position]) {
            is Entry.Day -> (holder as DayRow).binding.root.text = dayLabel(entry.timestamp)
            is Entry.Item -> {
                val movement = entry.movement
                val binding = (holder as MovementRow).binding
                binding.name.text = movement.name
                val time = if (grouped) dateText(movement.date, "HH.mm") else dayLabel(movement.date)
                binding.meta.text = "$time · ${movement.type.label}"
                binding.quantity.text = movement.type.sign + quantity(movement.quantity)
                binding.stockLabel.visibility = View.GONE
                holder.itemView.setOnClickListener { select(movement) }
                holder.itemView.isFocusable = true
            }
        }
    }
}
