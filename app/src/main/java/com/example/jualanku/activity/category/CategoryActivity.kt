package com.example.jualanku.activity.category

import android.os.Bundle
import com.example.jualanku.R
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.adapter.CategoryAdapter
import com.example.jualanku.databinding.ActivityCategoryBinding

class CategoryActivity : PrivateActivity() {
    private lateinit var binding: ActivityCategoryBinding
    private val categories = CategoryAdapter(
        edit = { open(CategoryFormActivity::class.java, it.id, CATEGORY_ID) },
        delete = { category, action ->
            confirm("Hapus kategori?", "Hapus kategori ${category.name}?", "Hapus") {
                work(action, { storage.deleteCategory(userId, category.id) }, R.string.loading_delete) { refresh() }
            }
        },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCategoryBinding.inflate(layoutInflater)
        show(binding)
        binding.back.setOnClickListener { finish() }
        binding.create.setOnClickListener { open(CategoryFormActivity::class.java) }
        binding.items.layoutManager = LinearLayoutManager(this)
        binding.items.adapter = categories
    }

    override fun refresh() {
        work(task = { storage.categories(userId) }) {
            binding.empty.isVisible = it.isEmpty()
            categories.submit(it)
        }
    }
}
