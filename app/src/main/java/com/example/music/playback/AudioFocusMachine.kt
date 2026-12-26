package com.example.music.playback

enum class AudioFocusEvent {
    Gain,
    Loss,
    LossTransient,
    LossTransientCanDuck,
    IncomingCall,
}

data class AudioFocusState(
    val playing: Boolean = false,
    val pausedByFocus: Boolean = false,
    val ducked: Boolean = false,
)

object AudioFocusMachine {
    fun reduce(state: AudioFocusState, event: AudioFocusEvent): AudioFocusState = when (event) {
        AudioFocusEvent.Gain -> if (state.pausedByFocus) {
            state.copy(playing = true, pausedByFocus = false, ducked = false)
        } else {
            state.copy(ducked = false)
        }
        AudioFocusEvent.Loss,
        AudioFocusEvent.LossTransient,
        AudioFocusEvent.IncomingCall,
        -> if (state.playing) {
            state.copy(playing = false, pausedByFocus = true, ducked = false)
        } else {
            state.copy(ducked = false)
        }
        AudioFocusEvent.LossTransientCanDuck -> if (state.playing) {
            state.copy(ducked = true)
        } else {
            state
        }
    }
}
