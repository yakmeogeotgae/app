package app.yakmeogeotgae.feature.today

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.ChoiceChip
import app.yakmeogeotgae.core.designsystem.component.InfoBanner
import app.yakmeogeotgae.core.designsystem.component.InfoBannerKind
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion

/** C2-NudgeSheet: 받는 사람, 보낼 말, `n명에게 보내기`(#30). 직접 쓰기는 2차다(D-163). iOS `NudgeForm`과 같다. */
@Composable
internal fun ColumnScope.NudgeForm(
    summary: String,
    nudge: NudgeUiState,
    onAction: (TodayAction) -> Unit,
) {
    val colors = YakTheme.colors
    Text(
        stringResource(R.string.nudge_sheet_title),
        style = AppType.sheetTitle,
        color = colors.text,
        modifier = Modifier.semantics { heading() },
    )
    Text(summary, style = AppType.sub14, color = colors.sub, modifier = Modifier.padding(bottom = Space.s10))
    // 큰 글자에서도 보내기 버튼이 남게, 제목과 버튼 사이만 스크롤한다(AC-2).
    FittingScroll {
        Column(Modifier.padding(bottom = Space.s16)) {
            nudge.recipients.forEach { recipient ->
                NudgeRecipientRow(recipient) { onAction(TodayAction.ToggleNudgeRecipient(recipient.id)) }
            }
            Text(
                stringResource(R.string.nudge_sheet_message_label),
                style = AppType.label,
                color = colors.sub,
                modifier = Modifier.padding(top = Space.s12, bottom = Space.s6).semantics { heading() },
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.s8),
                verticalArrangement = Arrangement.spacedBy(Space.s8),
            ) {
                nudge.messages.forEachIndexed { index, message ->
                    ChoiceChip(
                        message,
                        isSelected = nudge.selectedMessage == index,
                        onClick = { onAction(TodayAction.SelectNudgeMessage(index)) },
                    )
                }
            }
            nudge.banner?.let {
                InfoBanner(
                    it,
                    InfoBannerKind.Warn,
                    AppIcons.hourglass,
                    modifier = Modifier.padding(top = Space.s12).testTag("NudgeBanner"),
                )
            }
        }
    }
    NudgeSendButton(nudge, onAction)
}

/** M6: 버튼이 종이비행기로 바뀌어 오른쪽 위로 날아간다. 동작 줄이기면 그대로 둔다. */
@Composable
private fun NudgeSendButton(
    nudge: NudgeUiState,
    onAction: (TodayAction) -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val isFlying = nudge.isSent && !reduceMotion
    val flight by animateDpAsState(
        if (isFlying) ComponentSize.planeFlight else 0.dp, // lint-ui: allow 제자리
        Motion.enter(ComponentMotion.PLANE_FLIGHT),
        label = "plane",
    )
    Box(contentAlignment = Alignment.Center) {
        AppButton(
            stringResource(R.string.nudge_sheet_send, nudge.sendCount),
            { onAction(TodayAction.ConfirmNudge(flies = !reduceMotion)) },
            modifier = Modifier.alpha(if (isFlying) 0f else 1f).testTag("NudgeSend"),
            icon = AppIcons.send,
            // 보낸 뒤에는 꺼진 모양이 아니다. 누름은 뷰모델이 무시한다.
            enabled = nudge.canSend || nudge.isSent,
        )
        if (isFlying) {
            Icon(
                painterResource(AppIcons.send),
                contentDescription = null,
                tint = YakTheme.colors.accent,
                modifier =
                    Modifier
                        .offset { IntOffset(flight.roundToPx(), -flight.roundToPx()) }
                        .size(Sizes.icon)
                        .testTag("NudgePlane"),
            )
        }
    }
}

/** 받는 사람 한 줄. 대기 중이면 흐리고 고를 수 없다(NOTI-16). */
@Composable
private fun NudgeRecipientRow(
    recipient: NudgeUiState.Recipient,
    onToggle: () -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    val isWaiting = recipient.waitMinutes != null
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Sizes.touch)
                .pressScale(interactionSource)
                .toggleable(
                    value = recipient.isSelected,
                    enabled = !isWaiting,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Checkbox,
                    onValueChange = {
                        // 누른 때만 울린다. 대기 시간이 선택을 풀 때는 울리지 않는다.
                        haptic(Haptic.Selection)
                        onToggle()
                    },
                ).padding(vertical = Space.s8)
                .testTag("NudgeRecipient"),
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberAvatar(
            recipient.icon,
            ComponentSize.sheetActionBox,
            Modifier.alpha(if (isWaiting) ComponentSize.WAITING_ALPHA else 1f),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
            Text(recipient.name, style = AppType.rowTitle, color = if (isWaiting) colors.sub else colors.text)
            recipient.waitMinutes?.let { minutes ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s4), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(AppIcons.hourglass), null, tint = colors.hint, modifier = Modifier.size(Sizes.iconBadge))
                    Text(stringResource(R.string.nudge_wait, minutes), style = AppType.sub13_5, color = colors.hint)
                }
            }
        }
        Box(
            modifier =
                Modifier
                    .size(Sizes.check)
                    .then(
                        if (recipient.isSelected) {
                            Modifier.background(colors.accent, CircleShape)
                        } else {
                            Modifier.border(Strokes.checkOff, colors.line, CircleShape)
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (recipient.isSelected) {
                Icon(
                    painterResource(AppIcons.check),
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(ComponentSize.fieldErrorIcon),
                )
            }
        }
    }
}

private val previewNudge =
    NudgeUiState(
        recipients =
            listOf(
                NudgeUiState.Recipient("1", "누나", MemberIcon.entries[0], isSelected = true, waitMinutes = null),
                NudgeUiState.Recipient("2", "아빠", MemberIcon.entries[1], isSelected = false, waitMinutes = 6),
            ),
        messages = listOf("약 먹일 시간이에요", "콩이 약 챙겨 주세요", "먹였으면 기록해 주세요"),
        selectedMessage = 0,
        isSending = false,
        isSent = false,
        banner = null,
    )

@Composable
private fun NudgePreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(Modifier.background(YakTheme.colors.sheet).padding(Space.screen)) {
            NudgeForm("콩이 심장약 0.5정 · 오후 8:00", previewNudge) {}
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun NudgeLightPreview() = NudgePreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun NudgeDarkPreview() = NudgePreview(darkTheme = true)
