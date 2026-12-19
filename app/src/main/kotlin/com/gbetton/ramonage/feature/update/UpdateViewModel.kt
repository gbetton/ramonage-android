package com.gbetton.ramonage.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.BuildConfig
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Why the app was not updated. */
enum class UpdateProblem { DOWNLOAD, INSTALL }

/**
 * The version of the app.
 *
 * @param installed the version installed, as shown.
 * @param available the newer version published, null when none is known.
 * @param progress how much of it is downloaded, in percent, null when it is not being downloaded.
 * @param problem why the last update failed, until the next one.
 */
data class UpdateUiState(
    val installed: String,
    val available: AppUpdate? = null,
    val progress: Int? = null,
    val problem: UpdateProblem? = null,
)

/** Looks for a newer version of the app, then downloads and installs it when asked. */
class UpdateViewModel(private val repository: UpdatesRepository, installed: String) : ViewModel() {
    private val version = AppVersion.parse(installed)
    private val state = MutableStateFlow(UpdateUiState(installed))
    val uiState: StateFlow<UpdateUiState> = state.asStateFlow()
    private var updating: Job? = null

    /** Looks for a newer version; a failure changes nothing, so that it never announces one. */
    fun check() {
        viewModelScope.launch {
            val published = repository.published()
            if (published is ApiResult.Success) {
                val newer = published.value?.takeIf { version != null && it.version > version }
                state.update { it.copy(available = newer) }
            }
        }
    }

    /** Downloads the newer version, then has Android install it; nothing while it is being downloaded. */
    fun update() {
        val update = state.value.available
        if (update == null || state.value.progress != null) return
        // An installation still waiting for an answer gives way: its confirmation may have been left without one.
        updating?.cancel()
        state.update { it.copy(progress = 0, problem = null) }
        updating =
            viewModelScope.launch {
                val downloaded = repository.download(update) { percent -> state.update { it.copy(progress = percent) } }
                // The button is back while Android asks for the confirmation, to ask for it again.
                state.update { it.copy(progress = null) }
                when (downloaded) {
                    is ApiResult.Failure -> state.update { it.copy(problem = UpdateProblem.DOWNLOAD) }

                    is ApiResult.Success ->
                        if (repository.install(downloaded.value) == InstallOutcome.FAILED) {
                            state.update { it.copy(problem = UpdateProblem.INSTALL) }
                        }
                }
            }
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    UpdateViewModel(container.updatesRepository, BuildConfig.VERSION_NAME)
                }
            }
    }
}
