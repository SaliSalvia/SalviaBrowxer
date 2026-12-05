package com.salisalvia.salviabrowxer.data.cloud

import com.salisalvia.salviabrowxer.BuildConfig

/**
 * Non-secret description of the optional cloud backend this build was configured with.
 *
 * The backend resources (Postgres, Redis, S3 bucket, AI Gateway key) are declared in
 * `.env.example`, provisioned by the ExtraOrbital CLI and read from the environment by
 * `app/build.gradle.kts`. Only their names and this boolean summary reach the app: the
 * credentials themselves stay in the git-ignored env file and are never compiled into the
 * APK. A build with no env file exported therefore reports every capability as off, which
 * keeps the browser fully on-device by default.
 */
data class CloudCapabilities(
    val database: Boolean,
    val cache: Boolean,
    val storage: Boolean,
    val ai: Boolean,
) {
    /** True when at least one cloud capability is compiled into this build. */
    val any: Boolean get() = database || cache || storage || ai
}

object CloudBackendConfig {
    /** Capabilities derived at build time from the ExtraOrbital-provisioned env variables. */
    fun capabilities(
        database: Boolean = BuildConfig.CLOUD_DATABASE_CONFIGURED,
        cache: Boolean = BuildConfig.CLOUD_CACHE_CONFIGURED,
        storage: Boolean = BuildConfig.CLOUD_STORAGE_CONFIGURED,
        ai: Boolean = BuildConfig.CLOUD_AI_CONFIGURED,
    ): CloudCapabilities = CloudCapabilities(database, cache, storage, ai)

    /** OpenAI-compatible AI Gateway endpoint; defaults to OpenRouter when none is configured. */
    fun aiBaseUrl(): String = BuildConfig.CLOUD_AI_BASE_URL
}
