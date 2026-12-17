import java.util.Locale

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val buildNumberText = providers.gradleProperty("buildNumber").orNull
    ?: System.getenv("BUILD_NUMBER")
    ?: rootProject.file("build-number.txt").let { file ->
        if (file.isFile) file.readText().trim() else "0"
    }.ifBlank { "0" }
val buildNumber = (buildNumberText.toIntOrNull() ?: 0).coerceAtLeast(0)
// Version scheme: 0.71 + build / 100, shown with two decimals.
// build 0 -> 0.71, build 1 -> 0.72, ..., build 29 -> 1.00, build 30 -> 1.01.
val versionHundredths = 71 + buildNumber
val computedVersionName = String.format(Locale.US, "%d.%02d", versionHundredths / 100, versionHundredths % 100)
// The previous 0.6+1 release used versionCode 1; this lineage starts at 2.
val computedVersionCode = 2 + buildNumber

android {
    namespace = "com.powerremote.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.powerremote.app"
        minSdk = 26
        targetSdk = 37
        versionCode = computedVersionCode
        versionName = computedVersionName
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.json)
}
