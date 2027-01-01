plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kover)
}

// ---------------------------------------------------------------------------
// Optional cloud backend (see `.env.example`)
// ---------------------------------------------------------------------------
// The browser is fully on-device; these variables configure the planned backup/sync and
// AI-summary backend, which the ExtraOrbital CLI provisions into the git-ignored `.env`
// file: `npx --yes extraorbital provision . --source freebuff`. Export them before a build
// (`set -a && . ./.env && set +a`). The values themselves are never compiled into the APK.
val cloudDatabaseConfigured = System.getenv("POSTGRES_URL")?.isNotBlank() == true
val cloudCacheConfigured = System.getenv("REDIS_URL")?.isNotBlank() == true
val cloudStorageConfigured = System.getenv("S3_BUCKET")?.isNotBlank() == true
val cloudAiConfigured = System.getenv("OPENROUTER_API_KEY")?.isNotBlank() == true
val cloudAiUrl = System.getenv("OPENROUTER_BASE_URL")?.trim()?.ifEmpty { null } ?: "https://openrouter.ai/api/v1"
val cloudAiUrlBuildConfigValue = '"' + cloudAiUrl + '"'

android {
    namespace = "com.salisalvia.salviabrowxer"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 1
            }
    }

    defaultConfig {
        applicationId = "com.salisalvia.salviabrowxer"
        minSdk = 24
        targetSdk = 36
        versionCode = 15
        versionName = "2.6.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Optional cloud backend flags, declared in `.env.example` and provisioned by the
        // ExtraOrbital CLI. Only non-secret flags are compiled into the APK; the credentials
        // stay in the git-ignored env file (see PRIVACY_NETWORK_CALLS.md).
        buildConfigField("boolean", "CLOUD_DATABASE_CONFIGURED", cloudDatabaseConfigured.toString())
        buildConfigField("boolean", "CLOUD_CACHE_CONFIGURED", cloudCacheConfigured.toString())
        buildConfigField("boolean", "CLOUD_STORAGE_CONFIGURED", cloudStorageConfigured.toString())
        buildConfigField("boolean", "CLOUD_AI_CONFIGURED", cloudAiConfigured.toString())
        buildConfigField("String", "CLOUD_AI_BASE_URL", cloudAiUrlBuildConfigValue)
    }

    // Release signing reads the keystore from KEYSTORE_PATH (default: my-upload-key.jks in the
    // repository root) and the passwords from STORE_PASSWORD / KEY_PASSWORD. CI materialises all
    // three from repository secrets; a local release build can export the same variables.
    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH") ?: "$rootDir/my-upload-key.jks"
            storeFile = file(keystorePath)
            storePassword = System.getenv("STORE_PASSWORD")
            keyAlias = "upload"
            keyPassword = System.getenv("KEY_PASSWORD")
        }
        // Debug builds use the local debug keystore so a build never needs release secrets.
        create("debugConfig") {
            storeFile = file("$rootDir/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isCrunchPngs = false
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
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
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Robolectric fetches android-all at test runtime. Use Google's Maven Central
                // mirror to avoid repo1.maven.org rate-limit and transient fetch failures on CI.
                it.systemProperty(
                    "robolectric.dependency.repo.url",
                    "https://maven-central.storage-download.googleapis.com/maven2/",
                )
                it.systemProperty("robolectric.dependency.repo.id", "google-maven-central-mirror")
            }
        }
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = true
    }
}

// Room schema history is committed so every future version bump can be covered by a real
// migration test (MigrationTestHelper) instead of a destructive fallback.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Room's KSP processor writes app/schemas/<db>/<version>.json from every variant. When the
// debug and release KSP tasks run in parallel they create the same schema file at once and
// one variant then reads a half-written JSON (JsonDecodingException at path $.database).
// Ordering release after debug keeps a single schema writer active at a time without
// disabling parallelism for unrelated tasks.
tasks.matching { it.name == "kspReleaseKotlin" }.configureEach {
    mustRunAfter(tasks.matching { it.name == "kspDebugKotlin" })
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
    implementation(platform(libs.androidx.compose.bom))
    // implementation(libs.accompanist.permissions)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.work.runtime.ktx)
    // implementation(libs.androidx.camera.camera2)
    // implementation(libs.androidx.camera.core)
    // implementation(libs.androidx.camera.lifecycle)
    // implementation(libs.androidx.camera.view)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.coil.compose)
    // implementation(libs.converter.moshi)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    // implementation(libs.logging.interceptor)
    // implementation(libs.moshi.kotlin)
    implementation(libs.okhttp)
    // implementation(libs.play.services.location)
    // implementation(libs.retrofit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.core)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.junit)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.work.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.runner)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    // LeakCanary (P1): memory-leak detection in debug builds only. No-op in release.
    debugImplementation(libs.leakcanary.android)
    "ksp"(libs.androidx.room.compiler)
    // "ksp"(libs.moshi.kotlin.codegen)
}

// ---------------------------------------------------------------------------
// Static analysis and coverage
// ---------------------------------------------------------------------------
// detekt and ktlint run in *baseline* mode: the committed baselines list every finding
// that already existed, so the build only fails on findings introduced from now on.
// Regenerate them with
//   ./gradlew :app:detektBaseline :app:ktlintGenerateBaseline
// whenever a large, intentional change makes the baseline stale.
detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    baseline = file("$rootDir/config/detekt/baseline.xml")
    parallel = true
}

ktlint {
    version.set(libs.versions.ktlint.get())
    android.set(true)
    baseline.set(file("$rootDir/config/ktlint/baseline.xml"))
}

// Coverage is reported, not enforced: there is no coverage threshold yet.
kover {
    reports {
        total {
            html { onCheck.set(false) }
            xml { onCheck.set(false) }
        }
    }
}
