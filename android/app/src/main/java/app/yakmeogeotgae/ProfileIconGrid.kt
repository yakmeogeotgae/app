package app.yakmeogeotgae

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.domain.member.ProfileIcons
import app.yakmeogeotgae.feature.start.StartLayout

/** 회원 아이콘 8개, 4개씩 두 줄. 고른 아이콘은 accent 링(A2, G4). 가입 프로필과 내 프로필이 함께 쓴다. */
@Composable
fun ProfileIconGrid(
    selection: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.s8)) {
        ICON_ROWS.forEach { row ->
            Row {
                row.forEach { (code, icon) ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ProfileIconButton(code = code, icon = icon, isSelected = selection == code, onSelect = onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileIconButton(
    code: String,
    icon: MemberIcon,
    isSelected: Boolean,
    onSelect: (String) -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    val name = stringResource(icon.accessibilityName)
    Box(
        modifier =
            Modifier
                .size(StartLayout.profileIconRing)
                .pressScale(interactionSource)
                .selectable(selected = isSelected, interactionSource = interactionSource, indication = null, role = Role.RadioButton) {
                    if (!isSelected) haptic(Haptic.Selection)
                    onSelect(code)
                }.then(if (isSelected) Modifier.border(Strokes.avatarRing, colors.accent, CircleShape) else Modifier)
                .semantics { contentDescription = name }
                .testTag("ProfileIcon-$code"),
        contentAlignment = Alignment.Center,
    ) {
        MemberAvatar(icon = icon, size = StartLayout.profileIcon)
    }
}

private const val COLUMNS = 4

/** 회원 아이콘 코드(`sun` …)와 그림을 4개씩 나눈 줄. 한 번만 만든다. 그림이 없는 코드는 뺀다. */
private val ICON_ROWS: List<List<Pair<String, MemberIcon>>> =
    ProfileIcons.all
        .mapNotNull { code -> MemberIcon.entries.firstOrNull { it.name.equals(code, ignoreCase = true) }?.let { code to it } }
        .chunked(COLUMNS)

/** 읽어 주는 아이콘 이름 */
@get:StringRes
private val MemberIcon.accessibilityName: Int
    get() =
        when (this) {
            MemberIcon.Sun -> R.string.member_icon_sun
            MemberIcon.Flower -> R.string.member_icon_flower
            MemberIcon.Leaf -> R.string.member_icon_leaf
            MemberIcon.Cloud -> R.string.member_icon_cloud
            MemberIcon.Star -> R.string.member_icon_star
            MemberIcon.Moon -> R.string.member_icon_moon
            MemberIcon.Heart -> R.string.member_icon_heart
            MemberIcon.Drop -> R.string.member_icon_drop
        }
