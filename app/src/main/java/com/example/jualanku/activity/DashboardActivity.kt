package com.example.jualanku.activity

import android.os.Bundle
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.jualanku.R
import com.example.jualanku.activity.category.CategoryActivity
import com.example.jualanku.activity.auth.AuthTiming
import com.example.jualanku.activity.history.HistoryDetailActivity
import com.example.jualanku.activity.product.ProductActivity
import com.example.jualanku.activity.stock.StockInActivity
import com.example.jualanku.activity.stock.StockOutActivity
import com.example.jualanku.adapter.MovementAdapter
import com.example.jualanku.databinding.ActivityDashboardBinding
import com.example.jualanku.utils.rupiah

class DashboardActivity : PrivateActivity() {
    private var loginStarted = 0L
    private lateinit var binding: ActivityDashboardBinding
    private val recent = MovementAdapter(grouped = false) { open(HistoryDetailActivity::class.java, it.id) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loginStarted = intent.getLongExtra(AuthTiming.LOGIN_STARTED, 0L)
        binding = ActivityDashboardBinding.inflate(layoutInflater)
        show(binding)
        navigation(binding.navigation, Tab.HOME)
        binding.items.layoutManager = LinearLayoutManager(this)
        binding.items.adapter = recent
        binding.products.setOnClickListener { open(ProductActivity::class.java) }
        binding.categories.setOnClickListener { open(CategoryActivity::class.java) }
        binding.stockIn.setOnClickListener { pickProduct(StockInActivity::class.java) }
        binding.stockOut.setOnClickListener { pickProduct(StockOutActivity::class.java) }
    }

    override fun refresh() {
        work(task = { storage.dashboard(userId) }) { data ->
            if (data == null) return@work
            binding.business.text = data.profile.business
            binding.greeting.text = getString(R.string.greeting, data.profile.owner)
            binding.productCount.text = data.productCount.toString()
            binding.categoryCount.text = data.categoryCount.toString()
            binding.inventoryValue.text = rupiah(data.value)
            binding.empty.isVisible = data.recent.isEmpty()
            recent.submit(data.recent)
            if (loginStarted > 0) {
                val started = loginStarted
                loginStarted = 0L
                intent.removeExtra(AuthTiming.LOGIN_STARTED)
                binding.root.doOnPreDraw { AuthTiming.log(this, "dashboard_ready", System.nanoTime() - started) }
            }
        }
    }

    private fun pickProduct(screen: Class<out InventoryActivity>) {
        work(task = { storage.products(userId) }) { products ->
            if (products.isEmpty()) {
                notifyUser("Tambahkan barang terlebih dahulu.")
            } else {
                choose("Pilih barang", products.map { "${it.fields.name} · ${it.code}" }) {
                    open(screen, products[it].id)
                }
            }
        }
    }
}
