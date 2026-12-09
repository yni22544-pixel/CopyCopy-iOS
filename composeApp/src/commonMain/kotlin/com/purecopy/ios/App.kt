package com.purecopy.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.DownloadEntry
import com.purecopy.ios.data.Downloads
import com.purecopy.ios.data.Net
import com.purecopy.ios.data.Stats
import com.purecopy.ios.data.ThemeMode
import com.purecopy.ios.ui.AuthorScreen
import com.purecopy.ios.ui.CategoryScreen
import com.purecopy.ios.ui.DetailScreen
import com.purecopy.ios.ui.DownloadsScreen
import com.purecopy.ios.ui.HomeScreen
import com.purecopy.ios.ui.MangaReaderScreen
import com.purecopy.ios.ui.BackupScreen
import com.purecopy.ios.ui.CacheScreen
import com.purecopy.ios.ui.NetworkSettingsScreen
import com.purecopy.ios.ui.NovelReaderScreen
import com.purecopy.ios.ui.AccountScreen
import com.purecopy.ios.ui.ProfileScreen
import com.purecopy.ios.ui.RankScreen
import com.purecopy.ios.ui.ReaderSettingsScreen
import com.purecopy.ios.ui.SearchScreen
import com.purecopy.ios.ui.SectionScreen
import com.purecopy.ios.ui.ShelfScreen
import kotlin.time.TimeSource

sealed class Route {
    data object Home : Route()
    data object Category : Route()
    data object Rank : Route()
    data object Shelf : Route()
    data class Search(val query: String = "") : Route()
    data object Downloads : Route()
    data object Profile : Route()
    data object ReaderSettings : Route()
    data object NetworkSettings : Route()
    data object Backup : Route()
    data object Account : Route()
    data object Cache : Route()
    data class Author(val name: String) : Route()
    data class Section(
        val type: ContentType,
        val title: String,
        val ordering: String,
        val theme: String,
    ) : Route()
    data class Detail(val type: ContentType, val pathWord: String) : Route()
    data class Manga(
        val pathWord: String,
        val chapterId: String,
        val chapterName: String,
        val group: String,
        val page: Int = 0,
    ) : Route()

    data class Novel(val pathWord: String, val volumeId: String, val volumeName: String) : Route()
}

private val primaryBlue = Color(0xFF3B5BDB)

@Composable
fun App() {
    Downloads.loadIfNeeded()

    setSingletonImageLoaderFactory { ctx: PlatformContext ->
        ImageLoader.Builder(ctx)
            .components { add(KtorNetworkFetcherFactory(httpClient = Net.client)) }
            .build()
    }

    val mode = ThemeMode.current
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) {
        darkColorScheme(primary = Color(0xFF8FA5FF))
    } else {
        lightColorScheme(primary = primaryBlue)
    }

    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val stack = remember { mutableStateListOf<Route>(Route.Home) }

            val back: () -> Unit = {
                if (stack.size > 1) stack.removeAt(stack.lastIndex)
            }
            val push: (Route) -> Unit = { stack.add(it) }
            val reset: (Route) -> Unit = {
                stack.clear()
                stack.add(it)
            }

            val current = stack.last()
            val tabbed = current is Route.Home || current is Route.Category || current is Route.Rank ||
                current is Route.Shelf || current is Route.Profile
            val fullBleed = current is Route.Manga || current is Route.Novel

            DisposableEffect(current is Route.Manga || current is Route.Novel) {
                val reader = current is Route.Manga || current is Route.Novel
                val start = if (reader) TimeSource.Monotonic.markNow() else null
                onDispose {
                    if (start != null) Stats.record(start.elapsedNow().inWholeSeconds)
                }
            }

            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (fullBleed) Modifier else Modifier.safeDrawingPadding()),
            ) {
                Box(Modifier.weight(1f)) {
                    when (current) {
                        is Route.Home -> HomeScreen(
                            onOpenDetail = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                            onOpenSearch = { push(Route.Search()) },
                            onOpenSection = { t, title, ordering, theme ->
                                push(Route.Section(t, title, ordering, theme))
                            },
                        )

                        is Route.Section -> SectionScreen(
                            type = current.type,
                            title = current.title,
                            ordering = current.ordering,
                            theme = current.theme,
                            onBack = back,
                            onOpenDetail = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                        )

                        is Route.Category -> CategoryScreen(
                            onOpenDetail = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                            onOpenSearch = { push(Route.Search()) },
                        )

                        is Route.Rank -> RankScreen(
                            onOpenDetail = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                            onOpenSearch = { push(Route.Search()) },
                        )

                        is Route.Shelf -> ShelfScreen(
                            onOpen = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                            onOpenChapters = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                        )

                        is Route.Search -> SearchScreen(
                            onOpenDetail = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                            onBack = back,
                            initialQuery = current.query,
                        )

                        is Route.Downloads -> DownloadsScreen(
                            onBack = back,
                            onOpen = { entry: DownloadEntry -> openDownload(entry, push) },
                        )

                        is Route.ReaderSettings -> ReaderSettingsScreen(onBack = back)

                        is Route.NetworkSettings -> NetworkSettingsScreen(onBack = back)

                        is Route.Account -> AccountScreen(onBack = back)

                        is Route.Cache -> CacheScreen(
                            onBack = back,
                            onChanged = { push(Route.Downloads) },
                        )

            is Route.Backup -> BackupScreen(onBack = back)

                        is Route.Profile -> ProfileScreen(
                            onOpenDownloads = { push(Route.Downloads) },
                            onOpenCache = { push(Route.Cache) },
                            onOpenReaderSettings = { push(Route.ReaderSettings) },
                            onOpenNetworkSettings = { push(Route.NetworkSettings) },
            onOpenBackup = { push(Route.Backup) },
            onOpenAccount = { push(Route.Account) },
                            onOpenDetail = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                        )

                        is Route.Detail -> DetailScreen(
                            type = current.type,
                            pathWord = current.pathWord,
                            onBack = back,
                            onOpenManga = { pathWord, chapterId, chapterName, group, page ->
                                push(Route.Manga(pathWord, chapterId, chapterName, group, page))
                            },
                            onOpenNovel = { pathWord, volumeId, volumeName ->
                                push(Route.Novel(pathWord, volumeId, volumeName))
                            },
                            onOpenAuthor = { name -> push(Route.Author(name)) },
                            onOpenWork = { t, pw -> push(Route.Detail(t, pw)) },
                            onTagClick = { tag, _ -> push(Route.Search(tag)) },
                        )

                        is Route.Author -> AuthorScreen(
                            author = current.name,
                            onBack = back,
                            onOpenDetail = { type, pathWord -> push(Route.Detail(type, pathWord)) },
                        )

                        is Route.Manga -> MangaReaderScreen(
                            pathWord = current.pathWord,
                            chapterId = current.chapterId,
                            chapterName = current.chapterName,
                            group = current.group,
                            startPage = current.page,
                            onBack = back,
                        )

                        is Route.Novel -> NovelReaderScreen(
                            pathWord = current.pathWord,
                            volumeId = current.volumeId,
                            volumeName = current.volumeName,
                            onBack = back,
                        )
                    }
                }

                if (tabbed) {
                    BottomTabs(current = current, onSelect = { reset(it) })
                }
            }
        }
    }
}

private fun openDownload(entry: DownloadEntry, push: (Route) -> Unit) {
    if (entry.kind == "MANGA") {
        push(Route.Manga(entry.pathWord, entry.unitId, entry.unitName, "default"))
    } else {
        push(Route.Novel(entry.pathWord, entry.unitId, entry.unitName))
    }
}

@Composable
private fun BottomTabs(current: Route, onSelect: (Route) -> Unit) {
    val tabs = listOf(
        Triple("首页", Route.Home, current is Route.Home),
        Triple("分类", Route.Category, current is Route.Category),
        Triple("排行", Route.Rank, current is Route.Rank),
        Triple("书架", Route.Shelf, current is Route.Shelf),
        Triple("我的", Route.Profile, current is Route.Profile),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surface),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { (label, route, active) ->
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clickable { onSelect(route) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}
