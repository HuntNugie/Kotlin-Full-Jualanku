package com.example.jualanku.activity.product

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.viewbinding.ViewBinding
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.model.ProductCodeChanged
import com.example.jualanku.databinding.ActivityProductCreateBinding
import com.example.jualanku.databinding.ActivityProductEditBinding
import com.example.jualanku.databinding.FormProductBinding
import com.example.jualanku.utils.parsePrice
import com.example.jualanku.utils.parseQuantity
import com.example.jualanku.utils.quantity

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
    private var initialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        form = createForm()
        show(form.layout)
        initialized = savedInstanceState?.getBoolean("initialized") ?: false
        form.back.setOnClickListener { finish() }
        form.submit.isEnabled = false
        form.submit.setOnClickListener { save() }
    }

    override fun refresh() {
        val id = recordId()
        if (editing && id == null) return missing("Barang tidak ditemukan.")
        val account = userId
        work(task = {
            val product = id?.let { storage.product(account, it) }
            val code = if (editing) product?.code else storage.nextProductCode(account)
            product to code
        }) { (product, code) ->
            if (editing && product == null) {
                missing("Barang tidak ditemukan.")
                return@work
            }
            with(form.fields) {
                this.code.text = code
                if (!initialized) {
                    if (product == null) {
                        stock.setText("0")
                    } else {
                        name.setText(product.name)
                        category.setText(product.category)
                        purchasePrice.setText(product.purchasePrice.toString())
                        sellingPrice.setText(product.sellingPrice.toString())
                        stock.setText(quantity(product.stock))
                        unit.setText(product.unit)
                        description.setText(product.description)
                    }
                    initialized = true
                }
            }
            enableWhenIdle(form.submit)
        }
    }

    private fun save() {
        val id = if (editing) recordId() ?: return missing("Barang tidak ditemukan.") else null
        val account = userId
        with(form.fields) {
            val name = name.text.toString()
            val category = category.text.toString()
            val purchase = purchasePrice.text.toString()
            val selling = sellingPrice.text.toString()
            val stock = stock.text.toString()
            val unit = unit.text.toString()
            val description = description.text.toString()
            val expectedCode = code.text.toString().takeUnless { editing }
            work(form.submit, {
                try {
                    storage.saveProduct(account, id, name, category, parsePrice(purchase), parsePrice(selling),
                        parseQuantity(stock), unit, description, expectedCode)
                    null
                } catch (change: ProductCodeChanged) {
                    change.code
                }
            }) { updatedCode ->
                if (updatedCode == null) finish()
                else {
                    code.text = updatedCode
                    notifyUser("Kode barang diperbarui. Periksa kode sebelum menyimpan kembali.")
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("initialized", initialized)
        super.onSaveInstanceState(outState)
    }
}
