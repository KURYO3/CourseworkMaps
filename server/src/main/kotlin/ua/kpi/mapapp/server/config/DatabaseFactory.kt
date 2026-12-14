package ua.kpi.mapapp.server.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.slf4j.LoggerFactory
import java.sql.Connection

// Flyway має завершити міграції до підключення Exposed.
object DatabaseFactory {

    private val logger = LoggerFactory.getLogger(DatabaseFactory::class.java)
    private var dataSource: HikariDataSource? = null

    fun init(config: AppConfig, runMigrations: Boolean = true) {
        val hikariConfig = HikariConfig().apply {
            jdbcUrl = config.dbUrl
            username = config.dbUser
            password = config.dbPassword
            driverClassName = "org.postgresql.Driver"
            maximumPoolSize = 10
            minimumIdle = 2
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        }

        val ds = HikariDataSource(hikariConfig)
        dataSource = ds

        if (runMigrations) {
            logger.info("Запускаємо міграції Flyway...")
            Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load()
                .migrate()
        }

        Database.connect(ds)
        logger.info("Підключення до PostgreSQL налаштовано.")
    }

    fun isHealthy(): Boolean {
        val ds = dataSource ?: return false
        return runCatching {
            ds.connection.use { conn -> conn.isValid(2) }
        }.getOrDefault(false)
    }

    fun close() {
        dataSource?.close()
        dataSource = null
    }

    suspend fun <T> dbQuery(block: suspend () -> T): T =
        newSuspendedTransaction(Dispatchers.IO) { block() }

    // Транзакція JDBC для просторових запитів PostGIS і колонок JSONB.
    suspend fun <T> withJdbcTransaction(block: (Connection) -> T): T =
        withContext(Dispatchers.IO) {
            val ds = dataSource ?: error("База даних не ініціалізована")
            ds.connection.use { conn ->
                try {
                    val result = block(conn)
                    conn.commit()
                    result
                } catch (e: Throwable) {
                    runCatching { conn.rollback() }
                    throw e
                }
            }
        }
}