package ua.kpi.mapapp.server.config

// Типові значення призначені лише для локальної розробки.
data class AppConfig(
    val serverPort: Int,
    val dbUrl: String,
    val dbUser: String,
    val dbPassword: String,
    val jwtSecret: String,
    val jwtIssuer: String,
    val jwtAudience: String,
    val jwtExpiresMs: Long,
    val stadiaApiKey: String
) {
    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()): AppConfig {
            val host = env["DB_HOST"] ?: "localhost"
            val port = env["DB_PORT"] ?: "5432"
            val dbName = env["DB_NAME"] ?: "mapapp"
            val defaultUrl = "jdbc:postgresql://$host:$port/$dbName"

            return AppConfig(
                serverPort = env["SERVER_PORT"]?.toIntOrNull() ?: 8080,
                dbUrl = env["DATABASE_URL"] ?: defaultUrl,
                dbUser = env["DB_USER"] ?: "mapapp_user",
                dbPassword = env["DB_PASSWORD"] ?: "mapapp_pass",
                jwtSecret = env["JWT_SECRET"] ?: "dev_local_jwt_secret_key_change_in_prod_32",
                jwtIssuer = env["JWT_ISSUER"] ?: "ua.kpi.mapapp.server",
                jwtAudience = env["JWT_AUDIENCE"] ?: "mapapp-android",
                jwtExpiresMs = env["JWT_EXPIRES_MS"]?.toLongOrNull() ?: 30L * 24 * 60 * 60 * 1000,
                stadiaApiKey = env["STADIA_API_KEY"].orEmpty()
            )
        }
    }
}