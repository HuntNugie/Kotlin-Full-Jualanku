package com.example.jualanku.activity.history

import android.os.Bundle
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.adapter.MovementAdapter
import com.example.jualanku.model.MovementType
import com.example.jualanku.databinding.ActivityHistoryBinding
import com.example.jualanku.utils.dateText
import com.example.jualanku.utils.dayStart
import com.example.jualanku.utils.shiftDay
import kotlinx.coroutines.Job

class HistoryActivity : PrivateActivity() {
    private lateinit var binding: ActivityHistoryBinding
    private var type: MovementType? = null
    private var firstDay: Long? = null
    private var lastDay: Long? = null
    private var listJob: Job? = null
    private val movements = MovementAdapter(grouped = true) { open(HistoryDetailActivity::class.java, it.id) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistoryBinding.inflate(layoutInflater)
        show(binding)
        navigation(binding.navigation, Tab.HISTORY)
        type = savedInstanceState?.getString("type")?.let(MovementType::valueOf)
        if (savedInstanceState?.containsKey("first_day") == true) {
            firstDay = savedInstanceState.getLong("first_day")
            lastDay = savedInstanceState.getLong("last_day")
        }
        binding.items.layoutManager = LinearLayoutManager(this)
        binding.items.adapter = movements
        binding.all.setOnClickListener { selectType(null) }
        binding.inbound.setOnClickListener { selectType(MovementType.IN) }
        binding.outbound.setOnClickListener { selectType(MovementType.OUT) }
        binding.period.setOnClickListener { selectPeriod() }
    }

    override fun refresh() {
        if (userId <= 0) return
        chipSelection(binding.all, type == null)
        chipSelection(binding.inbound, type == MovementType.IN)
        chipSelection(binding.outbound, type == MovementType.OUT)
        val from = firstDay
        val end = lastDay
        val selectedType = type
        binding.period.text = when {
            from == null || end == null -> "Semua tanggal"
            from == end -> dateText(from)
            else -> "${dateText(from)} – ${dateText(end)}"
        }
        listJob?.cancel()
        listJob = work(task = { storage.movements(userId, selectedType, from, end?.let { shiftDay(it, 1) }) }) {
            binding.empty.isVisible = it.isEmpty()
            movements.submit(it)
        }
    }

    private fun selectType(selected: MovementType?) {
        type = selected
        refresh()
    }

    private fun selectPeriod() {
        choose("Periode", listOf("Semua tanggal", "Pilih tanggal", "Pilih rentang tanggal")) { index ->
            when (index) {
                0 -> applyPeriod(null, null)
                1 -> pickDate(firstDay ?: System.currentTimeMillis()) { applyPeriod(it, it) }
                2 -> pickDate(firstDay ?: System.currentTimeMillis()) { start ->
                    pickDate(lastDay ?: start) { end ->
                        if (dayStart(end) < dayStart(start)) notifyUser("Tanggal akhir harus sama atau setelah tanggal awal.")
                        else applyPeriod(start, end)
                    }
                }
            }
        }
    }

    private fun applyPeriod(start: Long?, end: Long?) {
        firstDay = start?.let(::dayStart)
        lastDay = end?.let(::dayStart)
        refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("type", type?.name)
        firstDay?.let { outState.putLong("first_day", it) }
        lastDay?.let { outState.putLong("last_day", it) }
        super.onSaveInstanceState(outState)
    }
}
