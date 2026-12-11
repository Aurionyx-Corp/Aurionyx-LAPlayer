import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.io.DataOutputStream
import javax.imageio.ImageIO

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
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Reuse the real LAPlayer Android launcher artwork for the Windows installer icon.
// The ICO contains the original PNG payload, so no third-party icon converter is needed.
val launcherPng = rootProject.file("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png")
val generatedWindowsIcon = layout.buildDirectory.file("generated/windows/LAPlayer.ico")
val generateWindowsIcon by tasks.registering {
    inputs.file(launcherPng)
    outputs.file(generatedWindowsIcon)

    doLast {
        require(launcherPng.isFile) { "LAPlayer launcher artwork was not found: $launcherPng" }
        val image = ImageIO.read(launcherPng)
            ?: error("Unable to read LAPlayer launcher artwork: $launcherPng")
        val pngBytes = launcherPng.readBytes()
        val iconFile = generatedWindowsIcon.get().asFile
        iconFile.parentFile.mkdirs()

        DataOutputStream(iconFile.outputStream().buffered()).use { out ->
            fun writeLe16(value: Int) {
                out.writeByte(value and 0xFF)
                out.writeByte((value ushr 8) and 0xFF)
            }
            fun writeLe32(value: Int) {
                out.writeByte(value and 0xFF)
                out.writeByte((value ushr 8) and 0xFF)
                out.writeByte((value ushr 16) and 0xFF)
                out.writeByte((value ushr 24) and 0xFF)
            }

            // ICONDIR: one image, followed by an ICONDIRENTRY and the embedded PNG.
            writeLe16(0)
            writeLe16(1)
            writeLe16(1)
            out.writeByte(if (image.width >= 256) 0 else image.width)
            out.writeByte(if (image.height >= 256) 0 else image.height)
            out.writeByte(0)
            out.writeByte(0)
            writeLe16(1)
            writeLe16(32)
            writeLe32(pngBytes.size)
            writeLe32(22)
            out.write(pngBytes)
        }
    }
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

            // Bundles staged Windows native runtimes under app/resources/windows/.
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))

            windows {
                iconFile.set(generatedWindowsIcon.get().asFile)
                menuGroup = "LAPlayer"
                shortcut = true
                perUserInstall = true
                upgradeUuid = "8d91c742-9c35-4d8d-b2b0-5d90a8c4e120"
            }
        }
    }
}

// Ensure jpackage and the desktop classpath both receive the same original LAPlayer artwork.
tasks.withType<org.gradle.language.jvm.tasks.ProcessResources>().configureEach {
    from(launcherPng) { rename { "laplayer-icon.png" } }
}
tasks.matching { it.name == "packageExe" || it.name == "packageMsi" }
    .configureEach { dependsOn(generateWindowsIcon) }
