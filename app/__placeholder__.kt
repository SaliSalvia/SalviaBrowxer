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
val cloudCacheConfiged_PLACEHOLDER = false
