package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.rememberModalBottomSheetState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.PageBottomBar
import com.junkfood.seal.ui.component.PageInsets
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PageSheet
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealTopBar
import com.junkfood.seal.ui.component.SegmentedChoice
import com.junkfood.seal.ui.component.pageWidth
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SelectionState
import com.junkfood.seal.ui.page.settings.ChoiceDialog
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.SONG_AS_ON_SITE
import com.junkfood.seal.util.SONG_CLEAN
import com.junkfood.seal.util.SONG_EDIT
import com.junkfood.seal.util.SongCover
import com.junkfood.seal.util.SongDetails
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.toHttpsUrl
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private val SongChoices =
    listOf(
        SONG_AS_ON_SITE to R.string.song_as_on_site,
        SONG_CLEAN to R.string.song_clean,
        SONG_EDIT to R.string.song_edit,
    )

/** @param canEdit false for several songs at once, whose names are cleaned instead */
@Composable
internal fun songChoiceText(choice: Int, canEdit: Boolean = true): String =
    stringResource(
        when {
            choice == SONG_AS_ON_SITE -> R.string.song_as_on_site
            choice == SONG_EDIT && canEdit -> R.string.song_edit
            else -> R.string.song_clean
        }
    )

@Composable
internal fun SongChoiceDialog(
    choice: Int,
    onDismissRequest: () -> Unit,
    canEdit: Boolean = true,
    onConfirm: (Int) -> Unit,
) {
    ChoiceDialog(
        title = stringResource(R.string.song_details),
        description = stringResource(R.string.song_details_desc),
        choices = if (canEdit) SongChoices else SongChoices.dropLast(1),
        initialChoice = if (canEdit) choice else choice.coerceAtMost(SONG_CLEAN),
        onDismissRequest = onDismissRequest,
        onConfirm = onConfirm,
    )
}

/** The names and the cover of one song, which is then downloaded with the preset. */
@Composable
fun SongPage(state: SelectionState.SongSelection, onDismissRequest: () -> Unit) {
    val sheetState =
        rememberModalBottomSheetState(
            initialValue = ModalBottomSheetValue.Hidden,
            skipHalfExpanded = true,
        )
    LaunchedEffect(state) { sheetState.show() }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide(); onDismissRequest() } }
    BackHandler(onBack = close)

    PageSheet(sheetState = sheetState) {
        key(state) { SongDetailsPage(state.info, state.preferences, onNavigateBack = close) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongDetailsPage(
    videoInfo: VideoInfo,
    preferences: DownloadPreferences,
    downloader: DownloaderV2 = koinInject(),
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    var song by remember { mutableStateOf(SongDetails.of(videoInfo, coverOf(preferences))) }
    // The page can still be tapped while it slides out.
    var isEnqueued by remember { mutableStateOf(false) }

    fun download() {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            context.makeToast(PreferenceUtil.getNetworkErrorMessage())
            return
        }
        if (isEnqueued || song.title.isBlank()) return
        isEnqueued = true
        downloader.enqueue(TaskFactory.createForSong(videoInfo, song.trimmed(), preferences))
        onNavigateBack()
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier =
            Modifier.fillMaxSize().imePadding().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = PageInsets,
        topBar = {
            SealTopBar(
                title = stringResource(R.string.song_details),
                onNavigateBack = onNavigateBack,
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            PageBottomBar {
                Spacer(Modifier.weight(1f))
                DownloadButton(
                    text = stringResource(R.string.start_download),
                    onClick = ::download,
                    enabled = song.title.isNotBlank(),
                )
            }
        },
    ) { padding ->
        Column(
            modifier =
                Modifier.padding(padding)
                    .verticalScroll(rememberScrollState())
                    .pageWidth()
                    .padding(horizontal = PageMargin)
                    .padding(top = 8.dp, bottom = 24.dp)
        ) {
            SongFields(videoInfo = videoInfo, song = song, onChange = { song = it })
        }
    }
}

/** The same fields, on top of a page that is about something else. */
@Composable
internal fun SongDetailsDialog(
    videoInfo: VideoInfo,
    song: SongDetails,
    onDismissRequest: () -> Unit,
    onConfirm: (SongDetails) -> Unit,
) {
    var edited by remember { mutableStateOf(song) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.song_details)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                SongFields(videoInfo = videoInfo, song = edited, onChange = { edited = it })
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton(enabled = edited.title.isNotBlank()) {
                onConfirm(edited.trimmed())
                onDismissRequest()
            }
        },
    )
}

internal fun coverOf(preferences: DownloadPreferences): SongDetails.Cover =
    if (preferences.cropArtwork) SongDetails.Cover.Square else SongDetails.Cover.Original

private fun SongDetails.trimmed() =
    copy(title = title.trim(), artist = artist.trim(), album = album.trim())

@Composable
private fun SongFields(videoInfo: VideoInfo, song: SongDetails, onChange: (SongDetails) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The picture arrives later than the tap.
    val current by rememberUpdatedState(song)
    val update by rememberUpdatedState(onChange)
    val picker =
        rememberLauncherForActivityResult(PickVisualMedia()) { picture ->
            if (picture == null) return@rememberLauncherForActivityResult
            scope.launch {
                val saved = SongCover.save(context, picture)
                if (saved == null) context.makeToast(R.string.song_cover_unreadable)
                else update(current.copy(cover = SongDetails.Cover.Own, ownCover = saved))
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(videoInfo, song)
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.song_file_name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = song.trimmed().fileTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        SegmentedChoice(
            options = SongDetails.Cover.entries,
            selected = song.cover,
            label = {
                stringResource(
                    when (it) {
                        SongDetails.Cover.Original -> R.string.song_cover_original
                        SongDetails.Cover.Square -> R.string.song_cover_square
                        SongDetails.Cover.Own -> R.string.song_cover_own
                    }
                )
            },
            onSelect = {
                // Also with a picture already: this is the way to another one.
                if (it == SongDetails.Cover.Own) {
                    picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                } else {
                    onChange(song.copy(cover = it))
                }
            },
        )
        OutlinedTextField(
            value = song.title,
            onValueChange = { onChange(song.copy(title = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.title)) },
            isError = song.title.isBlank(),
            trailingIcon = {
                IconButton(
                    onClick = { onChange(song.copy(title = song.artist, artist = song.title)) },
                    enabled = song.artist.isNotBlank(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapVert,
                        contentDescription = stringResource(R.string.song_swap),
                    )
                }
            },
            singleLine = true,
            keyboardOptions = nameKeyboard(ImeAction.Next),
        )
        OutlinedTextField(
            value = song.artist,
            onValueChange = { onChange(song.copy(artist = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.song_artist)) },
            singleLine = true,
            keyboardOptions = nameKeyboard(ImeAction.Next),
        )
        OutlinedTextField(
            value = song.album,
            onValueChange = { onChange(song.copy(album = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.song_album)) },
            placeholder = { Text(stringResource(R.string.song_album_hint)) },
            singleLine = true,
            keyboardOptions = nameKeyboard(ImeAction.Done),
        )
        val site = remember(videoInfo) { SongDetails.asOnSite(videoInfo) }
        val clean = remember(videoInfo) { SongDetails.of(videoInfo) }
        // Nothing to choose when both are the same.
        if (site != clean) {
            val isAsOnSite = song.title == site.title && song.artist == site.artist
            TextButton(
                onClick = {
                    val names = if (isAsOnSite) clean else site
                    onChange(song.copy(title = names.title, artist = names.artist, album = names.album))
                },
                modifier = Modifier.align(Alignment.Start),
            ) {
                Text(
                    stringResource(if (isAsOnSite) R.string.song_clean_names else R.string.song_site_names)
                )
            }
        }
    }
}

private fun nameKeyboard(action: ImeAction) =
    KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = action)

/** What a player will show. */
@Composable
private fun Cover(videoInfo: VideoInfo, song: SongDetails) {
    Box(
        modifier =
            Modifier.size(96.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        AsyncImage(
            model =
                if (song.cover == SongDetails.Cover.Own) song.ownCover
                else videoInfo.thumbnail.toHttpsUrl(),
            contentDescription = stringResource(R.string.thumbnail),
            modifier = Modifier.fillMaxSize(),
            contentScale =
                if (song.cover == SongDetails.Cover.Original) ContentScale.Fit else ContentScale.Crop,
        )
    }
}
