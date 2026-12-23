plugins {
    alias(libs.plugins.android.application) apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10" apply false
    // The desktop app: same Kotlin, Compose Multiplatform for Windows and Linux.
    kotlin("jvm") version "2.4.10" apply false
    id("org.jetbrains.compose") version "1.13.0" apply false
}
