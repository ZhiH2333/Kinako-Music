package com.example.music

import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.Text
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun SettingsScreen() {
    MochiLargeTitleScaffold(title = "设置") {
        Text("暂无设置项", color = MochiTheme.colorScheme.onSurfaceVariant)
    }
}
