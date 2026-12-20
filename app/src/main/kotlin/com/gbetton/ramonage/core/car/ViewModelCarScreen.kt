package com.gbetton.ramonage.core.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * A screen of the car over `ViewModel`s, which end with it: drawn again at each of the [changes], and loaded again by
 * [refresh] each time it shows.
 */
abstract class ViewModelCarScreen(carContext: CarContext) : Screen(carContext) {
    protected val store = ViewModelStore()

    /** Emits each time the screen must be drawn again. */
    protected abstract val changes: Flow<*>

    init {
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onCreate(owner: LifecycleOwner) {
                    lifecycleScope.launch { changes.collect { invalidate() } }
                }

                override fun onStart(owner: LifecycleOwner) = refresh()

                override fun onDestroy(owner: LifecycleOwner) = store.clear()
            },
        )
    }

    protected abstract fun refresh()

    /** The `ViewModel` made by [create], kept until the screen is closed. */
    protected inline fun <reified T : ViewModel> viewModel(noinline create: () -> T): T =
        ViewModelProvider.create(store, viewModelFactory { initializer { create() } })[T::class]
}
