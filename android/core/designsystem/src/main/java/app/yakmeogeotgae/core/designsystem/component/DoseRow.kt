package app.yakmeogeotgae.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.R
import app.yakmeogeotgae.core.designsystem.Radius
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion

/** 복용 줄의 상태 (14-components.md 2절의 7개와 기록 탭의 [Upcoming]). 이름과 값은 iOS `DoseRowState`와 같다. */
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

    /** 건너뜀. 건너뛴 사람과 누른 시각, 사유를 보인다 */
    data class Skip(
        val memberIcon: MemberIcon?,
        val memberName: String,
        val timeText: String,
        val reason: String?,
    ) : DoseRowState

    /** 놓침, 자정이 지나 닫힘 */
    data object Closed : DoseRowState

    /** 기록 탭: 아직 놓침이 아닌 기록 없는 복용. 오른쪽이 비어 있다(#31 AC-12) */
    data object Upcoming : DoseRowState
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

/** 먹였어요의 완료 효과: 평소 발도장(M3b), 그날 마지막 약이면 마스코트(M3c) */
enum class DoseRowEffectKind { PAW, MASCOT }

/** 완료 효과 한 번. [id]가 바뀌면 다시 튼다 */
@Immutable
data class DoseRowEffect(
    val id: Int,
    val kind: DoseRowEffectKind,
)

/** 오른쪽 영역의 모양. 모양이 바뀔 때만 크로스페이드한다 */
internal val DoseRowLayout.trailingKind: Int
    get() =
        when (trailing) {
            is DoseRowLayout.Trailing.WaitNote -> 0
            is DoseRowLayout.Trailing.Actions -> 1
            is DoseRowLayout.Trailing.Badge -> 2
            DoseRowLayout.Trailing.Empty -> 3
        }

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
    /** 배지 아래 줄: `누나 · 오후 8:09` */
    val detailText: String?,
    /** 건너뛴 사유. [detailText] 아래 줄이다 */
    val reasonText: String?,
    val accessibilityText: String,
) {
    sealed interface Trailing {
        data object Empty : Trailing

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

    data class Detail(
        val icon: MemberIcon?,
        val name: String,
        val timeText: String,
    )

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
                            detail = Detail(state.memberIcon, state.memberName, state.timeText),
                        ) to listOf(texts.badgeDone, state.memberName, state.timeText)
                    is DoseRowState.Skip ->
                        Trailing.Badge(
                            kind = StatusBadgeKind.Skip,
                            text = texts.badgeSkip,
                            icon = AppIcons.skip,
                            detail = Detail(state.memberIcon, state.memberName, state.timeText),
                        ) to listOfNotNull(texts.badgeSkip, state.memberName, state.timeText, state.reason)
                    DoseRowState.Closed ->
                        Trailing.Badge(StatusBadgeKind.Miss, texts.badgeMiss, icon = null, detail = null) to listOf(texts.badgeMiss)
                    DoseRowState.Upcoming -> Trailing.Empty to emptyList()
                }
            val detail = (trailing as? Trailing.Badge)?.detail
            return DoseRowLayout(
                trailing = trailing,
                showsMissedPrefix = state == DoseRowState.Miss,
                missedPrefix = "${texts.missed} · ",
                subtitle = "${item.petName} · ${item.timeText}",
                detailText = detail?.let { "${it.name} · ${it.timeText}" },
                reasonText = (state as? DoseRowState.Skip)?.reason,
                accessibilityText = (listOf(item.medicineName, item.petName, item.timeText) + status).joinToString(", "),
            )
        }
    }
}

/** 큰 글자 판정 (spec #14 "AI가 정한 것"). 이 배율부터 오른쪽 영역이 줄 아래로 내려간다. */
const val LARGE_FONT_SCALE = 1.3f

/**
 * 복용 줄 (14-components.md 2절). 줄을 누르면 [onTap](R0 시트), 먹였어요는 [onGive], 종은 [onNudge].
 * [onTap]이 없으면 줄을 누를 수 없다(기록 탭).
 * 큰 글자(`fontScale` 1.3 이상)에서는 오른쪽 영역이 줄 아래로 내려가고 버튼이 꽉 찬 너비가 된다.
 */
@Composable
fun DoseRow(
    dose: DoseRowItem,
    onTap: (() -> Unit)? = null,
    onGive: () -> Unit = {},
    onNudge: () -> Unit = {},
    modifier: Modifier = Modifier,
    effect: DoseRowEffect? = null,
) {
    val texts = rememberDoseRowTexts()
    val layout = remember(dose, texts) { DoseRowLayout.of(dose, texts) }
    val stacked = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    val reduceMotion = rememberReduceMotion()
    // 처음 그릴 때의 effect는 틀지 않는다. 화면을 다시 조합해도 효과가 다시 나오지 않는다.
    val initialEffect = remember { effect?.id }
    var pawCount by remember { mutableIntStateOf(0) }
    var mascotCount by remember { mutableIntStateOf(0) }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(effect?.id) {
        if (effect == null || effect.id == initialEffect) return@LaunchedEffect
        if (effect.kind == DoseRowEffectKind.PAW) pawCount++ else mascotCount++
    }
    // 반짝임과 체크는 횟수를 따라 돈다. 다른 줄을 눌러 effect가 비어도 끝까지 간다.
    val plays = pawCount + mascotCount
    val checkProgress = rememberCheckDraw(plays)
    LaunchedEffect(plays) {
        if (plays > 0 && !reduceMotion) {
            flash.animateTo(ComponentMotion.ROW_FLASH_ALPHA, Motion.enter(Motion.SWAP))
            flash.animateTo(0f, Motion.enter(Motion.NORMAL))
        }
    }
    val doneBg = YakTheme.colors.doneBg
    val flashed =
        modifier.drawBehind {
            if (flash.value > 0f) {
                val bleed = Space.s8.toPx()
                drawRoundRect(
                    color = doneBg,
                    topLeft = Offset(-bleed, 0f),
                    size = Size(size.width + bleed * 2, size.height),
                    cornerRadius = CornerRadius(Radius.field.toPx()),
                    alpha = flash.value,
                )
            }
        }
    val effects: @Composable (@Composable () -> Unit) -> Unit = { content ->
        Box(contentAlignment = Alignment.TopCenter) {
            CompositionLocalProvider(LocalBadgeCheckProgress provides checkProgress, content = content)
            PawBurst(trigger = pawCount)
            DoneMascotPop(trigger = mascotCount)
        }
    }
    if (stacked) {
        Column(
            modifier = flashed.fillMaxWidth().padding(vertical = Space.rowVertical),
            verticalArrangement = Arrangement.spacedBy(Space.s10),
        ) {
            Summary(dose, layout, onTap, Modifier.fillMaxWidth())
            Box(if (layout.hasActions) Modifier else Modifier.padding(start = Sizes.petAvatarRow + Space.s12)) {
                effects { SwappingTrailing(layout, texts, true, reduceMotion, onTap, onGive, onNudge) }
            }
        }
    } else {
        Row(
            modifier = flashed.fillMaxWidth().padding(vertical = Space.rowVertical),
            horizontalArrangement = Arrangement.spacedBy(Space.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Summary(dose, layout, onTap, Modifier.weight(1f))
            effects { SwappingTrailing(layout, texts, false, reduceMotion, onTap, onGive, onNudge) }
        }
    }
}

/** M1 ③ [trigger]가 늘면 배지의 체크를 0.3초에 긋는다(0~1). 동작 줄이기면 다 그린 채로 페이드만 한다. */
@Composable
internal fun rememberCheckDraw(trigger: Int): () -> Float {
    val reduceMotion = rememberReduceMotion()
    val check = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger == 0 || reduceMotion) return@LaunchedEffect
        check.snapTo(0f)
        check.animateTo(1f, Motion.enter(ComponentMotion.CHECK_DRAW))
    }
    return remember(check) { { check.value } }
}

/** 오른쪽 영역. 먹임이 되면 0.12초(M1), 버튼이 돌아오거나 놓침이 되면 0.25초(M2, M8)에 크로스페이드한다. */
@Composable
private fun SwappingTrailing(
    layout: DoseRowLayout,
    texts: DoseRowTexts,
    stacked: Boolean,
    reduceMotion: Boolean,
    onTap: (() -> Unit)?,
    onGive: () -> Unit,
    onNudge: () -> Unit,
) {
    AnimatedContent(
        targetState = layout,
        contentKey = { it.trailingKind to it.showsMissedPrefix },
        transitionSpec = {
            val duration = if (targetState.trailing is DoseRowLayout.Trailing.Badge) Motion.SWAP else ComponentMotion.ROW_SWAP
            val spec = Motion.resolve(Motion.swap<Float>(duration), reduceMotion)
            (fadeIn(spec) togetherWith fadeOut(spec)).using(SizeTransform(clip = false))
        },
        contentAlignment = Alignment.CenterEnd,
        label = "doseTrailing",
    ) { shown ->
        Trailing(shown, texts, stacked = stacked, onTap = onTap, onGive = onGive, onNudge = onNudge)
    }
}

/** 아바타와 약 이름, 보조 줄. 누르면 줄 메뉴를 연다. 줄 전체를 한 문장으로 읽는다. */
@Composable
private fun Summary(
    dose: DoseRowItem,
    layout: DoseRowLayout,
    onTap: (() -> Unit)?,
    modifier: Modifier,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val tappable =
        if (onTap == null) {
            Modifier
        } else {
            Modifier.pressScale(interactionSource).clickable(interactionSource = interactionSource, indication = null, onClick = onTap)
        }
    Row(
        modifier =
            modifier
                .then(tappable)
                .clearAndSetSemantics {
                    contentDescription = layout.accessibilityText
                    if (onTap != null) role = Role.Button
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
                    MemberAvatar(detail.icon, ComponentSize.memberInline)
                    Text(text = layout.detailText, style = AppType.sub14, color = colors.sub)
                }
            }
            layout.reasonText?.let { Text(text = it, style = AppType.sub14, color = colors.sub) }
        }
    }
}

@Composable
private fun Trailing(
    layout: DoseRowLayout,
    texts: DoseRowTexts,
    stacked: Boolean,
    onTap: (() -> Unit)?,
    onGive: () -> Unit,
    onNudge: () -> Unit,
) {
    val colors = YakTheme.colors
    val tappable =
        if (onTap == null) Modifier else Modifier.clickable(interactionSource = null, indication = null, onClick = onTap)
    when (val trailing = layout.trailing) {
        DoseRowLayout.Trailing.Empty -> Unit
        is DoseRowLayout.Trailing.WaitNote ->
            Column(
                modifier = tappable.clearAndSetSemantics {},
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
                modifier = tappable.clearAndSetSemantics {},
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
    val disabled = LocalRecordingDisabled.current
    Box(
        modifier =
            Modifier
                .then(if (fill) Modifier.weight(1f) else Modifier)
                .defaultMinSize(minWidth = Sizes.touch, minHeight = Sizes.touch)
                .pressScale(interactionSource)
                .background(if (disabled) colors.line else kind.background(colors), AppShapes.doseButton)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = !disabled,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(ComponentInset.doseGive),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppType.buttonInline,
            color = if (disabled) colors.hint else kind.foreground(colors),
            textAlign = TextAlign.Center,
        )
    }
}

private val previewStates =
    listOf(
        DoseRowState.Wait("오후 9:00"),
        DoseRowState.Ready,
        DoseRowState.Due,
        DoseRowState.Miss,
        DoseRowState.Done(MemberIcon.Sun, "누나", "오후 8:09"),
        DoseRowState.Skip(MemberIcon.Sun, "누나", "오후 8:09", "병원에서 쉬래요"),
        DoseRowState.Closed,
        DoseRowState.Upcoming,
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
