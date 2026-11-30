package com.example.jualanku.activity.stock

import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.updateLayoutParams
import androidx.viewbinding.ViewBinding
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.activity.product.ProductDetailActivity
import com.example.jualanku.adapter.bind
import com.example.jualanku.storage.LocalStorageManager
import com.example.jualanku.model.MovementType
import com.example.jualanku.model.Product
import com.example.jualanku.databinding.ActivityStockInBinding
import com.example.jualanku.databinding.ActivityStockOutBinding
import com.example.jualanku.databinding.ItemProductBinding
import com.example.jualanku.utils.dateText
import com.example.jualanku.utils.parseQuantity
import com.example.jualanku.utils.stockText
import java.util.UUID

class StockInActivity : StockActivity(MovementType.IN) {
    override fun createForm(): Form {
        val view = ActivityStockInBinding.inflate(layoutInflater)
        return Form(view, view.product, view.back, view.quantity, null, view.date, view.notes, view.preview, view.submit)
    }
}

class StockOutActivity : StockActivity(MovementType.OUT) {
    override fun createForm(): Form {
        val view = ActivityStockOutBinding.inflate(layoutInflater)
        return Form(view, view.product, view.back, view.quantity, view.reason, view.date, view.notes, view.preview, view.submit)
    }
}

abstract class StockActivity(private val type: MovementType) : PrivateActivity() {
    protected data class Form(
        val layout: ViewBinding, val item: FrameLayout, val back: TextView, val quantity: EditText,
        val reason: TextView?, val date: TextView, val notes: EditText, val preview: TextView, val submit: TextView,
    )
    protected abstract fun createForm(): Form

    private lateinit var form: Form
    private var product: Product? = null
    private var timestamp = System.currentTimeMillis()
    private var reason: String? = null
    private var requestId = UUID.randomUUID().toString()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        form = createForm()
        show(form.layout)
        timestamp = savedInstanceState?.getLong("timestamp") ?: timestamp
        reason = savedInstanceState?.getString("reason")
        requestId = savedInstanceState?.getString("request_id") ?: requestId
        form.reason?.text = reason ?: "Pilih alasan"
        form.date.text = dateText(timestamp)
        form.back.setOnClickListener { finish() }
        form.date.setOnClickListener {
            pickDate(timestamp) {
                timestamp = it
                form.date.text = dateText(it)
            }
        }
        form.reason?.setOnClickListener {
            val reasons = LocalStorageManager.OUT_REASONS
            choose("Alasan barang keluar", reasons, reasons.indexOf(reason)) {
                reason = reasons[it]
                form.reason?.text = reason
            }
        }
        form.quantity.doAfterTextChanged {
            form.quantity.error = null
            updatePreview()
        }
        form.submit.isEnabled = false
        form.submit.setOnClickListener { save() }
    }

    override fun refresh() {
        val id = recordId() ?: return missing("Barang tidak ditemukan.")
        work(task = { storage.product(userId, id) }) { item ->
            if (item == null) {
                missing("Barang tidak ditemukan.")
                return@work
            }
            product = item
            form.item.removeAllViews()
            val row = ItemProductBinding.inflate(layoutInflater, form.item, true)
            row.root.updateLayoutParams<FrameLayout.LayoutParams> { bottomMargin = 0 }
            row.bind(item, "Stok sebelum perubahan")
            enableWhenIdle(form.submit)
            updatePreview()
        }
    }

    private fun updatePreview() {
        val item = product ?: return
        val input = form.quantity.text.toString()
        val after = if (input.isBlank()) item.stock else runCatching {
            LocalStorageManager.stockAfter(item.stock, parseQuantity(input), type)
        }.getOrNull()
        form.preview.text = after?.let { stockText(it, item.fields.unit) } ?: "—"
        if (input.isNotBlank() && after == null) {
            form.quantity.error = if (type == MovementType.OUT &&
                runCatching { parseQuantity(input) > item.stock }.getOrDefault(false)
            ) "Jumlah keluar melebihi stok saat ini." else "Masukkan jumlah yang valid."
        }
    }

    private fun save() {
        val item = product ?: return
        val qty = form.quantity.text.toString()
        val notes = form.notes.text.toString()
        val selectedReason = reason.orEmpty()
        val date = timestamp
        work(form.submit, {
            storage.moveStock(userId, item.id, type, parseQuantity(qty), selectedReason, notes, date, requestId)
        }) {
            startActivity(Intent(this, ProductDetailActivity::class.java)
                .putExtra(RECORD_ID, item.id)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("timestamp", timestamp)
        outState.putString("reason", reason)
        outState.putString("request_id", requestId)
        super.onSaveInstanceState(outState)
    }
}
