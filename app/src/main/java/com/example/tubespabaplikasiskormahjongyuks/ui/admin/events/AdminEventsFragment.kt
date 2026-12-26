package com.example.tubespabaplikasiskormahjongyuks.ui.admin.events

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.databinding.DialogEventFormBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentAdminEventsBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.common.EventDateFormatter
import com.example.tubespabaplikasiskormahjongyuks.ui.common.ImageLoaderHelper
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import kotlinx.coroutines.launch

class AdminEventsFragment : Fragment() {

    private var _binding: FragmentAdminEventsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by activityViewModels()

    private lateinit var eventAdapter: EventAdapter
    private var activeFormDialog: BottomSheetDialog? = null
    private var activeFormBinding: DialogEventFormBinding? = null

    private val bannerPicker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                requireContext().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.updateEventForm { it.copy(bannerUri = uri.toString(), removeBanner = false) }
            refreshDialogBanner(uri.toString())
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdminEventsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        eventAdapter = EventAdapter(
            onEdit = { ev -> viewModel.openEditEventForm(ev) },
            onDelete = { ev -> showDeleteDialog(ev) },
            onOpenPlayers = { ev -> viewModel.openEventPlayers(ev.id) },
            onOpenScoring = { ev -> viewModel.openEventScoring(ev.id) },
        )
        binding.rvEvents.layoutManager = LinearLayoutManager(requireContext())
        binding.rvEvents.adapter = eventAdapter

        binding.btnCreateEvent.setOnClickListener {
            viewModel.openCreateEventForm()
        }

        binding.etSearchEvent.doAfterTextChanged { text ->
            val q = text?.toString().orEmpty()
            if (viewModel.uiState.value.eventSearchQuery != q) {
                viewModel.onEventSearchChange(q)
            }
        }

        binding.chipGroupStatus.setOnCheckedStateChangeListener { _, checkedIds ->
            val status = when (checkedIds.firstOrNull()) {
                R.id.chipOngoing -> EventStatus.ONGOING
                R.id.chipUpcoming -> EventStatus.UPCOMING
                R.id.chipFinished -> EventStatus.FINISHED
                else -> null
            }
            viewModel.onEventStatusFilterChange(status)
        }

        binding.stateView.btnRetry.setOnClickListener {
            viewModel.retryDataLoad()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun render(state: AdminUiState) {
        binding.chipAll.text = "Semua (${state.events.size})"
        binding.chipOngoing.text = "Berlangsung (${state.events.count { it.status == EventStatus.ONGOING }})"
        binding.chipUpcoming.text = "Akan Datang (${state.events.count { it.status == EventStatus.UPCOMING }})"
        binding.chipFinished.text = "Selesai (${state.events.count { it.status == EventStatus.FINISHED }})"

        if (state.eventForm.isOpen && activeFormDialog == null) {
            showEventFormSheet()
        } else if (!state.eventForm.isOpen && activeFormDialog != null) {
            activeFormDialog?.dismiss()
            activeFormDialog = null
            activeFormBinding = null
        } else if (state.eventForm.isOpen) {
            syncFormErrors(state)
        }

        when (state.dataMode) {
            UiDataMode.LOADING -> {
                binding.rvEvents.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = true
                binding.stateView.cardError.isVisible = false
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvLoadingTitle.text = "Memuat daftar event dan banner..."
            }
            UiDataMode.ERROR -> {
                binding.rvEvents.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = false
                binding.stateView.cardError.isVisible = true
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvErrorTitle.text = "Daftar Event Tidak Dapat Dimuat"
                binding.stateView.tvErrorDesc.text = "Permintaan daftar event gagal diproses. Coba muat ulang halaman."
            }
            UiDataMode.NORMAL -> {
                val filtered = state.filteredEvents
                if (filtered.isEmpty()) {
                    binding.rvEvents.isVisible = false
                    binding.stateView.layoutStateRoot.isVisible = true
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = true

                    val hasFilter = state.eventSearchQuery.isNotBlank() || state.eventStatusFilter != null
                    binding.stateView.tvEmptyTitle.text =
                        if (hasFilter) "Tidak Ada Event yang Cocok" else "Daftar Event Masih Kosong"
                    binding.stateView.tvEmptyDesc.text =
                        if (hasFilter) "Tidak ditemukan event dengan kata kunci atau filter status saat ini."
                        else "Tambahkan jadwal pertandingan baru beserta lokasi dan batas minimal/maksimal Fan."
                    binding.stateView.btnEmptyAction.text =
                        if (hasFilter) "Reset Filter" else "Buat Event Baru"
                    binding.stateView.btnEmptyAction.setOnClickListener {
                        if (hasFilter) {
                            binding.etSearchEvent.setText("")
                            binding.chipAll.isChecked = true
                            viewModel.onEventSearchChange("")
                            viewModel.onEventStatusFilterChange(null)
                        } else {
                            viewModel.openCreateEventForm()
                        }
                    }
                } else {
                    binding.stateView.layoutStateRoot.isVisible = false
                    binding.rvEvents.isVisible = true
                    val rows = filtered.map { ev ->
                        val evPlayers = state.allPlayers.filter { it.eventId == ev.id }
                        EventRowUi(
                            event = ev,
                            tableCount = ev.effectiveTableCount(evPlayers),
                            playerCount = evPlayers.size,
                            roundCount = state.allRounds.count { it.eventId == ev.id },
                        )
                    }
                    eventAdapter.submitList(rows)
                }
            }
        }
    }

    private fun showEventFormSheet() {
        val form = viewModel.uiState.value.eventForm
        val dialog = BottomSheetDialog(requireContext())
        val formBinding = DialogEventFormBinding.inflate(layoutInflater)
        dialog.setContentView(formBinding.root)

        formBinding.tvDialogEventTitle.text =
            if (form.editingId == null) "Buat Event Baru" else "Edit Data Event"
        formBinding.btnSaveEvent.text =
            if (form.editingId == null) "Simpan Event" else "Simpan Perubahan"

        formBinding.etEventName.setText(form.title)
        formBinding.etEventDate.setText(form.eventDate)
        formBinding.etStartTime.setText(form.startTime)
        formBinding.etEndTime.setText(form.endTime)
        formBinding.etEventLocation.setText(form.location)
        formBinding.etMinFan.setText(form.minFanText)
        formBinding.etMaxFan.setText(form.maxFanText)
        renderTableStepper(formBinding, form.totalTables)

        val openCalendarClick = View.OnClickListener {
            openEventDatePicker(formBinding)
        }
        formBinding.etEventDate.setOnClickListener(openCalendarClick)
        formBinding.tilEventDate.setOnClickListener(openCalendarClick)
        formBinding.tilEventDate.setEndIconOnClickListener(openCalendarClick)

        val openStartTimeClick = View.OnClickListener {
            openEventTimePicker(formBinding, isStartTime = true)
        }
        formBinding.etStartTime.setOnClickListener(openStartTimeClick)
        formBinding.tilStartTime.setOnClickListener(openStartTimeClick)
        formBinding.tilStartTime.setEndIconOnClickListener(openStartTimeClick)

        val openEndTimeClick = View.OnClickListener {
            openEventTimePicker(formBinding, isStartTime = false)
        }
        formBinding.etEndTime.setOnClickListener(openEndTimeClick)
        formBinding.tilEndTime.setOnClickListener(openEndTimeClick)
        formBinding.tilEndTime.setEndIconOnClickListener(openEndTimeClick)

        formBinding.btnEventTableMinus.setOnClickListener {
            val cur = viewModel.uiState.value.eventForm.totalTables
            if (cur > 1) {
                val next = cur - 1
                viewModel.updateEventForm { it.copy(totalTables = next, tableCountError = null) }
                renderTableStepper(formBinding, next)
            }
        }
        formBinding.btnEventTablePlus.setOnClickListener {
            val cur = viewModel.uiState.value.eventForm.totalTables
            if (cur < 30) {
                val next = cur + 1
                viewModel.updateEventForm { it.copy(totalTables = next, tableCountError = null) }
                renderTableStepper(formBinding, next)
            }
        }

        when (form.status) {
            EventStatus.ONGOING -> formBinding.chipFormOngoing.isChecked = true
            EventStatus.UPCOMING -> formBinding.chipFormUpcoming.isChecked = true
            EventStatus.FINISHED -> formBinding.chipFormFinished.isChecked = true
        }

        activeFormDialog = dialog
        activeFormBinding = formBinding
        refreshDialogBanner(form.bannerUri)

        formBinding.btnPickBanner.setOnClickListener {
            bannerPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        formBinding.btnClearBanner.setOnClickListener {
            viewModel.updateEventForm { it.copy(bannerUri = null, removeBanner = true) }
            refreshDialogBanner(null)
        }
        formBinding.btnCancelEvent.setOnClickListener {
            viewModel.dismissEventForm()
        }
        formBinding.btnSaveEvent.setOnClickListener {
            val selectedStatus = when (formBinding.cgFormStatus.checkedChipId) {
                R.id.chipFormOngoing -> EventStatus.ONGOING
                R.id.chipFormFinished -> EventStatus.FINISHED
                else -> EventStatus.UPCOMING
            }
            viewModel.updateEventForm {
                it.copy(
                    title = formBinding.etEventName.text?.toString().orEmpty(),
                    eventDate = formBinding.etEventDate.text?.toString().orEmpty(),
                    startTime = formBinding.etStartTime.text?.toString().orEmpty(),
                    endTime = formBinding.etEndTime.text?.toString().orEmpty(),
                    location = formBinding.etEventLocation.text?.toString().orEmpty(),
                    minFanText = formBinding.etMinFan.text?.toString().orEmpty(),
                    maxFanText = formBinding.etMaxFan.text?.toString().orEmpty(),
                    status = selectedStatus,
                )
            }
            viewModel.saveEvent()
        }
        dialog.setOnDismissListener {
            activeFormDialog = null
            activeFormBinding = null
            if (viewModel.uiState.value.eventForm.isOpen) {
                viewModel.dismissEventForm()
            }
        }
        dialog.show()
    }

    private fun openEventDatePicker(formBinding: DialogEventFormBinding) {
        if (childFragmentManager.findFragmentByTag(DATE_PICKER_TAG) != null) return

        formBinding.root.clearFocus()
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(formBinding.root.windowToken, 0)

        val currentText = formBinding.etEventDate.text?.toString().orEmpty()
        val initialSelection = EventDateFormatter.parseToUtcMillisOrNull(currentText)
            ?: MaterialDatePicker.todayInUtcMilliseconds()

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Pilih Tanggal Pertandingan")
            .setPositiveButtonText("Pilih Tanggal")
            .setNegativeButtonText("Batal")
            .setInputMode(MaterialDatePicker.INPUT_MODE_CALENDAR)
            .setSelection(initialSelection)
            .build()

        picker.addOnPositiveButtonClickListener { selectedUtcMillis ->
            val standardizedDate = EventDateFormatter.formatUtcMillis(selectedUtcMillis)
            formBinding.etEventDate.setText(standardizedDate)
            formBinding.tilEventDate.error = null
            viewModel.updateEventForm {
                it.copy(
                    eventDate = standardizedDate,
                    dateError = null,
                )
            }
        }

        picker.show(childFragmentManager, DATE_PICKER_TAG)
    }

    private fun openEventTimePicker(formBinding: DialogEventFormBinding, isStartTime: Boolean) {
        val tag = if (isStartTime) START_TIME_PICKER_TAG else END_TIME_PICKER_TAG
        if (childFragmentManager.findFragmentByTag(tag) != null) return

        formBinding.root.clearFocus()
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(formBinding.root.windowToken, 0)

        val currentRaw = if (isStartTime) {
            formBinding.etStartTime.text?.toString().orEmpty()
        } else {
            formBinding.etEndTime.text?.toString().orEmpty()
        }
        val (initHour, initMinute) = EventDateFormatter.parseHourMinuteOrDefault(
            raw = currentRaw,
            defaultHour = if (isStartTime) 13 else 16,
            defaultMinute = 0,
        )

        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setInputMode(MaterialTimePicker.INPUT_MODE_CLOCK)
            .setHour(initHour)
            .setMinute(initMinute)
            .setTitleText(if (isStartTime) "Pilih Jam Mulai (24 Jam)" else "Pilih Jam Selesai (24 Jam)")
            .setPositiveButtonText("Pilih Jam")
            .setNegativeButtonText("Batal")
            .build()

        picker.addOnPositiveButtonClickListener {
            val formatted = EventDateFormatter.formatTime24h(picker.hour, picker.minute)
            val newStart = if (isStartTime) formatted else formBinding.etStartTime.text?.toString().orEmpty()
            val newEnd = if (isStartTime) formBinding.etEndTime.text?.toString().orEmpty() else formatted

            if (isStartTime) {
                formBinding.etStartTime.setText(formatted)
            } else {
                formBinding.etEndTime.setText(formatted)
            }

            val instantTimeErr = if (
                newStart.isNotBlank() &&
                newEnd.isNotBlank() &&
                !EventDateFormatter.isValidTimeRange(newStart, newEnd)
            ) {
                "Jam selesai tidak boleh lebih awal atau sama dengan jam mulai"
            } else {
                null
            }

            formBinding.tvTimeError.text = instantTimeErr
            formBinding.tvTimeError.isVisible = instantTimeErr != null

            viewModel.updateEventForm {
                it.copy(
                    startTime = newStart,
                    endTime = newEnd,
                    timeError = instantTimeErr,
                )
            }
        }

        picker.show(childFragmentManager, tag)
    }

    private fun renderTableStepper(formBinding: DialogEventFormBinding, tableCount: Int) {
        formBinding.tvEventTableCount.text = "$tableCount Meja"
        formBinding.tvTableCapacityHint.text =
            "Kapasitas ${tableCount * 4} kursi pemain (4 mata angin/meja)"
    }

    private fun refreshDialogBanner(uriString: String?) {
        val fb = activeFormBinding ?: return
        val hasImage = ImageLoaderHelper.loadUriInto(fb.ivBannerPreview, uriString)
        fb.ivBannerPreview.isVisible = hasImage
        fb.tvBannerEmptyHint.isVisible = !hasImage
        fb.btnClearBanner.isVisible = hasImage
        fb.btnPickBanner.text = if (hasImage) "Ganti Gambar" else "Pilih Gambar Banner"
    }

    private fun syncFormErrors(state: AdminUiState) {
        val fb = activeFormBinding ?: return
        val form = state.eventForm
        fb.tilEventName.error = form.titleError
        fb.tilEventDate.error = form.dateError
        fb.tvTimeError.text = form.timeError
        fb.tvTimeError.isVisible = form.timeError != null
        fb.tvTableCountError.text = form.tableCountError
        fb.tvTableCountError.isVisible = form.tableCountError != null
        fb.tilEventLocation.error = form.locationError
        fb.tvFanError.text = form.fanError
        fb.tvFanError.isVisible = form.fanError != null
        renderTableStepper(fb, form.totalTables)
    }

    private fun showDeleteDialog(event: MahjongEvent) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hapus Event?")
            .setMessage("Menghapus \"${event.title}\" juga akan menghapus seluruh pembagian meja dan riwayat skor pada event tersebut.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus Event") { _, _ ->
                viewModel.requestDeleteEvent(event)
                viewModel.confirmDeleteEvent()
            }
            .show()
    }

    override fun onDestroyView() {
        activeFormDialog?.setOnDismissListener(null)
        activeFormDialog?.dismiss()
        activeFormDialog = null
        activeFormBinding = null
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val DATE_PICKER_TAG = "event_date_picker"
        private const val START_TIME_PICKER_TAG = "event_start_time_picker"
        private const val END_TIME_PICKER_TAG = "event_end_time_picker"
    }
}
