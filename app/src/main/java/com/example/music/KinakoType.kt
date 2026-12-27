package com.example.music

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import ui.feice.mochi.theme.defaultTextStyles

// The OS supplies emoji and any uncommon glyphs missing from the bundled fonts.
internal val kinakoRound = FontFamily(
    Font(R.font.kinako_round_regular, FontWeight.Normal),
    Font(R.font.kinako_round, FontWeight.Bold),
)

internal val kinakoType = defaultTextStyles().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = kinakoRound),
        displayMedium = displayMedium.copy(fontFamily = kinakoRound),
        displaySmall = displaySmall.copy(fontFamily = kinakoRound),
        headlineLarge = headlineLarge.copy(fontFamily = kinakoRound),
        headlineMedium = headlineMedium.copy(fontFamily = kinakoRound),
        headlineSmall = headlineSmall.copy(fontFamily = kinakoRound),
        titleLarge = titleLarge.copy(fontFamily = kinakoRound),
        titleMedium = titleMedium.copy(fontFamily = kinakoRound),
        titleSmall = titleSmall.copy(fontFamily = kinakoRound),
        bodyLarge = bodyLarge.copy(fontFamily = kinakoRound),
        bodyMedium = bodyMedium.copy(fontFamily = kinakoRound),
        bodySmall = bodySmall.copy(fontFamily = kinakoRound),
        labelLarge = labelLarge.copy(fontFamily = kinakoRound),
        labelMedium = labelMedium.copy(fontFamily = kinakoRound),
        labelSmall = labelSmall.copy(fontFamily = kinakoRound),
        largeTitle = largeTitle.copy(fontFamily = kinakoRound),
        navTitle = navTitle.copy(fontFamily = kinakoRound),
        body = body.copy(fontFamily = kinakoRound),
        subhead = subhead.copy(fontFamily = kinakoRound),
        footnote = footnote.copy(fontFamily = kinakoRound),
    )
}
