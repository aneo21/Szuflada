plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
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
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // SHA-1 of the debug keystore as base64, see docs/PLAN.md.
            manifestPlaceholders["msalSignatureHash"] = "/V8xAyZktc/PMiTxHSZTVt4COE4="
        }
        release {
            // Fill in with the hash of the release signing key before publishing.
            manifestPlaceholders["msalSignatureHash"] = "RELEASE_SIGNATURE_HASH_NOT_SET"
            // For local tests of the optimized build only: ./gradlew assembleRelease -PreleaseWithDebugKey
            // signs it with the debug key, so it installs over the debug app and OneDrive sign-in works.
            if (providers.gradleProperty("releaseWithDebugKey").isPresent) {
                signingConfig = signingConfigs.getByName("debug")
                manifestPlaceholders["msalSignatureHash"] = "/V8xAyZktc/PMiTxHSZTVt4COE4="
            }
            // Shrink and optimize the whole app. Limiting it to some packages (packageScope) made R8
            // rename Kotlin classes that code outside the scope still extends, and the app crashed at start.
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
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