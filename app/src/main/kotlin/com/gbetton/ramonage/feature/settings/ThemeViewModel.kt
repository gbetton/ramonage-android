package com.gbetton.ramonage.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The [theme] of the administrator [email]. */
data class AdminTheme(val email: String, val theme: AppTheme)

/** The theme of the administrator signed in, which they change in the settings. */
class ThemeViewModel(private val repository: ThemeRepository) : ViewModel() {
    private val state = MutableStateFlow<AdminTheme?>(null)

    /** Null until the theme of the first administrator is read. */
    val uiState: StateFlow<AdminTheme?> = state.asStateFlow()
    private var reading: Job? = null

    /** Reads the theme of the administrator [email], unless it is already known. */
    fun open(email: String) {
        reading?.cancel()
        if (state.value?.email == email) return
        reading = viewModelScope.launch { state.value = AdminTheme(email, repository.theme(email)) }
    }

    /** Shows [theme] at once, and keeps it for the next launches. */
    fun choose(theme: AppTheme) {
        val email = state.value?.email ?: return
        state.value = AdminTheme(email, theme)
        viewModelScope.launch { repository.keep(email, theme) }
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    ThemeViewModel((this[APPLICATION_KEY] as RamonageApplication).container.themeRepository)
                }
            }
    }
}
