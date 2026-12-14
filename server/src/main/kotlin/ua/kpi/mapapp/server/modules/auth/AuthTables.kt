package ua.kpi.mapapp.server.modules.auth

import org.jetbrains.exposed.sql.Table

object UsersTable : Table("users") {
    val id = long("id").autoIncrement()
    val name = varchar("name", 120)
    val email = varchar("email", 255).uniqueIndex()
    val passwordHash = varchar("password_hash", 255)
    val salt = varchar("salt", 64)
    val createdAt = long("created_at")

    override val primaryKey = PrimaryKey(id)
}

object SavedPlacesTable : Table("saved_places") {
    val id = long("id").autoIncrement()
    val userId = long("user_id").references(UsersTable.id)
    val name = varchar("name", 255)
    val address = text("address")
    val latitude = double("latitude")
    val longitude = double("longitude")
    val category = varchar("category", 32)
    val note = text("note").nullable()
    val createdAt = long("created_at")

    override val primaryKey = PrimaryKey(id)
}

object SearchHistoryTable : Table("search_history") {
    val id = long("id").autoIncrement()
    val userId = long("user_id").references(UsersTable.id)
    val query = varchar("query", 255)
    val placeName = varchar("place_name", 255)
    val address = text("address")
    val latitude = double("latitude")
    val longitude = double("longitude")
    val searchedAt = long("searched_at")

    override val primaryKey = PrimaryKey(id)
}