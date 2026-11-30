package com.example.jualanku.activity.profile

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.jualanku.R
import com.example.jualanku.activity.InventoryActivity
import com.example.jualanku.databinding.ViewProfilePhotoEditorBinding
import com.example.jualanku.utils.ProfilePhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class ProfilePhotoEditor(
    activity: InventoryActivity,
    private val binding: ViewProfilePhotoEditorBinding,
    state: Bundle?,
    private val onUnreadable: () -> Unit,
) {
    private val scope = activity.lifecycleScope
    private val photos = ProfilePhotos(activity.applicationContext)
    private var currentFile: String? = state?.getString("photo_current")
    private var preview: Job? = null
    private var previewGeneration = 0
    var selection: Uri? = state?.getString("photo_selection")?.let(Uri::parse)
        private set
    var changed: Boolean = state?.getBoolean("photo_changed") ?: false
        private set

    private val picker = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selection = uri
            changed = true
            render()
        }
    }

    init {
        binding.choosePhoto.setOnClickListener { picker.launch(arrayOf("image/*")) }
        binding.removePhoto.setOnClickListener {
            selection = null
            changed = true
            render()
        }
        render()
    }

    fun showSavedPhoto(file: String?) {
        currentFile = file
        if (!changed) render()
    }

    fun saveState(state: Bundle) {
        state.putString("photo_current", currentFile)
        state.putString("photo_selection", selection?.toString())
        state.putBoolean("photo_changed", changed)
    }

    private fun render() {
        val uri = selection
        val file = currentFile.takeUnless { changed }
        val generation = ++previewGeneration
        preview?.cancel()
        binding.photoProgress.isVisible = false
        binding.removePhoto.isVisible = uri != null || file != null
        binding.choosePhoto.setText(if (binding.removePhoto.isVisible) R.string.ganti_foto else R.string.pilih_foto)
        if (uri == null && file == null) {
            binding.avatar.showProfilePhoto(null)
            return
        }
        preview = scope.launch {
            val showProgress = Runnable {
                if (generation == previewGeneration) binding.photoProgress.isVisible = true
            }
            binding.avatar.postOnAnimation(showProgress)
            try {
                val image = withContext(Dispatchers.IO) {
                    if (uri != null) photos.preview(uri) else photos.load(file)
                }
                binding.avatar.showProfilePhoto(image)
                if (uri != null && image == null) onUnreadable()
            } finally {
                binding.avatar.removeCallbacks(showProgress)
                if (generation == previewGeneration) binding.photoProgress.isVisible = false
            }
        }
    }
}

internal fun ImageView.showProfilePhoto(photo: Bitmap?) {
    if (photo == null) {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setImageResource(R.drawable.ic_profile_avatar)
    } else {
        scaleType = ImageView.ScaleType.CENTER_CROP
        setImageBitmap(photo)
    }
}
