package dev.jakubzika.befair

import dev.jakubzika.befair.auth.JwtConfig
import dev.jakubzika.befair.data.db.DatabaseConfig

/**
 * Explicit configuration for tests, so they never depend on `APP_ENV`. The database config is
 * a placeholder: [TestDatabase.ensureReady] connects first and `DatabaseFactory.init` is
 * idempotent, so it is never used to connect.
 */
object TestConfig {
    const val JWT_SECRET = "test-only-jwt-secret-0123456789-abcdefghij"

    val appConfig = AppConfig(
        env = Env.Development,
        jwtSecret = JWT_SECRET,
        database = DatabaseConfig(url = "unused", user = "unused", password = "unused"),
    )
    val jwt = JwtConfig(JWT_SECRET)
}
