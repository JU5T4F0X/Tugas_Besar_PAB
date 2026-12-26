package com.example.tubespabaplikasiskormahjongyuks.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.repository.MahjongRepository
import com.example.tubespabaplikasiskormahjongyuks.data.repository.RemoteMahjongRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminTab(val label: String) {
    HOME("Beranda"),
    EVENTS("Event"),
    PLAYERS("Pemain"),
    SCORING("Skor"),
    PROFILE("Profil"),
}

enum class PlayersSubView(val label: String) {
    TABLES("Meja & Kursi"),
    LEADERBOARD("Leaderboard"),
}

data class EventFormState(
    val isOpen: Boolean = false,
    val editingId: Long? = null,
    val title: String = "",
    val eventDate: String = "",
    val location: String = "",
    val bannerUri: String? = null,
    val removeBanner: Boolean = false,
    val minFanText: String = "3",
    val maxFanText: String = "10",
    val status: EventStatus = EventStatus.UPCOMING,
    val titleError: String? = null,
    val dateError: String? = null,
    val locationError: String? = null,
    val fanError: String? = null,
)

data class PlayerFormState(
    val isOpen: Boolean = false,
    val editingId: Long? = null,
    val playerName: String = "",
    val tableNumber: Int = 1,
    val seatWind: SeatWind = SeatWind.EAST,
    val errorMessage: String? = null,
)

data class ScoreFormState(
    val editingRoundId: Long? = null,
    val tableNumber: Int = 1,
    val windRound: SeatWind = SeatWind.EAST,
    val winType: WinType = WinType.ZIMO,
    val winnerPlayerId: Long? = null,
    val discarderPlayerId: Long? = null,
    val fanCount: Int = 3,
    val errorMessage: String? = null,
)

data class AdminUiState(
    val currentUser: UserProfile? = null,
    val activeTab: AdminTab = AdminTab.HOME,
    val dataMode: UiDataMode = UiDataMode.NORMAL,
    val events: List<MahjongEvent> = emptyList(),
    val allPlayers: List<EventPlayer> = emptyList(),
    val allRounds: List<MatchRoundScore> = emptyList(),
    val selectedEventId: Long? = null,
    val eventSearchQuery: String = "",
    val eventStatusFilter: EventStatus? = null,
    val playersSubView: PlayersSubView = PlayersSubView.TABLES,
    val leaderboardSearchQuery: String = "",
    val eventForm: EventFormState = EventFormState(),
    val playerForm: PlayerFormState = PlayerFormState(),
    val scoreForm: ScoreFormState = ScoreFormState(),
    val pendingDeleteEvent: MahjongEvent? = null,
    val pendingDeletePlayer: EventPlayer? = null,
    val pendingDeleteRound: MatchRoundScore? = null,
    val snackbarMessage: String? = null,
) {
    val selectedEvent: MahjongEvent?
        get() = events.firstOrNull { it.id == selectedEventId }
            ?: events.firstOrNull { it.status == EventStatus.ONGOING }
            ?: events.firstOrNull()

    val filteredEvents: List<MahjongEvent>
        get() {
            val q = eventSearchQuery.trim()
            return events.filter { ev ->
                val matchesStatus = eventStatusFilter == null || ev.status == eventStatusFilter
                val matchesQuery = q.isEmpty() ||
                    ev.title.contains(q, ignoreCase = true) ||
                    ev.location.contains(q, ignoreCase = true)
                matchesStatus && matchesQuery
            }
        }

    val selectedEventPlayers: List<EventPlayer>
        get() {
            val evId = selectedEvent?.id ?: return emptyList()
            return allPlayers.filter { it.eventId == evId }
        }

    val selectedEventRounds: List<MatchRoundScore>
        get() {
            val evId = selectedEvent?.id ?: return emptyList()
            return allRounds.filter { it.eventId == evId }
        }

    val leaderboardPlayers: List<EventPlayer>
        get() {
            val q = leaderboardSearchQuery.trim()
            return selectedEventPlayers
                .sortedWith(compareByDescending<EventPlayer> { it.totalScore }.thenBy { it.playerName })
                .filter { q.isEmpty() || it.playerName.contains(q, ignoreCase = true) }
        }
}

private data class LocalControlsState(
    val activeTab: AdminTab = AdminTab.HOME,
    val dataMode: UiDataMode = UiDataMode.NORMAL,
    val selectedEventId: Long? = null,
    val eventSearchQuery: String = "",
    val eventStatusFilter: EventStatus? = null,
    val playersSubView: PlayersSubView = PlayersSubView.TABLES,
    val leaderboardSearchQuery: String = "",
    val eventForm: EventFormState = EventFormState(),
    val playerForm: PlayerFormState = PlayerFormState(),
    val scoreForm: ScoreFormState = ScoreFormState(),
    val pendingDeleteEvent: MahjongEvent? = null,
    val pendingDeletePlayer: EventPlayer? = null,
    val pendingDeleteRound: MatchRoundScore? = null,
    val snackbarMessage: String? = null,
)

class AdminViewModel(
    private val repository: MahjongRepository = RemoteMahjongRepository,
) : ViewModel() {

    private val controls = MutableStateFlow(LocalControlsState())

    val uiState: StateFlow<AdminUiState> = combine(
        repository.currentUser,
        repository.events,
        repository.players,
        repository.rounds,
        controls,
    ) { user, events, players, rounds, ctrl ->
        val resolvedEvent = events.firstOrNull { it.id == ctrl.selectedEventId }
            ?: events.firstOrNull { it.status == EventStatus.ONGOING }
            ?: events.firstOrNull()

        val tableNumbers = players
            .filter { it.eventId == resolvedEvent?.id }
            .map { it.tableNumber }
            .distinct()
            .sorted()

        val activeTable = if (ctrl.scoreForm.tableNumber in tableNumbers) {
            ctrl.scoreForm.tableNumber
        } else {
            tableNumbers.firstOrNull() ?: 1
        }

        val clampedFan = resolvedEvent?.let { ev ->
            ctrl.scoreForm.fanCount.coerceIn(ev.minFan, ev.maxFan)
        } ?: ctrl.scoreForm.fanCount

        AdminUiState(
            currentUser = user,
            activeTab = ctrl.activeTab,
            dataMode = ctrl.dataMode,
            events = events,
            allPlayers = players,
            allRounds = rounds,
            selectedEventId = resolvedEvent?.id,
            eventSearchQuery = ctrl.eventSearchQuery,
            eventStatusFilter = ctrl.eventStatusFilter,
            playersSubView = ctrl.playersSubView,
            leaderboardSearchQuery = ctrl.leaderboardSearchQuery,
            eventForm = ctrl.eventForm,
            playerForm = ctrl.playerForm,
            scoreForm = ctrl.scoreForm.copy(
                tableNumber = activeTable,
                fanCount = clampedFan,
            ),
            pendingDeleteEvent = ctrl.pendingDeleteEvent,
            pendingDeletePlayer = ctrl.pendingDeletePlayer,
            pendingDeleteRound = ctrl.pendingDeleteRound,
            snackbarMessage = ctrl.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AdminUiState(),
    )

    init {
        fetchFromBackend(showToastOnSuccess = false)
    }

    private fun fetchFromBackend(showToastOnSuccess: Boolean) {
        if (repository.events.value.isEmpty()) {
            controls.update { it.copy(dataMode = UiDataMode.LOADING) }
        }
        viewModelScope.launch {
            val res = repository.refreshAllData()
            res.fold(
                onSuccess = {
                    controls.update { it.copy(dataMode = UiDataMode.NORMAL) }
                    if (showToastOnSuccess) {
                        postSnackbar("Data berhasil disinkronkan dari MySQL.")
                    }
                },
                onFailure = { err ->
                    controls.update { it.copy(dataMode = UiDataMode.ERROR) }
                    postSnackbar(err.message ?: "Gagal memuat data dari server.")
                },
            )
        }
    }

    fun selectTab(tab: AdminTab) {
        controls.update { it.copy(activeTab = tab) }
    }

    fun selectEvent(eventId: Long) {
        val event = repository.events.value.firstOrNull { it.id == eventId }
        val firstTable = repository.players.value
            .filter { it.eventId == eventId }
            .minOfOrNull { it.tableNumber } ?: 1

        controls.update { state ->
            state.copy(
                selectedEventId = eventId,
                scoreForm = ScoreFormState(
                    tableNumber = firstTable,
                    fanCount = event?.minFan ?: 3,
                ),
            )
        }
    }

    fun openEventPlayers(eventId: Long, subView: PlayersSubView = PlayersSubView.TABLES) {
        selectEvent(eventId)
        controls.update { it.copy(activeTab = AdminTab.PLAYERS, playersSubView = subView) }
    }

    fun openEventScoring(eventId: Long, tableNumber: Int? = null) {
        selectEvent(eventId)
        controls.update { state ->
            state.copy(
                activeTab = AdminTab.SCORING,
                scoreForm = if (tableNumber != null) {
                    state.scoreForm.copy(tableNumber = tableNumber, errorMessage = null)
                } else {
                    state.scoreForm
                },
            )
        }
    }

    fun setDataMode(mode: UiDataMode) {
        controls.update { it.copy(dataMode = mode) }
    }

    fun retryDataLoad() {
        fetchFromBackend(showToastOnSuccess = true)
    }

    fun consumeSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    private fun postSnackbar(message: String) {
        controls.update { it.copy(snackbarMessage = message) }
    }

    // --- Event Search & CRUD (FR-05, FR-10, FR-11) ---

    fun onEventSearchChange(query: String) {
        controls.update { it.copy(eventSearchQuery = query) }
    }

    fun onEventStatusFilterChange(status: EventStatus?) {
        controls.update { it.copy(eventStatusFilter = status) }
    }

    fun openCreateEventForm(switchToEventsTab: Boolean = false) {
        controls.update { state ->
            state.copy(
                activeTab = if (switchToEventsTab) AdminTab.EVENTS else state.activeTab,
                eventForm = EventFormState(isOpen = true),
            )
        }
    }

    fun openEditEventForm(event: MahjongEvent) {
        controls.update { state ->
            state.copy(
                eventForm = EventFormState(
                    isOpen = true,
                    editingId = event.id,
                    title = event.title,
                    eventDate = event.eventDate,
                    location = event.location,
                    bannerUri = event.bannerUri,
                    removeBanner = false,
                    minFanText = event.minFan.toString(),
                    maxFanText = event.maxFan.toString(),
                    status = event.status,
                ),
            )
        }
    }

    fun dismissEventForm() {
        controls.update { it.copy(eventForm = EventFormState(isOpen = false)) }
    }

    fun updateEventForm(transform: (EventFormState) -> EventFormState) {
        controls.update { it.copy(eventForm = transform(it.eventForm)) }
    }

    fun saveEvent() {
        val form = controls.value.eventForm
        val titleErr = when {
            form.title.trim().isBlank() -> "Nama event wajib diisi"
            form.title.trim().length < 3 -> "Nama event minimal 3 karakter"
            else -> null
        }
        val dateErr = if (form.eventDate.trim().isBlank()) "Tanggal event wajib diisi" else null
        val locErr = if (form.location.trim().isBlank()) "Lokasi pertandingan wajib diisi" else null

        val minFan = form.minFanText.trim().toIntOrNull()
        val maxFan = form.maxFanText.trim().toIntOrNull()
        val fanErr = when {
            minFan == null || maxFan == null -> "Min Fan dan Max Fan harus berupa angka"
            minFan < 0 || minFan > 13 -> "Min Fan harus di antara 0 sampai 13"
            maxFan < 1 || maxFan > 13 -> "Max Fan harus di antara 1 sampai 13"
            maxFan < minFan -> "Max Fan tidak boleh lebih kecil dari Min Fan"
            else -> null
        }

        if (titleErr != null || dateErr != null || locErr != null || fanErr != null) {
            controls.update {
                it.copy(
                    eventForm = form.copy(
                        titleError = titleErr,
                        dateError = dateErr,
                        locationError = locErr,
                        fanError = fanErr,
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            val result = repository.upsertEvent(
                id = form.editingId,
                title = form.title,
                eventDate = form.eventDate,
                location = form.location,
                bannerUri = form.bannerUri,
                removeBanner = form.removeBanner,
                minFan = minFan!!,
                maxFan = maxFan!!,
                status = form.status,
            )
            result.fold(
                onSuccess = { saved ->
                    controls.update {
                        it.copy(
                            selectedEventId = saved.id,
                            eventForm = EventFormState(isOpen = false),
                        )
                    }
                    postSnackbar(
                        if (form.editingId == null) "Event \"${saved.title}\" tersimpan ke MySQL."
                        else "Perubahan event \"${saved.title}\" tersimpan."
                    )
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            eventForm = it.eventForm.copy(
                                fanError = err.message ?: "Gagal menyimpan event ke server."
                            )
                        )
                    }
                },
            )
        }
    }

    fun requestDeleteEvent(event: MahjongEvent?) {
        controls.update { it.copy(pendingDeleteEvent = event) }
    }

    fun confirmDeleteEvent() {
        val target = controls.value.pendingDeleteEvent ?: return
        viewModelScope.launch {
            val result = repository.deleteEvent(target.id)
            result.fold(
                onSuccess = {
                    controls.update { state ->
                        state.copy(
                            pendingDeleteEvent = null,
                            selectedEventId = if (state.selectedEventId == target.id) null else state.selectedEventId,
                        )
                    }
                    postSnackbar("Event \"${target.title}\" dihapus dari database.")
                },
                onFailure = { err ->
                    controls.update { it.copy(pendingDeleteEvent = null) }
                    postSnackbar(err.message ?: "Gagal menghapus event.")
                },
            )
        }
    }

    // --- Players & Leaderboard CRUD (FR-06, FR-10) ---

    fun setPlayersSubView(subView: PlayersSubView) {
        controls.update { it.copy(playersSubView = subView) }
    }

    fun onLeaderboardSearchChange(query: String) {
        controls.update { it.copy(leaderboardSearchQuery = query) }
    }

    fun openAddPlayerForm(
        switchToPlayersTab: Boolean = false,
        suggestedTable: Int? = null,
        suggestedWind: SeatWind? = null,
    ) {
        val current = uiState.value
        val eventPlayers = current.selectedEventPlayers
        val table = suggestedTable ?: findFirstIncompleteTable(eventPlayers)
        val occupied = eventPlayers.filter { it.tableNumber == table }.map { it.seatWind }.toSet()
        val wind = suggestedWind ?: SeatWind.entries.firstOrNull { it !in occupied } ?: SeatWind.EAST

        controls.update { state ->
            state.copy(
                activeTab = if (switchToPlayersTab) AdminTab.PLAYERS else state.activeTab,
                playersSubView = if (switchToPlayersTab) PlayersSubView.TABLES else state.playersSubView,
                playerForm = PlayerFormState(
                    isOpen = true,
                    tableNumber = table,
                    seatWind = wind,
                ),
            )
        }
    }

    fun openEditPlayerForm(player: EventPlayer) {
        controls.update { state ->
            state.copy(
                playerForm = PlayerFormState(
                    isOpen = true,
                    editingId = player.id,
                    playerName = player.playerName,
                    tableNumber = player.tableNumber,
                    seatWind = player.seatWind,
                ),
            )
        }
    }

    fun dismissPlayerForm() {
        controls.update { it.copy(playerForm = PlayerFormState(isOpen = false)) }
    }

    fun updatePlayerForm(transform: (PlayerFormState) -> PlayerFormState) {
        controls.update { it.copy(playerForm = transform(it.playerForm)) }
    }

    fun savePlayer() {
        val event = uiState.value.selectedEvent
        if (event == null) {
            updatePlayerForm { it.copy(errorMessage = "Buat atau pilih event terlebih dahulu.") }
            return
        }
        val form = controls.value.playerForm
        if (form.playerName.trim().length < 2) {
            updatePlayerForm { it.copy(errorMessage = "Nama pemain minimal 2 karakter.") }
            return
        }

        viewModelScope.launch {
            val result = repository.upsertPlayer(
                id = form.editingId,
                eventId = event.id,
                playerName = form.playerName,
                tableNumber = form.tableNumber.coerceIn(1, 30),
                seatWind = form.seatWind,
            )
            result.fold(
                onSuccess = { saved ->
                    controls.update { it.copy(playerForm = PlayerFormState(isOpen = false)) }
                    postSnackbar(
                        if (form.editingId == null) {
                            "${saved.playerName} ditempatkan di Meja ${saved.tableNumber} (${saved.seatWind.kanji})."
                        } else {
                            "Data kursi ${saved.playerName} diperbarui."
                        }
                    )
                },
                onFailure = { err ->
                    updatePlayerForm { it.copy(errorMessage = err.message ?: "Gagal menyimpan pemain.") }
                },
            )
        }
    }

    fun requestDeletePlayer(player: EventPlayer?) {
        controls.update { it.copy(pendingDeletePlayer = player) }
    }

    fun confirmDeletePlayer() {
        val target = controls.value.pendingDeletePlayer ?: return
        viewModelScope.launch {
            val result = repository.deletePlayer(target.id)
            result.fold(
                onSuccess = {
                    controls.update { it.copy(pendingDeletePlayer = null) }
                    postSnackbar("${target.playerName} dihapus dari daftar meja.")
                },
                onFailure = { err ->
                    controls.update { it.copy(pendingDeletePlayer = null) }
                    postSnackbar(err.message ?: "Gagal menghapus pemain.")
                },
            )
        }
    }

    // --- HKOS Match Scoring CRUD (FR-07, FR-08, FR-09) ---

    fun updateScoreForm(transform: (ScoreFormState) -> ScoreFormState) {
        controls.update { state ->
            state.copy(scoreForm = transform(state.scoreForm).copy(errorMessage = null))
        }
    }

    fun startEditRound(round: MatchRoundScore) {
        controls.update { state ->
            state.copy(
                activeTab = AdminTab.SCORING,
                selectedEventId = round.eventId,
                scoreForm = ScoreFormState(
                    editingRoundId = round.id,
                    tableNumber = round.tableNumber,
                    windRound = round.windRound,
                    winType = round.winType,
                    winnerPlayerId = round.winnerPlayerId,
                    discarderPlayerId = round.discarderPlayerId,
                    fanCount = round.fanCount.coerceAtLeast(1),
                    errorMessage = null,
                ),
            )
        }
    }

    fun cancelEditRound() {
        val currentEvent = uiState.value.selectedEvent
        val currentTable = uiState.value.scoreForm.tableNumber
        controls.update { state ->
            state.copy(
                scoreForm = ScoreFormState(
                    tableNumber = currentTable,
                    fanCount = currentEvent?.minFan ?: 3,
                )
            )
        }
    }

    fun submitRoundScore() {
        val current = uiState.value
        val event = current.selectedEvent
        if (event == null) {
            controls.update {
                it.copy(scoreForm = it.scoreForm.copy(errorMessage = "Pilih event terlebih dahulu."))
            }
            return
        }
        val form = current.scoreForm
        viewModelScope.launch {
            val result = repository.upsertRoundScore(
                id = form.editingRoundId,
                eventId = event.id,
                tableNumber = form.tableNumber,
                windRound = form.windRound,
                winType = form.winType,
                winnerPlayerId = form.winnerPlayerId,
                discarderPlayerId = form.discarderPlayerId,
                fanCount = form.fanCount,
            )
            result.fold(
                onSuccess = { saved ->
                    val wasEditing = form.editingRoundId != null
                    controls.update { state ->
                        state.copy(
                            scoreForm = ScoreFormState(
                                tableNumber = saved.tableNumber,
                                windRound = saved.windRound,
                                winType = saved.winType,
                                fanCount = event.minFan,
                            )
                        )
                    }
                    postSnackbar(
                        if (wasEditing) "Skor Ronde #${saved.roundNumber} (Meja ${saved.tableNumber}) diperbarui."
                        else "Skor Ronde #${saved.roundNumber} (Meja ${saved.tableNumber}) tersimpan ke MySQL."
                    )
                },
                onFailure = { err ->
                    controls.update { state ->
                        state.copy(
                            scoreForm = state.scoreForm.copy(
                                errorMessage = err.message ?: "Input skor belum lengkap."
                            )
                        )
                    }
                },
            )
        }
    }

    fun requestDeleteRound(round: MatchRoundScore?) {
        controls.update { it.copy(pendingDeleteRound = round) }
    }

    fun confirmDeleteRound() {
        val target = controls.value.pendingDeleteRound ?: return
        viewModelScope.launch {
            val result = repository.deleteRoundScore(target.id)
            result.fold(
                onSuccess = {
                    controls.update { state ->
                        val resetForm = if (state.scoreForm.editingRoundId == target.id) {
                            ScoreFormState(tableNumber = target.tableNumber)
                        } else {
                            state.scoreForm
                        }
                        state.copy(pendingDeleteRound = null, scoreForm = resetForm)
                    }
                    postSnackbar("Log Ronde #${target.roundNumber} (Meja ${target.tableNumber}) dihapus.")
                },
                onFailure = { err ->
                    controls.update { it.copy(pendingDeleteRound = null) }
                    postSnackbar(err.message ?: "Gagal menghapus ronde.")
                },
            )
        }
    }

    // --- Profile & Logout (FR-04, FR-11) ---

    fun updateAdminProfile(name: String, avatarUri: String?) {
        viewModelScope.launch {
            val result = repository.updateProfile(name = name, avatarUri = avatarUri)
            result.fold(
                onSuccess = { postSnackbar("Profil Admin tersimpan ke server.") },
                onFailure = { err -> postSnackbar(err.message ?: "Gagal memperbarui profil.") },
            )
        }
    }

    suspend fun logoutSession() {
        repository.logout()
    }

    private fun findFirstIncompleteTable(players: List<EventPlayer>): Int {
        if (players.isEmpty()) return 1
        val byTable = players.groupBy { it.tableNumber }
        val maxTable = byTable.keys.maxOrNull() ?: 1
        for (t in 1..maxTable) {
            if ((byTable[t]?.size ?: 0) < 4) return t
        }
        return maxTable + 1
    }
}
