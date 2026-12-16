package app.yakmeogeotgae.gallery

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import app.yakmeogeotgae.flow.SituationRunner

/** 릴리스 빌드에는 갤러리가 없다(spec #14 AC-2). 앱 화면만 그린다. */
@Composable
fun GalleryHost(
    @Suppress("UNUSED_PARAMETER") intent: Intent?,
    @Suppress("UNUSED_PARAMETER") situations: SituationRunner? = null,
    content: @Composable () -> Unit,
) {
    content()
}

/** 가족 탭 오른쪽 위의 톱니바퀴 칸. 릴리스 빌드에는 갤러리가 없어 누르는 것만 받는다. */
@Composable
fun GalleryEntry(
    onClick: () -> Unit,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
