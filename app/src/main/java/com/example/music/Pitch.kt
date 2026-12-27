package com.example.music

import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

internal fun pitchRatio(semitones: Int): Float = 2f.pow(semitones.coerceIn(-12, 12) / 12f)
internal fun pitchSteps(ratio: Float): Int = (12f * log2(ratio.coerceIn(.5f, 2f))).roundToInt()
