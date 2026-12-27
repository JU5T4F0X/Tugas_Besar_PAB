package com.example.tubespabaplikasiskormahjongyuks.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Kontrak Retrofit 2 untuk ke-19 endpoint REST API Mahjongyuks (PRD Bagian 8).
 */
interface MahjongApiService {

    // 1. POST /api/auth/register
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<ApiResponse<AuthPayloadDto>>

    // 2. POST /api/auth/login
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<ApiResponse<AuthPayloadDto>>

    // 3. POST /api/auth/logout
    @POST("auth/logout")
    suspend fun logout(): Response<ApiResponse<Any?>>

    // 4. GET /api/profile & PUT /api/profile
    @GET("profile")
    suspend fun getProfile(): Response<ApiResponse<UserDto>>

    @PUT("profile")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): Response<ApiResponse<UserDto>>

    // 5. POST /api/profile/avatar (Multipart)
    @Multipart
    @POST("profile/avatar")
    suspend fun uploadAvatar(
        @Part avatar: MultipartBody.Part,
    ): Response<ApiResponse<UserDto>>

    // 6. GET /api/events?search=
    @GET("events")
    suspend fun getEvents(
        @Query("search") search: String? = null,
        @Query("status") status: String? = null,
    ): Response<ApiResponse<List<EventDto>>>

    // 7. GET /api/events/{id}
    @GET("events/{id}")
    suspend fun getEventDetail(
        @Path("id") eventId: Long,
    ): Response<ApiResponse<EventDto>>

    // 8. POST /api/events (Multipart dengan banner opsional)
    @Multipart
    @POST("events")
    suspend fun createEvent(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part banner: MultipartBody.Part? = null,
    ): Response<ApiResponse<EventDto>>

    // 9. PUT /api/events/{id} (Multipart dengan banner opsional)
    @Multipart
    @PUT("events/{id}")
    suspend fun updateEvent(
        @Path("id") eventId: Long,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part banner: MultipartBody.Part? = null,
    ): Response<ApiResponse<EventDto>>

    // 10. DELETE /api/events/{id}
    @DELETE("events/{id}")
    suspend fun deleteEvent(
        @Path("id") eventId: Long,
    ): Response<ApiResponse<Any?>>

    // 11. GET /api/events/{id}/players & daftar akun pemain terdaftar untuk Admin
    @GET("users/players")
    suspend fun getRegisteredUsers(): Response<ApiResponse<List<UserDto>>>

    @GET("events/{id}/players")
    suspend fun getEventPlayers(
        @Path("id") eventId: Long,
    ): Response<ApiResponse<List<PlayerDto>>>

    // 12. POST /api/events/{id}/players
    @POST("events/{id}/players")
    suspend fun addPlayerToEvent(
        @Path("id") eventId: Long,
        @Body body: PlayerUpsertRequest,
    ): Response<ApiResponse<PlayerDto>>

    // 13. PUT /api/players/{id}
    @PUT("players/{id}")
    suspend fun updatePlayer(
        @Path("id") playerId: Long,
        @Body body: PlayerUpsertRequest,
    ): Response<ApiResponse<PlayerDto>>

    // 14. DELETE /api/players/{id}
    @DELETE("players/{id}")
    suspend fun deletePlayer(
        @Path("id") playerId: Long,
    ): Response<ApiResponse<Any?>>

    // 15. GET /api/events/{id}/scores
    @GET("events/{id}/scores")
    suspend fun getEventScores(
        @Path("id") eventId: Long,
    ): Response<ApiResponse<List<ScoreDto>>>

    // 16. POST /api/events/{id}/scores
    @POST("events/{id}/scores")
    suspend fun createEventScore(
        @Path("id") eventId: Long,
        @Body body: ScoreUpsertRequest,
    ): Response<ApiResponse<ScoreDto>>

    // 17. PUT /api/scores/{id}
    @PUT("scores/{id}")
    suspend fun updateScore(
        @Path("id") scoreId: Long,
        @Body body: ScoreUpsertRequest,
    ): Response<ApiResponse<ScoreDto>>

    // 18. DELETE /api/scores/{id}
    @DELETE("scores/{id}")
    suspend fun deleteScore(
        @Path("id") scoreId: Long,
    ): Response<ApiResponse<Any?>>

    // 19. GET /api/events/{id}/leaderboard?search=
    @GET("events/{id}/leaderboard")
    suspend fun getEventLeaderboard(
        @Path("id") eventId: Long,
        @Query("search") search: String? = null,
    ): Response<ApiResponse<LeaderboardPayloadDto>>
}
