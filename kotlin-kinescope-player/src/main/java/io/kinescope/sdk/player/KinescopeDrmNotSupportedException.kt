package io.kinescope.sdk.player

/**
 * Passed to `onFailed` of [KinescopeVideoPlayer.loadVideo] when the video needs DRM the device
 * cannot play — for example a protected live broadcast (HLS + Widevine `cbcs`) below Android 7.1.
 */
class KinescopeDrmNotSupportedException(message: String) : UnsupportedOperationException(message)
