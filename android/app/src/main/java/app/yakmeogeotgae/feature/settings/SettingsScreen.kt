package app.yakmeogeotgae.feature.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.BuildConfig
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.OfflineRetryToast
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.ListRow
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.component.SectionTitle
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.model.Member

/** G1-Settings. 화면이 보일 때마다(앱이 앞으로 올 때, 내 프로필에서 돌아올 때) 내 정보를 다시 불러온다. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(SettingsAction.Load)
        onStopOrDispose {}
    }
    OfflineRetryToast(
        id = state.offlineToast,
        onShown = { viewModel.onAction(SettingsAction.ToastShown(it)) },
        onRetry = { viewModel.onAction(SettingsAction.Withdraw) },
    )
    SettingsContent(
        state = state,
        appVersion = BuildConfig.VERSION_NAME,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpenNotificationSettings = onOpenNotificationSettings,
        onOpenTerms = onOpenTerms,
        onOpenPrivacy = onOpenPrivacy,
    )
    LogoutDialog(shows = state.showsLogoutDialog, onAction = viewModel::onAction)
}

@Composable
fun SettingsContent(
    state: SettingsUiState,
    appVersion: String,
    onAction: (SettingsAction) -> Unit,
    onBack: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(YakTheme.colors.page).testTag("SettingsScreen")) {
        AppTopBar(
            title = stringResource(R.string.settings_title),
            onLeading = onBack,
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        when (state.loadState) {
            LoadState.LOADING -> Spacer(Modifier.weight(1f))
            LoadState.FAILED ->
                FullScreenError(
                    title = stringResource(R.string.load_failed_title),
                    message = stringResource(R.string.load_failed_message),
                    retryTitle = stringResource(R.string.common_retry),
                    onRetry = { onAction(SettingsAction.Load) },
                    modifier = Modifier.weight(1f),
                )
            LoadState.LOADED ->
                SettingsRows(
                    state = state,
                    appVersion = appVersion,
                    onAction = onAction,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onOpenTerms = onOpenTerms,
                    onOpenPrivacy = onOpenPrivacy,
                    modifier = Modifier.weight(1f),
                )
        }
    }
}

@Composable
private fun SettingsRows(
    state: SettingsUiState,
    appVersion: String,
    onAction: (SettingsAction) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.s24),
    ) {
        state.member?.let { member ->
            ProfileCard(member, onClick = { onAction(SettingsAction.EditProfile) }, Modifier.padding(top = Space.s4))
        }
        Section(R.string.settings_section_notification)
        ListRow(
            title = stringResource(R.string.settings_notification_title),
            subtitle = stringResource(R.string.settings_notification_subtitle),
            showsChevron = false,
            showsDivider = false,
            onClick = onOpenNotificationSettings,
            leading = { RowIcon(AppIcons.bell, colors.sub) },
            trailing = {
                Text(stringResource(R.string.settings_notification_open), style = AppType.bodyStrong, color = colors.accent)
            },
            modifier = Modifier.testTag("SettingsNotificationRow"),
        )
        Section(R.string.settings_section_app)
        ListRow(title = stringResource(R.string.settings_terms), onClick = onOpenTerms, leading = { RowIcon(AppIcons.info, colors.sub) })
        ListRow(
            title = stringResource(R.string.settings_privacy),
            onClick = onOpenPrivacy,
            leading = { RowIcon(AppIcons.lock, colors.sub) },
        )
        VersionRow(appVersion)
        Section(R.string.settings_section_account)
        ListRow(
            title = stringResource(R.string.settings_logout),
            subtitle = state.provider?.let { stringResource(it.loginText) },
            onClick = { onAction(SettingsAction.RequestLogout) },
            leading = { RowIcon(AppIcons.logout, colors.sub) },
            modifier = Modifier.testTag("SettingsLogoutRow"),
        )
        ListRow(
            title = stringResource(R.string.settings_withdraw),
            titleColor = colors.sub,
            showsDivider = false,
            onClick = { onAction(SettingsAction.Withdraw) },
            leading = { RowIcon(AppIcons.door, colors.sub) },
            enabled = !state.isPreparingWithdraw,
            modifier = Modifier.testTag("SettingsWithdrawRow"),
        )
    }
}

private val SocialProvider.loginText: Int
    get() =
        when (this) {
            SocialProvider.KAKAO -> R.string.settings_provider_kakao
            SocialProvider.APPLE -> R.string.settings_provider_apple
        }

/** 내 아이콘, 닉네임, `내 프로필 · 닉네임과 아이콘 바꾸기`(G1). */
@Composable
private fun ProfileCard(
    member: Member,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .background(colors.soft, AppShapes.card)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .padding(Space.s16)
            .testTag("SettingsProfileCard"),
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = MemberIcon.entries.firstOrNull { it.name.equals(member.icon, ignoreCase = true) }
        MemberAvatar(icon = icon, size = SettingsLayout.profileCardAvatar)
        Column(Modifier.weight(1f)) {
            Text(member.nickname.orEmpty(), style = AppType.listTitle, color = colors.text)
            Text(stringResource(R.string.settings_profile_subtitle), style = AppType.sub14, color = colors.sub)
        }
        Icon(painterResource(AppIcons.chevR), contentDescription = null, tint = colors.hint, modifier = Modifier.size(Sizes.iconButton))
    }
}

@Composable
private fun Section(title: Int) {
    SectionTitle(stringResource(title), Modifier.padding(top = SettingsLayout.sectionTop, bottom = Space.s4))
}

@Composable
private fun RowIcon(
    @DrawableRes icon: Int,
    color: Color,
) {
    Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(Sizes.icon))
}

/** `앱 버전` 줄. 누르지 않는다. */
@Composable
private fun VersionRow(version: String) {
    val colors = YakTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touch)
            .padding(vertical = Space.rowVertical)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(AppIcons.phone, colors.sub)
        Text(stringResource(R.string.settings_version), style = AppType.rowTitle, color = colors.text, modifier = Modifier.weight(1f))
        Text(version, style = AppType.bodyStrong, color = colors.sub)
    }
}

/** `로그아웃할까요?`(10-exceptions 1절). 로그아웃 버튼은 검은 버튼이다(spec #34 "AI가 정한 것"). */
@Composable
private fun LogoutDialog(
    shows: Boolean,
    onAction: (SettingsAction) -> Unit,
) {
    val title = stringResource(R.string.logout_dialog_title)
    val message = stringResource(R.string.logout_dialog_message)
    val cancel = stringResource(R.string.common_cancel)
    val confirm = stringResource(R.string.logout_dialog_confirm)
    val dialog =
        remember(shows, title, message, cancel, confirm) {
            if (!shows) {
                null
            } else {
                AppDialogContent(
                    title = title,
                    message = message,
                    actions =
                        AppDialogActions.Pair(
                            cancel = AppDialogButton(cancel, ButtonKind.Secondary) { onAction(SettingsAction.DismissLogout) },
                            confirm = AppDialogButton(confirm, ButtonKind.Dark) { onAction(SettingsAction.ConfirmLogout) },
                        ),
                )
            }
        }
    AppDialog(content = dialog, onDismiss = { onAction(SettingsAction.DismissLogout) })
}

private val previewState =
    SettingsUiState(
        loadState = LoadState.LOADED,
        member = Member("me", "태풍", "cloud"),
        provider = SocialProvider.KAKAO,
    )

@Preview(name = "화이트")
@Composable
private fun SettingsLightPreview() {
    YakTheme(darkTheme = false) { SettingsContent(previewState, "1.0.0", {}, {}, {}, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun SettingsDarkPreview() {
    YakTheme(darkTheme = true) { SettingsContent(previewState, "1.0.0", {}, {}, {}, {}, {}) }
}
