package dev.jakubzika.befair

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AppConfigTest {
    private val goodSecret = "x".repeat(AppConfig.MIN_JWT_SECRET_LENGTH)
    private val prodEnv = mapOf(
        "JWT_SECRET" to goodSecret,
        "DATABASE_URL" to "jdbc:postgresql://db:5432/app",
        "DATABASE_USER" to "u",
        "DATABASE_PASSWORD" to "p",
    )

    private fun load(vars: Map<String, String>) = AppConfig.fromEnv { vars[it] }

    @Test
    fun `unset APP_ENV is production`() {
        assertEquals(Env.Production, load(prodEnv).env)
    }

    @Test
    fun `unknown APP_ENV is production`() {
        assertEquals(Env.Production, load(prodEnv + ("APP_ENV" to "staging")).env)
    }

    @Test
    fun `APP_ENV development is case-insensitive`() {
        assertEquals(Env.Development, load(mapOf("APP_ENV" to "Development")).env)
    }

    @Test
    fun `missing required values in production name every variable`() {
        val e = assertFailsWith<ConfigException> { load(emptyMap()) }
        listOf("JWT_SECRET", "DATABASE_URL", "DATABASE_USER", "DATABASE_PASSWORD").forEach {
            assertTrue(e.message!!.contains(it), "message should name $it: ${e.message}")
        }
    }

    @Test
    fun `blank value counts as missing in production`() {
        val e = assertFailsWith<ConfigException> { load(prodEnv + ("DATABASE_USER" to " ")) }
        assertTrue(e.message!!.contains("DATABASE_USER"))
    }

    @Test
    fun `missing values in development use defaults`() {
        val config = load(mapOf("APP_ENV" to "development"))
        assertEquals(AppConfig.DEV_JWT_SECRET, config.jwtSecret)
        assertEquals("jdbc:postgresql://localhost:5432/befair", config.database.url)
    }

    @Test
    fun `explicit values override development defaults`() {
        val config = load(mapOf("APP_ENV" to "development", "JWT_SECRET" to "custom"))
        assertEquals("custom", config.jwtSecret)
    }

    @Test
    fun `short JWT secret in production fails`() {
        val e = assertFailsWith<ConfigException> { load(prodEnv + ("JWT_SECRET" to "short")) }
        assertTrue(e.message!!.contains("JWT_SECRET"))
    }

    @Test
    fun `valid production config loads`() {
        val config = load(prodEnv + ("DATABASE_MAX_POOL_SIZE" to "5"))
        assertEquals(goodSecret, config.jwtSecret)
        assertEquals(5, config.database.maxPoolSize)
    }
}
