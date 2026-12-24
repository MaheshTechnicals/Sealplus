package com.junkfood.seal.ui.page.tools

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.rememberStoragePermissionRequester
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.page.settings.format.AudioQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.format.VideoQuickSettingsDialog
import com.junkfood.seal.util.AUDIO_CONVERSION_FORMAT
import com.junkfood.seal.util.AUDIO_CONVERT
import com.junkfood.seal.util.AUDIO_FORMAT
import com.junkfood.seal.util.AUDIO_QUALITY
import com.junkfood.seal.util.CONVERT_M4A
import com.junkfood.seal.util.CONVERT_MP3
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.EXTRACT_AUDIO
import com.junkfood.seal.util.FORMAT_COMPATIBILITY
import com.junkfood.seal.util.FORMAT_QUALITY
import com.junkfood.seal.util.HIGH
import com.junkfood.seal.util.LOW
import com.junkfood.seal.util.M4A
import com.junkfood.seal.util.MEDIUM
import com.junkfood.seal.util.NOT_SPECIFIED
import com.junkfood.seal.util.OPUS
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.RES_HIGHEST
import com.junkfood.seal.util.USE_CUSTOM_AUDIO_PRESET
import com.junkfood.seal.util.VIDEO_FORMAT
import com.junkfood.seal.util.VIDEO_QUALITY
import com.junkfood.seal.util.findURLsFromString
import com.junkfood.seal.util.makeToast
import org.koin.compose.koinInject

private object BatchColors {
    val Background = Color(0xFF09090B)
    val Surface = Color(0xFF14141A)
    val SurfaceVariant = Color(0xFF1E1E28)
    val Primary = Color(0xFF7C4DFF)
    val Border = Color(0xFF2A2A35)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9E9EAB)
}

private val GradientBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF7C4DFF), Color(0xFF9C6DFF)),
)

private data class QualityChipItem(
    val value: Int,
    val label: String,
    val subtitle: String = "",
    val icon: ImageVector? = null,
)

/** Room for about 2000 links. The text is kept in the saved state, which has a size limit. */
private const val MAX_URL_TEXT_LENGTH = 100_000

/** The page is not a lazy list, so a huge import would make it slow. */
private const val MAX_LISTED_URLS = 100

/** Adds the [urls] that [text] does not contain yet, each on its own line. */
internal fun appendNewUrls(text: String, urls: List<String>): String {
    val newUrls = urls.distinct() - findURLsFromString(text).toSet()
    return (listOf(text.trimEnd()) + newUrls).filter { it.isNotEmpty() }.joinToString("\n")
}

/** The audio format these settings lead to (see DownloadUtil), or null for the best available one. */
internal fun getBatchAudioFormat(preferences: DownloadUtil.DownloadPreferences): String? =
    with(preferences) {
        when {
            !useCustomAudioPreset -> null
            convertAudio && audioConvertFormat == CONVERT_MP3 -> "MP3"
            convertAudio && audioConvertFormat == CONVERT_M4A -> "M4A"
            audioFormat == OPUS -> "OPUS"
            audioFormat == M4A -> "M4A"
            else -> null
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchUrlImportPage(
    onNavigateBack: () -> Unit,
    downloader: DownloaderV2 = koinInject(),
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val isDarkMode = LocalDarkTheme.current.isDarkTheme()

    val requestStoragePermission = rememberStoragePermissionRequester()

    var urlText by rememberSaveable { mutableStateOf("") }
    var preferences by remember {
        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
    }
    var selectedType by remember {
        mutableStateOf(
            if (preferences.extractAudio) DownloadType.Audio else DownloadType.Video
        )
    }
    var showLinksExpanded by remember { mutableStateOf(true) }
    var showVideoPresetDialog by remember { mutableStateOf(false) }
    var showAudioPresetDialog by remember { mutableStateOf(false) }

    val detectedUrls = remember(urlText) { findURLsFromString(urlText).distinct() }
    var showPasteSuccess by remember { mutableStateOf(false) }

    if (showPasteSuccess) {
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(1800)
            showPasteSuccess = false
        }
    }

    val bg = if (isDarkMode) BatchColors.Background else MaterialTheme.colorScheme.background
    val surface = if (isDarkMode) BatchColors.Surface else MaterialTheme.colorScheme.surface
    val surfaceVariant = if (isDarkMode) BatchColors.SurfaceVariant else MaterialTheme.colorScheme.surfaceVariant
    val border = if (isDarkMode) BatchColors.Border else MaterialTheme.colorScheme.outlineVariant
    val primary = if (isDarkMode) BatchColors.Primary else MaterialTheme.colorScheme.primary
    val textPrimary = if (isDarkMode) BatchColors.TextPrimary else MaterialTheme.colorScheme.onSurface
    val textSecondary = if (isDarkMode) BatchColors.TextSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    val chipSelectedBg = if (isDarkMode) BatchColors.Primary.copy(alpha = 0.12f)
    else MaterialTheme.colorScheme.primaryContainer
    val chipSelectedBorder = if (isDarkMode) BatchColors.Primary
    else MaterialTheme.colorScheme.primary
    val chipUnselectedBorder = if (isDarkMode) BatchColors.Border
    else MaterialTheme.colorScheme.outlineVariant

    // Without the custom preset, the saved audio settings are not used for the download.
    val isConverting = preferences.useCustomAudioPreset && preferences.convertAudio
    val audioFormat = if (preferences.useCustomAudioPreset) preferences.audioFormat else NOT_SPECIFIED
    val audioQuality = if (preferences.useCustomAudioPreset) preferences.audioQuality else NOT_SPECIFIED

    fun updatePreferences() {
        preferences = DownloadUtil.DownloadPreferences.createFromPreferences()
    }

    fun updateAudioPreset(format: Int, quality: Int, convert: Boolean) {
        AUDIO_FORMAT.updateInt(format)
        AUDIO_QUALITY.updateInt(quality)
        AUDIO_CONVERT.updateBoolean(convert)
        USE_CUSTOM_AUDIO_PRESET.updateBoolean(
            format != NOT_SPECIFIED || quality != NOT_SPECIFIED || convert
        )
        updatePreferences()
    }

    Scaffold(
        containerColor = bg,
        contentWindowInsets = toolSideInsets,
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .windowInsetsPadding(toolSideInsets)
                        .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(onNavigateBack)
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.batch_url_import),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.batch_url_import_short_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary,
                        )
                    }
                }
                HorizontalDivider(color = border.copy(alpha = 0.4f))
            }
        },
        bottomBar = {
            Surface(color = bg) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(toolSideInsets)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Button(
                        onClick = {
                            if (!PreferenceUtil.isNetworkAvailableForDownload()) {
                                context.makeToast(PreferenceUtil.getNetworkErrorMessage())
                                return@Button
                            }
                            requestStoragePermission {
                                detectedUrls.forEach { url ->
                                    downloader.enqueue(
                                        Task(
                                            url = url,
                                            preferences = preferences.copy(
                                                extractAudio = selectedType == DownloadType.Audio,
                                            ),
                                        )
                                    )
                                }
                                context.makeToast(context.getString(R.string.task_added))
                                onNavigateBack()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        enabled = detectedUrls.isNotEmpty(),
                        shape = RoundedCornerShape(25.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 6.dp,
                            pressedElevation = 8.dp,
                        ),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(25.dp))
                                .then(
                                    if (detectedUrls.isNotEmpty())
                                        Modifier.background(GradientBrush)
                                    else
                                        Modifier.background(surfaceVariant)
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (detectedUrls.isNotEmpty()) Color.White
                                    else textSecondary.copy(alpha = 0.5f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (detectedUrls.isEmpty()) stringResource(R.string.download)
                                    else stringResource(R.string.download_task_count, detectedUrls.size),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = if (detectedUrls.isNotEmpty()) Color.White
                                    else textSecondary.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(8.dp))

            // ── URL Input Card ──
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = surface,
                border = BorderStroke(1.dp, border.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Link,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = primary,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.video_links),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = textPrimary,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it.take(MAX_URL_TEXT_LENGTH) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp),
                        placeholder = {
                            Text(
                                stringResource(R.string.batch_url_hint),
                                color = textSecondary.copy(alpha = 0.5f),
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        maxLines = 12,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 22.sp,
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = primary.copy(alpha = 0.4f),
                            unfocusedBorderColor = border.copy(alpha = 0.3f),
                            cursorColor = primary,
                            focusedTextColor = textPrimary,
                            unfocusedTextColor = textPrimary,
                            focusedContainerColor = bg,
                            unfocusedContainerColor = bg,
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val urls = findURLsFromString(clipboardManager.getText()?.toString().orEmpty())
                            if (urls.isEmpty()) {
                                context.makeToast(R.string.paste_fail_msg)
                            } else {
                                urlText = appendNewUrls(urlText, urls).take(MAX_URL_TEXT_LENGTH)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showPasteSuccess = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (showPasteSuccess) Icons.Outlined.CheckCircle
                                else Icons.Outlined.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = Color.White,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(
                                    if (showPasteSuccess) R.string.urls_pasted
                                    else R.string.paste_from_clipboard
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Download Type ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    DownloadType.Video to (Icons.Outlined.PlayCircle to R.string.download_video),
                    DownloadType.Audio to (Icons.Outlined.MusicNote to R.string.extract_audio),
                ).forEach { (type, pair) ->
                    val (icon, desc) = pair
                    val isSelected = selectedType == type
                    val selectedBgAnim by animateColorAsState(
                        targetValue = if (isSelected) chipSelectedBg else surface,
                        animationSpec = tween(250),
                        label = "cardBg"
                    )
                    val selectedIconTint by animateColorAsState(
                        targetValue = if (isSelected) primary else textSecondary,
                        animationSpec = tween(250),
                        label = "cardIconTint"
                    )
                    val selectedTextColor by animateColorAsState(
                        targetValue = if (isSelected) textPrimary else textSecondary,
                        animationSpec = tween(250),
                        label = "cardTextColor"
                    )
                    Surface(
                        modifier = Modifier.weight(1f).clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {
                                selectedType = type
                                EXTRACT_AUDIO.updateBoolean(type == DownloadType.Audio)
                                updatePreferences()
                            },
                        ),
                        shape = RoundedCornerShape(20.dp),
                        color = selectedBgAnim,
                        border = if (isSelected) null
                        else BorderStroke(1.dp, chipUnselectedBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = selectedIconTint,
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = when (type) {
                                        DownloadType.Video -> stringResource(R.string.video)
                                        DownloadType.Audio -> stringResource(R.string.audio)
                                        else -> ""
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = selectedTextColor,
                                )
                                Text(
                                    text = stringResource(desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textSecondary.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Selection Info ──
            if (detectedUrls.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().animateContentSize(),
                    shape = RoundedCornerShape(20.dp),
                    color = surface,
                    border = BorderStroke(1.dp, border.copy(alpha = 0.5f)),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = { showLinksExpanded = !showLinksExpanded },
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(chipSelectedBg, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Outlined.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = primary,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.link_count,
                                        detectedUrls.size,
                                        detectedUrls.size,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = textPrimary,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (detectedUrls.size > 1) {
                                    Text(
                                        text = stringResource(
                                            if (showLinksExpanded) R.string.collapse
                                            else R.string.view_all
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = primary,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {
                                                urlText = ""
                                                showLinksExpanded = true
                                            },
                                        )
                                        .padding(4.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.clear),
                                        modifier = Modifier.size(14.dp),
                                        tint = textSecondary,
                                    )
                                }
                            }
                        }
                        AnimatedVisibility(
                            visible = showLinksExpanded && detectedUrls.size > 1,
                            enter = expandVertically(),
                            exit = shrinkVertically(),
                        ) {
                            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)) {
                                HorizontalDivider(color = border.copy(alpha = 0.3f))
                                Spacer(Modifier.height(4.dp))
                                detectedUrls.take(MAX_LISTED_URLS).forEachIndexed { index, url ->
                                    Text(
                                        text = "${index + 1}. $url",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (index < detectedUrls.lastIndex) {
                                        Spacer(Modifier.height(2.dp))
                                    }
                                }
                                if (detectedUrls.size > MAX_LISTED_URLS) {
                                    Text(
                                        text = "…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // ── Format Settings Card ──
            Surface(
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                shape = RoundedCornerShape(20.dp),
                color = surface,
                border = BorderStroke(1.dp, border.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (selectedType == DownloadType.Video) Icons.Outlined.HighQuality
                            else Icons.Outlined.AudioFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (selectedType == DownloadType.Video) R.string.video_settings
                                else R.string.audio_settings
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = textPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(chipSelectedBg.copy(alpha = 0.5f), CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = {
                                        when (selectedType) {
                                            DownloadType.Video -> showVideoPresetDialog = true
                                            DownloadType.Audio -> showAudioPresetDialog = true
                                            else -> {}
                                        }
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.edit),
                                modifier = Modifier.size(14.dp),
                                tint = primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    if (selectedType == DownloadType.Video) {
                        Text(
                            text = stringResource(R.string.resolution),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = textSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val chips = listOf(
                                QualityChipItem(RES_HIGHEST, stringResource(R.string.quality_best), icon = Icons.Outlined.LocalFireDepartment),
                                QualityChipItem(1, "2160p"),
                                QualityChipItem(2, "1440p"),
                                QualityChipItem(3, "1080p"),
                                QualityChipItem(4, "720p"),
                                QualityChipItem(5, "480p"),
                            )
                            chips.forEach { chip ->
                                val sel = preferences.videoResolution == chip.value
                                Box(
                                    modifier = Modifier.widthIn(min = 48.dp),
                                    propagateMinConstraints = true,
                                ) {
                                    CompactChip(
                                        selected = sel,
                                        title = chip.label,
                                        icon = chip.icon,
                                        chipSelectedBg = chipSelectedBg,
                                        chipSelectedBorder = chipSelectedBorder,
                                        chipUnselectedBorder = chipUnselectedBorder,
                                        primary = primary,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary,
                                        onClick = {
                                            VIDEO_QUALITY.updateInt(chip.value)
                                            updatePreferences()
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.format),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = textSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SegmentedButton(
                                selected = preferences.videoFormat == FORMAT_QUALITY,
                                onClick = {
                                    VIDEO_FORMAT.updateInt(FORMAT_QUALITY)
                                    updatePreferences()
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                colors = segmentedColors(textPrimary, textSecondary, chipSelectedBg, chipUnselectedBorder),
                            ) {
                                Text(stringResource(R.string.quality), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium))
                            }
                            SegmentedButton(
                                selected = preferences.videoFormat == FORMAT_COMPATIBILITY,
                                onClick = {
                                    VIDEO_FORMAT.updateInt(FORMAT_COMPATIBILITY)
                                    updatePreferences()
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                colors = segmentedColors(textPrimary, textSecondary, chipSelectedBg, chipUnselectedBorder),
                            ) {
                                Text(stringResource(R.string.legacy), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium))
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.quality),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = textSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val chips = listOf(
                                QualityChipItem(NOT_SPECIFIED, stringResource(R.string.quality_best), icon = Icons.Outlined.LocalFireDepartment),
                                QualityChipItem(HIGH, "192K"),
                                QualityChipItem(MEDIUM, "128K"),
                                QualityChipItem(LOW, "64K"),
                            )
                            chips.forEach { chip ->
                                val sel = audioQuality == chip.value
                                Box(
                                    modifier = Modifier.widthIn(min = 56.dp),
                                    propagateMinConstraints = true,
                                ) {
                                    CompactChip(
                                        selected = sel,
                                        title = chip.label,
                                        icon = chip.icon,
                                        chipSelectedBg = chipSelectedBg,
                                        chipSelectedBorder = chipSelectedBorder,
                                        chipUnselectedBorder = chipUnselectedBorder,
                                        primary = primary,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary,
                                        onClick = { updateAudioPreset(audioFormat, chip.value, isConverting) },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.format),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = textSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SegmentedButton(
                                selected = !isConverting && audioFormat == OPUS,
                                onClick = { updateAudioPreset(OPUS, audioQuality, convert = false) },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                colors = segmentedColors(textPrimary, textSecondary, chipSelectedBg, chipUnselectedBorder),
                            ) {
                                Text("OPUS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium))
                            }
                            SegmentedButton(
                                selected = !isConverting && audioFormat == M4A,
                                onClick = { updateAudioPreset(M4A, audioQuality, convert = false) },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                colors = segmentedColors(textPrimary, textSecondary, chipSelectedBg, chipUnselectedBorder),
                            ) {
                                Text("M4A", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Download Summary ──
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = chipSelectedBg,
                border = BorderStroke(1.dp, chipSelectedBorder.copy(alpha = 0.25f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(primary.copy(alpha = 0.15f), RoundedCornerShape(5.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (selectedType == DownloadType.Video) Icons.Outlined.HighQuality
                            else Icons.Outlined.AudioFile,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = primary,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        val summary = if (selectedType == DownloadType.Video) {
                            listOf(
                                PreferenceStrings.getVideoResolutionDesc(preferences.videoResolution),
                                if (preferences.mergeToMkv) "MKV" else "MP4",
                                "${stringResource(R.string.video)} + ${stringResource(R.string.audio)}",
                            )
                        } else {
                            listOfNotNull(
                                getBatchAudioFormat(preferences),
                                PreferenceStrings.getAudioQualityDesc(audioQuality),
                                stringResource(R.string.audio),
                            )
                        }
                        Text(
                            text = summary.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.current_selection),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = textSecondary.copy(alpha = 0.6f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    // ── Dialogs ──
    if (showVideoPresetDialog) {
        var res by remember(preferences) { mutableIntStateOf(preferences.videoResolution) }
        var format by remember(preferences) { mutableIntStateOf(preferences.videoFormat) }
        VideoQuickSettingsDialog(
            videoResolution = res,
            videoFormatPreference = format,
            onResolutionSelect = { res = it },
            onFormatSelect = { format = it },
            onDismissRequest = { showVideoPresetDialog = false },
            onSave = {
                VIDEO_FORMAT.updateInt(format)
                VIDEO_QUALITY.updateInt(res)
                updatePreferences()
            },
        )
    }

    if (showAudioPresetDialog) {
        var quality by remember(preferences) { mutableIntStateOf(preferences.audioQuality) }
        var customPreset by remember(preferences) { mutableStateOf(preferences.useCustomAudioPreset) }
        var conversionFmt by remember(preferences) { mutableIntStateOf(preferences.audioConvertFormat) }
        var convertAudio by remember(preferences) { mutableStateOf(preferences.convertAudio) }
        var preferredFormat by remember(preferences) { mutableIntStateOf(preferences.audioFormat) }
        AudioQuickSettingsDialog(
            modifier = Modifier,
            preferences = preferences,
            audioQuality = quality,
            onQualitySelect = { quality = it },
            useCustomAudioPreset = customPreset,
            onCustomPresetToggle = { customPreset = it },
            convertAudio = convertAudio,
            onConvertToggled = { convertAudio = it },
            conversionFormat = conversionFmt,
            onConversionSelect = { conversionFmt = it },
            preferredFormat = preferredFormat,
            onPreferredSelect = { preferredFormat = it },
            onDismissRequest = { showAudioPresetDialog = false },
            onSave = {
                AUDIO_QUALITY.updateInt(quality)
                USE_CUSTOM_AUDIO_PRESET.updateBoolean(customPreset)
                AUDIO_CONVERSION_FORMAT.updateInt(conversionFmt)
                AUDIO_CONVERT.updateBoolean(convertAudio)
                AUDIO_FORMAT.updateInt(preferredFormat)
                updatePreferences()
            },
        )
    }
}

// ── Compact Chip ──
@Composable
private fun CompactChip(
    selected: Boolean,
    title: String,
    icon: ImageVector?,
    chipSelectedBg: Color,
    chipSelectedBorder: Color,
    chipUnselectedBorder: Color,
    primary: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
) {
    val bgAnim by animateColorAsState(
        targetValue = if (selected) chipSelectedBg else Color.Transparent,
        animationSpec = tween(250),
        label = "chipBg"
    )
    val contentAnim by animateColorAsState(
        targetValue = if (selected) primary else textSecondary,
        animationSpec = tween(250),
        label = "chipContent"
    )
    val textAnim by animateColorAsState(
        targetValue = if (selected) textPrimary else textSecondary,
        animationSpec = tween(250),
        label = "chipText"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            ),
        shape = RoundedCornerShape(10.dp),
        color = bgAnim,
        border = if (selected) BorderStroke(0.dp, Color.Transparent)
        else BorderStroke(1.dp, chipUnselectedBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(11.dp),
                    tint = contentAnim,
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = textAnim,
            )
        }
    }
}

@Composable
private fun segmentedColors(
    textPrimary: Color,
    textSecondary: Color,
    chipSelectedBg: Color,
    chipUnselectedBorder: Color,
) = SegmentedButtonDefaults.colors(
    activeContainerColor = chipSelectedBg,
    activeContentColor = textPrimary,
    inactiveContainerColor = Color.Transparent,
    inactiveContentColor = textSecondary,
    activeBorderColor = chipUnselectedBorder.copy(alpha = 0.3f),
    inactiveBorderColor = chipUnselectedBorder,
)
