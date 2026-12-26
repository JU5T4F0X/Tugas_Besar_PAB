package com.example.tubespabaplikasiskormahjongyuks.ui.admin.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.HkosCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentAdminProfileBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminMainActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.common.ImageLoaderHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class AdminProfileFragment : Fragment() {

    private var _binding: FragmentAdminProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by activityViewModels()

    private var currentAvatarUri: String? = null
    private var nameInitialized = false

    private val avatarPicker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                requireContext().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            currentAvatarUri = uri.toString()
            val name = binding.etAdminDisplayName.text?.toString().orEmpty()
            viewModel.updateAdminProfile(name, currentAvatarUri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdminProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        populateHkosReferenceTable()

        binding.btnPickAvatar.setOnClickListener {
            avatarPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnRemoveAvatar.setOnClickListener {
            currentAvatarUri = null
            val name = binding.etAdminDisplayName.text?.toString().orEmpty()
            viewModel.updateAdminProfile(name, null)
        }

        binding.btnSaveProfile.setOnClickListener {
            val name = binding.etAdminDisplayName.text?.toString().orEmpty().trim()
            if (name.length < 2) {
                binding.tilAdminDisplayName.error = "Nama tampilan minimal 2 karakter"
            } else {
                binding.tilAdminDisplayName.error = null
                viewModel.updateAdminProfile(name, currentAvatarUri)
            }
        }

        binding.cgDataMode.setOnCheckedStateChangeListener { _, checkedIds ->
            val mode = when (checkedIds.firstOrNull()) {
                R.id.chipModeLoading -> UiDataMode.LOADING
                R.id.chipModeError -> UiDataMode.ERROR
                else -> UiDataMode.NORMAL
            }
            if (viewModel.uiState.value.dataMode != mode) {
                viewModel.setDataMode(mode)
            }
        }

        binding.btnLogoutProfile.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar dari Akun Admin?")
                .setMessage("Sesi lokal saat ini akan ditutup dan kembali ke halaman Login utama.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar") { _, _ ->
                    (activity as? AdminMainActivity)?.performAdminLogout()
                }
                .show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun render(state: AdminUiState) {
        val user = state.currentUser
        val name = user?.name ?: "Panitia Mahjongyuks"
        if (!nameInitialized) {
            binding.etAdminDisplayName.setText(name)
            nameInitialized = true
        }
        currentAvatarUri = user?.avatarUri

        binding.tvProfileRole.text = user?.role?.label ?: "Admin Panitia"
        binding.tvProfileEmail.text = user?.email ?: "admin@mahjongyuks.id"
        binding.tvAvatarInitial.text = name.firstOrNull()?.uppercase() ?: "A"

        val loaded = ImageLoaderHelper.loadUriInto(
            binding.ivProfileAvatar,
            currentAvatarUri,
            binding.tvAvatarInitial,
        )
        binding.ivProfileAvatar.isVisible = loaded
        binding.tvAvatarInitial.isVisible = !loaded
        binding.btnRemoveAvatar.isVisible = loaded
        binding.btnPickAvatar.text = if (loaded) "Ganti Foto Profil" else "Unggah Foto Profil"

        val modeChipId = when (state.dataMode) {
            UiDataMode.NORMAL -> R.id.chipModeNormal
            UiDataMode.LOADING -> R.id.chipModeLoading
            UiDataMode.ERROR -> R.id.chipModeError
        }
        if (binding.cgDataMode.checkedChipId != modeChipId) {
            binding.cgDataMode.check(modeChipId)
        }
    }

    private fun populateHkosReferenceTable() {
        val container = binding.containerHkosRows
        container.removeAllViews()
        val ctx = requireContext()
        val padH = (16 * resources.displayMetrics.density).toInt()
        val padV = (9 * resources.displayMetrics.density).toInt()

        HkosCalculator.referenceRows.forEach { (fanLabel, discardPts, zimoPts) ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(padH, padV, padH, padV)
            }
            row.addView(makeTableCell(fanLabel, 1.1f, R.color.ink_dark, bold = false))
            row.addView(makeTableCell("$discardPts poin", 1.0f, R.color.ink_dark, bold = true))
            row.addView(makeTableCell("$zimoPts (+${zimoPts * 3})", 1.2f, R.color.jade_deep, bold = true))
            container.addView(row)
        }
    }

    private fun makeTableCell(textValue: String, weight: Float, colorRes: Int, bold: Boolean): TextView =
        TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight)
            text = textValue
            textSize = 13f
            fontFeatureSettings = "tnum"
            setTextColor(ContextCompat.getColor(requireContext(), colorRes))
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
