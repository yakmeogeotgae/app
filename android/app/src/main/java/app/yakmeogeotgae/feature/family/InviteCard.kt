package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ButtonWidth
import app.yakmeogeotgae.core.designsystem.component.InfoBanner
import app.yakmeogeotgae.core.designsystem.component.InfoBannerKind
import app.yakmeogeotgae.core.domain.family.InviteRemaining

/** 가족 탭 위의 초대 칸: 코드 카드, 만들기 전 카드, 가족장이 아닌 사람의 배너(FAM-9, FAM-12, 10-exceptions 2절). */
@Composable
fun InviteCard(
    invite: InviteCardState,
    isCreating: Boolean,
    onAction: (FamilyAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (invite) {
        is InviteCardState.MemberNote ->
            InfoBanner(
                text = stringResource(R.string.family_tab_invite_member_note, invite.leaderWithParticle),
                kind = InfoBannerKind.Neutral,
                icon = AppIcons.info,
                modifier = modifier.testTag("InviteMemberNote"),
            )
        is InviteCardState.Empty ->
            InviteEmptyCard(
                expired = invite.expired,
                isCreating = isCreating,
                onCreate = { onAction(FamilyAction.CreateInvite) },
                modifier = modifier,
            )
        is InviteCardState.Code -> InviteCodeCard(invite, onAction, modifier)
    }
}

/** `가족을 초대해요` (App-5-FamilyNew). 연 채 만료됐으면 만료 문구다(AC-4). */
@Composable
private fun InviteEmptyCard(
    expired: Boolean,
    isCreating: Boolean,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.soft, AppShapes.card)
            .padding(Space.s16)
            .testTag("InviteEmptyCard"),
        verticalArrangement = Arrangement.spacedBy(Space.s6),
    ) {
        Text(
            stringResource(R.string.family_tab_invite_empty_title),
            style = AppType.sectionTitle,
            color = colors.text,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(if (expired) R.string.family_tab_invite_expired_message else R.string.family_tab_invite_empty_message),
            style = AppType.sub14,
            color = colors.sub,
            modifier = Modifier.padding(bottom = Space.s8),
        )
        AppButton(
            text = stringResource(R.string.family_tab_invite_create),
            onClick = onCreate,
            size = ButtonSize.Small,
            enabled = !isCreating,
            modifier = Modifier.testTag("InviteCreate"),
        )
    }
}

/** `초대 코드` 카드 (App-5-Family): 남은 시간, 6칸, 복사, 카카오톡으로 보내기, 새 코드 만들기. */
@Composable
private fun InviteCodeCard(
    invite: InviteCardState.Code,
    onAction: (FamilyAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val characters = remember(invite.code) { invite.code.map(Char::toString) }
    val spoken = remember(invite.code) { invite.code.toList().joinToString(" ") }
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.soft, AppShapes.card)
            .padding(start = Space.s16, end = Space.s16, top = Space.s16, bottom = Space.s4)
            .testTag("InviteCodeCard"),
        verticalArrangement = Arrangement.spacedBy(Space.s12),
    ) {
        // 글자가 커지면 남은 시간이 제목 아래로 내려간다.
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(Space.s4),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.family_tab_invite_title),
                style = AppType.sectionTitle,
                color = colors.text,
                modifier = Modifier.padding(end = Space.s8).semantics { heading() },
            )
            RemainingLabel(invite.remaining, invite.urgent)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = spoken }
                .testTag("InviteCode"),
            horizontalArrangement = Arrangement.spacedBy(Space.s8),
        ) {
            characters.forEach { character ->
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.touch)
                        .background(colors.surface, AppShapes.field)
                        .padding(vertical = Space.s10),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(character, style = AppType.code, color = colors.text)
                }
            }
        }
        // 새 코드 만들기는 버튼 줄 바로 아래에 붙는다(App-5-Family).
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
                AppButton(
                    text = stringResource(R.string.family_tab_invite_copy),
                    onClick = { onAction(FamilyAction.CopyCode) },
                    kind = ButtonKind.Outline,
                    size = ButtonSize.Small,
                    icon = AppIcons.copy,
                    modifier = Modifier.weight(1f).testTag("InviteCopy"),
                )
                AppButton(
                    text = stringResource(R.string.family_tab_invite_kakao),
                    onClick = { onAction(FamilyAction.ShareCode) },
                    kind = ButtonKind.Kakao,
                    size = ButtonSize.Small,
                    icon = AppIcons.kakao,
                    modifier = Modifier.weight(1f).testTag("InviteShare"),
                )
            }
            AppButton(
                text = stringResource(R.string.family_tab_invite_new),
                onClick = { onAction(FamilyAction.RequestNewCode) },
                kind = ButtonKind.Ghost,
                size = ButtonSize.Small,
                width = ButtonWidth.Hug,
                icon = AppIcons.refresh,
                modifier = Modifier.testTag("InviteNewCode"),
            )
        }
    }
}

/** `23시간 12분 남았어요`. 1시간 아래면 분만 warn 색이다(AC-3). */
@Composable
private fun RemainingLabel(
    remaining: InviteRemaining,
    urgent: Boolean,
) {
    val color = if (urgent) YakTheme.colors.warn else YakTheme.colors.sub
    val text =
        when (remaining) {
            is InviteRemaining.HoursAndMinutes -> stringResource(R.string.family_tab_invite_hours, remaining.hours, remaining.minutes)
            is InviteRemaining.Minutes -> stringResource(R.string.family_tab_invite_minutes, remaining.minutes)
            InviteRemaining.Expired -> ""
        }
    Row(
        Modifier.semantics(mergeDescendants = true) {}.testTag("InviteRemaining"),
        horizontalArrangement = Arrangement.spacedBy(Space.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(AppIcons.clock), contentDescription = null, tint = color, modifier = Modifier.size(Sizes.iconButton))
        Text(text, style = AppType.timeHeader, color = color)
    }
}

@Composable
private fun InviteCardPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s12),
        ) {
            InviteCard(InviteCardState.Code("K7Q2MX", InviteRemaining.HoursAndMinutes(23, 12)), isCreating = false, onAction = {})
            InviteCard(InviteCardState.Code("K7Q2MX", InviteRemaining.Minutes(59)), isCreating = false, onAction = {})
            InviteCard(InviteCardState.Empty(expired = true), isCreating = false, onAction = {})
            InviteCard(InviteCardState.MemberNote("태풍이"), isCreating = false, onAction = {})
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun InviteCardLightPreview() = InviteCardPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun InviteCardDarkPreview() = InviteCardPreview(darkTheme = true)
