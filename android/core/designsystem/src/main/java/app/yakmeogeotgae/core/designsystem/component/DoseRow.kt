package app.yakmeogeotgae.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.R
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale

/** 복용 줄의 상태 7개 (14-components.md 2절). 이름과 값은 iOS `DoseRowState`와 같다. */
@Immutable
sealed interface DoseRowState {
    /** 기록 가능 시각 전. `availableFromText`는 `오후 9:00` */
    data class Wait(
        val availableFromText: String,
    ) : DoseRowState

    /** 기록 가능, 예정 시각 전 */
    data object Ready : DoseRowState

    /** 예정 시각이 지남(잔소리 가능) */
    data object Due : DoseRowState

    /** 놓침, 아직 기록할 수 있음 */
    data object Miss : DoseRowState

    /** 먹임. 탈퇴한 회원이면 `memberIcon`이 없다 */
    data class Done(
        val memberIcon: MemberIcon?,
        val memberName: String,
        val timeText: String,
    ) : DoseRowState

    /** 건너뜀 */
    data class Skip(
        val reason: String?,
    ) : DoseRowState

    /** 놓침, 자정이 지나 닫힘 */
    data object Closed : DoseRowState
}

/** 복용 줄에 그릴 값. 모델이 아니라 화면이 만든 값이다(architecture.md 의존 방향). */
@Immutable
data class DoseRowItem(
    val id: String,
    val petIcon: PetIcon,
    val petName: String,
    val medicineName: String,
    /** 예정 시각 `오후 8:00` */
    val timeText: String,
    val state: DoseRowState,
)

/** 부품 안의 고정 문구 (strings.xml의 키). 줄 판정을 Android 리소스 없이 시험하려고 값으로 받는다. */
@Immutable
data class DoseRowTexts(
    val give: String,
    val nudge: String,
    val waitFrom: (String) -> String,
    val waitRecord: String,
    val missed: String,
    val badgeDone: String,
    val badgeSkip: String,
    val badgeMiss: String,
)

@Composable
private fun rememberDoseRowTexts(): DoseRowTexts {
    val give = stringResource(R.string.dose_give)
    val nudge = stringResource(R.string.dose_nudge)
    val waitFrom = stringResource(R.string.dose_wait_from)
    val waitRecord = stringResource(R.string.dose_wait_record)
    val missed = stringResource(R.string.dose_missed)
    val badgeDone = stringResource(R.string.badge_done)
    val badgeSkip = stringResource(R.string.badge_skip)
    val badgeMiss = stringResource(R.string.badge_miss)
    return remember(give, nudge, waitFrom, waitRecord, missed, badgeDone, badgeSkip, badgeMiss) {
        DoseRowTexts(give, nudge, { waitFrom.format(it) }, waitRecord, missed, badgeDone, badgeSkip, badgeMiss)
    }
}

/** 상태에서 정한 줄 오른쪽의 모양과 읽을 문장. iOS `DoseRowLayout`과 같다. */
@Immutable
data class DoseRowLayout(
    val trailing: Trailing,
    val showsMissedPrefix: Boolean,
    /** `놓침 · ` */
    val missedPrefix: String,
    val subtitle: String,
    /** 배지 아래 줄: `누나 · 오후 8:09` 또는 건너뛴 사유 */
    val detailText: String?,
    val accessibilityText: String,
) {
    sealed interface Trailing {
        data class WaitNote(
            val first: String,
            val second: String,
        ) : Trailing

        data class Actions(
            val showsNudge: Boolean,
            val giveKind: ButtonKind,
        ) : Trailing

        data class Badge(
            val kind: StatusBadgeKind,
            val text: String,
            @param:DrawableRes val icon: Int?,
            val detail: Detail?,
        ) : Trailing
    }

    sealed interface Detail {
        data class Member(
            val icon: MemberIcon?,
            val name: String,
            val timeText: String,
        ) : Detail

        data class Reason(
            val text: String,
        ) : Detail
    }

    val hasActions: Boolean get() = trailing is Trailing.Actions

    companion object {
        fun of(
            item: DoseRowItem,
            texts: DoseRowTexts,
        ): DoseRowLayout {
            val state = item.state
            val (trailing, status) =
                when (state) {
                    is DoseRowState.Wait -> {
                        val from = texts.waitFrom(state.availableFromText)
                        Trailing.WaitNote(from, texts.waitRecord) to listOf("$from ${texts.waitRecord}")
                    }
                    DoseRowState.Ready -> Trailing.Actions(showsNudge = false, giveKind = ButtonKind.Primary) to emptyList()
                    DoseRowState.Due -> Trailing.Actions(showsNudge = true, giveKind = ButtonKind.Primary) to emptyList()
                    DoseRowState.Miss -> Trailing.Actions(showsNudge = true, giveKind = ButtonKind.Tint) to listOf(texts.missed)
                    is DoseRowState.Done ->
                        Trailing.Badge(
                            kind = StatusBadgeKind.Done,
                            text = texts.badgeDone,
                            icon = AppIcons.check,
                            detail = Detail.Member(state.memberIcon, state.memberName, state.timeText),
                        ) to listOf(texts.badgeDone, state.memberName, state.timeText)
                    is DoseRowState.Skip ->
                        Trailing.Badge(
                            kind = StatusBadgeKind.Skip,
                            text = texts.badgeSkip,
                            icon = AppIcons.skip,
                            detail = state.reason?.let { Detail.Reason(it) },
                        ) to listOfNotNull(texts.badgeSkip, state.reason)
                    DoseRowState.Closed ->
                        Trailing.Badge(StatusBadgeKind.Miss, texts.badgeMiss, icon = null, detail = null) to listOf(texts.badgeMiss)
                }
            val detail = (trailing as? Trailing.Badge)?.detail
            return DoseRowLayout(
                trailing = trailing,
                showsMissedPrefix = state == DoseRowState.Miss,
                missedPrefix = "${texts.missed} · ",
                subtitle = "${item.petName} · ${item.timeText}",
                detailText =
                    when (detail) {
                        is Detail.Member -> "${detail.name} · ${detail.timeText}"
                        is Detail.Reason -> detail.text
                        null -> null
                    },
                accessibilityText = (listOf(item.medicineName, item.petName, item.timeText) + status).joinToString(", "),
            )
        }
    }
}

/** 큰 글자 판정 (spec #14 "AI가 정한 것"). 이 배율부터 오른쪽 영역이 줄 아래로 내려간다. */
const val LARGE_FONT_SCALE = 1.3f

/**
 * 복용 줄 (14-components.md 2절). 줄을 누르면 [onTap](R0 시트), 먹였어요는 [onGive], 종은 [onNudge].
 * 큰 글자(`fontScale` 1.3 이상)에서는 오른쪽 영역이 줄 아래로 내려가고 버튼이 꽉 찬 너비가 된다.
 */
@Composable
fun DoseRow(
    dose: DoseRowItem,
    onTap: () -> Unit,
    onGive: () -> Unit,
    onNudge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val texts = rememberDoseRowTexts()
    val layout = remember(dose, texts) { DoseRowLayout.of(dose, texts) }
    val stacked = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    if (stacked) {
        Column(
            modifier = modifier.fillMaxWidth().padding(vertical = Space.rowVertical),
            verticalArrangement = Arrangement.spacedBy(Space.s10),
        ) {
            Summary(dose, layout, onTap, Modifier.fillMaxWidth())
            Box(if (layout.hasActions) Modifier else Modifier.padding(start = Sizes.petAvatarRow + Space.s12)) {
                Trailing(layout, texts, stacked = true, onTap = onTap, onGive = onGive, onNudge = onNudge)
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth().padding(vertical = Space.rowVertical),
            horizontalArrangement = Arrangement.spacedBy(Space.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Summary(dose, layout, onTap, Modifier.weight(1f))
            Trailing(layout, texts, stacked = false, onTap = onTap, onGive = onGive, onNudge = onNudge)
        }
    }
}

/** 아바타와 약 이름, 보조 줄. 누르면 줄 메뉴를 연다. 줄 전체를 한 문장으로 읽는다. */
@Composable
private fun Summary(
    dose: DoseRowItem,
    layout: DoseRowLayout,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier =
            modifier
                .pressScale(interactionSource)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onTap)
                .clearAndSetSemantics {
                    contentDescription = layout.accessibilityText
                    role = Role.Button
                },
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PetAvatar(dose.petIcon)
        Column(verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
            Text(text = dose.medicineName, style = AppType.listTitle, color = colors.text)
            Text(
                text =
                    buildAnnotatedString {
                        if (layout.showsMissedPrefix) {
                            withStyle(SpanStyle(color = colors.miss, fontWeight = AppType.timeHeader.fontWeight)) {
                                append(layout.missedPrefix)
                            }
                        }
                        append(layout.subtitle)
                    },
                style = AppType.sub14,
                color = colors.sub,
            )
            // 먹임·건너뜀의 누가·언제, 사유는 보조 줄 아래에 둔다(H2-DoseDone).
            val badge = layout.trailing as? DoseRowLayout.Trailing.Badge
            val detail = badge?.detail
            if (detail != null && layout.detailText != null) {
                Row(
                    modifier = Modifier.padding(top = ComponentSize.hairlineGap),
                    horizontalArrangement = Arrangement.spacedBy(Space.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (detail is DoseRowLayout.Detail.Member) {
                        MemberAvatar(detail.icon, ComponentSize.memberInline)
                    }
                    Text(text = layout.detailText, style = AppType.sub14, color = colors.sub)
                }
            }
        }
    }
}

@Composable
private fun Trailing(
    layout: DoseRowLayout,
    texts: DoseRowTexts,
    stacked: Boolean,
    onTap: () -> Unit,
    onGive: () -> Unit,
    onNudge: () -> Unit,
) {
    val colors = YakTheme.colors
    when (val trailing = layout.trailing) {
        is DoseRowLayout.Trailing.WaitNote ->
            Column(
                modifier = Modifier.clickable(interactionSource = null, indication = null, onClick = onTap).clearAndSetSemantics {},
                horizontalAlignment = if (stacked) Alignment.Start else Alignment.End,
            ) {
                val align = if (stacked) TextAlign.Start else TextAlign.End
                Text(text = trailing.first, style = AppType.waitNote, color = colors.hint, textAlign = align)
                Text(text = trailing.second, style = AppType.waitNote, color = colors.hint, textAlign = align)
            }
        is DoseRowLayout.Trailing.Actions ->
            Row(
                modifier = if (stacked) Modifier.fillMaxWidth() else Modifier,
                horizontalArrangement = Arrangement.spacedBy(Space.s6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (trailing.showsNudge) NudgeButton(texts.nudge, onNudge)
                GiveButton(texts.give, trailing.giveKind, fill = stacked, onClick = onGive)
            }
        is DoseRowLayout.Trailing.Badge ->
            StatusBadge(
                text = trailing.text,
                kind = trailing.kind,
                icon = trailing.icon,
                modifier = Modifier.clickable(interactionSource = null, indication = null, onClick = onTap).clearAndSetSemantics {},
            )
    }
}

@Composable
private fun NudgeButton(
    label: String,
    onClick: () -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size(Sizes.touch)
                .pressScale(interactionSource)
                .background(colors.soft, AppShapes.doseButton)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(AppIcons.bell),
            contentDescription = null,
            tint = colors.sub,
            modifier = Modifier.size(ComponentSize.nudgeIcon),
        )
    }
}

/** 줄 안 먹였어요: 보이는 칸은 위아래 11 좌우 16이고, 누를 곳은 44를 지킨다. */
@Composable
private fun RowScope.GiveButton(
    label: String,
    kind: ButtonKind,
    fill: Boolean,
    onClick: () -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .then(if (fill) Modifier.weight(1f) else Modifier)
                .defaultMinSize(minWidth = Sizes.touch, minHeight = Sizes.touch)
                .pressScale(interactionSource)
                .background(kind.background(colors), AppShapes.doseButton)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                .padding(ComponentInset.doseGive),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = AppType.buttonInline, color = kind.foreground(colors), textAlign = TextAlign.Center)
    }
}

private val previewStates =
    listOf(
        DoseRowState.Wait("오후 9:00"),
        DoseRowState.Ready,
        DoseRowState.Due,
        DoseRowState.Miss,
        DoseRowState.Done(MemberIcon.Sun, "누나", "오후 8:09"),
        DoseRowState.Skip("병원에서 쉬래요"),
        DoseRowState.Closed,
    )

@Composable
private fun DoseRowPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            Modifier
                .background(YakTheme.colors.page)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
        ) {
            previewStates.forEachIndexed { index, state ->
                DoseRow(
                    dose = DoseRowItem("$index", PetIcon.Dog1, "콩이", "심장약 0.5정", "오후 8:00", state),
                    onTap = {},
                    onGive = {},
                    onNudge = {},
                )
            }
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun DoseRowLightPreview() = DoseRowPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun DoseRowDarkPreview() = DoseRowPreview(darkTheme = true)
