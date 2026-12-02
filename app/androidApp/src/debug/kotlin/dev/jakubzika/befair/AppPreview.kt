package dev.jakubzika.befair

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

// Debug-only: the preview tooling is a debugImplementation dependency, so it is absent in release.
@Preview
@Composable
fun AppAndroidPreview() {
    App(appConfig)
}
