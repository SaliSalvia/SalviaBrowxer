package com.salisalvia.salviabrowxer.engine

/**
 * Quality-selection rules shared by the HLS master-playlist parser (quality picker) and
 * the downloader (variant selection), mirroring the reference engine:
 * NAME="<number>" wins when it is a meaningful height (>= 120), otherwise the height of
 * RESOLUTION=WxH is used, otherwise a 720 default. Textual labels are normalised so
 * "4K" means 2160 and "Source"/"original" means 1080 or higher.
 */
object HlsVariantPolicy {
    const val MIN_MEANINGFUL_HEIGHT = 120
    const val DEFAULT_VARIANT_HEIGHT = 720
    const val SOURCE_HEIGHT = 1080

    private const val HEIGHT_4K = 2160
    private const val HEIGHT_2K = 1440
    private const val HEIGHT_FHD = 1080
    private const val HEIGHT_HD = 720
    private const val HEIGHT_SD = 480
    private const val BITS_PER_KBIT = 1000L

    private val namePattern = Regex("(?:^|[,:\\s])NAME=\"([^\"]*)\"")
    private val resolutionPattern = Regex("RESOLUTION=(\\d+)x(\\d+)")
    private val bandwidthPattern = Regex("(?<![A-Z-])BANDWIDTH=(\\d+)")
    private val digitsPattern = Regex("^(\\d+)$")
    private val heightLabelPattern = Regex("(\\d{3,4})p?")

    fun nameValue(attributes: String): String? =
        namePattern
            .find(attributes)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    fun bandwidthFor(attributes: String): Long =
        bandwidthPattern
            .find(attributes)
            ?.groupValues
            ?.getOrNull(1)
            ?.toLongOrNull() ?: 0L

    fun resolutionHeightFor(attributes: String): Int =
        resolutionPattern
            .find(attributes)
            ?.groupValues
            ?.getOrNull(2)
            ?.toIntOrNull()
            ?.takeIf { it > 0 } ?: 0

    private fun namedHeight(attributes: String): Int? =
        nameValue(attributes)
            ?.let {
                digitsPattern
                    .matchEntire(it)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
            }?.takeIf { it >= MIN_MEANINGFUL_HEIGHT }

    fun heightForAttributes(
        attributes: String,
        fallback: Int = DEFAULT_VARIANT_HEIGHT,
    ): Int =
        namedHeight(attributes)
            ?: resolutionHeightFor(attributes).takeIf { it > 0 }
            ?: fallback

    /** Converts textual quality labels (4k / 1080p / source / original) into a height. */
    fun heightForLabel(label: String): Int {
        val lower = label.trim().lowercase()
        return when {
            lower.isEmpty() -> {
                0
            }

            lower.contains("4k") || lower.contains("2160") -> {
                HEIGHT_4K
            }

            lower.contains("source") || lower.contains("original") -> {
                SOURCE_HEIGHT
            }

            else -> {
                heightLabelPattern
                    .find(lower)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
                    ?.takeIf { it >= MIN_MEANINGFUL_HEIGHT } ?: 0
            }
        }
    }

    fun qualityLabel(
        height: Int,
        bandwidth: Long,
        suffix: String,
    ): String =
        when {
            height >= HEIGHT_4K -> "2160p 4K ($suffix)"
            height >= HEIGHT_2K -> "1440p 2K ($suffix)"
            height >= HEIGHT_FHD -> "1080p Full HD ($suffix)"
            height >= HEIGHT_HD -> "720p HD ($suffix)"
            height >= HEIGHT_SD -> "480p SD ($suffix)"
            height > 0 -> "${height}p ($suffix)"
            bandwidth > 0 -> "${bandwidth / BITS_PER_KBIT} kbps ($suffix)"
            else -> "Original ($suffix)"
        }
}
