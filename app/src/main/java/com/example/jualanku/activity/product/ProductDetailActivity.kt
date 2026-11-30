package com.example.jualanku.activity.product

import android.os.Bundle
import android.content.Intent
import com.example.jualanku.R
import com.example.jualanku.activity.PrivateActivity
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
            binding.subtitle.text = "${product.code} · ${product.category}"
            binding.name.text = product.name
            binding.stock.text = stockText(product.stock, product.unit)
            binding.purchasePrice.text = rupiah(product.purchasePrice)
            binding.sellingPrice.text = rupiah(product.sellingPrice)
            binding.description.text = product.description.ifBlank { "—" }
            binding.edit.setOnClickListener { open(ProductEditActivity::class.java, id) }
            binding.delete.setOnClickListener {
                confirm("Hapus barang?", "${product.name} akan dihapus dari daftar aktif. Riwayat yang sudah ada tetap tersimpan.", "Hapus") {
                    work(binding.delete, { storage.deleteProduct(userId, id) }, R.string.loading_delete) {
                        notifyUser("Barang berhasil dihapus.")
                        startActivity(Intent(this, ProductActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                        finish()
                    }
                }
            }
        }
    }
}
