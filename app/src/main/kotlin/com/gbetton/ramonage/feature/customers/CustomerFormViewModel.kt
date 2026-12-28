package com.gbetton.ramonage.feature.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.isSessionExpired
import com.gbetton.ramonage.feature.address.AddressesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The form to add a customer, or to change one.
 *
 * @param opened the form shown: [NEW_CUSTOMER], the id of the customer changed, or null before it is opened.
 * @param initial the values the form opened with: closing it once they are changed asks for a confirmation.
 * @param submitted whether *Enregistrer* was tapped: every field then shows its error.
 * @param edited the fields typed in or chosen: each one shows its error as soon as it is.
 * @param saveError why the last save failed; the values stay for another try.
 * @param usedEmail the email address the last save was refused for, already another customer's: in error until changed.
 * @param saved the customer added, once the back end has saved it.
 */
data class CustomerFormUiState(
    val opened: String? = null,
    val initial: CustomerFormValues = CustomerFormValues(),
    val values: CustomerFormValues = initial,
    val submitted: Boolean = false,
    val edited: Set<CustomerField> = emptySet(),
    val suggestions: List<String> = emptyList(),
    val saving: Boolean = false,
    val saveError: ApiError? = null,
    val usedEmail: String? = null,
    val saved: Customer? = null,
) {
    /**
     * The errors to show: those of the fields edited, or all of them once the form was submitted, and the address
     * refused by the back end. That one does not prevent saving again: the other customer may have been corrected.
     */
    val errors: Map<CustomerField, FieldError>
        get() {
            val found = values.errors().filterKeys { submitted || it in edited }
            return if (emailRefused) found + (CustomerField.EMAIL to FieldError.EMAIL_USED) else found
        }

    /** Whether the email address typed is the one the back end refused. */
    val emailRefused: Boolean
        get() = usedEmail != null && values.email.trim() == usedEmail

    /** Whether something was typed or chosen: closing the form then asks for a confirmation. */
    val changed: Boolean
        get() = values != initial

    /** The id of the customer changed, or null for a new one. */
    val editing: String?
        get() = opened?.takeIf { it != NEW_CUSTOMER }

    /** Whether the back end no longer knows the session. */
    val sessionExpired: Boolean
        get() = saveError.isSessionExpired

    companion object {
        /** [opened] for the form of a new customer. */
        const val NEW_CUSTOMER = ""
    }
}

/** Fills the form to add or change a customer, suggests addresses, and saves the customer through the back end. */
class CustomerFormViewModel(private val customers: CustomersRepository, private val addresses: AddressesRepository) :
    ViewModel() {
    private val state = MutableStateFlow(CustomerFormUiState())
    val uiState: StateFlow<CustomerFormUiState> = state.asStateFlow()
    private var suggesting: Job? = null
    private var saving: Job? = null

    /**
     * Opens the form of [customer], or of a new customer when null. The form already open for it is kept as it is,
     * when the screen is shown again (rotation).
     */
    fun open(customer: Customer?) {
        val opened = customer?.id ?: CustomerFormUiState.NEW_CUSTOMER
        if (state.value.opened == opened) return
        close()
        val initial = customer?.toFormValues() ?: CustomerFormValues()
        state.value = CustomerFormUiState(opened = opened, initial = initial)
    }

    /** The form with a field typed in or chosen; [field] names it, null for one that has no error (flue pipe). */
    fun change(field: CustomerField?, values: CustomerFormValues) = state.update {
        it.copy(values = values, edited = if (field == null) it.edited else it.edited + field)
    }

    /** The address typed in: the back end suggests whole addresses once the typing pauses. */
    fun changeAddress(address: String) {
        change(CustomerField.ADDRESS, state.value.values.copy(address = address))
        suggesting?.cancel()
        suggesting =
            viewModelScope.launch {
                delay(SUGGESTION_DELAY_MILLIS)
                // No suggestion when the address service fails: the address typed is kept as it is.
                val found = (addresses.suggest(address) as? ApiResult.Success)?.value.orEmpty()
                state.update { it.copy(suggestions = found.filter { label -> label != address }) }
            }
    }

    fun pickAddress(address: String) {
        suggesting?.cancel()
        change(CustomerField.ADDRESS, state.value.values.copy(address = address))
        state.update { it.copy(suggestions = emptyList()) }
    }

    /**
     * Saves the customer if the form is valid.
     *
     * @return the first field in error, for the focus, or null when the form is sent.
     */
    fun save(): CustomerField? {
        val current = state.value
        // A suggestion still coming would show again under the address.
        suggesting?.cancel()
        state.update { it.copy(submitted = true, suggestions = emptyList()) }
        val invalid = CustomerField.entries.firstOrNull { it in current.values.errors() }
        // A form not open yet (the customer changed is still loading) would be saved as a new customer.
        if (invalid != null || current.saving || current.opened == null) return invalid
        state.update { it.copy(saving = true, saveError = null, usedEmail = null) }
        saving =
            viewModelScope.launch {
                val result =
                    current.editing?.let { customers.update(it, current.values) } ?: customers.create(current.values)
                state.update {
                    when (result) {
                        is ApiResult.Success -> it.copy(saving = false, saved = result.value)

                        is ApiResult.Failure ->
                            if (result.error.isEmailUsed) {
                                it.copy(saving = false, usedEmail = current.values.email.trim())
                            } else {
                                it.copy(saving = false, saveError = result.error)
                            }
                    }
                }
            }
        return null
    }

    /**
     * Closes the form; a save still running is dropped. The values stay on screen while it closes: the next
     * [open] starts again from the customer.
     */
    fun close() {
        suggesting?.cancel()
        saving?.cancel()
        state.update {
            it.copy(opened = null, saving = false, saved = null, saveError = null, suggestions = emptyList())
        }
    }

    companion object {
        const val SUGGESTION_DELAY_MILLIS = 300L

        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    CustomerFormViewModel(container.customersRepository, container.addressesRepository)
                }
            }
    }
}
