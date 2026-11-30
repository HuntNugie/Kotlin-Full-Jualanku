package com.example.jualanku.activity.product

import android.os.Bundle
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.activity.category.CategoryActivity
import com.example.jualanku.adapter.ProductAdapter
import com.example.jualanku.model.ProductOrder
import com.example.jualanku.databinding.ActivityProductBinding
import kotlinx.coroutines.Job

class ProductActivity : PrivateActivity() {
    private lateinit var binding: ActivityProductBinding
    private var categoryId: Long? = null
    private var order = ProductOrder.NAME
    private var searchJob: Job? = null
    private val products = ProductAdapter { open(ProductDetailActivity::class.java, it.id) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductBinding.inflate(layoutInflater)
        show(binding)
        navigation(binding.navigation, Tab.PRODUCTS)
        categoryId = savedInstanceState?.getLong("category")?.takeIf { it > 0 }
        order = ProductOrder.entries[savedInstanceState?.getInt("order") ?: 0]
        binding.items.layoutManager = LinearLayoutManager(this)
        binding.items.adapter = products
        binding.search.doAfterTextChanged { if (userId > 0) loadProducts(showLoading = false) }
        binding.create.setOnClickListener { open(ProductCreateActivity::class.java) }
        binding.categories.setOnClickListener { open(CategoryActivity::class.java) }
        binding.all.setOnClickListener {
            categoryId = null
            refresh()
        }
        binding.filter.setOnClickListener {
            work(task = { storage.categories(userId) }) { categories ->
                choose("Kategori", listOf("Semua") + categories.map { it.name },
                    categories.indexOfFirst { it.id == categoryId } + 1) { index ->
                    categoryId = categories.getOrNull(index - 1)?.id
                    refresh()
                }
            }
        }
        binding.sort.setOnClickListener {
            choose("Urutkan", ProductOrder.entries.map { it.label }, order.ordinal) { index ->
                order = ProductOrder.entries[index]
                loadProducts()
            }
        }
    }

    override fun refresh() {
        work(task = { storage.categories(userId) }) { categories ->
            val category = categories.firstOrNull { it.id == categoryId }
            categoryId = category?.id
            binding.filter.text = category?.name ?: "Kategori"
            binding.filter.maxWidth = (resources.displayMetrics.widthPixels * 0.39).toInt()
            binding.filter.maxLines = 1
            binding.filter.ellipsize = android.text.TextUtils.TruncateAt.END
            chipSelection(binding.all, categoryId == null)
            chipSelection(binding.filter, categoryId != null)
            loadProducts()
        }
    }

    private fun loadProducts(showLoading: Boolean = true) {
        val search = binding.search.text.toString()
        val category = categoryId
        val sort = order
        searchJob?.cancel()
        searchJob = work(task = { storage.products(userId, search, category, sort) }, showPageLoading = showLoading) {
            binding.empty.isVisible = it.isEmpty()
            binding.empty.text = if (search.isBlank() && category == null) "Belum ada barang." else "Barang tidak ditemukan."
            products.submit(it)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("category", categoryId ?: -1)
        outState.putInt("order", order.ordinal)
        super.onSaveInstanceState(outState)
    }
}
