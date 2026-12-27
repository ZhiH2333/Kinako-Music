package com.example.music.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.music.R
import com.example.music.Song
import com.example.music.providers.AndroidProviderRegistry
import com.example.music.providers.NcsBookmark
import com.example.music.shared.CurationSong
import com.example.music.shared.LocalCuration
import com.example.music.shared.MatchCandidate
import com.example.music.shared.PlaylistSnapshotParser
import com.example.music.shared.ProviderSearchPage
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun DiscoveryScreen(
    songs: List<Song>,
    discoveryEnabled: Boolean,
    ncsBookmarks: List<NcsBookmark>,
    snapshotText: String,
    snapshotName: String,
    rejectedIds: Set<String>,
    onBack: () -> Unit,
    onPlayLocal: (Song) -> Unit,
    onImportSnapshot: () -> Unit,
    onAddNcs: (String, String) -> Unit,
    onReject: (String) -> Unit,
    onResetCuration: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf<List<ProviderSearchPage>>(emptyList()) }
    var ncsTitle by remember { mutableStateOf("") }
    var ncsUrl by remember { mutableStateOf("") }
    val registry = remember(songs, discoveryEnabled, ncsBookmarks) {
        AndroidProviderRegistry.create(
            songs = { songs },
            nasEnabled = songs.any { it.libraryId != "local" },
            ncs = { ncsBookmarks },
            includeExperimentalNetease = com.example.music.BuildConfig.DEBUG,
        )
    }
    LaunchedEffect(query, registry) {
        pages = emptyList()
        if (discoveryEnabled && query.isNotBlank()) {
            kotlinx.coroutines.delay(180)
            pages = registry.searchAll(query.trim())
        }
    }
    val byId = remember(songs) { songs.associateBy { it.id } }
    val shelves = remember(songs, rejectedIds) {
        LocalCuration.shelves(
            songs.map {
                CurationSong(it.id, it.title, it.artist, it.album, it.favorite, it.playCount, it.lastPlayedAt, it.dateAdded, it.missing)
            },
            now = System.currentTimeMillis(),
            rejectedIds = rejectedIds,
        )
    }
    val snapshot = remember(snapshotText, snapshotName, songs) {
        if (snapshotText.isBlank()) emptyList()
        else PlaylistSnapshotParser.pair(
            PlaylistSnapshotParser.parse(snapshotName.ifBlank { "import.m3u" }, snapshotText),
            songs.map { MatchCandidate(it.id, it.title, it.artist, it.album, it.durationSeconds) },
        )
    }
    MochiCompactTitleScaffold(title = "探索", navigationIcon = { MochiBackButton(onClick = onBack) }) {
        if (discoveryEnabled) MochiListSection(header = stringResource(R.string.discovery_search), footer = stringResource(R.string.discovery_offline)) {
            MochiTextField(value = query, onValueChange = { query = it }, placeholder = stringResource(R.string.discovery_search_hint))
        }
        if (discoveryEnabled) pages.forEach { page ->
            MochiListSection(header = page.sourceInstanceId) {
                if (page.error != null) {
                    MochiListRow(title = page.error ?: "来源失败")
                } else if (page.tracks.isEmpty()) {
                    MochiListRow(title = "没有结果")
                } else {
                    page.tracks.forEach { track ->
                        MochiListRow(
                            title = track.title,
                            subtitle = "${track.artist} · ${if (track.playableOffline) "可离线" else "需来源"}",
                            onClick = {
                                val local = songs.firstOrNull { it.id == track.localTrackId }
                                if (local != null) onPlayLocal(local)
                            },
                        )
                    }
                }
            }
        }
        if (!discoveryEnabled) {
            MochiListSection {
                MochiListRow(title = "探索未开启", subtitle = "可在设置中打开。本机播放不受影响。")
            }
        }
        shelves.forEach { (title, items) ->
            MochiListSection(header = title) {
                items.forEach { item ->
                    val song = byId[item.song.id] ?: return@forEach
                    MochiListRow(
                        title = song.title,
                        subtitle = listOf(song.artist, item.reason).filter { it.isNotBlank() }.joinToString(" · "),
                        onClick = { onPlayLocal(song) },
                        trailing = {
                            MochiIconButton(
                                onClick = { onReject(song.id) },
                                colors = MochiButtonDefaults.colors(MochiButtonStyle.Text),
                                size = 44.dp,
                            ) {
                                MochiLucideIcon("minus", size = 18.dp, contentDescription = "减少推荐 · ${song.title}")
                            }
                        },
                    )
                }
            }
        }
        MochiListSection(header = "歌单快照") {
            MochiListRow(title = "导入 M3U / CSV / JSON", chevron = true, onClick = onImportSnapshot)
            if (snapshot.isNotEmpty()) {
                val paired = snapshot.count { it.status == "已配对" }
                val pending = snapshot.count { it.status == "待确认" }
                val missing = snapshot.count { it.status == "未配对" }
                MochiListRow(title = "已配对 $paired · 待确认 $pending · 未配对 $missing")
                snapshot.take(40).forEach { row ->
                    MochiListRow(
                        title = row.entry.title.ifBlank { row.entry.location },
                        subtitle = "${row.status} · ${row.entry.artist}",
                        onClick = {
                            val local = songs.firstOrNull { it.id == row.localId }
                            if (local != null) onPlayLocal(local)
                        },
                    )
                }
            }
        }
        MochiListSection(header = "NCS 书签", footer = "只保存官方链接，不抓取页面，不自动下载。") {
            MochiTextField(value = ncsTitle, onValueChange = { ncsTitle = it }, placeholder = "标题")
            MochiTextField(value = ncsUrl, onValueChange = { ncsUrl = it }, placeholder = "https://ncs.io/...")
            MochiButton(onClick = {
                if (ncsTitle.isNotBlank() && ncsUrl.startsWith("https://ncs.io")) {
                    onAddNcs(ncsTitle, ncsUrl)
                    ncsTitle = ""
                    ncsUrl = ""
                }
            }) { Text("保存书签") }
            ncsBookmarks.forEach { bookmark ->
                MochiListRow(
                    title = bookmark.title,
                    subtitle = if (bookmark.localTrackId == null) "仅外开" else "已配对本地文件",
                )
            }
        }
        MochiButton(onClick = onResetCuration, modifier = Modifier.padding(top = 12.dp)) {
            Text("重设推荐偏好", color = MochiTheme.colorScheme.primary)
        }
    }
}
