package dev.jakubzika.befair

import androidx.compose.ui.window.ComposeUIViewController

/** Entry point called from Swift; [apiBaseUrl] and [isDebug] come from the Xcode build configuration. */
fun MainViewController(apiBaseUrl: String, isDebug: Boolean) =
    ComposeUIViewController { App(AppConfig(apiBaseUrl, isDebug)) }
