package com.salisalvia.salviabrowxer.engine

import java.io.File

/**
 * Optional InShot-grade remux stage: FFmpegKit (`-c copy`) when the dependency is present,
 * transparent fallback to the existing MediaExtractor/MediaMuxer path when it is not.
 *
 * Why: the reference engine (XDownloader 2.6.8) links `libavcodec/libavformat/libffmpegkit`
 * and finishes HLS/DASH downloads with a native stream-copy remux. That handles streams the
 * platform muxer rejects — MPEG-TS with restarted timestamps, discontinuities, HEVC/AV1 in
 * TS, odd sample-entry boxes — and it is what keeps InShot's success rate near 100%.
 *
 * Integration (see UPGRADE_MASTER_FA.md): the first line of
 * `MediaDownloadManager.remuxToMp4` becomes
 *
 *     if (TurboMuxer.remux(videoInput, audioInput, outputMp4)) return true
 *
 * and the existing MediaMuxer code stays as the fallback, so nothing changes for users who
 * do not add the dependency. All FFmpegKit access is reflection-based: the app compiles and
 * runs identically with or without the native library, and R8 never sees a hard reference.
 *
 * To enable, add to `app/build.gradle.kts` dependencies:
 *
 *     implementation("com.arthenica:ffmpeg-kit-min:6.0-2")
 *
 * and to `app/proguard-rules.pro`:
 *
 *     -keep class com.arthenica.ffmpegkit.** { *; }
 *
 * `ffmpeg-kit-min` is the LGPL build (stream-copy remux only, ~7-8 MB per ABI); the project
 * deliberately avoids the GPL/full variants because the browser does not re-encode.
 */
object TurboMuxer {
    @Volatile
    private var ffmpegAvailable: Boolean? = null

    private const val FFMPEG_KIT_CLASS = "com.arthenica.ffmpegkit.FFmpegKit"
    private const val ABNORMAL_RETURN_CODE = 255

    /**
     * Remuxes [videoFile] (MPEG-TS or fMP4) plus an optional [audioFile] into [outputMp4]
     * with a pure stream copy (no re-encode, same as the reference engine's
     * `ffmpeg -c copy` finish). Returns false whenever FFmpegKit is absent or the run
     * fails, so the caller can fall back to the platform muxer.
     */
    fun remux(
        videoFile: File,
        audioFile: File?,
        outputMp4: File,
    ): Boolean {
        if (ffmpegAvailable == false) return false
        if (!videoFile.exists() || videoFile.length() == 0L) return false
        outputMp4.delete()

        val command =
            if (audioFile != null && audioFile.exists() && audioFile.length() > 0L) {
                listOf(
                    "-y",
                    "-i", videoFile.absolutePath,
                    "-i", audioFile.absolutePath,
                    "-map", "0:v:0",
                    "-map", "1:a:0",
                    "-c", "copy",
                    "-bsf:a", "aac_adtstoasc",
                    "-movflags", "+faststart",
                    outputMp4.absolutePath,
                )
            } else {
                listOf(
                    "-y",
                    "-i", videoFile.absolutePath,
                    "-map", "0",
                    "-c", "copy",
                    "-movflags", "+faststart",
                    outputMp4.absolutePath,
                )
            }

        return try {
            val executed = executeWithFfmpegKit(command)
            val ok = executed && outputMp4.exists() && outputMp4.length() > 0L
            if (!ok) outputMp4.delete()
            ffmpegAvailable = true
            ok
        } catch (t: Throwable) {
            // No FFmpegKit on the classpath (or a native crash): permanently disable and
            // let every later call go straight to the platform muxer.
            ffmpegAvailable = false
            outputMp4.delete()
            false
        }
    }

    /** Reflectively runs one FFmpegKit command; true only on return code 0. */
    @Suppress("TooGenericExceptionCaught")
    private fun executeWithFfmpegKit(command: List<String>): Boolean {
        val ffmpegKitClass = Class.forName(FFMPEG_KIT_CLASS)
        val session =
            try {
                val executeMethod = ffmpegKitClass.getMethod("executeWithArguments", Array<String>::class.java)
                executeMethod.invoke(null, command.toTypedArray())
            } catch (e: NoSuchMethodException) {
                val executeMethod = ffmpegKitClass.getMethod("execute", String::class.java)
                executeMethod.invoke(null, command.joinToString(" ") { escapeArgument(it) })
            }

        // FFmpegKit's session returns a ReturnCode wrapper object, not a primitive int:
        // read its int value and treat 0 as success, everything else as failure.
        val returnCode =
            try {
                val rcObject = session.javaClass.getMethod("getReturnCode").invoke(session)
                if (rcObject != null) {
                    val valueMethod = rcObject.javaClass.getMethod("getValue")
                    (valueMethod.invoke(rcObject) as? Int) ?: ABNORMAL_RETURN_CODE
                } else {
                    ABNORMAL_RETURN_CODE
                }
            } catch (t: Throwable) {
                ABNORMAL_RETURN_CODE
            }
        return returnCode == 0
    }

    private fun escapeArgument(argument: String): String =
        if (argument.contains(' ') || argument.contains('\'')) {
            "'" + argument.replace("'", "'\\''") + "'"
        } else {
            argument
        }
}
