import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.vlcj)
    implementation(libs.okhttp)
    implementation(libs.moshi.kotlin)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

compose.desktop {
    application {
        mainClass = "com.example.desktop.DesktopMainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "LAPlayer"
            packageVersion = "5.0.0"
            description = "LAPlayer 5 NEXT — HarmonyOS 7-inspired Audio & Video Player"
            vendor = "Aurionyx"

            // Bundles staged Windows native runtimes (resources/windows/vlc and resources/windows/ffmpeg)
            // inside the installed app's app/resources directory with zero manual PATH configuration.
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))

            windows {
                menuGroup = "LAPlayer"
                shortcut = true
                perUserInstall = true
                upgradeUuid = "8d91c742-9c35-4d8d-b2b0-5d90a8c4e120"
            }
        }
    }
}
