package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.domain.model.RemovalNotice

/** B6-Kicked. 가족에서 내보내졌다고 가족마다 한 번 알린다(FAM-7, NOTI-6). */
@Composable
fun KickedScreen(viewModel: KickedViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KickedContent(state = state, onAction = viewModel::onAction)
}

@Composable
fun KickedContent(
    state: KickedUiState,
    onAction: (KickedAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(YakTheme.colors.page)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("KickedScreen"),
    ) {
        FamilyMessage(
            mood = MascotMood.Sad,
            title = stringResource(R.string.kicked_title),
            message = state.notice?.let { stringResource(R.string.kicked_message, it.familyName) }.orEmpty(),
            modifier = Modifier.weight(1f),
        )
        BottomCTA {
            AppButton(
                text = stringResource(R.string.common_ok),
                onClick = { onAction(KickedAction.Confirm) },
                enabled = !state.isWorking,
                modifier = Modifier.testTag("KickedConfirm"),
            )
        }
    }
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { onAction(KickedAction.DismissSaveFailure) },
        onRetry = { onAction(KickedAction.Retry) },
    )
}

@Preview(name = "화이트")
@Composable
private fun KickedLightPreview() {
    YakTheme(darkTheme = false) { KickedContent(KickedUiState(listOf(RemovalNotice("family-1", "콩이네"))), {}) }
}

@Preview(name = "다크")
@Composable
private fun KickedDarkPreview() {
    YakTheme(darkTheme = true) { KickedContent(KickedUiState(listOf(RemovalNotice("family-1", "콩이네"))), {}) }
}
