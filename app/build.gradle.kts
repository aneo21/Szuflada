import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.aboutlibraries)
}

/** SHA-1 of the debug keystore as base64; the Azure app registration has a redirect for it. */
val debugSignatureHash = "/V8xAyZktc/PMiTxHSZTVt4COE4="

/**
 * Release signing lives outside the repository, in keystore.properties next to this project
 * (see docs/RELEASE.md). Without the file the release build is not signed.
 */
val releaseProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "io.github.aneo21.szuflada"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.aneo21.szuflada"
        minSdk = 34
        targetSdk = 37
        versionCode = 2
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseProperties.containsKey("storeFile")) {
            create("release") {
                storeFile = file(releaseProperties.getProperty("storeFile"))
                storePassword = releaseProperties.getProperty("storePassword")
                keyAlias = releaseProperties.getProperty("keyAlias")
                keyPassword = releaseProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["msalSignatureHash"] = debugSignatureHash
            buildConfigField("String", "MSAL_SIGNATURE_HASH", "\"$debugSignatureHash\"")
        }
        release {
            // The hash of the key the installed app is signed with. With Play App Signing this is
            // Google's app signing key, shown in Play Console, not the upload key.
            val releaseHash = releaseProperties.getProperty("msalSignatureHash") ?: "RELEASE_SIGNATURE_HASH_NOT_SET"
            manifestPlaceholders["msalSignatureHash"] = releaseHash
            buildConfigField("String", "MSAL_SIGNATURE_HASH", "\"$releaseHash\"")
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // For local tests of the optimized build only: ./gradlew assembleRelease -PreleaseWithDebugKey
            // signs it with the debug key, so it installs over the debug app and OneDrive sign-in works.
            if (providers.gradleProperty("releaseWithDebugKey").isPresent) {
                signingConfig = signingConfigs.getByName("debug")
                manifestPlaceholders["msalSignatureHash"] = debugSignatureHash
                buildConfigField("String", "MSAL_SIGNATURE_HASH", "\"$debugSignatureHash\"")
            }
            // Shrink and optimize the whole app. Limiting it to some packages (packageScope) made R8
            // rename Kotlin classes that code outside the scope still extends, and the app crashed at start.
            optimization {
                enable = true
            }
            // Symbol tables of the native libraries from dependencies, for Play Console crash reports.
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.reorderable)
    implementation(libs.androidx.palette)
    implementation(libs.microsoft.msal)
    implementation(libs.gson)
    implementation(libs.aboutlibraries.compose.m3)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}