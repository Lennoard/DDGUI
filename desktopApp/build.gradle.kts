import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":shared-ui"))
    implementation(compose.desktop.currentOs)
    implementation(libs.coroutines.swing)
    implementation(libs.koin.core)
}

compose.desktop {
    application {
        mainClass = "com.androidvip.ddgui.desktop.MainKt"

        nativeDistributions {
            modules("jdk.unsupported")
            targetFormats(
                TargetFormat.Deb,
                TargetFormat.Rpm,
                TargetFormat.AppImage
            )
            packageName = "dd-gui"
            packageVersion = "2.1.1"
            description = "Graphical interface for running the dd command"
            vendor = "Android VIP"
            licenseFile.set(rootProject.file("LICENSE.md"))

            linux {
                menuGroup = "Utility"
                appCategory = "Utility"
                debMaintainer = "lennoardrai@gmail.com"
                rpmLicenseType = "MIT"
                iconFile.set(project.file("src/main/resources/icon.png"))
            }
        }
    }
}
