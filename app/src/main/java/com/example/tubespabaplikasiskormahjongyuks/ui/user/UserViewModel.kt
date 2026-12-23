package com.example.tubespabaplikasiskormahjongyuks.ui.user

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.data.repository.InMemoryMahjongRepository
import com.example.tubespabaplikasiskormahjongyuks.data.repository.MahjongRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class UserTab {
    EVENTS,
    LEADERBOARD,
    PROFILE,
}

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
    val isGuest: Boolean
        get() = currentUser?.role == UserRole.GUEST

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
    private val repository: MahjongRepository = InMemoryMahjongRepository,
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
        initialValue = UserUiState(),
    )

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
        controls.update {
            it.copy(
                dataMode = UiDataMode.NORMAL,
                snackbarMessage = "Data pertandingan berhasil dimuat ulang.",
            )
        }
    }

    fun updateUserProfile(name: String, avatarUri: String?) {
        repository.updateProfile(name = name, avatarUri = avatarUri)
        controls.update {
            it.copy(snackbarMessage = "Profil pemain berhasil diperbarui.")
        }
    }

    fun consumeSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    fun logout() {
        repository.logout()
    }
}
