package app.yakmeogeotgae.feature.medication

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppCard
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarActionStyle
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ButtonWidth
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.domain.Josa

/**
 * D2-MedDetail. 처방 줄, `다시 먹이기`, `다른 반려동물에게 걸기`는 처방 화면(#28)이 생기기 전까지 눌러도 아무것도 하지 않는다.
 */
@Composable
fun MedicationDetailScreen(
    list: MedicationListViewModel,
    medicationId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    viewModel: MedicationDetailViewModel =
        hiltViewModel<MedicationDetailViewModel, MedicationDetailViewModel.Factory> { it.create(list, medicationId) },
) {
    val listState by list.state.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(list) {
        list.onAction(MedicationListAction.Load)
        onStopOrDispose {}
    }
    MedicationDetailContent(
        detail = listState.details[medicationId],
        onBack = onBack,
        onEdit = onEdit,
        onDelete = { viewModel.onAction(MedicationDetailAction.DeleteTapped) },
    )
    MedicationDetailDialogHost(state.dialog, viewModel::onAction)
}

@Composable
fun MedicationDetailContent(
    detail: MedicationDetail?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(YakTheme.colors.page)
            .statusBarsPadding()
            .testTag("MedicationDetailScreen"),
    ) {
        AppTopBar(
            title = detail?.name.orEmpty(),
            onLeading = onBack,
            actionTitle = if (detail?.canDelete == true) stringResource(R.string.med_delete) else null,
            actionStyle = AppTopBarActionStyle.Sub,
            onAction = onDelete,
        )
        if (detail == null) return@Column
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Space.screen, vertical = Space.s8),
        ) {
            MedicationCard(detail, onEdit)
            if (detail.isLocked) {
                Text(
                    text = stringResource(R.string.med_locked_note),
                    style = AppType.caption,
                    color = YakTheme.colors.hint,
                    modifier = Modifier.padding(top = Space.s10),
                )
            }
            if (detail.active.isNotEmpty()) {
                SectionTitle(stringResource(R.string.med_active_section))
                detail.active.forEach { item -> ActivePrescriptionRow(item) }
            }
            if (detail.ended.isNotEmpty()) {
                SectionTitle(stringResource(R.string.med_ended_section))
                detail.ended.forEach { item ->
                    PrescriptionRow(item) {
                        AppButton(
                            text = stringResource(R.string.med_restart),
                            onClick = {},
                            kind = ButtonKind.Secondary,
                            size = ButtonSize.Small,
                            width = ButtonWidth.Hug,
                        )
                    }
                }
            }
            AppButton(
                text = stringResource(R.string.med_prescribe_other),
                onClick = {},
                kind = ButtonKind.Tint,
                icon = AppIcons.plus,
                modifier = Modifier.padding(top = Space.s16).testTag("MedicationPrescribe"),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = AppType.sectionTitle,
        color = YakTheme.colors.text,
        modifier = Modifier.padding(top = Space.s20).semantics { heading() },
    )
}

/** 이름, 단위, 메모 카드 */
@Composable
private fun MedicationCard(
    detail: MedicationDetail,
    onEdit: () -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    AppCard {
        CardRow(stringResource(R.string.med_detail_name), detail.name, detail.isLocked)
        Divider()
        CardRow(stringResource(R.string.med_unit_label), detail.unit, detail.isLocked)
        Divider()
        Row(
            Modifier.padding(vertical = Space.s10),
            horizontalArrangement = Arrangement.spacedBy(Space.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                Text(text = stringResource(R.string.med_detail_memo), style = AppType.rowTitle, color = colors.text)
                detail.memo?.let { Text(text = it, style = AppType.sub14, color = colors.sub) }
            }
            Box(
                Modifier
                    .sizeIn(minWidth = Sizes.touch, minHeight = Sizes.touch)
                    .pressScale(interactionSource)
                    .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onEdit)
                    .testTag("MedicationEdit"),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(text = stringResource(R.string.med_edit), style = AppType.buttonSmall, color = colors.accent)
            }
        }
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(Strokes.card).background(YakTheme.colors.line))
}

@Composable
private fun CardRow(
    label: String,
    value: String,
    isLocked: Boolean,
) {
    val colors = YakTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.s14).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Space.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = AppType.rowTitle, color = colors.text)
        Text(text = value, style = AppType.rowTitle, color = colors.text, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        if (isLocked) {
            Icon(
                painterResource(AppIcons.lock),
                contentDescription = stringResource(R.string.med_locked),
                tint = colors.hint,
                modifier = Modifier.size(Sizes.iconButton),
            )
        }
    }
}

@Composable
private fun ActivePrescriptionRow(item: MedicationPrescriptionItem) {
    val interactionSource = remember { MutableInteractionSource() }
    PrescriptionRow(
        item,
        Modifier
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button) {}
            .testTag("PrescriptionRow"),
    ) {
        Icon(
            painterResource(AppIcons.chevR),
            contentDescription = null,
            tint = YakTheme.colors.hint,
            modifier = Modifier.size(Sizes.iconButton),
        )
    }
}

@Composable
private fun PrescriptionRow(
    item: MedicationPrescriptionItem,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    val colors = YakTheme.colors
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(vertical = Space.rowVertical),
            horizontalArrangement = Arrangement.spacedBy(Space.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            petIcon(item.petIcon)?.let { PetAvatar(icon = it, size = Sizes.petAvatarRow) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
                Text(text = item.petName, style = AppType.rowTitle, color = colors.text)
                Text(text = item.schedule, style = AppType.sub13_5, color = colors.sub)
                Text(text = item.period, style = AppType.sub13_5, color = colors.sub)
            }
            trailing()
        }
        Divider()
    }
}

@Composable
private fun MedicationDetailDialogHost(
    dialog: MedicationDetailDialog?,
    onAction: (MedicationDetailAction) -> Unit,
) {
    val content =
        when (dialog) {
            is MedicationDetailDialog.ConfirmDelete ->
                AppDialogContent(
                    title = stringResource(R.string.med_delete_confirm_title, Josa.attach(dialog.name, Josa.Particle.EUL_REUL)),
                    message = stringResource(R.string.med_delete_confirm_message),
                    actions =
                        AppDialogActions.Pair(
                            cancel = AppDialogButton(stringResource(R.string.common_cancel), ButtonKind.Secondary),
                            confirm =
                                AppDialogButton(stringResource(R.string.med_delete), ButtonKind.DangerSolid) {
                                    onAction(MedicationDetailAction.ConfirmDelete)
                                },
                        ),
                )
            MedicationDetailDialog.CannotDelete ->
                AppDialogContent(
                    title = stringResource(R.string.med_cannot_delete_title),
                    message = stringResource(R.string.med_cannot_delete_message),
                    actions = AppDialogActions.Single(AppDialogButton(stringResource(R.string.common_ok), ButtonKind.Primary)),
                )
            // 저장 실패는 공용 다이얼로그가 그린다
            MedicationDetailDialog.SaveFailure, null -> null
        }
    // 내용이 같으면 같은 객체를 넘겨 다이얼로그가 다시 열린 것으로 보지 않게 한다.
    val remembered = remember(dialog) { content }
    AppDialog(content = remembered, onDismiss = { onAction(MedicationDetailAction.CloseDialog) })
    SaveFailureDialog(
        shows = dialog == MedicationDetailDialog.SaveFailure,
        onDismiss = { onAction(MedicationDetailAction.CloseDialog) },
        onRetry = { onAction(MedicationDetailAction.ConfirmDelete) },
    )
}

@Preview(name = "화이트")
@Composable
private fun MedicationDetailLightPreview() {
    YakTheme(darkTheme = false) { MedicationDetailPreview() }
}

@Preview(name = "다크")
@Composable
private fun MedicationDetailDarkPreview() {
    YakTheme(darkTheme = true) { MedicationDetailPreview() }
}

@Composable
private fun MedicationDetailPreview() {
    val item = MedicationPrescriptionItem("1", "콩이", "dog1", "매일 · 오전 8:00 1정", "11월 2일부터 · 끝나는 날 없음")
    MedicationDetailContent(
        MedicationDetail("심장약", "정", "밥 먹고 30분 뒤에 먹여요", true, true, listOf(item), emptyList()),
        {},
        {},
        {},
    )
}
