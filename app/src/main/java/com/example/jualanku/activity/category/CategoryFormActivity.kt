package com.example.jualanku.activity.category

import android.os.Bundle
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.databinding.ActivityCategoryFormBinding

class CategoryFormActivity : PrivateActivity() {
    private lateinit var binding: ActivityCategoryFormBinding
    private val categoryId by lazy { recordId(CATEGORY_ID) }
    private var initialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCategoryFormBinding.inflate(layoutInflater)
        show(binding)
        initialized = savedInstanceState?.getBoolean("initialized") ?: false
        binding.back.setOnClickListener { finish() }
        binding.cancel.setOnClickListener { finish() }
        if (categoryId != null) binding.title.text = "Edit kategori"
        binding.submit.isEnabled = false
        binding.submit.setOnClickListener {
            val name = binding.name.text.toString()
            val description = binding.description.text.toString()
            work(binding.submit, { storage.saveCategory(userId, categoryId, name, description) }) { finish() }
        }
    }

    override fun refresh() {
        val id = categoryId
        if (id == null || initialized) {
            enableWhenIdle(binding.submit)
            return
        }
        work(task = { storage.categories(userId).firstOrNull { it.id == id } }) { category ->
            if (category == null) {
                missing("Kategori tidak ditemukan.")
            } else {
                binding.name.setText(category.name)
                binding.description.setText(category.description)
                initialized = true
                enableWhenIdle(binding.submit)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("initialized", initialized)
        super.onSaveInstanceState(outState)
    }
}
