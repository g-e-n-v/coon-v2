buildscript {
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    }
}

plugins {
    alias(libs.plugins.coon.android.application)
    alias(libs.plugins.coon.ktlint)
    alias(libs.plugins.coon.detekt)
}

android {
    namespace = "app.coon"
    useLibrary("android.car")
    compileSdk =
        libs.versions.compileSdk
            .get()
            .toInt()

    defaultConfig {
        applicationId = "app.coon"
        minSdk = 28
        targetSdk = 28
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += "arm64-v8a" }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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
        aidl = true // Vendor IConnectionManager stubs for the NJDA projection stack (ADR-0023).
    }

    lint {
        abortOnError = true
        disable +=
            listOf(
                "AndroidGradlePluginVersion",
                "ChromeOsAbiSupport",
                "DiscouragedApi",
                "ExpiredTargetSdkVersion",
                "MissingApplicationIcon",
            )
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom("$rootDir/config/detekt.yml")
}

dependencies {
    testImplementation(libs.junit)
}
