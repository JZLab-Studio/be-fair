package dev.jakubzika.befair

import dev.jakubzika.befair.data.db.DatabaseConfig

/** Runtime mode, selected by the `APP_ENV` environment variable. */
enum class Env { Development, Production }

/**
 * Thrown when required configuration is missing or invalid. The message names every offending
 * variable so a misconfigured deploy can be fixed in one pass.
 */
class ConfigException(message: String) : IllegalStateException(message)

/**
 * Reads configuration for one [Env], collecting problems instead of failing on the first one.
 * Call [verify] once everything has been read.
 */
class ConfigReader(
    val env: Env,
    private val getenv: (String) -> String? = System::getenv,
) {
    private val problems = mutableListOf<String>()

    /** Raw value of [name], or null when unset or blank. */
    fun optional(name: String): String? = getenv(name)?.takeIf { it.isNotBlank() }

    /**
     * The value of [name]. When it is unset, [devDefault] is used in [Env.Development] only;
     * in [Env.Production] the variable is recorded as missing.
     */
    fun required(name: String, devDefault: String): String {
        optional(name)?.let { return it }
        if (env == Env.Development) return devDefault
        problems += "$name is required in production but is not set"
        return ""
    }

    fun problem(message: String) {
        problems += message
    }

    /** Throws a [ConfigException] listing every recorded problem. */
    fun verify() {
        if (problems.isNotEmpty()) {
            throw ConfigException(
                "Invalid server configuration (APP_ENV=${env.name.lowercase()}):\n" +
                    problems.joinToString("\n") { " - $it" },
            )
        }
    }
}

/**
 * Everything that differs between DEV and PROD. Fail-safe: anything but `APP_ENV=development`
 * (case-insensitive), including unset, is [Env.Production].
 */
data class AppConfig(
    val env: Env,
    val jwtSecret: String,
    val database: DatabaseConfig,
) {
    companion object {
        const val MIN_JWT_SECRET_LENGTH = 32

        /** Clearly labelled, publicly known value: never valid in production. */
        const val DEV_JWT_SECRET = "dev-only-insecure-jwt-secret-do-not-use-in-production"

        fun envFrom(getenv: (String) -> String? = System::getenv): Env =
            if (getenv("APP_ENV")?.trim().equals("development", ignoreCase = true)) Env.Development
            else Env.Production

        fun fromEnv(getenv: (String) -> String? = System::getenv): AppConfig {
            val reader = ConfigReader(envFrom(getenv), getenv)
            val jwtSecret = reader.required("JWT_SECRET", DEV_JWT_SECRET)
            if (reader.env == Env.Production && jwtSecret.isNotEmpty() && jwtSecret.length < MIN_JWT_SECRET_LENGTH) {
                reader.problem("JWT_SECRET must be at least $MIN_JWT_SECRET_LENGTH characters")
            }
            if (reader.env == Env.Production && jwtSecret == DEV_JWT_SECRET) {
                reader.problem("JWT_SECRET must not use the publicly known development value in production")
            }
            val database = DatabaseConfig.read(reader)
            reader.verify()
            return AppConfig(reader.env, jwtSecret, database)
        }
    }
}
