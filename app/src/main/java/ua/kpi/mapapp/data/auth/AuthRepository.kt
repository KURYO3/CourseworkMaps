package ua.kpi.mapapp.data.auth

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteConstraintException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ua.kpi.mapapp.data.local.AppDatabase
import ua.kpi.mapapp.data.local.entity.UserEntity
import ua.kpi.mapapp.data.models.User
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Акаунти зберігаємо в Room, а ідентифікатор активного користувача — у SharedPreferences.
// Паролі зберігаємо як хеші PBKDF2WithHmacSHA256 з випадковою сіллю.
class AuthRepository private constructor(context: Context) {

    sealed class AuthResult {
        data class Success(val user: User) : AuthResult()
        data object UserAlreadyExists : AuthResult()
        data object WrongCredentials : AuthResult()
    }

    private val database = AppDatabase.getInstance(context)
    private val userDao = database.userDao()
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Гостьовий режим діє до закриття застосунку.
    var isGuest: Boolean = false
        private set

    val currentUserId: Long?
        get() = prefs.getLong(KEY_CURRENT_USER_ID, NO_USER).takeIf { it != NO_USER }

    val isLoggedIn: Boolean get() = currentUserId != null

    suspend fun getCurrentUser(): User? {
        val id = currentUserId ?: return null
        val user = userDao.findById(id)
        if (user == null) logout() // Скидаємо сесію, якщо запису користувача вже немає.
        return user?.toUser()
    }

    fun observeCurrentUser(): Flow<User?> {
        val id = currentUserId ?: return flowOf(null)
        return userDao.observeById(id).map { it?.toUser() }
    }

    suspend fun register(name: String, email: String, password: String): AuthResult {
        val normalizedEmail = email.trim().lowercase()
        if (userDao.isEmailTaken(normalizedEmail)) return AuthResult.UserAlreadyExists

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = withContext(Dispatchers.Default) { hash(password, salt) }
        val entity = UserEntity(
            name = name.trim(),
            email = normalizedEmail,
            passwordHash = hash,
            salt = encode(salt)
        )

        val id = try {
            userDao.insert(entity)
        } catch (e: SQLiteConstraintException) {
            // Інший запит міг створити акаунт із цією адресою після перевірки.
            return AuthResult.UserAlreadyExists
        }
        startSession(id)
        return AuthResult.Success(entity.copy(id = id).toUser())
    }

    suspend fun login(email: String, password: String): AuthResult {
        val user = userDao.findByEmail(email.trim().lowercase())
            ?: return AuthResult.WrongCredentials
        val actual = withContext(Dispatchers.Default) { hash(password, decode(user.salt)) }
        // Сталий час порівняння приховує, на якому байті хеші різняться.
        val matches = MessageDigest.isEqual(actual.toByteArray(), user.passwordHash.toByteArray())
        if (!matches) return AuthResult.WrongCredentials

        startSession(user.id)
        return AuthResult.Success(user.toUser())
    }

    fun continueAsGuest() {
        prefs.edit().remove(KEY_CURRENT_USER_ID).apply()
        isGuest = true
    }

    fun logout() {
        prefs.edit().remove(KEY_CURRENT_USER_ID).apply()
        isGuest = false
    }


    private fun startSession(userId: Long) {
        prefs.edit().putLong(KEY_CURRENT_USER_ID, userId).apply()
        isGuest = false
    }

    private fun hash(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return encode(bytes)
    }

    private fun encode(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)
    private fun decode(text: String) = Base64.getDecoder().decode(text)

    companion object {
        private const val PREFS_NAME = "auth_prefs"
        private const val KEY_CURRENT_USER_ID = "current_user_id"
        private const val NO_USER = -1L
        private const val ITERATIONS = 10_000
        private const val KEY_LENGTH = 256

        @Volatile
        private var instance: AuthRepository? = null

        fun getInstance(context: Context): AuthRepository =
            instance ?: synchronized(this) {
                instance ?: AuthRepository(context.applicationContext).also { instance = it }
            }
    }
}
