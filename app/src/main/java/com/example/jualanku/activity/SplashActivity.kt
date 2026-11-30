package com.example.jualanku.activity

import android.os.Bundle
import com.example.jualanku.activity.auth.LoginActivity
import com.example.jualanku.databinding.ActivitySplashBinding

class SplashActivity : InventoryActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        show(ActivitySplashBinding.inflate(layoutInflater))
        work(task = {
            val id = session.activeUserId()
            storage.initialize()
            val valid = id != null && storage.hasAccount(id)
            if (id != null && !valid) session.logout()
            valid
        }) { valid ->
            replaceTask(if (valid) DashboardActivity::class.java else LoginActivity::class.java)
        }
    }
}
