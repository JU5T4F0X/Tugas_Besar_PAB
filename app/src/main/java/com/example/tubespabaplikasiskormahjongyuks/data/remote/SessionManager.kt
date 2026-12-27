package com.example.tubespabaplikasiskormahjongyuks.data.remote

import android.content.Context
import android.content.SharedPreferences
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole

/**
 * Penyimpan sesi lokal menggunakan SharedPreferences (PRD FR-02 & FR-04).
 * Menyimpan Bearer Token JWT dan informasi dasar akun yang sedang login.
 */
object SessionManager {

    private const val PREF_NAME = "pab_skoring_mahjongyuks_prefs"
    private const val KEY_TOKEN = "auth_token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_USER_EMAIL = "user_email"
    private const val KEY_USER_ROLE = "user_role"
    private const val KEY_USER_AVATAR = "user_avatar"

    private var prefs: SharedPreferences? = null
    private var appContext: Context? = null

    // Fallback di memori agar unit test JVM tetap berjalan tanpa Android Context
    private var memoryToken: String? = null
    private var memoryUser: UserProfile? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun getAppContext(): Context? = appContext

    fun saveSession(token: String?, user: UserProfile) {
        memoryToken = token
        memoryUser = user
        prefs?.edit()?.apply {
            putString(KEY_TOKEN, token)
            putLong(KEY_USER_ID, user.id)
            putString(KEY_USER_NAME, user.name)
            putString(KEY_USER_EMAIL, user.email)
            putString(KEY_USER_ROLE, user.role.name)
            putString(KEY_USER_AVATAR, user.avatarUri)
            apply()
        }
    }

    fun updateStoredUser(user: UserProfile) {
        memoryUser = user
        prefs?.edit()?.apply {
            putString(KEY_USER_NAME, user.name)
            putString(KEY_USER_AVATAR, user.avatarUri)
            apply()
        }
    }

    fun getToken(): String? = prefs?.getString(KEY_TOKEN, null) ?: memoryToken

    fun getSavedUser(): UserProfile? {
        val sp = prefs ?: return memoryUser
        val roleRaw = sp.getString(KEY_USER_ROLE, null) ?: return null
        val role = runCatching { UserRole.valueOf(roleRaw) }.getOrNull() ?: return null
        return UserProfile(
            id = sp.getLong(KEY_USER_ID, 0L),
            name = sp.getString(KEY_USER_NAME, "") ?: "",
            email = sp.getString(KEY_USER_EMAIL, "") ?: "",
            role = role,
            avatarUri = sp.getString(KEY_USER_AVATAR, null),
        )
    }

    fun clearSession() {
        memoryToken = null
        memoryUser = null
        prefs?.edit()?.clear()?.apply()
    }
}
