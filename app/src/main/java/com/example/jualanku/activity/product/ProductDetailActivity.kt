package com.example.jualanku.activity.product

import android.os.Bundle
import android.content.Intent
import com.example.jualanku.R
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.activity.stock.StockInActivity
import com.example.jualanku.activity.stock.StockOutActivity
import com.example.jualanku.databinding.ActivityProductDetailBinding
import com.example.jualanku.utils.stockText
import com.example.jualanku.utils.rupiah

class ProductDetailActivity : PrivateActivity() {
    private lateinit var binding: ActivityProductDetailBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductDetailBinding.inflate(layoutInflater)
        show(binding)
        binding.back.setOnClickListener { finish() }
    }

    override fun refresh() {
        val id = recordId() ?: return missing("Barang tidak ditemukan.")
        work(task = { storage.product(userId, id) }) { product ->
            if (product == null) {
                missing("Barang tidak ditemukan.")
                return@work
            }
            val fields = product.fields
            binding.subtitle.text = "${product.code} · ${product.category}"
            binding.name.text = fields.name
            binding.stock.text = stockText(product.stock, fields.unit)
            binding.purchasePrice.text = rupiah(fields.purchasePrice)
            binding.sellingPrice.text = rupiah(fields.sellingPrice)
            binding.description.text = fields.description.ifBlank { "—" }
            binding.edit.setOnClickListener { open(ProductEditActivity::class.java, id) }
            binding.stockIn.setOnClickListener { open(StockInActivity::class.java, id) }
            binding.stockOut.setOnClickListener { open(StockOutActivity::class.java, id) }
            binding.delete.setOnClickListener {
                confirm("Hapus barang?", "${fields.name} akan dihapus dari daftar aktif. Riwayat yang sudah ada tetap tersimpan.", "Hapus") {
                    work(binding.delete, { storage.deleteProduct(userId, id) }, R.string.loading_delete) { archived ->
                        notifyUser(if (archived) "Barang diarsipkan. Riwayat tetap tersimpan." else "Barang berhasil dihapus.")
                        startActivity(Intent(this, ProductActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                        finish()
                    }
                }
            }
        }
    }
}
