package com.example.jualanku.activity.product

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.viewbinding.ViewBinding
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.activity.category.CategoryActivity
import com.example.jualanku.model.Category
import com.example.jualanku.model.ProductCodeChanged
import com.example.jualanku.model.ProductInput
import com.example.jualanku.databinding.ActivityProductCreateBinding
import com.example.jualanku.databinding.ActivityProductEditBinding
import com.example.jualanku.databinding.FormProductBinding
import com.example.jualanku.utils.parsePrice
import com.example.jualanku.utils.parseQuantity
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class ProductCreateActivity : ProductFormActivity(false) {
    override fun createForm(): Form {
        val binding = ActivityProductCreateBinding.inflate(layoutInflater)
        return Form(binding, binding.form, binding.back, binding.submit)
    }
}

class ProductEditActivity : ProductFormActivity(true) {
    override fun createForm(): Form {
        val binding = ActivityProductEditBinding.inflate(layoutInflater)
        return Form(binding, binding.form, binding.back, binding.submit)
    }
}

abstract class ProductFormActivity(private val editing: Boolean) : PrivateActivity() {
    protected data class Form(val layout: ViewBinding, val fields: FormProductBinding, val back: TextView, val submit: View)
    protected abstract fun createForm(): Form

    private lateinit var form: Form
    private var categoryId: Long? = null
    private var categories = emptyList<Category>()
    private var initialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        form = createForm()
        show(form.layout)
        categoryId = savedInstanceState?.getLong("category")?.takeIf { it > 0 }
        initialized = savedInstanceState?.getBoolean("initialized") ?: false
        form.back.setOnClickListener { finish() }
        form.submit.isEnabled = false
        with(form.fields) {
            initialStockGroup.isVisible = !editing
            category.setOnClickListener { pickCategory() }
        }
        form.submit.setOnClickListener { save() }
    }

    override fun refresh() {
        val id = recordId()
        if (editing && id == null) return missing("Barang tidak ditemukan.")
        work(task = {
            val product = id?.let { storage.product(userId, it) }
            Triple(storage.categories(userId), product, if (editing) product?.code else storage.nextProductCode(userId))
        }) { (available, product, code) ->
            if (editing && product == null) {
                missing("Barang tidak ditemukan.")
                return@work
            }
            categories = available
            form.fields.code.text = code
            val fields = product?.fields
            if (!initialized && fields != null) {
                with(form.fields) {
                    name.setText(fields.name)
                    purchasePrice.setText(fields.purchasePrice.toString())
                    sellingPrice.setText(fields.sellingPrice.toString())
                    unit.setText(fields.unit)
                    description.setText(fields.description)
                }
                categoryId = fields.categoryId
            }
            if (!initialized && !editing) form.fields.initialStock.setText("0")
            initialized = true
            displayCategory()
            enableWhenIdle(form.submit)
        }
    }

    private fun pickCategory() {
        if (categories.isEmpty()) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Belum ada kategori")
                .setMessage("Tambahkan kategori sebelum menyimpan barang.")
                .setPositiveButton("Kelola kategori") { _, _ -> open(CategoryActivity::class.java) }
                .setNegativeButton("Batal", null)
                .show()
            return
        }
        choose("Pilih kategori", categories.map { it.name }, categories.indexOfFirst { it.id == categoryId }) {
            categoryId = categories[it].id
            displayCategory()
        }
    }

    private fun displayCategory() {
        form.fields.category.text = categories.firstOrNull { it.id == categoryId }?.name ?: "Pilih kategori"
    }

    private fun save() {
        val id = if (editing) recordId() ?: return missing("Barang tidak ditemukan.") else null
        val category = categoryId
        if (category == null) {
            notifyUser("Pilih kategori terlebih dahulu.")
            return
        }
        with(form.fields) {
            val name = name.text.toString()
            val purchase = purchasePrice.text.toString()
            val selling = sellingPrice.text.toString()
            val unit = unit.text.toString()
            val description = description.text.toString()
            val stock = initialStock.text.toString()
            val expectedCode = form.fields.code.text.toString().takeUnless { editing }
            val account = userId
            work(form.submit, {
                val input = ProductInput(name, category, parsePrice(purchase), parsePrice(selling), unit, description)
                try {
                    storage.saveProduct(account, id, input, if (editing) 0 else parseQuantity(stock), expectedCode)
                    null
                } catch (change: ProductCodeChanged) {
                    change.code
                }
            }) { updatedCode ->
                if (updatedCode == null) {
                    finish()
                } else {
                    form.fields.code.text = updatedCode
                    notifyUser("Kode barang diperbarui. Periksa kode sebelum menyimpan kembali.")
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("category", categoryId ?: -1)
        outState.putBoolean("initialized", initialized)
        super.onSaveInstanceState(outState)
    }
}
