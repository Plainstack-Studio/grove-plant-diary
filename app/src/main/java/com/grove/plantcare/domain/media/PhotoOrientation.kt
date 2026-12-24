package com.grove.plantcare.domain.media

/**
 * Maps JPEG EXIF orientation tags to the pixel transform needed so a decoded
 * bitmap displays upright. BitmapFactory ignores EXIF, so callers must apply
 * this transform before re-encoding.
 *
 * Values match [android.media.ExifInterface] orientation constants.
 */
object PhotoOrientation {
    const val UNDEFINED = 0
    const val NORMAL = 1
    const val FLIP_HORIZONTAL = 2
    const val ROTATE_180 = 3
    const val FLIP_VERTICAL = 4
    const val TRANSPOSE = 5
    const val ROTATE_90 = 6
    const val TRANSVERSE = 7
    const val ROTATE_270 = 8

    data class Transform(
        val rotationDegrees: Int,
        val flipHorizontal: Boolean,
        val flipVertical: Boolean,
    ) {
        val isIdentity: Boolean
            get() = rotationDegrees == 0 && !flipHorizontal && !flipVertical
    }

    fun transformFor(exifOrientation: Int): Transform = when (exifOrientation) {
        FLIP_HORIZONTAL -> Transform(rotationDegrees = 0, flipHorizontal = true, flipVertical = false)
        ROTATE_180 -> Transform(rotationDegrees = 180, flipHorizontal = false, flipVertical = false)
        FLIP_VERTICAL -> Transform(rotationDegrees = 0, flipHorizontal = false, flipVertical = true)
        TRANSPOSE -> Transform(rotationDegrees = 90, flipHorizontal = true, flipVertical = false)
        ROTATE_90 -> Transform(rotationDegrees = 90, flipHorizontal = false, flipVertical = false)
        TRANSVERSE -> Transform(rotationDegrees = 270, flipHorizontal = true, flipVertical = false)
        ROTATE_270 -> Transform(rotationDegrees = 270, flipHorizontal = false, flipVertical = false)
        else -> Transform(rotationDegrees = 0, flipHorizontal = false, flipVertical = false)
    }

    fun needsCorrection(exifOrientation: Int): Boolean = !transformFor(exifOrientation).isIdentity

    fun sizeAfterClockwise90(width: Int, height: Int): Pair<Int, Int> = height to width
}
