package com.example.jualanku.activity.history

import android.content.Intent
import android.os.Bundle
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.databinding.ActivityHistoryDetailBinding
import com.example.jualanku.utils.dateText
import com.example.jualanku.utils.quantity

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
        work(task = { storage.movement(userId, id) }) { movement ->
            if (movement == null) {
                missing("Riwayat tidak ditemukan.")
                return@work
            }
            binding.subtitle.text = dateText(movement.date, "d MMMM yyyy · HH.mm")
            binding.type.text = movement.type.label
            binding.name.text = movement.name
            binding.quantity.text = "${movement.type.sign}${quantity(movement.quantity)} ${movement.unit}"
            binding.before.text = "${quantity(movement.before)} ${movement.unit}"
            binding.after.text = "${quantity(movement.after)} ${movement.unit}"
            (binding.reason.parent as android.view.View).visibility =
                if (movement.reason.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
            binding.reason.text = movement.reason
            binding.notes.text = movement.notes.ifBlank { "—" }
        }
    }
}
