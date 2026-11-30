package com.example.jualanku.activity.profile

import android.os.Bundle
import com.example.jualanku.R
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.activity.auth.LoginActivity
import com.example.jualanku.databinding.ActivityProfileBinding

class ProfileActivity : PrivateActivity() {
    private lateinit var binding: ActivityProfileBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        show(binding)
        navigation(binding.navigation, Tab.PROFILE)
        binding.edit.setOnClickListener { open(ProfileEditActivity::class.java) }
        binding.logout.setOnClickListener {
            confirm("Keluar dari akun?", "Anda dapat masuk kembali dengan akun yang sama.", "Keluar") {
                work(binding.logout, { session.logout() }, R.string.loading_logout) {
                    replaceTask(LoginActivity::class.java)
                }
            }
        }
    }

    override fun refresh() {
        work(task = { storage.profile(userId) }) { profile ->
            if (profile == null) return@work
            binding.business.text = profile.businessName
            binding.businessType.text = profile.businessType.ifBlank { "—" }
            binding.owner.text = profile.name
            binding.email.text = profile.email
        }
    }
}
