package com.example.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MochiTheme(colors = darkColorScheme(style = PaletteStyle.Neutral, pureBlackDark = true)) {
                MusicApp()
            }
        }
    }
}

private val tabs = persistentListOf(
    MochiTabItem("音乐库") { tint -> MochiLucideIcon("list-music", tint = tint) },
    MochiTabItem("播放") { tint -> MochiLucideIcon("disc-3", tint = tint) },
    MochiTabItem("设置") { tint -> MochiLucideIcon("settings", tint = tint) },
)

@Composable
private fun MusicApp() {
    var player by rememberSaveable { mutableStateOf(PlayerState()) }
    MochiTabScaffold(
        items = tabs,
        adaptiveNavigation = false,
        collapseOnScroll = false,
        swipeBetweenTabs = false,
        behavior = MochiTabBarDefaults.behavior(gel = 0f, fuseRadius = 0.dp),
    ) { page ->
        when (page) {
            0 -> LibraryScreen(player.index) { player = player.select(it) }
            1 -> PlayerScreen(
                state = player,
                onPrevious = { player = player.previous() },
                onToggle = { player = player.togglePlayback() },
                onNext = { player = player.next() },
                onSeek = { player = player.seek(it) },
            )
            2 -> SettingsScreen()
        }
    }
}
