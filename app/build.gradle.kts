import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.uplixam3e"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.uplixam3e"
        // COUI-Kit (ColorOS 17 look) needs Android 12 and up.
        minSdk = 31
        targetSdk = 36
        // The public version restarts at 1.0.0 with the rebrand. versionCode must keep climbing:
        // Android refuses to install a build whose code is lower than the one already there.
        versionCode = 40
        versionName = "1.0.0"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            // The same key every time, so an update installs over the installed app.
            val props = Properties()
            val file = rootProject.file("keystore.properties")
            if (file.exists()) {
                file.inputStream().use { props.load(it) }
            }
            storeFile = rootProject.file(props.getProperty("storeFile", "release.keystore"))
            storeType = props.getProperty("storeType", "PKCS12")
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signed with the release key when it is present; a debug-signed release would not
            // update an installed copy.
            signingConfig =
                if (rootProject.file("keystore.properties").exists()) {
                    signingConfigs.getByName("release")
                } else {
                    signingConfigs.getByName("debug")
                }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // So the About page can print the version it was built as, rather than a literal that drifts.
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    // Material 3 expressive shapes: the cookie polygons the panels morph between.
    implementation(libs.androidx.graphics.shapes)
    // SSH and SFTP: pulling a finished build off a Linux box.
    implementation("com.github.mwiede:jsch:2.28.9")
    // COUI-Kit: the ColorOS 17 look — capsule buttons, material blending, following light.
    implementation("io.github.itoseo:coui:17.0.3")

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
}
