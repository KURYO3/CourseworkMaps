package ua.kpi.mapapp.data.remote.backend

import android.content.Context
import android.content.SharedPreferences

// Зберігаємо JWT у SharedPreferences, щоб відновити сеанс після перезапуску.
object TokenManager {
    private const val PREFS_NAME = "auth_prefs"
    private const val KEY_JWT_TOKEN = "jwt_token"

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var cachedToken: String? = null

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs == null) {
                val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs = sp
                cachedToken = sp.getString(KEY_JWT_TOKEN, null)
            }
        }
    }

    fun getToken(): String? = cachedToken ?: prefs?.getString(KEY_JWT_TOKEN, null)

    fun hasToken(): Boolean = !getToken().isNullOrBlank()

    fun saveToken(token: String) {
        cachedToken = token
        prefs?.edit()?.putString(KEY_JWT_TOKEN, token)?.apply()
    }

    fun clear() {
        cachedToken = null
        prefs?.edit()?.remove(KEY_JWT_TOKEN)?.apply()
    }
}