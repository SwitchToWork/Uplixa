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

/**
 * jpackage only builds for the machine it runs on, so the formats are chosen here rather than
 * asked for everywhere: an .exe and an .msi on Windows, a .deb, an .rpm and an AppImage on Linux.
 * The AppImage is the one that runs on any distribution — the others are for people whose package
 * manager prefers them.
 */
val onWindows = System.getProperty("os.name").startsWith("Windows")

compose.desktop {
    application {
        mainClass = "com.uplixa.desktop.MainKt"

        nativeDistributions {
            targetFormats(
                *(
                    if (onWindows) {
                        arrayOf(TargetFormat.Exe, TargetFormat.Msi)
                    } else {
                        arrayOf(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.AppImage)
                    }
                    )
            )
            packageName = "Uplixa"
            packageVersion = "1.0.0"
            // Every module the runtime could ask for, so an install is never short of one.
            includeAllModules = true
            description = "Upload to nine free hosts, download straight from a link."
            vendor = "SwitchToWork"
            copyright = "© 2026 MockUpToAlive · GPL-3.0"

            linux {
                iconFile.set(project.file("icons/icon.png"))
                menuGroup = "Utility"
                appCategory = "Utility"
                // The name the launcher and `which` see.
                packageName = "uplixa"
            }
            windows {
                iconFile.set(project.file("icons/icon.ico"))
                menuGroup = "Uplixa"
                shortcut = true
                // Per-user, into %LOCALAPPDATA%: an installer that never asks Windows for
                // elevation cannot fail with 2503, which is Windows Installer being denied a
                // privileged write.
                // Stable id, so an install over an older one replaces it instead of adding a second.
                upgradeUuid = "6F1C2B54-2B4E-4A1E-9E5B-7A0E9C3D4F21"
                // Offered when someone runs the .exe: per-user install, no admin prompt.
                perUserInstall = true
                dirChooser = true
            }
        }
    }
}
