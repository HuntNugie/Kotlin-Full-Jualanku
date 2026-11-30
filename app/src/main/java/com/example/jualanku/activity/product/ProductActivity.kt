package com.example.jualanku.activity.product

import android.os.Bundle
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.adapter.ProductAdapter
import com.example.jualanku.databinding.ActivityProductBinding

class ProductActivity : PrivateActivity() {
    private lateinit var binding: ActivityProductBinding
    private val products = ProductAdapter { open(ProductDetailActivity::class.java, it.id) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductBinding.inflate(layoutInflater)
        show(binding)
        navigation(binding.navigation, Tab.PRODUCTS)
        binding.items.layoutManager = LinearLayoutManager(this)
        binding.items.adapter = products
        binding.create.setOnClickListener { open(ProductCreateActivity::class.java) }
    }

    override fun refresh() {
        work(task = { storage.products(userId) }) {
            binding.empty.isVisible = it.isEmpty()
            products.submit(it)
        }
    }
}
