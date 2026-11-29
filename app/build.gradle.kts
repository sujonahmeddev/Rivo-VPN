plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// Optional release signing — only wired when the environment provides the material.
// Never hardcode credentials. See README.md "Release signing" for the exact
// GitHub Secrets this build reads.
val releaseStoreFile: String? = System.getenv("RELEASE_KEYSTORE_FILE")
val releaseStorePassword: String? = System.getenv("RELEASE_KEYSTORE_PASSWORD")
val releaseKeyAlias: String? = System.getenv("RELEASE_KEY_ALIAS")
val releaseKeyPassword: String? = System.getenv("RELEASE_KEY_PASSWORD")
val hasReleaseSigning = !releaseStoreFile.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        file(releaseStoreFile).exists()

android {
    namespace = "app.rivo.vpn"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.rivo.vpn"
        // Spec: Android 7.0 (API 24). Engines used (SSH/proxy) run fine on 24+.
        minSdk = 24
        targetSdk = 34
        versionCode = (System.getenv("VERSION_CODE") ?: "110").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "1.1.0"

        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                // CI keystore is PKCS#12 (generated with OpenSSL); be explicit so
                // the type never depends on the runner JDK's default.
                storeType = "PKCS12"
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            // R8 enabled for release (repo is private; obfuscation is defence
            // in depth, not a secrecy guarantee). Debug stays unminified so
            // debugging is unaffected. shrinkResources stays off: resource
            // shrinking cannot be verified without a device in this project.
            isMinifyEnabled = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                // No owner release key in CI/board yet: fall back to the standard
                // debug signing so the release APK is still installable/sharable.
                // Android forbids installing an unsigned APK. The moment the
                // owner sets RELEASE_KEYSTORE_* secrets this branch is bypassed
                // and every release is signed with the real key automatically.
                // NOTE: a debug-signed APK cannot be upgraded in place to a
                // real-key-signed one (different certificate) — uninstall first.
                signingConfig = signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }

    packaging {
        jniLibs {
            // CRITICAL: the dnstt client is EXECUTED as a standalone process
            // from applicationInfo.nativeLibraryDir (see DnsttRuntime), so its
            // .so must be extracted onto the filesystem at install time.
            // AGP 8 defaults useLegacyPackaging=false (extractNativeLibs=false):
            // the .so then stays inside the APK (dlopen-only), File.exists() in
            // nativeLibraryDir is false on every device, and the engine
            // honestly-but-wrongly reported "not bundled" (field bug, v1.1.3).
            // Legacy packaging stores the .so compressed and the installer
            // extracts it with execute permission — the only arrangement in
            // which a bundled binary can actually be run.
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/versions/**"
            excludes += "META-INF/INDEX.LIST"
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            // Full stack traces in CI logs: the compact one-line summaries hide the
            // actual assertion messages, which made remote diagnosis impossible.
            it.testLogging {
                events("passed", "failed", "skipped")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                showStandardStreams = false
            }
        }
    }
}

dependencies {
    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.navigation:navigation-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")

    // Background subscription auto-update

    // Persistence
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Serialization (RIVO container payload + metadata)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Real protocol engine dependency: JSch (pure Java SSH client, BSD-style Armor license)
    implementation("com.jcraft:jsch:0.1.55")

    // QR encode/decode (Apache-2.0) — decoding is done on still images, no camera dependency required

    // CI-downloaded, checksum-verified engine binaries (never committed to git)
    // .github/workflows/android-build.yml fetches AndroidLibXrayLite (v26.11.9) from the
    // official GitHub release of 2dust/AndroidLibXrayLite and verifies its SHA-256.

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
