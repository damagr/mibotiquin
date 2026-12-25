package com.mibotiquin.presentation.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.mibotiquin.domain.model.ExpiryStatus

@Composable
fun MiBotiquinTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CalmDarkColorScheme else CalmLightColorScheme
    val context = LocalContext.current

    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CalmTypography,
        shapes = CalmShapes,
        content = content
    )
}

// Paleta de estado de caducidad (recuadro de fecha + texto). Rojo solo para caducado.
@Composable
fun ExpiryColors(status: ExpiryStatus): ExpiryColorSet {
    val colors = MaterialTheme.colorScheme
    return when (status) {
        ExpiryStatus.OK, ExpiryStatus.EMPTY -> ExpiryColorSet(
            container = colors.surfaceContainerHighest,
            onContainer = colors.onSurface,
            text = colors.onSurfaceVariant
        )
        ExpiryStatus.SOON, ExpiryStatus.CRITICAL -> ExpiryColorSet(
            container = colors.tertiaryContainer,
            onContainer = colors.onTertiaryContainer,
            text = colors.onTertiaryContainer
        )
        ExpiryStatus.EXPIRED -> ExpiryColorSet(
            container = colors.errorContainer,
            onContainer = colors.onErrorContainer,
            text = colors.onErrorContainer
        )
    }
}

data class ExpiryColorSet(
    val container: Color,
    val onContainer: Color,
    val text: Color
)
