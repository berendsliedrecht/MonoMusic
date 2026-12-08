package com.monoapps.monomusic.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monoapps.monomusic.MonoMusicViewModel
import com.monoapps.monomusic.local.DevicePlaylist
import com.monoapps.monomusic.tidal.TidalAlbum
import com.monoapps.monomusic.tidal.TidalArtist
import com.monoapps.monomusic.tidal.TidalPlaylist
import com.monoapps.monomusic.tidal.TidalTrack
import com.mudita.mmd.components.lazy.LazyColumnMMD
import com.mudita.mmd.components.tabs.PrimaryTabRowMMD
import com.mudita.mmd.components.tabs.TabMMD
import com.mudita.mmd.components.text.TextMMD

// Icon tabs: four text labels wrap mid-word on the 480px-wide screen.
// Same order as the nav bar tabs.
private val searchTabs = listOf(
    "Playlists" to Icons.Outlined.LibraryMusic,
    "Artists" to Icons.Outlined.PersonOutline,
    "Songs" to Icons.AutoMirrored.Outlined.QueueMusic,
    "Albums" to Icons.Outlined.Album,
)

/**
 * Library results (local files plus Tidal favorites and playlists) come from
 * memory and show instantly; the Tidal catalog section below them fills in
 * when the network search returns.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun SearchScreen(
    viewModel: MonoMusicViewModel,
    onOpenAlbum: (TidalAlbum) -> Unit,
    onOpenArtist: (TidalArtist) -> Unit,
    onOpenPlaylist: (TidalPlaylist) -> Unit,
    onOpenDevicePlaylist: (DevicePlaylist) -> Unit,
) {
    // Songs is the most common search, so it starts selected.
    var tab by remember { mutableIntStateOf(2) }
    var pickerTrack by remember { mutableStateOf<TidalTrack?>(null) }
    val local = viewModel.localSearchResults
    val tidal = viewModel.searchResults
    // Library hits are left out of the Tidal section so nothing shows twice.
    val localTracksIds = remember(local) { local?.tracks.orEmpty().map { it.id }.toSet() }
    val localAlbumsIds = remember(local) { local?.albums.orEmpty().map { it.id }.toSet() }
    val localArtistsIds = remember(local) { local?.artists.orEmpty().map { it.id }.toSet() }

    Column(modifier = Modifier.fillMaxSize()) {
        // The stock underline is too faint on e-ink, so the selected tab
        // gets a full border instead.
        PrimaryTabRowMMD(selectedTabIndex = tab, indicator = {}) {
            searchTabs.forEachIndexed { index, (label, icon) ->
                TabMMD(
                    selected = tab == index,
                    onClick = { tab = index },
                    modifier = if (tab == index) {
                        Modifier
                            .padding(4.dp)
                            .border(2.dp, Color.Black, RoundedCornerShape(12.dp))
                    } else {
                        Modifier.padding(4.dp)
                    },
                    icon = { Icon(imageVector = icon, contentDescription = label) },
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (local == null && tidal == null && !viewModel.isSearching) {
                CenteredMessage(
                    if (viewModel.isLoggedIn) "Search your library and Tidal."
                    else "Search the music on this phone."
                )
            } else when (tab) {
                0 -> SearchTab(
                    viewModel = viewModel,
                    localItems = local?.playlists.orEmpty(),
                    localTidalItems = local?.tidalPlaylists.orEmpty(),
                    // Beyond avoiding a repeated row, this dedupe is required:
                    // both lists use the same row keys, and a duplicate key
                    // crashes the list.
                    tidalItems = tidal?.playlists.orEmpty().filter { p ->
                        local?.tidalPlaylists.orEmpty().none { it.uuid == p.uuid }
                    },
                    emptyText = "No playlists found.",
                    localSection = { items ->
                        itemsIndexed(items, key = { _, p -> "local-${p.id}" }) { index, playlist ->
                            TwoLineRow(
                                title = playlist.title,
                                subtitle = if (playlist.tracks.size == 1) "1 song"
                                else "${playlist.tracks.size} songs",
                                onClick = { onOpenDevicePlaylist(playlist) },
                                showDivider = index != items.lastIndex ||
                                    !local?.tidalPlaylists.isNullOrEmpty(),
                            )
                        }
                    },
                    tidalSection = { items ->
                        itemsIndexed(items, key = { _, p -> "tidal-${p.uuid}" }) { index, playlist ->
                            PlaylistRow(
                                playlist = playlist,
                                onClick = { onOpenPlaylist(playlist) },
                                showDivider = index != items.lastIndex,
                            )
                        }
                    },
                )

                1 -> SearchTab(
                    viewModel = viewModel,
                    localItems = local?.artists.orEmpty(),
                    tidalItems = tidal?.artists.orEmpty().filter { it.id !in localArtistsIds },
                    emptyText = "No artists found.",
                    localSection = { items ->
                        itemsIndexed(items, key = { _, a -> "local-${a.id}" }) { index, artist ->
                            ArtistRow(
                                artist = artist,
                                onClick = { onOpenArtist(artist) },
                                showDivider = index != items.lastIndex,
                            )
                        }
                    },
                    tidalSection = { items ->
                        itemsIndexed(items, key = { _, a -> "tidal-${a.id}" }) { index, artist ->
                            ArtistRow(
                                artist = artist,
                                onClick = { onOpenArtist(artist) },
                                showDivider = index != items.lastIndex,
                            )
                        }
                    },
                )

                2 -> SearchTab(
                    viewModel = viewModel,
                    localItems = local?.tracks.orEmpty(),
                    tidalItems = tidal?.tracks.orEmpty().filter { it.id !in localTracksIds },
                    emptyText = "No songs found.",
                    localSection = { items -> trackRows("local", items, viewModel) { pickerTrack = it } },
                    tidalSection = { items -> trackRows("tidal", items, viewModel) { pickerTrack = it } },
                )

                else -> SearchTab(
                    viewModel = viewModel,
                    localItems = local?.albums.orEmpty(),
                    tidalItems = tidal?.albums.orEmpty().filter { it.id !in localAlbumsIds },
                    emptyText = "No albums found.",
                    localSection = { items ->
                        itemsIndexed(items, key = { _, a -> "local-${a.id}" }) { index, album ->
                            AlbumRow(
                                album = album,
                                onClick = { onOpenAlbum(album) },
                                showDivider = index != items.lastIndex,
                            )
                        }
                    },
                    tidalSection = { items ->
                        itemsIndexed(items, key = { _, a -> "tidal-${a.id}" }) { index, album ->
                            AlbumRow(
                                album = album,
                                onClick = { onOpenAlbum(album) },
                                showDivider = index != items.lastIndex,
                            )
                        }
                    },
                )
            }
        }
    }

    pickerTrack?.let { track ->
        TrackPlaylistPicker(viewModel, track) { pickerTrack = null }
    }
}

@Composable
private fun <L, T> SearchTab(
    viewModel: MonoMusicViewModel,
    localItems: List<L>,
    tidalItems: List<T>,
    emptyText: String,
    localSection: LazyListScope.(List<L>) -> Unit,
    tidalSection: LazyListScope.(List<T>) -> Unit,
    // Library matches of the Tidal kind; only playlists keep these apart
    // from the local ones.
    localTidalItems: List<T> = emptyList(),
) {
    val tidalPending = viewModel.isSearching || viewModel.searchError != null
    val hasLocal = localItems.isNotEmpty() || localTidalItems.isNotEmpty()
    if (!hasLocal && tidalItems.isEmpty() && !tidalPending) {
        CenteredMessage(emptyText)
        return
    }
    LazyColumnMMD(contentPadding = PaddingValues(16.dp)) {
        if (hasLocal) {
            if (viewModel.isLoggedIn) sectionLabel("Your library")
            localSection(localItems)
            tidalSection(localTidalItems)
        }
        if (viewModel.isLoggedIn) {
            if (hasLocal) {
                item { Spacer(modifier = Modifier.height(16.dp)) }
                sectionLabel("Tidal")
            }
            when {
                viewModel.isSearching -> statusLine("Searching Tidal…")
                viewModel.searchError != null -> statusLine(viewModel.searchError!!)
                // With library hits above, an empty list may just mean they
                // were all deduplicated away.
                tidalItems.isEmpty() -> statusLine(
                    if (hasLocal) "Nothing more found on Tidal."
                    else emptyText.replace("found", "found on Tidal")
                )
                else -> tidalSection(tidalItems)
            }
        }
    }
}

private fun LazyListScope.trackRows(
    keyPrefix: String,
    items: List<TidalTrack>,
    viewModel: MonoMusicViewModel,
    onAddToPlaylist: (TidalTrack) -> Unit,
) {
    itemsIndexed(items, key = { _, t -> "$keyPrefix-${t.id}" }) { index, track ->
        val isFavorite = track.id in viewModel.favoriteTrackIds
        val trackPinned = viewModel.isPinned("track", track.id.toString())
        TrackRow(
            track = track,
            isCurrentlyPlaying = track.id == viewModel.currentTrack?.id,
            isDownloaded = track.id in viewModel.offlineTrackIds,
            isLocal = track.id < 0,
            onClick = { viewModel.playTracks(items, index) },
            menuEntries = remember(track, isFavorite, trackPinned) {
                // Local files have no Tidal actions beyond playlists.
                if (track.id < 0) listOf(
                    RowMenuEntry("Add to playlist") { onAddToPlaylist(track) },
                )
                else listOf(
                    RowMenuEntry(
                        if (isFavorite) "Remove from favorites" else "Add to favorites"
                    ) { viewModel.toggleFavoriteTrack(track) },
                    RowMenuEntry("Add to playlist") { onAddToPlaylist(track) },
                    keepOfflineMenuEntry(viewModel, track),
                )
            },
            showDivider = index != items.lastIndex,
        )
    }
}

private fun LazyListScope.sectionLabel(text: String) {
    item {
        TextMMD(
            text = text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}

private fun LazyListScope.statusLine(text: String) {
    item { TextMMD(text = text, fontSize = 14.sp) }
}
