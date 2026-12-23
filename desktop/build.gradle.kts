import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
}

compose.desktop {
    application {
        mainClass = "com.uplixa.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.AppImage)
            packageName = "Uplixa"
            packageVersion = "1.0.0"
            description = "Upload to twelve free hosts, download straight from a link."
            vendor = "SwitchToWork"

            linux {
                menuGroup = "Utility"
                appCategory = "Utility"
            }
            windows {
                menuGroup = "Uplixa"
                shortcut = true
                // Stable id, so an install over an older one replaces it instead of adding a second.
                upgradeUuid = "6F1C2B54-2B4E-4A1E-9E5B-7A0E9C3D4F21"
            }
        }
    }
}
