package com.salisalvia.salviabrowxer.ui.i18n

/**
 * Strings for the in-app media viewer. Kept in their own object because [AppStrings] has
 * reached the JVM constructor parameter limit; callers pass [AppStrings.isPersian].
 */
object ViewerStrings {
    /** Opens the in-app viewer from the Downloads list. */
    fun playInApp(persian: Boolean): String = if (persian) "پخش در خود برنامه" else "Play in app"

    /** Opens the file with whatever external app can handle it. */
    fun openInExternalApp(persian: Boolean): String = if (persian) "باز کردن با برنامه دیگر" else "Open in another app"

    /** Playback failed or the file cannot be opened by the platform player. */
    fun playbackError(persian: Boolean): String = if (persian) "پخش این فایل ممکن نیست" else "This file can't be played"

    /** Accessibility label for the zoomable image surface. */
    fun imageViewer(persian: Boolean): String = if (persian) "نمایشگر تصویر" else "Image viewer"

    /** Accessibility label for the playback position slider. */
    fun playbackPosition(persian: Boolean): String = if (persian) "موقعیت پخش" else "Playback position"

    /** Play action inside the viewer (kept separate from the download "resume" string). */
    fun play(persian: Boolean): String = if (persian) "پخش" else "Play"
}
