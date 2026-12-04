plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kotlinSerialization)
    application
}

group = "dev.jakubzika.befair"
version = "1.0.0"
application {
    mainClass.set("dev.jakubzika.befair.ApplicationKt")
}

// `./gradlew :server:run` is the zero-config DEV entry point. Nothing else sets APP_ENV, so
// the installed distribution (and the Docker image) defaults to production. Ktor development
// mode is derived from APP_ENV at startup in `main()`.
tasks.named<JavaExec>("run") {
    environment("APP_ENV", "development")
    environment("LOG_LEVEL", "DEBUG")
}

dependencies {
    implementation(projects.core)
    implementation(libs.logback)
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    implementation(libs.ktor.serverContentNegotiation)
    implementation(libs.ktor.serverAuth)
    implementation(libs.ktor.serverAuthJwt)
    implementation(libs.ktor.serverStatusPages)
    implementation(libs.ktor.serializationKotlinxJson)
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.postgresql)
    implementation(libs.hikari)
    implementation(libs.flyway.core)
    runtimeOnly(libs.flyway.postgresql)
    implementation(libs.bcrypt)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.ktor.client.contentNegotiation)
    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.testcontainers.postgresql)
}