package com.example.music

import android.app.Application
import android.graphics.*
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.music.audio.SpectrumAnalyzer
import com.example.music.playback.SpectrumStore
import com.example.music.ui.DiscoveryScreen
import java.io.File
import kotlin.math.sin
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.theme.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "zh-rCN-w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KinakoScreensTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private fun artwork(index: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val hue = (index * 81f + 194f) % 360
        fun tint(offset: Float, s: Float, v: Float) =
            android.graphics.Color.HSVToColor(floatArrayOf((hue + offset) % 360, s, v))
        paint.shader = LinearGradient(0f, 0f, 120f, 520f, tint(0f, .72f, .55f), tint(195f, .42f, 1f), Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        paint.color = 0xffffe7bf.toInt()
        canvas.drawCircle(420f - index * 36, 245f, 104f, paint)
        repeat(5) { layer ->
            paint.color = tint(layer * 6f, .55f, .65f - layer * .11f)
            val path = Path()
            path.moveTo(0f, 640f)
            for (x in 0..640) {
                val wave = sin(x * .008 + layer * 2 + index) * 55 + sin(x * .021 + layer) * 12
                path.lineTo(x.toFloat(), 335f + layer * 58 + wave.toFloat())
            }
            path.lineTo(640f, 640f)
            canvas.drawPath(path, paint)
        }
        return bitmap
    }

    @After fun reset() = SpectrumStore.publish(null)

    @Test fun gallery() = render("phone")

    @Test @Config(qualifiers = "zh-rCN-w320dp-h640dp-xhdpi")
    fun compact() = render("compact")

    @Test @Config(qualifiers = "zh-rCN-w840dp-h900dp-xhdpi")
    fun wide() = render("wide")

    @Test @Config(qualifiers = "zh-rCN-w390dp-h844dp-xhdpi", fontScale = 1.3f)
    fun largeText() = render("largeText")

    @Test @Config(qualifiers = "zh-rHK-w390dp-h844dp-xhdpi")
    fun traditional() = render("traditional")

    @Test @Config(qualifiers = "en-rUS-w390dp-h844dp-xhdpi")
    fun english() = render("english")

    private fun render(profile: String) {
        val title = when (profile) {
            "traditional" -> "潮汐來信"
            "english" -> "Letters from the Tide"
            else -> "潮汐来信"
        }
        val titles = listOf(title, "Between Islands", "月光航线", "南风", "Lighthouse", "晨雾", "琥珀色", "云层之上", "After Rain", "春日", "回声", "河岸")
        val albums = listOf("远岸", "日落之前", "雾与光", "北方来信", "漫游", "四月")
        val songs = titles.mapIndexed { i, title ->
            Song("track$i", title, if (i%2 == 0) "Mira" else "Aster", albums[i%6], 210, 0xff256378L,
                year = "2026", albumId = i%6 + 1L, trackNumber = i/6 + 1)
        }
        val art = albums.indices.map(::artwork)
        val covers = songs.mapIndexed { i, song -> song.id to art[i%6] }.toMap()
        val state = PlayerState(positionMs = 16500, durationMs = 210000, progress = 16.5f/210f)
        val lyrics = when (profile) {
            "traditional" -> listOf("清早的風", "翻開海面", "沿著微光", "等一封潮汐來信", "小島慢慢醒來", "在遠方", "又亮起一盞燈")
            "english" -> listOf("Morning breeze", "Across the sea", "Follow the glow", "A letter from the tide", "The island wakes", "In the distance", "Another light")
            else -> listOf("清早的风", "翻开海面", "沿着微光", "等一封潮汐来信", "小岛慢慢醒来", "在远方", "又亮起一盏灯")
        }
        val lines = parseLrc(lyrics.mapIndexed { i, line -> "[00:${(i * 5).toString().padStart(2, '0')}.00]$line" }.joinToString("\n"))
        val rng = kotlin.random.Random(42)
        val pcm = FloatArray(8192) {
            (.5 * sin(it / 2 * .13) + .25 * sin(it / 2 * .53) + .12 * (rng.nextFloat() - .5)).toFloat()
        }
        SpectrumStore.publish(SpectrumAnalyzer().analyze(pcm, 4096, 2, 48000, "Test PCM"))
        var page by mutableStateOf("Home")
        ui.mainClock.autoAdvance = false
        ui.setContent {
            val accent = Color(0xff256378)
            val colors = if (profile == "wide") darkColorScheme(keyColor = accent) else lightColorScheme(keyColor = accent)
            MochiTheme(textStyles = kinakoType, colors = colors) {
                ProvideMochiOverscroll {
                    Box(Modifier.fillMaxSize().background(MochiTheme.colorScheme.background)) {
                        key(page) {
                            when (page) {
                                "Home" -> MusicHomeScreen(songs, emptyList(), covers, false, true, {}, {}, {}, {}, {})
                                "Library" -> LibraryScreen(songs, state, emptyMap(), covers, false, true, LibrarySort.Title, {}, {}, {}, {})
                                "Albums" -> AlbumsScreen(songs, emptyMap(), covers, "", {}, {})
                                "Detail" -> AlbumDetailScreen(buildLocalAlbums(songs).first(), covers, { _, _ -> }, {}, {})
                                "Discover" -> DiscoveryScreen(songs, true, emptyList(), "", "", emptySet(), {}, {}, {}, { _, _ -> }, {}, {})
                                "Cover", "Lyrics", "Spectrum", "Queue", "Practice" -> PlayerScreen(
                                    state, songs, SongEnrichment(lyrics = lines, lyricsSource = LyricsSource.Local),
                                    art.first(), Color(0xff256378), PlayerVisualMode.entries.firstOrNull { it.name == page } ?: PlayerVisualMode.Cover,
                                    {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, covers,
                                    bookmarks = listOf(15000L to "第一段"), spectrumCapturing = true, reduceMotion = true,
                                    outputLabel = "PCM · 48 kHz"
                                )
                                else -> SettingsScreen(AppSettings(), 0, songs.size, false, false, {}, {}, {}, {},
                                    initialPage = if (page == "Settings" || page == "Search") "Home" else page.removePrefix("Settings"))
                            }
                        }
                    }
                }
            }
        }
        fun settle() {
            repeat(4) {
                ui.mainClock.advanceTimeBy(300)
                ui.waitForIdle()
            }
        }
        val dir = File("build/screens/$profile").apply { mkdirs() }
        val pages = if (profile != "phone") listOf("Cover", "Lyrics", "Settings") else listOf(
            "Search", "Queue", "Practice", "Home", "Library", "Albums", "Detail", "Cover", "Lyrics",
            "Spectrum", "Settings", "SettingsAppearance", "SettingsAudio", "SettingsLyrics", "Discover")
        pages.forEach { name ->
            ui.runOnIdle { page = name }
            settle()
            when (name) {
                "Search" -> ui.onNode(hasSetTextAction()).performTextReplacement("歌词")
                "Queue" -> ui.onNodeWithContentDescription("播放队列", useUnmergedTree = true).performClick()
                "Practice" -> {
                    ui.onNodeWithContentDescription("更多", useUnmergedTree = true).performClick()
                    settle()
                    ui.onNodeWithText("书签与练习").performClick()
                }
            }
            settle()
            when (name) {
                "Search" -> ui.onNodeWithText("外观与动态").assertDoesNotExist()
                "Practice" -> ui.onNodeWithText("第一段").assertIsDisplayed()
                "Queue" -> ui.onNodeWithText("Between Islands").assertIsDisplayed()
            }
            val image = ui.runOnIdle {
                val view = ui.activity.window.decorView
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
            }
            val colors = mutableSetOf<Int>()
            for (x in 0 until image.width step 11) for (y in 0 until image.height step 11) colors.add(image.getPixel(x,y))
            check(colors.size > 12) { "Blank screen: $name" }
            File(dir, "$name.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        }
    }
}
