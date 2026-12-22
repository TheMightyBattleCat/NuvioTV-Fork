package com.nuvio.tv.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nuvio.tv.R
import com.nuvio.tv.data.mediaserver.ServerVideoQuality
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.components.PlayerPanelRow
import java.util.Locale

/** The original file first, then what the server can convert it to. */
@Composable
internal fun ServerQualityDialog(
    state: ServerQualityState,
    onSelected: (ServerVideoQuality?) -> Unit,
    onDismiss: () -> Unit
) {
    val rows: List<ServerVideoQuality?> = remember(state.options) { listOf(null) + state.options }
    val selectedIndex = if (state.playsOriginal) 0 else rows.indexOfFirst { it != null && it == state.current }
    val focusIndex = selectedIndex.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = focusIndex)
    val focusRequesters = remember(rows.size) { rows.map { FocusRequester() } }
    val openingFocusGiven = remember { mutableStateOf(false) }

    NuvioDialog(onDismiss = onDismiss, title = stringResource(R.string.player_quality_title)) {
        val maxListHeight = (LocalConfiguration.current.screenHeightDp * 0.55f).dp
        LazyColumn(
            modifier = Modifier.heightIn(max = maxListHeight),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs),
            contentPadding = PaddingValues(vertical = NuvioTheme.spacing.sm)
        ) {
            itemsIndexed(rows) { index, quality ->
                if (index == focusIndex && !openingFocusGiven.value) {
                    LaunchedEffect(Unit) {
                        runCatching { focusRequesters[index].requestFocus() }
                        openingFocusGiven.value = true
                    }
                }
                val bitrate = quality?.maxBitrateKbps
                PlayerPanelRow(
                    title = when {
                        quality == null -> stringResource(R.string.player_quality_original)
                        bitrate == null -> stringResource(R.string.player_quality_convert)
                        else -> stringResource(R.string.player_quality_mbps, qualityMbps(bitrate))
                    },
                    selected = index == selectedIndex,
                    onClick = { onSelected(quality) },
                    modifier = Modifier.focusRequester(focusRequesters[index]),
                    subtitle = when {
                        quality == null -> stringResource(R.string.player_quality_original_detail)
                        bitrate == null -> stringResource(R.string.player_quality_convert_detail, sourceCodecName(state.sourceCodec))
                        else -> "${quality.height}p"
                    }
                )
            }
        }
    }
}

/** 20000 is "20", 1500 is "1.5". */
internal fun qualityMbps(kbps: Int): String =
    if (kbps % 1_000 == 0) (kbps / 1_000).toString() else String.format(Locale.getDefault(), "%.1f", kbps / 1_000f)

internal fun sourceCodecName(codec: String?): String = when (val name = codec?.trim()?.lowercase(Locale.ROOT).orEmpty()) {
    "vc1" -> "VC-1"
    "mpeg2video", "mpeg2" -> "MPEG-2"
    "mpeg4" -> "MPEG-4"
    else -> name.uppercase(Locale.ROOT)
}
