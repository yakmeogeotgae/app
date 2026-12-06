package app.yakmeogeotgae.gallery

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 릴리스 빌드에는 갤러리가 없다(spec #14 AC-2). 앱 화면만 그린다. */
@Composable
fun GalleryHost(
    @Suppress("UNUSED_PARAMETER") intent: Intent?,
    content: @Composable () -> Unit,
) {
    content()
}

/** 릴리스 빌드에서는 아무것도 그리지 않는다. */
@Composable
fun GalleryEntry(
    @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier,
) = Unit
