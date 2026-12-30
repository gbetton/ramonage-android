package com.gbetton.ramonage.feature.phone

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The kind of the requests that a notification touched asks for, until they are shown: after the sign-in if needed. */
class RequestToOpenViewModel : ViewModel() {
    private val state = MutableStateFlow<RequestKind?>(null)
    val kind: StateFlow<RequestKind?> = state.asStateFlow()

    fun open(kind: RequestKind) {
        state.value = kind
    }

    fun opened() {
        state.value = null
    }
}
