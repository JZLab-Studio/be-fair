import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

// ---- DEV / PROD configuration -------------------------------------------------------------
// DEV (debug): http://10.0.2.2:8080 (emulator -> host). Override for a physical device with
//   `befair.apiBaseUrl=http://192.168.x.x:8080` in local.properties or as -Pbefair.apiBaseUrl=...
// PROD (release): HTTPS URL taken from the BEFAIR_PROD_API_BASE_URL environment variable
//   (or -Pbefair.prodApiBaseUrl=...). Release packaging fails while it is a placeholder / not https.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val prodUrlPlaceholder = "https://prod.invalid"
val devApiBaseUrl: String = (providers.gradleProperty("befair.apiBaseUrl").orNull
    ?: localProps.getProperty("befair.apiBaseUrl")
    ?: "http://10.0.2.2:8080").trim()
val prodApiBaseUrl: String = (providers.environmentVariable("BEFAIR_PROD_API_BASE_URL").orNull
    ?: providers.gradleProperty("befair.prodApiBaseUrl").orNull
    ?: prodUrlPlaceholder).trim()

gradle.taskGraph.whenReady {
    val releasePackaging = allTasks.any {
        it.project == project && Regex("^(assemble|bundle|package)Release$").matches(it.name)
    }
    if (releasePackaging) {
        check(prodApiBaseUrl != prodUrlPlaceholder && prodApiBaseUrl.startsWith("https://")) {
            "PROD build needs a real HTTPS API URL. Set BEFAIR_PROD_API_BASE_URL (or -Pbefair.prodApiBaseUrl) " +
                "to e.g. https://api.example.com. Current value: $prodApiBaseUrl"
        }
    }
}

android {
    namespace = "dev.jakubzika.befair"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "dev.jakubzika.befair"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    buildFeatures {
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("debug") {
            buildConfigField("String", "API_BASE_URL", "\"$devApiBaseUrl\"")
        }
        getByName("release") {
            buildConfigField("String", "API_BASE_URL", "\"$prodApiBaseUrl\"")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(projects.app.shared)
    implementation(libs.androidx.activity.compose)
    debugImplementation(compose.uiTooling)
}
