package ua.kpi.mapapp.server.modules.auth

import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.notInList
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import ua.kpi.mapapp.server.config.DatabaseFactory.dbQuery
import ua.kpi.mapapp.server.plugins.ConflictException
import ua.kpi.mapapp.server.plugins.JwtService
import ua.kpi.mapapp.server.plugins.NotFoundException
import ua.kpi.mapapp.server.plugins.PasswordHasher
import ua.kpi.mapapp.server.plugins.UnauthorizedException
import ua.kpi.mapapp.server.plugins.ValidationException

class AuthService(private val jwtService: JwtService) {

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val allowedCategories = setOf(
        "CAFE", "GAS_STATION", "PARKING", "ATM", "SHOP", "TRANSPORT", "PARK", "OTHER"
    )

    suspend fun register(request: RegisterRequest): AuthResponse {
        val name = request.name.trim()
        val email = request.email.trim().lowercase()
        val password = request.password

        if (name.length < 2) throw ValidationException("Введіть ім'я (щонайменше 2 символи)")
        if (!emailRegex.matches(email)) throw ValidationException("Введіть дійсну електронну адресу")
        if (password.length < 6 || password.none { it.isLetter() } || password.none { it.isDigit() }) {
            throw ValidationException("Пароль має містити щонайменше 6 символів, літери та цифри")
        }

        val user = dbQuery {
            val exists = UsersTable.selectAll().where { UsersTable.email eq email }.any()
            if (exists) throw ConflictException("Акаунт із цією електронною адресою вже існує")

            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hash(password, salt)
            val now = System.currentTimeMillis()

            val newId = UsersTable.insert {
                it[UsersTable.name] = name
                it[UsersTable.email] = email
                it[UsersTable.passwordHash] = hash
                it[UsersTable.salt] = salt
                it[UsersTable.createdAt] = now
            } get UsersTable.id

            UserDto(id = newId, name = name, email = email, createdAt = now)
        }

        return AuthResponse(token = jwtService.generateToken(user.id, user.email), user = user)
    }

    suspend fun login(request: LoginRequest): AuthResponse {
        val email = request.email.trim().lowercase()
        val password = request.password

        if (email.isBlank() || password.isEmpty()) {
            throw ValidationException("Введіть електронну адресу та пароль")
        }

        val user = dbQuery {
            val row = UsersTable.selectAll().where { UsersTable.email eq email }.singleOrNull()
                ?: throw UnauthorizedException("Неправильна електронна адреса або пароль")

            val valid = PasswordHasher.verify(
                password = password,
                saltBase64 = row[UsersTable.salt],
                expectedHash = row[UsersTable.passwordHash]
            )
            if (!valid) throw UnauthorizedException("Неправильна електронна адреса або пароль")

            row.toUserDto()
        }

        return AuthResponse(token = jwtService.generateToken(user.id, user.email), user = user)
    }

    suspend fun getProfile(userId: Long): ProfileResponse = dbQuery {
        val user = UsersTable.selectAll().where { UsersTable.id eq userId }.singleOrNull()?.toUserDto()
            ?: throw NotFoundException("Користувача не знайдено")
        val savedCount = SavedPlacesTable.selectAll().where { SavedPlacesTable.userId eq userId }.count().toInt()
        ProfileResponse(user = user, savedPlacesCount = savedCount)
    }

    suspend fun listSavedPlaces(userId: Long): List<SavedPlaceDto> = dbQuery {
        SavedPlacesTable.selectAll()
            .where { SavedPlacesTable.userId eq userId }
            .orderBy(SavedPlacesTable.createdAt, SortOrder.DESC)
            .map { it.toSavedPlaceDto() }
    }

    suspend fun savePlace(userId: Long, request: CreateSavedPlaceRequest): SavedPlaceDto {
        val name = request.name.trim()
        if (name.isBlank()) throw ValidationException("Введіть назву місця")
        validateCoords(request.latitude, request.longitude)
        val category = request.category.uppercase().takeIf { it in allowedCategories } ?: "OTHER"

        return dbQuery {
            val existing = SavedPlacesTable.selectAll().where {
                (SavedPlacesTable.userId eq userId) and
                        (SavedPlacesTable.latitude eq request.latitude) and
                        (SavedPlacesTable.longitude eq request.longitude)
            }.singleOrNull()

            if (existing != null) return@dbQuery existing.toSavedPlaceDto()

            val now = System.currentTimeMillis()
            val id = SavedPlacesTable.insert {
                it[SavedPlacesTable.userId] = userId
                it[SavedPlacesTable.name] = name
                it[SavedPlacesTable.address] = request.address.trim()
                it[SavedPlacesTable.latitude] = request.latitude
                it[SavedPlacesTable.longitude] = request.longitude
                it[SavedPlacesTable.category] = category
                it[SavedPlacesTable.note] = request.note?.trim()
                it[SavedPlacesTable.createdAt] = now
            } get SavedPlacesTable.id

            SavedPlaceDto(
                id = id,
                name = name,
                address = request.address.trim(),
                latitude = request.latitude,
                longitude = request.longitude,
                category = category,
                note = request.note?.trim(),
                createdAt = now
            )
        }
    }

    suspend fun deleteSavedPlace(userId: Long, placeId: Long) {
        val deleted = dbQuery {
            SavedPlacesTable.deleteWhere {
                (SavedPlacesTable.userId eq userId) and (SavedPlacesTable.id eq placeId)
            }
        }
        if (deleted == 0) throw NotFoundException("Збережене місце не знайдено")
    }

    suspend fun deleteSavedPlaceByCoords(userId: Long, latitude: Double, longitude: Double) {
        validateCoords(latitude, longitude)
        dbQuery {
            SavedPlacesTable.deleteWhere {
                (SavedPlacesTable.userId eq userId) and
                        (SavedPlacesTable.latitude eq latitude) and
                        (SavedPlacesTable.longitude eq longitude)
            }
        }
    }

    suspend fun listSearchHistory(userId: Long, limit: Int = 20): List<SearchHistoryDto> = dbQuery {
        SearchHistoryTable.selectAll()
            .where { SearchHistoryTable.userId eq userId }
            .orderBy(SearchHistoryTable.searchedAt, SortOrder.DESC)
            .limit(limit.coerceIn(1, 50))
            .map { it.toSearchHistoryDto() }
    }

    suspend fun addSearchHistory(userId: Long, request: CreateSearchHistoryRequest): SearchHistoryDto {
        val placeName = request.placeName.trim()
        val query = request.query.trim().ifBlank { placeName }
        if (placeName.isBlank()) throw ValidationException("Введіть назву місця")
        validateCoords(request.latitude, request.longitude)

        return dbQuery {
            // Видаляємо попередній запис для цього місця і залишаємо 20 останніх записів.
            SearchHistoryTable.deleteWhere {
                (SearchHistoryTable.userId eq userId) and (SearchHistoryTable.placeName eq placeName)
            }

            val now = System.currentTimeMillis()
            val id = SearchHistoryTable.insert {
                it[SearchHistoryTable.userId] = userId
                it[SearchHistoryTable.query] = query
                it[SearchHistoryTable.placeName] = placeName
                it[SearchHistoryTable.address] = request.address.trim()
                it[SearchHistoryTable.latitude] = request.latitude
                it[SearchHistoryTable.longitude] = request.longitude
                it[SearchHistoryTable.searchedAt] = now
            } get SearchHistoryTable.id

            val keepIds = SearchHistoryTable.selectAll()
                .where { SearchHistoryTable.userId eq userId }
                .orderBy(SearchHistoryTable.searchedAt, SortOrder.DESC)
                .limit(20)
                .map { it[SearchHistoryTable.id] }

            if (keepIds.isNotEmpty()) {
                SearchHistoryTable.deleteWhere {
                    (SearchHistoryTable.userId eq userId) and (SearchHistoryTable.id notInList keepIds)
                }
            }

            SearchHistoryDto(
                id = id,
                query = query,
                placeName = placeName,
                address = request.address.trim(),
                latitude = request.latitude,
                longitude = request.longitude,
                searchedAt = now
            )
        }
    }

    suspend fun clearSearchHistory(userId: Long) {
        dbQuery {
            SearchHistoryTable.deleteWhere { SearchHistoryTable.userId eq userId }
        }
    }

    private fun validateCoords(lat: Double, lon: Double) {
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            throw ValidationException("Неправильні координати")
        }
    }

    private fun ResultRow.toUserDto() = UserDto(
        id = this[UsersTable.id],
        name = this[UsersTable.name],
        email = this[UsersTable.email],
        createdAt = this[UsersTable.createdAt]
    )

    private fun ResultRow.toSavedPlaceDto() = SavedPlaceDto(
        id = this[SavedPlacesTable.id],
        name = this[SavedPlacesTable.name],
        address = this[SavedPlacesTable.address],
        latitude = this[SavedPlacesTable.latitude],
        longitude = this[SavedPlacesTable.longitude],
        category = this[SavedPlacesTable.category],
        note = this[SavedPlacesTable.note],
        createdAt = this[SavedPlacesTable.createdAt]
    )

    private fun ResultRow.toSearchHistoryDto() = SearchHistoryDto(
        id = this[SearchHistoryTable.id],
        query = this[SearchHistoryTable.query],
        placeName = this[SearchHistoryTable.placeName],
        address = this[SearchHistoryTable.address],
        latitude = this[SearchHistoryTable.latitude],
        longitude = this[SearchHistoryTable.longitude],
        searchedAt = this[SearchHistoryTable.searchedAt]
    )
}