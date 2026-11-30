package com.example.jualanku.activity.auth

import android.os.Bundle
import com.example.jualanku.R
import com.example.jualanku.activity.DashboardActivity
import com.example.jualanku.activity.InventoryActivity
import com.example.jualanku.databinding.ActivityLoginBinding

class LoginActivity : InventoryActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityLoginBinding.inflate(layoutInflater)
        show(binding)
        binding.alternate.setOnClickListener {
            if (binding.submit.isEnabled) open(RegisterActivity::class.java)
        }
        binding.submit.setOnClickListener {
            val email = binding.email.text.toString()
            val password = binding.password.text.toString()
            val started = System.nanoTime()
            work(binding.submit, task = {
                val active = storage.login(email, password) { stage, elapsed -> AuthTiming.log(this, stage, elapsed) }
                val commitStart = System.nanoTime()
                session.login(active)
                AuthTiming.log(this, "session_commit", System.nanoTime() - commitStart)
            }, loadingText = R.string.loading_login) {
                AuthTiming.log(this, "dashboard_requested", System.nanoTime() - started)
                replaceTask(DashboardActivity::class.java) { putExtra(AuthTiming.LOGIN_STARTED, started) }
            }
        }
    }
}
