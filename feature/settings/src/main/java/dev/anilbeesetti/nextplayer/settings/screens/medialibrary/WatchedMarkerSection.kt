package dev.anilbeesetti.nextplayer.settings.screens.medialibrary

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ClickablePreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

/** Kids mode: the name tag that is written to descript.ion files for watched videos. */
@RequiresApi(Build.VERSION_CODES.R)
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WatchedMarkerSection(
    marker: String,
    onAction: (MediaLibraryPreferencesUiEvent) -> Unit,
) {
    val context = LocalContext.current
    var showDialog by rememberSaveable { mutableStateOf(value = false) }
    var hasAccess by remember { mutableStateOf(value = Environment.isExternalStorageManager()) }

    LifecycleResumeEffect(Unit) {
        hasAccess = Environment.isExternalStorageManager()
        if (hasAccess) onAction(MediaLibraryPreferencesUiEvent.MarkExistingWatchedVideos)
        onPauseOrDispose {}
    }

    ListSectionTitle(text = stringResource(id = R.string.watched_marker_section))
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        val needsAccess = marker.isNotBlank() && !hasAccess
        ClickablePreferenceItem(
            title = stringResource(id = R.string.watched_marker),
            description = if (marker.isBlank()) {
                stringResource(id = R.string.watched_marker_off)
            } else {
                stringResource(
                    R.string.watched_marker_on,
                    "$marker✓",
                )
            },
            icon = NextIcons.Check,
            onClick = { showDialog = true },
            isFirstItem = true,
            isLastItem = !needsAccess,
        )
        if (needsAccess) {
            ClickablePreferenceItem(
                title = stringResource(id = R.string.watched_marker_permission),
                description = stringResource(id = R.string.watched_marker_permission_desc),
                icon = NextIcons.Check,
                onClick = { context.openAllFilesAccessSettings() },
                isFirstItem = false,
                isLastItem = true,
            )
        }
    }

    if (showDialog) {
        var input by rememberSaveable { mutableStateOf(value = marker) }
        NextDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(text = stringResource(id = R.string.watched_marker)) },
            content = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(n = 10) },
                    singleLine = true,
                    placeholder = { Text(text = "A") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDialog = false
                        onAction(MediaLibraryPreferencesUiEvent.UpdateWatchedMarker(marker = input))
                        if (input.isNotBlank() && !hasAccess) context.openAllFilesAccessSettings()
                    },
                ) { Text(text = stringResource(id = R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            },
        )
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun Context.openAllFilesAccessSettings() {
    try {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                "package:$packageName".toUri(),
            ),
        )
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
    }
}
