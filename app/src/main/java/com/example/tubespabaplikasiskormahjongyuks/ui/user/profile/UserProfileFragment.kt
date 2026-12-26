package com.example.tubespabaplikasiskormahjongyuks.ui.user.profile

import android.content.Intent
import android.graphics.Typeface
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
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentUserProfileBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.common.ImageLoaderHelper
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserMainActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class UserProfileFragment : Fragment() {

    private var _binding: FragmentUserProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: UserViewModel by activityViewModels()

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
            val name = binding.etMemberName.text?.toString().orEmpty()
            viewModel.updateUserProfile(name, currentAvatarUri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentUserProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        populateHkosTable()

        binding.btnUserPickAvatar.setOnClickListener {
            avatarPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnUserRemoveAvatar.setOnClickListener {
            currentAvatarUri = null
            val name = binding.etMemberName.text?.toString().orEmpty()
            viewModel.updateUserProfile(name, null)
        }

        binding.btnSaveMemberProfile.setOnClickListener {
            val clean = binding.etMemberName.text?.toString().orEmpty().trim()
            if (clean.length < 3) {
                binding.tilMemberName.error = "Nama tampilan minimal 3 karakter"
            } else {
                binding.tilMemberName.error = null
                viewModel.updateUserProfile(clean, currentAvatarUri)
            }
        }

        binding.btnGuestRegisterNow.setOnClickListener {
            (activity as? UserMainActivity)?.openRegisterFromGuest()
        }

        binding.btnGuestGoLogin.setOnClickListener {
            (activity as? UserMainActivity)?.returnToLogin()
        }

        binding.cgUserDataMode.setOnCheckedStateChangeListener { _, checkedIds ->
            val mode = when (checkedIds.firstOrNull()) {
                R.id.chipUserModeLoading -> UiDataMode.LOADING
                R.id.chipUserModeError -> UiDataMode.ERROR
                else -> UiDataMode.NORMAL
            }
            if (viewModel.uiState.value.dataMode != mode) {
                viewModel.setDataMode(mode)
            }
        }

        binding.btnUserLogout.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar dari Akun?")
                .setMessage("Sesi Anda akan ditutup dan kembali ke halaman Login utama.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar") { _, _ ->
                    (activity as? UserMainActivity)?.returnToLogin()
                }
                .show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun render(state: UserUiState) {
        val isGuest = state.isGuest
        binding.cardMemberAccount.isVisible = !isGuest
        binding.btnUserLogout.isVisible = !isGuest
        binding.cardGuestStatus.isVisible = isGuest

        if (isGuest) {
            binding.tvUserProfileHeading.text = "Status Pengunjung"
            binding.tvUserProfileSubheading.text =
                "Anda sedang menjelajah dalam mode tamu (akses baca)."
        } else {
            binding.tvUserProfileHeading.text = "Profil Pemain"
            binding.tvUserProfileSubheading.text =
                "Kelola identitas akun dan foto profil member Mahjongyuks."

            val user = state.currentUser
            val name = user?.name ?: "Pemain Mahjongyuks"
            if (!nameInitialized) {
                binding.etMemberName.setText(name)
                nameInitialized = true
            }
            currentAvatarUri = user?.avatarUri
            binding.tvMemberEmail.text = user?.email ?: "-"
            binding.tvUserInitial.text = name.firstOrNull()?.uppercase() ?: "P"

            val hasAvatar = ImageLoaderHelper.loadUriInto(
                binding.ivUserAvatar,
                currentAvatarUri,
                binding.tvUserInitial,
            )
            binding.ivUserAvatar.isVisible = hasAvatar
            binding.tvUserInitial.isVisible = !hasAvatar
            binding.btnUserRemoveAvatar.isVisible = hasAvatar
            binding.btnUserPickAvatar.text =
                if (hasAvatar) "Ganti Foto Profil" else "Unggah Foto Profil"
        }

        val modeChip = when (state.dataMode) {
            UiDataMode.NORMAL -> R.id.chipUserModeNormal
            UiDataMode.LOADING -> R.id.chipUserModeLoading
            UiDataMode.ERROR -> R.id.chipUserModeError
        }
        if (binding.cgUserDataMode.checkedChipId != modeChip) {
            binding.cgUserDataMode.check(modeChip)
        }
    }

    private fun populateHkosTable() {
        val container = binding.containerUserHkosRows
        container.removeAllViews()
        val ctx = requireContext()
        val padH = (16 * resources.displayMetrics.density).toInt()
        val padV = (9 * resources.displayMetrics.density).toInt()

        HkosCalculator.referenceRows.forEach { (fanLabel, discardPts, zimoPts) ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(padH, padV, padH, padV)
            }
            row.addView(makeCell(fanLabel, 1.1f, R.color.ink_dark, false))
            row.addView(makeCell("$discardPts poin", 1.0f, R.color.ink_dark, true))
            row.addView(makeCell("$zimoPts (+${zimoPts * 3})", 1.2f, R.color.jade_deep, true))
            container.addView(row)
        }
    }

    private fun makeCell(textValue: String, weight: Float, colorRes: Int, bold: Boolean): TextView =
        TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight)
            text = textValue
            textSize = 13f
            fontFeatureSettings = "tnum"
            setTextColor(ContextCompat.getColor(requireContext(), colorRes))
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
