package com.gbetton.ramonage.feature.update

/** The version [installed], with a newer one [available] if given. */
fun updateState(
    installed: String = "0.1.0.57",
    available: String? = null,
    progress: Int? = null,
    problem: UpdateProblem? = null,
) = UpdateUiState(
    installed = installed,
    available = available?.let { AppUpdate(AppVersion.parse(it)!!, "https://example.com/apk", 9) },
    progress = progress,
    problem = problem,
)
