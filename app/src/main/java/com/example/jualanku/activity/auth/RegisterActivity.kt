package com.example.jualanku.activity.auth

import android.os.Bundle
import com.example.jualanku.R
import com.example.jualanku.activity.InventoryActivity
import com.example.jualanku.activity.profile.ProfilePhotoEditor
import com.example.jualanku.utils.ProfilePhotos
import com.example.jualanku.databinding.ActivityRegisterBinding
import com.example.jualanku.model.InventoryException
import com.example.jualanku.storage.LocalStorageManager

class RegisterActivity : InventoryActivity() {
    private lateinit var photoEditor: ProfilePhotoEditor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityRegisterBinding.inflate(layoutInflater)
        show(binding)
        photoEditor = ProfilePhotoEditor(this, binding.photoEditor, savedInstanceState) {
            notifyUser(getString(R.string.foto_tidak_dapat_dibaca))
        }
        val photos = ProfilePhotos(applicationContext)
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
            val photo = photoEditor.selection
            work(binding.submit, task = {
                storage.register(registration) { save -> photos.saveSelection(photo, save) }
            }, loadingText = R.string.loading_register) {
                notifyUser(getString(R.string.register_success))
                replaceTask(LoginActivity::class.java)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        photoEditor.saveState(outState)
        super.onSaveInstanceState(outState)
    }
}
