package com.example.tubespabaplikasiskormahjongyuks.ui.user

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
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

enum class UserTab {
    EVENTS,
    LEADERBOARD,
    PROFILE,
}

data class GlobalLeaderboardEntry(
    val rank: Int,
    val playerName: String,
    val eventsPlayed: Int,
    val roundsWon: Int,
    val totalScore: Int,
)

data class UserUiState(
    val currentUser: UserProfile? = null,
    val activeTab: UserTab = UserTab.EVENTS,
    val dataMode: UiDataMode = UiDataMode.NORMAL,
    val events: List<MahjongEvent> = emptyList(),
    val allPlayers: List<EventPlayer> = emptyList(),
    val allRounds: List<MatchRoundScore> = emptyList(),
    val eventSearchQuery: String = "",
    val eventStatusFilter: EventStatus? = null,
    val selectedEventId: Long? = null,
    val leaderboardSearchQuery: String = "",
    val snackbarMessage: String? = null,
) {
    val filteredEvents: List<MahjongEvent>
        get() {
            val q = eventSearchQuery.trim()
            return events.filter { ev ->
                val matchStatus = eventStatusFilter == null || ev.status == eventStatusFilter
                val matchQuery = q.isEmpty() ||
                    ev.title.contains(q, ignoreCase = true) ||
                    ev.location.contains(q, ignoreCase = true)
                matchStatus && matchQuery
            }
        }

    val ongoingSpotlightEvent: MahjongEvent?
        get() = events.firstOrNull { it.status == EventStatus.ONGOING }

    val selectedEvent: MahjongEvent?
        get() = events.firstOrNull { it.id == selectedEventId }
            ?: ongoingSpotlightEvent
            ?: events.firstOrNull()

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

    /** Akumulasi peringkat global seluruh event (dikelompokkan berdasarkan nama pemain). */
    val globalLeaderboard: List<GlobalLeaderboardEntry>
        get() {
            val winsByPlayerId = allRounds
                .asSequence()
                .filter { it.winType != WinType.DRAW && it.winnerPlayerId != null }
                .groupingBy { it.winnerPlayerId!! }
                .eachCount()

            val rankedAll = allPlayers
                .groupBy { it.playerName.trim().lowercase() }
                .values
                .map { entries ->
                    val displayName = entries.first().playerName.trim()
                    val eventCount = entries.map { it.eventId }.distinct().size
                    val wins = entries.sumOf { winsByPlayerId[it.id] ?: 0 }
                    val score = entries.sumOf { it.totalScore }
                    GlobalLeaderboardEntry(
                        rank = 0,
                        playerName = displayName,
                        eventsPlayed = eventCount,
                        roundsWon = wins,
                        totalScore = score,
                    )
                }
                .sortedWith(
                    compareByDescending<GlobalLeaderboardEntry> { it.totalScore }
                        .thenByDescending { it.roundsWon }
                        .thenBy { it.playerName.lowercase() }
                )
                .mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }

            val q = leaderboardSearchQuery.trim()
            return if (q.isEmpty()) {
                rankedAll
            } else {
                rankedAll.filter { it.playerName.contains(q, ignoreCase = true) }
            }
        }
}

private data class UserControls(
    val activeTab: UserTab = UserTab.EVENTS,
    val dataMode: UiDataMode = UiDataMode.NORMAL,
    val eventSearchQuery: String = "",
    val eventStatusFilter: EventStatus? = null,
    val selectedEventId: Long? = null,
    val leaderboardSearchQuery: String = "",
    val snackbarMessage: String? = null,
)

class UserViewModel(
    private val repository: MahjongRepository = RemoteMahjongRepository,
) : ViewModel() {

    private val controls = MutableStateFlow(UserControls())

    val uiState: StateFlow<UserUiState> = combine(
        repository.currentUser,
        repository.events,
        repository.players,
        repository.rounds,
        controls,
    ) { user, events, players, rounds, ctrl ->
        val resolvedEvent = events.firstOrNull { it.id == ctrl.selectedEventId }
            ?: events.firstOrNull { it.status == EventStatus.ONGOING }
            ?: events.firstOrNull()

        UserUiState(
            currentUser = user,
            activeTab = ctrl.activeTab,
            dataMode = ctrl.dataMode,
            events = events,
            allPlayers = players,
            allRounds = rounds,
            eventSearchQuery = ctrl.eventSearchQuery,
            eventStatusFilter = ctrl.eventStatusFilter,
            selectedEventId = resolvedEvent?.id,
            leaderboardSearchQuery = ctrl.leaderboardSearchQuery,
            snackbarMessage = ctrl.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserUiState(
            currentUser = repository.currentUser.value,
            events = repository.events.value,
            allPlayers = repository.players.value,
            allRounds = repository.rounds.value,
            dataMode = if (repository.events.value.isEmpty()) UiDataMode.LOADING else UiDataMode.NORMAL,
        ),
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
                    controls.update { state ->
                        state.copy(
                            dataMode = UiDataMode.NORMAL,
                            snackbarMessage = if (showToastOnSuccess) {
                                "Data pertandingan berhasil disinkronkan dari server."
                            } else {
                                state.snackbarMessage
                            },
                        )
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            dataMode = UiDataMode.ERROR,
                            snackbarMessage = err.message ?: "Gagal memuat data dari server.",
                        )
                    }
                },
            )
        }
    }

    fun selectTab(tab: UserTab) {
        controls.update { it.copy(activeTab = tab) }
    }

    fun onEventSearchChange(query: String) {
        controls.update { it.copy(eventSearchQuery = query) }
    }

    fun onEventStatusFilterChange(status: EventStatus?) {
        controls.update { it.copy(eventStatusFilter = status) }
    }

    fun selectEvent(eventId: Long) {
        controls.update { it.copy(selectedEventId = eventId) }
    }

    fun onLeaderboardSearchChange(query: String) {
        controls.update { it.copy(leaderboardSearchQuery = query) }
    }

    fun setDataMode(mode: UiDataMode) {
        controls.update { it.copy(dataMode = mode) }
    }

    fun retryDataLoad() {
        fetchFromBackend(showToastOnSuccess = true)
    }

    fun updateUserProfile(name: String, avatarUri: String?) {
        viewModelScope.launch {
            val result = repository.updateProfile(name = name, avatarUri = avatarUri)
            result.fold(
                onSuccess = {
                    controls.update {
                        it.copy(snackbarMessage = "Profil pemain berhasil tersimpan ke server.")
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(snackbarMessage = err.message ?: "Gagal menyimpan profil.")
                    }
                },
            )
        }
    }

    fun consumeSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    suspend fun logoutSession() {
        repository.logout()
    }
}
