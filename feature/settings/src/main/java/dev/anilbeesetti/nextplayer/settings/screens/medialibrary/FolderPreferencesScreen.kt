package dev.anilbeesetti.nextplayer.settings.screens.medialibrary

import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.common.extensions.prettyName
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.SelectablePreference
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.plus
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import java.io.File

@Composable
fun FolderPreferencesScreen(viewModel: FolderPreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle(
        minActiveState = Lifecycle.State.RESUMED,
    )

    FolderPreferencesScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun FolderPreferencesScreenContent(
    state: FolderPreferencesUiState,
    onAction: (FolderPreferencesUiEvent) -> Unit,
) {
    val context = LocalContext.current
    val listFocusRequester = rememberTvListFocusRequester()

    val pickFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        val path = treeUriToPath(treeUri)
        if (path != null) {
            onAction(FolderPreferencesUiEvent.AddAllowedFolder(path))
        } else {
            Toast.makeText(
                context,
                R.string.folder_not_supported,
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    Scaffold(
        topBar = {
            NextTopAppBar(
                title = stringResource(id = R.string.manage_folders),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = { onAction(FolderPreferencesUiEvent.NavigateUp) },
                        modifier = Modifier.tvFocusDown(target = listFocusRequester),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { innerPadding ->
        when (state.foldersDataState) {
            is DataState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues = innerPadding),
                ) { CircularProgressIndicator(modifier = Modifier.align(Alignment.Center)) }
            }

            is DataState.Success -> {
                val restrictMode = state.preferences.restrictToSelectedFolders
                val scannedFolders = state.foldersDataState.value

                // Folders the user picked via the folder browser that aren't in scannedFolders
                // themselves (e.g. a parent folder with no videos directly inside it, only in
                // its subfolders). Shown so they stay visible and removable; isFolderVisible
                // matches allowed folders by path prefix, so they already cover every current
                // and future subfolder without needing to be listed individually.
                val manuallyAddedFolders = if (restrictMode) {
                    state.preferences.allowedFolders
                        .filterNot { allowed -> scannedFolders.any { it.path == allowed } }
                        .map { path ->
                            Folder(
                                name = File(path).prettyName,
                                path = path,
                                dateModified = 0L,
                            )
                        }
                } else {
                    emptyList()
                }
                val displayFolders = (scannedFolders + manuallyAddedFolders).sortedBy { it.path }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .tvListFocus(focusRequester = listFocusRequester),
                    contentPadding = innerPadding + PaddingValues(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(id = R.string.restrict_to_selected_folders),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Switch(
                                checked = restrictMode,
                                onCheckedChange = {
                                    onAction(FolderPreferencesUiEvent.ToggleRestrictMode)
                                },
                            )
                        }
                        Text(
                            text = stringResource(id = R.string.restrict_to_selected_folders_desc),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    if (restrictMode) {
                        item {
                            PreferenceItem(
                                title = stringResource(id = R.string.add_folder),
                                description = stringResource(id = R.string.add_folder_desc),
                                icon = NextIcons.Add,
                                enabled = true,
                                onClick = { pickFolderLauncher.launch(null) },
                                isFirstItem = true,
                                isLastItem = displayFolders.isEmpty(),
                            )
                        }
                    }

                    itemsIndexed(displayFolders) { index, folder ->
                        SelectablePreference(
                            title = folder.name,
                            description = folder.path,
                            selected = if (restrictMode) {
                                folder.path in state.preferences.allowedFolders
                            } else {
                                folder.path in state.preferences.excludeFolders
                            },
                            onClick = {
                                onAction(
                                    if (restrictMode) {
                                        FolderPreferencesUiEvent.UpdateAllowList(folder.path)
                                    } else {
                                        FolderPreferencesUiEvent.UpdateExcludeList(folder.path)
                                    },
                                )
                            },
                            isFirstItem = index == 0 && !restrictMode,
                            isLastItem = index == displayFolders.lastIndex,
                        )
                    }
                }
            }

            is DataState.Error -> Unit
        }
    }
}

/**
 * File path of a folder picked with the system folder browser, for internal storage and
 * SD cards/USB drives, or null for providers that aren't plain storage (e.g. Downloads, cloud).
 */
private fun treeUriToPath(treeUri: Uri): String? {
    if (treeUri.authority != "com.android.externalstorage.documents") return null
    val documentId = DocumentsContract.getTreeDocumentId(treeUri)
    val volume = documentId.substringBefore(delimiter = ":")
    val relativePath = documentId.substringAfter(
        delimiter = ":",
        missingDelimiterValue = "",
    )
        .trim('/')
    val root = if (volume.equals(
            "primary",
            ignoreCase = true,
        )
    ) {
        Environment.getExternalStorageDirectory().path
    } else {
        "/storage/$volume"
    }
    return if (relativePath.isEmpty()) root else "$root/$relativePath"
}

@PreviewLightDark
@Composable
private fun FolderPreferencesScreenPreview() {
    NextPlayerTheme {
        FolderPreferencesScreenContent(
            state = FolderPreferencesUiState(),
            onAction = {},
        )
    }
}
