package com.example.jualanku.activity.history

import android.content.Intent
import android.os.Bundle
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.databinding.ActivityHistoryDetailBinding
import com.example.jualanku.utils.dateText
import com.example.jualanku.utils.rupiah
import com.example.jualanku.utils.stockText

class HistoryDetailActivity : PrivateActivity() {
    private lateinit var binding: ActivityHistoryDetailBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistoryDetailBinding.inflate(layoutInflater)
        show(binding)
        binding.back.setOnClickListener { finish() }
        binding.returnToHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish()
        }
    }

    override fun refresh() {
        val id = recordId() ?: return missing("Riwayat tidak ditemukan.")
        work(task = { storage.history(userId, id) }) { item ->
            if (item == null) {
                missing("Riwayat tidak ditemukan.")
                return@work
            }
            binding.name.text = item.productName
            binding.subtitle.text = "${item.productCode} · ${item.category}"
            binding.date.text = dateText(item.createdAt)
            binding.stock.text = stockText(item.stock, item.unit)
            binding.purchasePrice.text = rupiah(item.purchasePrice)
            binding.sellingPrice.text = rupiah(item.sellingPrice)
            binding.description.text = item.description.ifBlank { "—" }
        }
    }
}
