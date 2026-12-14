package ua.kpi.mapapp.server.modules.poi

import ua.kpi.mapapp.server.config.DatabaseFactory.withJdbcTransaction
import ua.kpi.mapapp.server.plugins.ForbiddenException
import ua.kpi.mapapp.server.plugins.NotFoundException
import ua.kpi.mapapp.server.plugins.ValidationException
import java.sql.ResultSet
import java.util.UUID

class PoiAlertService {

    private val allowedPoiTypes = setOf(
        "CAFE", "GAS_STATION", "PARKING", "ATM", "SHOP", "TRANSPORT", "PARK", "OTHER"
    )
    private val allowedAlertTypes = setOf(
        "ACCIDENT", "TRAFFIC_JAM", "ROADWORK", "ROAD_CLOSED", "HAZARD"
    )

    suspend fun listPois(
        minLat: Double?,
        maxLat: Double?,
        minLon: Double?,
        maxLon: Double?,
        type: String?
    ): List<PoiDto> = withJdbcTransaction { conn ->
        val hasBounds = minLat != null && maxLat != null && minLon != null && maxLon != null
        val normalizedType = type?.uppercase()?.takeIf { it in allowedPoiTypes }

        val sql = buildString {
            append(
                """
                SELECT id, name, type, latitude, longitude, address, description, author_id, updated_at
                FROM pois
                WHERE 1=1
                """.trimIndent()
            )
            if (hasBounds) append(" AND latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?")
            if (normalizedType != null) append(" AND type = ?")
            append(" ORDER BY updated_at DESC LIMIT 100")
        }

        conn.prepareStatement(sql).use { stmt ->
            var idx = 1
            if (hasBounds) {
                stmt.setDouble(idx++, minLat!!)
                stmt.setDouble(idx++, maxLat!!)
                stmt.setDouble(idx++, minLon!!)
                stmt.setDouble(idx++, maxLon!!)
            }
            if (normalizedType != null) {
                stmt.setString(idx, normalizedType)
            }
            stmt.executeQuery().use { rs ->
                buildList {
                    while (rs.next()) add(rs.toPoiDto())
                }
            }
        }
    }

    suspend fun createPoi(userId: Long, request: CreatePoiRequest): PoiDto {
        val name = request.name.trim()
        if (name.length !in 2..120) throw ValidationException("Назва точки інтересу має містити від 2 до 120 символів")
        validateCoords(request.latitude, request.longitude)
        val type = request.type.uppercase().takeIf { it in allowedPoiTypes }
            ?: throw ValidationException("Невідома категорія точки інтересу")

        val id = "user_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val address = request.address.trim()
        val description = request.description.trim()

        withJdbcTransaction { conn ->
            val sql = """
                INSERT INTO pois (id, name, type, latitude, longitude, location, address, description, author_id, updated_at)
                VALUES (?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?, ?, ?, ?)
            """.trimIndent()
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, id)
                stmt.setString(2, name)
                stmt.setString(3, type)
                stmt.setDouble(4, request.latitude)
                stmt.setDouble(5, request.longitude)
                stmt.setDouble(6, request.longitude)
                stmt.setDouble(7, request.latitude)
                stmt.setString(8, address)
                stmt.setString(9, description)
                stmt.setLong(10, userId)
                stmt.setLong(11, now)
                stmt.executeUpdate()
            }
        }

        return PoiDto(
            id = id,
            name = name,
            type = type,
            latitude = request.latitude,
            longitude = request.longitude,
            address = address,
            description = description,
            authorId = userId.toString(),
            updatedAt = now
        )
    }

    suspend fun updatePoi(userId: Long, poiId: String, request: UpdatePoiRequest): PoiDto {
        val name = request.name.trim()
        if (name.length !in 2..120) throw ValidationException("Назва точки інтересу має містити від 2 до 120 символів")
        val type = request.type.uppercase().takeIf { it in allowedPoiTypes }
            ?: throw ValidationException("Невідома категорія точки інтересу")
        val address = request.address.trim()
        val description = request.description.trim()
        val now = System.currentTimeMillis()

        return withJdbcTransaction { conn ->
            val existing = findPoiById(conn, poiId)
                ?: throw NotFoundException("Точку інтересу не знайдено")
            if (existing.authorId != userId.toString()) {
                throw ForbiddenException("Редагувати можна лише власні точки інтересу")
            }

            conn.prepareStatement(
                "UPDATE pois SET name = ?, type = ?, address = ?, description = ?, updated_at = ? WHERE id = ?"
            ).use { stmt ->
                stmt.setString(1, name)
                stmt.setString(2, type)
                stmt.setString(3, address)
                stmt.setString(4, description)
                stmt.setLong(5, now)
                stmt.setString(6, poiId)
                stmt.executeUpdate()
            }

            existing.copy(
                name = name,
                type = type,
                address = address,
                description = description,
                updatedAt = now
            )
        }
    }

    suspend fun deletePoi(userId: Long, poiId: String) {
        withJdbcTransaction { conn ->
            val existing = findPoiById(conn, poiId)
                ?: throw NotFoundException("Точку інтересу не знайдено")
            if (existing.authorId != userId.toString()) {
                throw ForbiddenException("Видаляти можна лише власні точки інтересу")
            }
            conn.prepareStatement("DELETE FROM pois WHERE id = ?").use { stmt ->
                stmt.setString(1, poiId)
                stmt.executeUpdate()
            }
        }
    }

    suspend fun listAlerts(
        minLat: Double?,
        maxLat: Double?,
        minLon: Double?,
        maxLon: Double?
    ): List<AlertDto> = withJdbcTransaction { conn ->
        val hasBounds = minLat != null && maxLat != null && minLon != null && maxLon != null
        val sql = buildString {
            append(
                """
                SELECT id, type, latitude, longitude, description, author_id, timestamp
                FROM alerts
                WHERE 1=1
                """.trimIndent()
            )
            if (hasBounds) append(" AND latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?")
            append(" ORDER BY timestamp DESC LIMIT 100")
        }

        conn.prepareStatement(sql).use { stmt ->
            if (hasBounds) {
                stmt.setDouble(1, minLat!!)
                stmt.setDouble(2, maxLat!!)
                stmt.setDouble(3, minLon!!)
                stmt.setDouble(4, maxLon!!)
            }
            stmt.executeQuery().use { rs ->
                buildList {
                    while (rs.next()) add(rs.toAlertDto())
                }
            }
        }
    }

    suspend fun createAlert(userId: Long, request: CreateAlertRequest): AlertDto {
        val type = request.type.uppercase().takeIf { it in allowedAlertTypes }
            ?: throw ValidationException("Невідомий тип дорожнього попередження")
        validateCoords(request.latitude, request.longitude)
        val description = request.description.trim()
        if (description.length !in 3..250) {
            throw ValidationException("Опис дорожнього попередження має містити від 3 до 250 символів")
        }

        val id = request.id?.trim()?.takeIf { it.isNotBlank() && it.length <= 64 }
            ?: "alert_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()

        withJdbcTransaction { conn ->
            val sql = """
                INSERT INTO alerts (id, type, latitude, longitude, location, description, author_id, timestamp)
                VALUES (?, ?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING
            """.trimIndent()
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, id)
                stmt.setString(2, type)
                stmt.setDouble(3, request.latitude)
                stmt.setDouble(4, request.longitude)
                stmt.setDouble(5, request.longitude)
                stmt.setDouble(6, request.latitude)
                stmt.setString(7, description)
                stmt.setLong(8, userId)
                stmt.setLong(9, now)
                stmt.executeUpdate()
            }
        }

        return AlertDto(
            id = id,
            type = type,
            latitude = request.latitude,
            longitude = request.longitude,
            description = description,
            authorId = userId.toString(),
            timestamp = now
        )
    }

    suspend fun deleteAlert(userId: Long, alertId: String) {
        withJdbcTransaction { conn ->
            val authorId = conn.prepareStatement("SELECT author_id FROM alerts WHERE id = ?").use { stmt ->
                stmt.setString(1, alertId)
                stmt.executeQuery().use { rs -> if (rs.next()) rs.getLong("author_id") else null }
            } ?: throw NotFoundException("Дорожнє попередження не знайдено")

            if (authorId != userId) {
                throw ForbiddenException("Видаляти можна лише власні дорожні попередження")
            }

            conn.prepareStatement("DELETE FROM alerts WHERE id = ?").use { stmt ->
                stmt.setString(1, alertId)
                stmt.executeUpdate()
            }
        }
    }

    private fun findPoiById(conn: java.sql.Connection, poiId: String): PoiDto? =
        conn.prepareStatement(
            "SELECT id, name, type, latitude, longitude, address, description, author_id, updated_at FROM pois WHERE id = ?"
        ).use { stmt ->
            stmt.setString(1, poiId)
            stmt.executeQuery().use { rs -> if (rs.next()) rs.toPoiDto() else null }
        }

    private fun validateCoords(lat: Double, lon: Double) {
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            throw ValidationException("Неправильні координати")
        }
    }

    private fun ResultSet.toPoiDto() = PoiDto(
        id = getString("id"),
        name = getString("name"),
        type = getString("type"),
        latitude = getDouble("latitude"),
        longitude = getDouble("longitude"),
        address = getString("address"),
        description = getString("description"),
        authorId = getLong("author_id").toString(),
        updatedAt = getLong("updated_at")
    )

    private fun ResultSet.toAlertDto() = AlertDto(
        id = getString("id"),
        type = getString("type"),
        latitude = getDouble("latitude"),
        longitude = getDouble("longitude"),
        description = getString("description"),
        authorId = getLong("author_id").toString(),
        timestamp = getLong("timestamp")
    )
}