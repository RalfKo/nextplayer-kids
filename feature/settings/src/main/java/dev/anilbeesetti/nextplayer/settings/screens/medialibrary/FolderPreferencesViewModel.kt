package dev.anilbeesetti.nextplayer.settings.screens.medialibrary

import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class FolderPreferencesViewModel(
    mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @InjectedParam internal var output: Output,
) : MviViewModel<FolderPreferencesUiState, FolderPreferencesUiEvent>() {

    data class Output(val navigateUp: () -> Unit)

    private val stateInternal = MutableStateFlow(
        value = FolderPreferencesUiState(
            preferences = preferencesRepository.applicationPreferences.value,
        ),
    )
    override val state: StateFlow<FolderPreferencesUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            mediaRepository.observeFolders().collect {
                stateInternal.update { currentState ->
                    currentState.copy(foldersDataState = DataState.Success(value = it))
                }
            }
        }

        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect { preferences ->
                stateInternal.update { currentState ->
                    currentState.copy(preferences = preferences)
                }
            }
        }
    }

    override fun onAction(action: FolderPreferencesUiEvent) {
        when (action) {
            is FolderPreferencesUiEvent.NavigateUp -> output.navigateUp()
            is FolderPreferencesUiEvent.UpdateExcludeList -> updateExcludeList(action.path)
            is FolderPreferencesUiEvent.UpdateAllowList -> updateAllowList(action.path)
            is FolderPreferencesUiEvent.ToggleRestrictMode -> toggleRestrictMode()
            is FolderPreferencesUiEvent.AddAllowedFolder -> addAllowedFolder(action.path)
        }
    }

    /**
     * Adds [path] to the allow list, if not already present. Unlike [updateAllowList] this never
     * removes it, so it's safe to call from a folder picker where re-picking the same folder
     * shouldn't toggle it off. Since [dev.anilbeesetti.nextplayer.core.model.isFolderVisible]
     * matches allowed folders by path prefix, any folder added here also covers all of its
     * current and future subfolders.
     */
    private fun addAllowedFolder(path: String) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    allowedFolders = if (path in
                        it.allowedFolders
                    ) {
                        it.allowedFolders
                    } else {
                        it.allowedFolders + path
                    },
                )
            }
        }
    }

    private fun updateAllowList(path: String) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    allowedFolders = if (path in it.allowedFolders) {
                        it.allowedFolders - path
                    } else {
                        it.allowedFolders + path
                    },
                )
            }
        }
    }

    private fun toggleRestrictMode() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(restrictToSelectedFolders = !it.restrictToSelectedFolders)
            }
        }
    }

    private fun updateExcludeList(path: String) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    excludeFolders = if (path in it.excludeFolders) {
                        it.excludeFolders - path
                    } else {
                        it.excludeFolders + path
                    },
                )
            }
        }
    }
}

data class FolderPreferencesUiState(
    val foldersDataState: DataState<List<Folder>> = DataState.Loading,
    val preferences: ApplicationPreferences = ApplicationPreferences(),
)

sealed interface FolderPreferencesUiEvent {
    data object NavigateUp : FolderPreferencesUiEvent

    data class UpdateExcludeList(val path: String) : FolderPreferencesUiEvent

    data class UpdateAllowList(val path: String) : FolderPreferencesUiEvent

    data object ToggleRestrictMode : FolderPreferencesUiEvent

    data class AddAllowedFolder(val path: String) : FolderPreferencesUiEvent
}
