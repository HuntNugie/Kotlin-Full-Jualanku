package com.example.jualanku.activity.profile

import android.os.Bundle
import com.example.jualanku.R
import com.example.jualanku.activity.PrivateActivity
import com.example.jualanku.activity.auth.LoginActivity
import com.example.jualanku.databinding.ActivityProfileBinding
import com.example.jualanku.utils.ProfilePhotos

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
        val photos = ProfilePhotos(applicationContext)
        work(task = { storage.profile(userId)?.let { it to photos.load(it.photoFile) } }) { result ->
            val (profile, avatar) = result ?: return@work
            binding.avatar.showProfilePhoto(avatar)
            binding.business.text = profile.business
            binding.businessType.text = profile.type.ifBlank { "—" }
            binding.owner.text = profile.owner
            binding.email.text = profile.email
        }
    }
}
