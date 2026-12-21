plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.androidvip.ddgui"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.androidvip.ddgui"
        minSdk = 24
        targetSdk = 37
        versionCode = 8
        versionName = "2.1.1"
        androidResources {
            localeFilters.addAll(listOf("en", "de", "pt-rBR"))
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        release {
            isShrinkResources = true
            isMinifyEnabled = true
            isCrunchPngs = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "proguard-kt.pro"
            )
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/**",
                "/androidsupportmultidexversion.txt",
                "/org/bouncycastle/**",
                "/kotlin/**",
                "/kotlinx/**",
                "/okhttp3/**"
            )
        }
    }

    compileOptions {
        targetCompatibility = JavaVersion.VERSION_11
        sourceCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(fileTree("libs") { include("*.jar") })
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":shared-ui"))
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.material)
    implementation(libs.koin.android)

    debugImplementation(libs.compose.ui.tooling)
}
