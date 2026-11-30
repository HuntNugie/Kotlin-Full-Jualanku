package com.example.jualanku.activity.auth

import android.os.Bundle
import com.example.jualanku.R
import com.example.jualanku.activity.InventoryActivity
import com.example.jualanku.databinding.ActivityRegisterBinding
import com.example.jualanku.model.InventoryException
import com.example.jualanku.storage.LocalStorageManager

class RegisterActivity : InventoryActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityRegisterBinding.inflate(layoutInflater)
        show(binding)
        binding.alternate.setOnClickListener {
            if (binding.submit.isEnabled) finish()
        }
        binding.submit.setOnClickListener {
            val registration = try {
                LocalStorageManager.validateRegistration(
                    binding.owner.text.toString(), binding.business.text.toString(), binding.email.text.toString(),
                    binding.password.text.toString(), binding.confirmation.text.toString(),
                )
            } catch (error: InventoryException) {
                notifyUser(error.message.orEmpty())
                return@setOnClickListener
            }
            work(binding.submit, task = {
                storage.register(registration)
            }, loadingText = R.string.loading_register) {
                notifyUser(getString(R.string.register_success))
                replaceTask(LoginActivity::class.java)
            }
        }
    }
}
