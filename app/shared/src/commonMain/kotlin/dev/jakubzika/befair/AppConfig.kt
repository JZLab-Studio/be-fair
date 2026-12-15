package dev.jakubzika.befair

/**
 * Build-time configuration, supplied by each platform entry point from its native build system
 * (Android `BuildConfig`, iOS `Info.plist`) and handed to `AppContainer`.
 *
 * @property apiBaseUrl Base URL of the backend, without a trailing slash path (e.g. `https://api.example.com`).
 * @property isDebug `true` for DEV (debug) builds, `false` for PROD (release) builds.
 */
data class AppConfig(
    val apiBaseUrl: String,
    val isDebug: Boolean,
)
