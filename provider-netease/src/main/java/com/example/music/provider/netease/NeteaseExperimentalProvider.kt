package com.example.music.provider.netease

import com.example.music.shared.MusicProvider
import com.example.music.shared.ProviderCapabilities
import com.example.music.shared.ProviderKind
import com.example.music.shared.ProviderSearchPage

/**
 * Debug-only experimental adapter. Formal/release builds must not depend on this module.
 * It never accepts cookies, passwords, or unofficial proxy logins.
 */
class NeteaseExperimentalProvider(
    override val enabled: Boolean = false,
) : MusicProvider {
    override val kind: ProviderKind = ProviderKind.NeteaseExperimental
    override val instanceId: String = "netease-experimental"
    override val displayName: String = "网易云实验适配（默认关闭）"
    override val capabilities: ProviderCapabilities = ProviderCapabilities(
        search = false,
        browse = false,
        playback = false,
        lyrics = false,
        download = false,
        account = false,
        write = false,
    )

    override suspend fun search(query: String): ProviderSearchPage = ProviderSearchPage(
        sourceInstanceId = instanceId,
        query = query,
        tracks = emptyList(),
        error = "未取得网易云开放平台授权，实验适配层不发起登录或拉流。",
        unavailable = true,
    )
}
