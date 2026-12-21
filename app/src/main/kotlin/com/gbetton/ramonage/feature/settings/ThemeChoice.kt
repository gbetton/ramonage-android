package com.gbetton.ramonage.feature.settings

import com.gbetton.ramonage.core.ui.theme.AppTheme

/** The theme shown, and what choosing another one does. */
class ThemeChoice(val theme: AppTheme, val onChoose: (AppTheme) -> Unit)
