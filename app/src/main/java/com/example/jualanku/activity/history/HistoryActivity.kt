package com.example.jualanku.activity.history

import android.os.Bundle
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.adapter.HistoryAdapter
import com.example.jualanku.databinding.ActivityHistoryBinding

class HistoryActivity : PrivateActivity() {
    private lateinit var binding: ActivityHistoryBinding
    private val histories = HistoryAdapter { open(HistoryDetailActivity::class.java, it.id) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistoryBinding.inflate(layoutInflater)
        show(binding)
        navigation(binding.navigation, Tab.HISTORY)
        binding.items.layoutManager = LinearLayoutManager(this)
        binding.items.adapter = histories
    }

    override fun refresh() {
        work(task = { storage.histories(userId) }) {
            binding.empty.isVisible = it.isEmpty()
            histories.submit(it)
        }
    }
}
