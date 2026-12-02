package dev.jakubzika.befair.data.db

import dev.jakubzika.befair.AppConfig
import dev.jakubzika.befair.ConfigReader

/**
 * Connection settings for the PostgreSQL database.
 *
 * In DEV, missing values fall back to the local development database so
 * `./gradlew :server:run` works against a freshly started Postgres. In PROD the URL, user and
 * password are mandatory: the server refuses to start rather than guess.
 */
data class DatabaseConfig(
    val url: String,
    val user: String,
    val password: String,
    val maxPoolSize: Int = DEFAULT_MAX_POOL_SIZE,
) {
    companion object {
        /** Development-only fallbacks; never applied in production. */
        private const val DEV_URL = "jdbc:postgresql://localhost:5432/befair"
        private const val DEV_USER = "befair"
        private const val DEV_PASSWORD = "befair"

        /**
         * Hikari's own default is 10. Netty serves requests from a bounded worker pool and
         * every repository call is a short transaction, so 10 connections per instance keeps
         * the pool well under Postgres' default `max_connections` of 100 even with a few
         * replicas running.
         */
        private const val DEFAULT_MAX_POOL_SIZE = 10

        /** Reads and validates configuration from the process environment. */
        fun fromEnv(): DatabaseConfig {
            val reader = ConfigReader(AppConfig.envFrom())
            return read(reader).also { reader.verify() }
        }

        /** Reads through [reader]; problems are collected there for [ConfigReader.verify]. */
        fun read(reader: ConfigReader): DatabaseConfig = DatabaseConfig(
            url = reader.required("DATABASE_URL", DEV_URL),
            user = reader.required("DATABASE_USER", DEV_USER),
            password = reader.required("DATABASE_PASSWORD", DEV_PASSWORD),
            maxPoolSize = reader.optional("DATABASE_MAX_POOL_SIZE")?.toIntOrNull()
                ?: DEFAULT_MAX_POOL_SIZE,
        )
    }
}
