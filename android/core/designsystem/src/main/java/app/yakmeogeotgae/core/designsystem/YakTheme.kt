// 약먹었개 테마. 앱 맨 바깥에서 YakTheme { ... } 로 감싸요.
// 화면에서는 YakTheme.colors.accent, AppType.listTitle 처럼 써요.
// Material 3 컴포넌트(텍스트 커서, 기본 다이얼로그 등)도 같은 색을 쓰도록 colorScheme을 맞춰 뒀어요.

package app.yakmeogeotgae.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

@Composable
fun YakTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val c = if (darkTheme) DarkAppColors else LightAppColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            primaryContainer = c.tint, onPrimaryContainer = c.accent,
            background = c.page, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.soft, onSurfaceVariant = c.sub,
            outline = c.line, outlineVariant = c.line,
            error = c.miss, onError = c.onAccent,
            scrim = c.overlay,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            primaryContainer = c.tint, onPrimaryContainer = c.accent,
            background = c.page, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.soft, onSurfaceVariant = c.sub,
            outline = c.line, outlineVariant = c.line,
            error = c.miss, onError = c.onAccent,
            scrim = c.overlay,
        )
    }
    val typography = Typography(
        headlineMedium = AppType.largeTitle,
        titleLarge = AppType.sheetTitle,
        titleMedium = AppType.sectionTitle,
        bodyLarge = AppType.listTitle,
        bodyMedium = AppType.body,
        bodySmall = AppType.sub13,
        labelLarge = AppType.button,
        labelMedium = AppType.badge,
        labelSmall = AppType.tabOff,
    )
    CompositionLocalProvider(LocalAppColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}

object YakTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable
        get() = LocalAppColors.current
}
