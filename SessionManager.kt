package com.example.leaf.data.prefs

import android.content.Context

class SessionManager(context: Context) {
    private val prefs = context.getSharedPreferences("cropguard_session", Context.MODE_PRIVATE)

    fun saveSession(userId: Long, fullName: String, email: String, role: String, state: String, language: String) {
        prefs.edit()
            .putLong(KEY_USER_ID, userId)
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_EMAIL, email)
            .putString(KEY_ROLE, role)
            .putString(KEY_STATE, state)
            .putString(KEY_LANG, language)
            .apply()
    }

    fun isLoggedIn(): Boolean = getUserId() > 0L

    fun getUserId(): Long = prefs.getLong(KEY_USER_ID, -1L)

    fun getFullName(): String = prefs.getString(KEY_FULL_NAME, "Farmer") ?: "Farmer"

    fun getEmail(): String = prefs.getString(KEY_EMAIL, "") ?: ""

    fun getRole(): String = prefs.getString(KEY_ROLE, ROLE_USER) ?: ROLE_USER

    fun isAdmin(): Boolean = getRole() == ROLE_ADMIN

    fun getPreferredState(): String = prefs.getString(KEY_STATE, "Maharashtra") ?: "Maharashtra"

    fun setPreferredState(state: String) {
        prefs.edit().putString(KEY_STATE, state).apply()
    }

    fun getLanguage(): String = prefs.getString(KEY_LANG, LANG_EN) ?: LANG_EN

    fun setLanguage(lang: String) {
        prefs.edit().putString(KEY_LANG, lang).apply()
    }

    fun updateProfile(fullName: String, state: String, language: String) {
        prefs.edit()
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_STATE, state)
            .putString(KEY_LANG, language)
            .apply()
    }

    fun clearSession() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val ROLE_ADMIN = "ADMIN"
        const val ROLE_USER = "USER"
        const val LANG_EN = "EN"
        const val LANG_HI = "HI"

        private const val KEY_USER_ID = "user_id"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_EMAIL = "email"
        private const val KEY_ROLE = "role"
        private const val KEY_STATE = "preferred_state"
        private const val KEY_LANG = "language"
    }
}
