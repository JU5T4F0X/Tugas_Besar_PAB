package com.example.tubespabaplikasiskormahjongyuks.data.repository

import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHand
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHandCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.remote.ApiClient
import com.example.tubespabaplikasiskormahjongyuks.data.remote.LoginRequest
import com.example.tubespabaplikasiskormahjongyuks.data.remote.MahjongApiService
import com.example.tubespabaplikasiskormahjongyuks.data.remote.PlayerUpsertRequest
import com.example.tubespabaplikasiskormahjongyuks.data.remote.RegisterRequest
import com.example.tubespabaplikasiskormahjongyuks.data.remote.ScoreUpsertRequest
import com.example.tubespabaplikasiskormahjongyuks.data.remote.SessionManager
import com.example.tubespabaplikasiskormahjongyuks.data.remote.UpdateProfileRequest
import com.example.tubespabaplikasiskormahjongyuks.ui.common.ImageLoaderHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.RequestBody

/**
 * Implementasi Repository terhubung langsung ke Web Service Express + MySQL (pab_skoring_mahjongyuks)
 * melalui Retrofit 2 + OkHttp Bearer Token + MultipartBody.Part.
 */
object RemoteMahjongRepository : MahjongRepository {

    private val api: MahjongApiService
        get() = ApiClient.service

    private val _currentUser = MutableStateFlow(SessionManager.getSavedUser())
    override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _registeredUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    override val registeredUsers: StateFlow<List<UserProfile>> = _registeredUsers.asStateFlow()

    private val _events = MutableStateFlow<List<MahjongEvent>>(emptyList())
    override val events: StateFlow<List<MahjongEvent>> = _events.asStateFlow()

    private val _players = MutableStateFlow<List<EventPlayer>>(emptyList())
    override val players: StateFlow<List<EventPlayer>> = _players.asStateFlow()

    private val _rounds = MutableStateFlow<List<MatchRoundScore>>(emptyList())
    override val rounds: StateFlow<List<MatchRoundScore>> = _rounds.asStateFlow()

    fun syncSessionFromStorage() {
        _currentUser.value = SessionManager.getSavedUser()
    }

    override suspend fun refreshAllData(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // Segarkan profil bila ada token login aktif
            if (!SessionManager.getToken().isNullOrBlank()) {
                val profRes = api.getProfile()
                if (profRes.isSuccessful && profRes.body()?.data != null) {
                    val freshUser = profRes.body()!!.data!!.toDomain()
                    SessionManager.updateStoredUser(freshUser)
                    _currentUser.value = freshUser
                }
                if (_currentUser.value?.role == UserRole.ADMIN) {
                    runCatching {
                        val regRes = api.getRegisteredUsers()
                        if (regRes.isSuccessful) {
                            _registeredUsers.value = regRes.body()?.data.orEmpty().map { it.toDomain() }
                        }
                    }
                }
            }

            val eventsRes = api.getEvents()
            if (!eventsRes.isSuccessful || eventsRes.body()?.success != true) {
                return@withContext Result.failure(
                    IllegalStateException(ApiClient.extractError(eventsRes))
                )
            }

            val domainEvents = eventsRes.body()?.data.orEmpty().map { it.toDomain() }

            val (allPlayers, allScores) = coroutineScope {
                val playerJobs = domainEvents.map { ev ->
                    async {
                        val res = api.getEventPlayers(ev.id)
                        if (res.isSuccessful) res.body()?.data.orEmpty().map { it.toDomain() }
                        else emptyList()
                    }
                }
                val scoreJobs = domainEvents.map { ev ->
                    async {
                        val res = api.getEventScores(ev.id)
                        if (res.isSuccessful) res.body()?.data.orEmpty().map { it.toDomain() }
                        else emptyList()
                    }
                }
                playerJobs.awaitAll().flatten() to scoreJobs.awaitAll().flatten()
            }

            _events.value = domainEvents
            _players.value = allPlayers
            _rounds.value = allScores
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
        }
    }

    override suspend fun registerPlayer(
        name: String,
        email: String,
        password: String,
    ): Result<UserProfile> = withContext(Dispatchers.IO) {
        try {
            val response = api.register(
                RegisterRequest(
                    name = name.trim(),
                    email = email.trim(),
                    password = password,
                )
            )
            val payload = response.body()?.data
            if (response.isSuccessful && response.body()?.success == true && payload != null) {
                Result.success(payload.user.toDomain())
            } else {
                Result.failure(IllegalArgumentException(ApiClient.extractError(response)))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
        }
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            try {
                val response = api.login(
                    LoginRequest(
                        email = email.trim(),
                        password = password,
                    )
                )
                val payload = response.body()?.data
                if (response.isSuccessful && response.body()?.success == true && payload != null) {
                    val user = payload.user.toDomain()
                    SessionManager.saveSession(token = payload.token, user = user)
                    _currentUser.value = user
                    Result.success(user)
                } else {
                    Result.failure(IllegalArgumentException(ApiClient.extractError(response)))
                }
            } catch (t: Throwable) {
                Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
            }
        }

    override fun loginAsGuest(): UserProfile {
        val guest = UserProfile(
            id = 0L,
            name = "Pengunjung",
            email = "guest@mahjongyuks.local",
            role = UserRole.GUEST,
        )
        SessionManager.saveSession(token = null, user = guest)
        _currentUser.value = guest
        return guest
    }

    override suspend fun logout() = withContext(Dispatchers.IO) {
        if (!SessionManager.getToken().isNullOrBlank()) {
            runCatching { api.logout() }
        }
        SessionManager.clearSession()
        _currentUser.value = null
    }

    override suspend fun updateProfile(name: String, avatarUri: String?): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            try {
                var latestDto = api.updateProfile(UpdateProfileRequest(name = name.trim())).let { res ->
                    if (!res.isSuccessful || res.body()?.data == null) {
                        return@withContext Result.failure(
                            IllegalArgumentException(ApiClient.extractError(res))
                        )
                    }
                    res.body()!!.data!!
                }

                // Jika avatarUri merupakan Uri lokal baru dari galeri (bukan http://...), unggah Multipart
                if (!avatarUri.isNullOrBlank() && !avatarUri.startsWith("http")) {
                    val ctx = SessionManager.getAppContext()
                    val tempFile = if (ctx != null) {
                        ImageLoaderHelper.copyUriToTempFile(ctx, avatarUri, "avatar_upload_")
                    } else null

                    if (tempFile != null) {
                        try {
                            val avatarPart = ApiClient.imagePart("avatar", tempFile)
                            val uploadRes = api.uploadAvatar(avatarPart)
                            if (uploadRes.isSuccessful && uploadRes.body()?.data != null) {
                                latestDto = uploadRes.body()!!.data!!
                            } else {
                                return@withContext Result.failure(
                                    IllegalArgumentException(ApiClient.extractError(uploadRes))
                                )
                            }
                        } finally {
                            tempFile.delete()
                        }
                    }
                }

                val updatedDomain = latestDto.toDomain()
                SessionManager.updateStoredUser(updatedDomain)
                _currentUser.value = updatedDomain
                Result.success(updatedDomain)
            } catch (t: Throwable) {
                Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
            }
        }

    override suspend fun upsertEvent(
        id: Long?,
        title: String,
        eventDate: String,
        startTime: String,
        endTime: String,
        totalTables: Int,
        location: String,
        bannerUri: String?,
        removeBanner: Boolean,
        minFan: Int,
        maxFan: Int,
        status: EventStatus,
    ): Result<MahjongEvent> = withContext(Dispatchers.IO) {
        var tempFile: java.io.File? = null
        try {
            val fields = mutableMapOf<String, RequestBody>(
                "title" to ApiClient.textPart(title.trim()),
                "event_date" to ApiClient.textPart(eventDate.trim()),
                "start_time" to ApiClient.textPart(startTime.trim()),
                "end_time" to ApiClient.textPart(endTime.trim()),
                "total_tables" to ApiClient.textPart(totalTables.toString()),
                "location" to ApiClient.textPart(location.trim()),
                "min_fan" to ApiClient.textPart(minFan.toString()),
                "max_fan" to ApiClient.textPart(maxFan.toString()),
                "status" to ApiClient.textPart(status.apiValue),
            )
            if (removeBanner) {
                fields["remove_banner"] = ApiClient.textPart("true")
            }

            val bannerPart = if (!removeBanner && !bannerUri.isNullOrBlank() && !bannerUri.startsWith("http")) {
                val ctx = SessionManager.getAppContext()
                tempFile = if (ctx != null) {
                    ImageLoaderHelper.copyUriToTempFile(ctx, bannerUri, "banner_upload_")
                } else null
                tempFile?.let { ApiClient.imagePart("banner", it) }
            } else null

            val response = if (id == null) {
                api.createEvent(fields = fields, banner = bannerPart)
            } else {
                api.updateEvent(eventId = id, fields = fields, banner = bannerPart)
            }

            val dto = response.body()?.data
            if (response.isSuccessful && response.body()?.success == true && dto != null) {
                val saved = dto.toDomain()
                refreshAllData()
                Result.success(saved)
            } else {
                Result.failure(IllegalArgumentException(ApiClient.extractError(response)))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
        } finally {
            tempFile?.delete()
        }
    }

    override suspend fun deleteEvent(eventId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = api.deleteEvent(eventId)
            if (response.isSuccessful && response.body()?.success == true) {
                refreshAllData()
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException(ApiClient.extractError(response)))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
        }
    }

    override suspend fun upsertPlayer(
        id: Long?,
        eventId: Long,
        playerName: String,
        tableNumber: Int,
        seatWind: SeatWind,
    ): Result<EventPlayer> = withContext(Dispatchers.IO) {
        try {
            val req = PlayerUpsertRequest(
                playerName = playerName.trim(),
                tableNumber = tableNumber,
                seatWind = seatWind.apiValue,
            )
            val response = if (id == null) {
                api.addPlayerToEvent(eventId = eventId, body = req)
            } else {
                api.updatePlayer(playerId = id, body = req)
            }
            val dto = response.body()?.data
            if (response.isSuccessful && response.body()?.success == true && dto != null) {
                val saved = dto.toDomain()
                refreshAllData()
                Result.success(saved)
            } else {
                Result.failure(IllegalArgumentException(ApiClient.extractError(response)))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
        }
    }

    override suspend fun deletePlayer(playerId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = api.deletePlayer(playerId)
            if (response.isSuccessful && response.body()?.success == true) {
                refreshAllData()
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException(ApiClient.extractError(response)))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
        }
    }

    override suspend fun upsertRoundScore(
        id: Long?,
        eventId: Long,
        tableNumber: Int,
        windRound: SeatWind,
        winType: WinType,
        winnerPlayerId: Long?,
        discarderPlayerId: Long?,
        fanCount: Int,
        winningHands: List<WinningHand>,
    ): Result<MatchRoundScore> = withContext(Dispatchers.IO) {
        try {
            val req = ScoreUpsertRequest(
                tableNumber = tableNumber,
                windRound = windRound.apiValue,
                winType = winType.apiValue,
                winnerPlayerId = if (winType == WinType.DRAW) null else winnerPlayerId,
                discarderPlayerId = if (winType == WinType.DISCARD) discarderPlayerId else null,
                fanCount = if (winType == WinType.DRAW) 0 else fanCount,
                winningHands = if (winType == WinType.DRAW) "" else WinningHandCalculator.toCodes(winningHands),
            )
            val response = if (id == null) {
                api.createEventScore(eventId = eventId, body = req)
            } else {
                api.updateScore(scoreId = id, body = req)
            }
            val dto = response.body()?.data
            if (response.isSuccessful && response.body()?.success == true && dto != null) {
                val saved = dto.toDomain()
                refreshAllData()
                Result.success(saved)
            } else {
                Result.failure(IllegalArgumentException(ApiClient.extractError(response)))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
        }
    }

    override suspend fun deleteRoundScore(roundId: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val response = api.deleteScore(roundId)
                if (response.isSuccessful && response.body()?.success == true) {
                    refreshAllData()
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalArgumentException(ApiClient.extractError(response)))
                }
            } catch (t: Throwable) {
                Result.failure(IllegalStateException(ApiClient.friendlyNetworkMessage(t), t))
            }
        }
}
