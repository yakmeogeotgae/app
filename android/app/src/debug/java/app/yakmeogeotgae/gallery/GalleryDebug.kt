package app.yakmeogeotgae.gallery

import android.content.Intent
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import app.yakmeogeotgae.core.designsystem.gallery.ComponentGallery
import app.yakmeogeotgae.core.designsystem.gallery.GalleryLaunch
import app.yakmeogeotgae.core.designsystem.gallery.GalleryPage
import app.yakmeogeotgae.core.designsystem.gallery.GallerySituation
import app.yakmeogeotgae.flow.SituationRunner
import app.yakmeogeotgae.launch.DebugSituation

/** 실행 인자의 이름 (spec #14 "AI가 정한 것"). `adb shell am start ... --es gallery Buttons` */
internal object GalleryExtras {
    const val PAGE = "gallery"
    const val BOTTOM = "galleryBottom"
    const val OPEN = "galleryOpen"

    /** 실행 인자를 읽는다. `gallery`가 없으면 갤러리를 열지 않는다. 모르는 쪽 이름이면 목록에서 연다. */
    fun launch(intent: Intent?): GalleryLaunch? {
        val page = intent?.getStringExtra(PAGE) ?: return null
        return GalleryLaunch(
            page = GalleryPage.fromName(page),
            startsAtBottom = intent.getBooleanExtra(BOTTOM, false),
            opensOverlay = intent.getBooleanExtra(OPEN, false),
        )
    }
}

private val LocalGalleryOpener = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * 디버그 빌드의 갤러리 자리. 앱 화면([content]) 위에 갤러리를 전체 화면으로 덮는다.
 * 앱 화면은 그대로 두므로 갤러리를 닫으면 보던 탭(가족 탭)으로 돌아간다.
 */
@Composable
fun GalleryHost(
    intent: Intent?,
    situations: SituationRunner? = null,
    content: @Composable () -> Unit,
) {
    val initial = remember(intent) { GalleryExtras.launch(intent) }
    var isOpen by rememberSaveable { mutableStateOf(initial != null) }
    CompositionLocalProvider(LocalGalleryOpener provides { isOpen = true }) {
        Box {
            // 갤러리가 덮는 동안 아래 앱 화면은 TalkBack이 읽지 않고, 누름도 받지 않는다.
            Box(if (isOpen) Modifier.clearAndSetSemantics {} else Modifier) { content() }
            if (isOpen) {
                ComponentGallery(
                    onClose = { isOpen = false },
                    launch = initial ?: GalleryLaunch(),
                    modifier = Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                    situations = DebugSituation.entries.map { GallerySituation(it.value, it.title) },
                    onSituation = { id ->
                        isOpen = false
                        DebugSituation.of(id)?.let { situations?.request(it) }
                    },
                )
            }
        }
    }
}

/**
 * 가족 탭 오른쪽 위의 톱니바퀴 칸. 누르면 [onClick]이고, 디버그 빌드는 길게 누르면 갤러리를 연다.
 * TalkBack은 사용자 지정 동작으로도 연다.
 */
@Composable
fun GalleryEntry(
    onClick: () -> Unit,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val open = LocalGalleryOpener.current
    Box(
        modifier =
            modifier
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onLongClick = open,
                    onClick = onClick,
                ).testTag("GalleryEntry")
                .semantics {
                    customActions =
                        listOf(
                            CustomAccessibilityAction("부품 갤러리 열기") {
                                open()
                                true
                            },
                        )
                },
        contentAlignment = Alignment.Center,
        content = content,
    )
}
