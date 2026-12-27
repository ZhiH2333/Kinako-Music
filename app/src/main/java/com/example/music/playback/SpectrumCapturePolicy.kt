package com.example.music.playback

/**
 * Single decision for PCM capture. Preference, spectrum page, playback,
 * foreground visibility and observable PCM must all agree.
 */
object SpectrumCapturePolicy {
    fun shouldCapture(
        spectrumWanted: Boolean,
        visualizerPref: Boolean,
        playing: Boolean,
        uiVisible: Boolean,
        foreground: Boolean,
        pcmObservable: Boolean = true,
    ): Boolean = spectrumWanted && visualizerPref && playing && uiVisible && foreground && pcmObservable
}
