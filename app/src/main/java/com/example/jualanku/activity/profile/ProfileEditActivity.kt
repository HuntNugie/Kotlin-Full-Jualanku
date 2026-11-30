package com.example.jualanku.activity.profile

import android.os.Bundle
import com.example.jualanku.R
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.utils.ProfilePhotos
import com.example.jualanku.databinding.ActivityProfileEditBinding

class ProfileEditActivity : PrivateActivity() {
    private lateinit var binding: ActivityProfileEditBinding
    private lateinit var photoEditor: ProfilePhotoEditor
    private var initialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileEditBinding.inflate(layoutInflater)
        show(binding)
        photoEditor = ProfilePhotoEditor(this, binding.photoEditor, savedInstanceState) {
            notifyUser(getString(R.string.foto_tidak_dapat_dibaca))
        }
        val photos = ProfilePhotos(applicationContext)
        initialized = savedInstanceState?.getBoolean("initialized") ?: false
        binding.back.setOnClickListener { finish() }
        binding.submit.isEnabled = false
        binding.submit.setOnClickListener {
            val owner = binding.owner.text.toString()
            val business = binding.business.text.toString()
            val type = binding.businessType.text.toString()
            val email = binding.email.text.toString()
            val changed = photoEditor.changed
            val selected = photoEditor.selection
            val account = userId
            work(binding.submit, {
                val previousPhoto = photos.saveSelection(selected) { file ->
                    storage.saveProfile(account, owner, business, type, email, changed, file)
                }
                photos.delete(previousPhoto)
            }) { finish() }
        }
    }

    override fun refresh() {
        if (initialized) {
            enableWhenIdle(binding.submit)
            return
        }
        work(task = { storage.profile(userId) }) { profile ->
            if (profile == null) return@work
            binding.owner.setText(profile.owner)
            binding.business.setText(profile.business)
            binding.businessType.setText(profile.type)
            binding.email.setText(profile.email)
            photoEditor.showSavedPhoto(profile.photoFile)
            initialized = true
            enableWhenIdle(binding.submit)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        photoEditor.saveState(outState)
        outState.putBoolean("initialized", initialized)
        super.onSaveInstanceState(outState)
    }
}
