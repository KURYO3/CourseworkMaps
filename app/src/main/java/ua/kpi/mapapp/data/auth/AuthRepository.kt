package ua.kpi.mapapp.data.auth

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteConstraintException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import ua.kpi.mapapp.data.local.AppDatabase
import ua.kpi.mapapp.data.local.entity.RouteEntity
import ua.kpi.mapapp.data.local.entity.SavedPlaceEntity
import ua.kpi.mapapp.data.local.entity.SearchHistoryEntity
import ua.kpi.mapapp.data.local.entity.UserEntity
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Maneuver
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.models.User
import ua.kpi.mapapp.data.remote.ApiClient
import ua.kpi.mapapp.data.remote.backend.BackendApi
import ua.kpi.mapapp.data.remote.backend.BackendUserDto
import ua.kpi.mapapp.data.remote.backend.LoginRequestDto
import ua.kpi.mapapp.data.remote.backend.RegisterRequestDto
import ua.kpi.mapapp.data.remote.backend.TokenManager
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Акаунти синхронізуються із сервером через JWT і кешуються в Room для офлайн-роботи.
// Паролі локально зберігаємо як хеші PBKDF2WithHmacSHA256 з випадковою сіллю.
class AuthRepository private constructor(
    context: Context,
    private val backendApi: BackendApi = ApiClient.backendApi
) {

    sealed class AuthResult {
        data class Success(val user: User) : AuthResult()
        data object UserAlreadyExists : AuthResult()
        data object WrongCredentials : AuthResult()
    }

    private val database = AppDatabase.getInstance(context)
    private val userDao = database.userDao()
    private val savedPlaceDao = database.savedPlaceDao()
    private val searchHistoryDao = database.searchHistoryDao()
    private val routeDao = database.routeDao()
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        TokenManager.init(context)
    }

    // Гостьовий режим діє до закриття застосунку.
    var isGuest: Boolean = false
        private set

    val currentUserId: Long?
        get() = prefs.getLong(KEY_CURRENT_USER_ID, NO_USER).takeIf { it != NO_USER }

    val isLoggedIn: Boolean get() = currentUserId != null

    suspend fun getCurrentUser(): User? {
        val id = currentUserId ?: return null
        val user = userDao.findById(id)
        if (user == null) logout()
        return user?.toUser()
    }

    fun observeCurrentUser(): Flow<User?> {
        val id = currentUserId ?: return flowOf(null)
        return userDao.observeById(id).map { it?.toUser() }
    }

    suspend fun register(name: String, email: String, password: String): AuthResult {
        val cleanName = name.trim()
        val normalizedEmail = email.trim().lowercase()

        // Спершу реєструємо акаунт на сервері, а якщо сервер недоступний — працюємо локально.
        val remoteResponse = try {
            backendApi.register(RegisterRequestDto(cleanName, normalizedEmail, password))
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 409) return AuthResult.UserAlreadyExists
            null
        } catch (_: Exception) {
            null
        }

        if (remoteResponse != null) {
            TokenManager.saveToken(remoteResponse.token)
            val entity = upsertLocalUser(remoteResponse.user, password)
            startSession(entity.id)
            syncUserDataFromServer(entity.id)
            return AuthResult.Success(entity.toUser())
        }

        return registerLocally(cleanName, normalizedEmail, password)
    }

    suspend fun login(email: String, password: String): AuthResult {
        val normalizedEmail = email.trim().lowercase()

        val remoteResponse = try {
            backendApi.login(LoginRequestDto(normalizedEmail, password))
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 401) return AuthResult.WrongCredentials
            null
        } catch (_: Exception) {
            null
        }

        if (remoteResponse != null) {
            TokenManager.saveToken(remoteResponse.token)
            val entity = upsertLocalUser(remoteResponse.user, password)
            startSession(entity.id)
            syncUserDataFromServer(entity.id)
            return AuthResult.Success(entity.toUser())
        }

        return loginLocally(normalizedEmail, password)
    }

    fun continueAsGuest() {
        TokenManager.clear()
        prefs.edit().remove(KEY_CURRENT_USER_ID).apply()
        isGuest = true
    }

    fun logout() {
        TokenManager.clear()
        prefs.edit().remove(KEY_CURRENT_USER_ID).apply()
        isGuest = false
    }

    // Після входу завантажуємо збережені місця, історію пошуку й маршрути із сервера.
    suspend fun syncUserDataFromServer(userId: Long) = withContext(Dispatchers.IO) {
        if (!TokenManager.hasToken()) return@withContext

        runCatching {
            backendApi.getSavedPlaces().forEach { dto ->
                savedPlaceDao.insert(
                    SavedPlaceEntity(
                        userId = userId,
                        name = dto.name,
                        address = dto.address,
                        latitude = dto.latitude,
                        longitude = dto.longitude,
                        category = runCatching { PoiType.valueOf(dto.category) }.getOrDefault(PoiType.OTHER),
                        note = dto.note,
                        createdAt = dto.createdAt
                    )
                )
            }
        }

        runCatching {
            backendApi.getSearchHistory().reversed().forEach { dto ->
                searchHistoryDao.addAndTrim(
                    SearchHistoryEntity(
                        userId = userId,
                        query = dto.query,
                        placeName = dto.placeName,
                        address = dto.address,
                        latitude = dto.latitude,
                        longitude = dto.longitude,
                        searchedAt = dto.searchedAt
                    ),
                    keep = 20
                )
            }
        }

        runCatching {
            backendApi.getRoutes().forEach { dto ->
                routeDao.insertRoute(
                    RouteEntity(
                        id = dto.id,
                        userId = userId,
                        startName = dto.startName,
                        endName = dto.endName,
                        startLat = dto.startCoordinates.latitude,
                        startLng = dto.startCoordinates.longitude,
                        endLat = dto.endCoordinates.latitude,
                        endLng = dto.endCoordinates.longitude,
                        transportMode = dto.transportMode,
                        distanceMetres = dto.distanceMetres,
                        durationSeconds = dto.durationSeconds,
                        polyline = dto.polyline.map { Coordinates(it.latitude, it.longitude) },
                        maneuvers = dto.maneuvers.map {
                            Maneuver(
                                type = it.type,
                                instruction = it.instruction,
                                distanceMetres = it.distanceMetres,
                                durationSeconds = it.durationSeconds,
                                beginShapeIndex = it.beginShapeIndex,
                                endShapeIndex = it.endShapeIndex
                            )
                        },
                        isFavorite = dto.isFavorite,
                        timestamp = dto.timestamp
                    )
                )
            }
        }
    }

    private suspend fun upsertLocalUser(remote: BackendUserDto, rawPassword: String): UserEntity {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = withContext(Dispatchers.Default) { hash(rawPassword, salt) }
        val entity = UserEntity(
            id = remote.id,
            name = remote.name,
            email = remote.email.trim().lowercase(),
            passwordHash = hash,
            salt = encode(salt),
            createdAt = remote.createdAt
        )

        val byId = userDao.findById(remote.id)
        if (byId != null) {
            userDao.update(entity)
            return entity
        }

        val byEmail = userDao.findByEmail(entity.email)
        if (byEmail != null && byEmail.id != remote.id) {
            userDao.deleteById(byEmail.id)
        }
        userDao.insertStubUser(entity)
        return entity
    }

    private suspend fun registerLocally(name: String, normalizedEmail: String, password: String): AuthResult {
        if (userDao.isEmailTaken(normalizedEmail)) return AuthResult.UserAlreadyExists

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = withContext(Dispatchers.Default) { hash(password, salt) }
        val entity = UserEntity(
            name = name,
            email = normalizedEmail,
            passwordHash = hash,
            salt = encode(salt)
        )

        val id = try {
            userDao.insert(entity)
        } catch (_: SQLiteConstraintException) {
            // Інший запит міг створити акаунт із цією адресою після перевірки.
            return AuthResult.UserAlreadyExists
        }
        startSession(id)
        return AuthResult.Success(entity.copy(id = id).toUser())
    }

    private suspend fun loginLocally(normalizedEmail: String, password: String): AuthResult {
        val user = userDao.findByEmail(normalizedEmail)
            ?: return AuthResult.WrongCredentials
        val actual = withContext(Dispatchers.Default) { hash(password, decode(user.salt)) }
        // Сталий час порівняння приховує, на якому байті хеші різняться.
        val matches = MessageDigest.isEqual(actual.toByteArray(), user.passwordHash.toByteArray())
        if (!matches) return AuthResult.WrongCredentials

        startSession(user.id)
        return AuthResult.Success(user.toUser())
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