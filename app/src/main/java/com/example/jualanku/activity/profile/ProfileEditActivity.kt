package com.example.jualanku.activity.profile

import android.os.Bundle
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.databinding.ActivityProfileEditBinding

class ProfileEditActivity : PrivateActivity() {
    private lateinit var binding: ActivityProfileEditBinding
    private var initialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileEditBinding.inflate(layoutInflater)
        show(binding)
        initialized = savedInstanceState?.getBoolean("initialized") ?: false
        binding.back.setOnClickListener { finish() }
        binding.submit.isEnabled = false
        binding.submit.setOnClickListener {
            val owner = binding.owner.text.toString()
            val business = binding.business.text.toString()
            val type = binding.businessType.text.toString()
            val email = binding.email.text.toString()
            val account = userId
            work(binding.submit, { storage.saveProfile(account, owner, business, type, email) }) { finish() }
        }
    }

    override fun refresh() {
        if (initialized) {
            enableWhenIdle(binding.submit)
            return
        }
        work(task = { storage.profile(userId) }) { profile ->
            if (profile == null) return@work
            binding.owner.setText(profile.name)
            binding.business.setText(profile.businessName)
            binding.businessType.setText(profile.businessType)
            binding.email.setText(profile.email)
            initialized = true
            enableWhenIdle(binding.submit)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("initialized", initialized)
        super.onSaveInstanceState(outState)
    }
}
