package ua.kpi.mapapp.data.auth

import android.content.Context

class AuthRepository private constructor() {
    val currentUserId: Long? = null
    val isLoggedIn: Boolean = false

    companion object {
        private val instance = AuthRepository()
        fun getInstance(context: Context): AuthRepository = instance
    }
}
