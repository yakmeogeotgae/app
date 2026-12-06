package app.yakmeogeotgae.feature.start

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.platform.LegalLinks

/**
 * A1-Terms. 이용약관, 개인정보, 만 14세 이상에 모두 동의해야 계속한다(MEM-13).
 * `보기`는 [onOpenLink]로 주소를 연다. 주소가 없으면(임시 값) 아무것도 하지 않는다.
 */
@Composable
fun TermsScreen(
    links: LegalLinks,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onOpenLink: (String) -> Unit,
    viewModel: TermsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TermsContent(
        state = state,
        links = links,
        onBack = onBack,
        onOpenLink = onOpenLink,
        onAction = { action ->
            if (action == TermsAction.Continue) {
                if (state.canContinue) onContinue()
            } else {
                viewModel.onAction(action)
            }
        },
    )
}

@Composable
fun TermsContent(
    state: TermsUiState,
    links: LegalLinks,
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    onAction: (TermsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(modifier.fillMaxSize().background(colors.page).testTag("TermsScreen")) {
        AppTopBar(
            title = "",
            leading = AppTopBarLeading.Back,
            onLeading = onBack,
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
        ) {
            PageTitle(stringResource(R.string.terms_title), modifier = Modifier.padding(top = Space.s16, bottom = Space.s12))
            Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                AllAgreeRow(isOn = state.allAgreed, onToggle = { onAction(TermsAction.ToggleAll) })
                TermsRow(
                    title = stringResource(R.string.terms_service),
                    isOn = state.isAgreed(TermsItem.TERMS),
                    onToggle = { onAction(TermsAction.Toggle(TermsItem.TERMS)) },
                    onView = { links.terms?.let(onOpenLink) },
                    tag = "TermsService",
                )
                TermsRow(
                    title = stringResource(R.string.terms_privacy),
                    isOn = state.isAgreed(TermsItem.PRIVACY),
                    onToggle = { onAction(TermsAction.Toggle(TermsItem.PRIVACY)) },
                    onView = { links.privacy?.let(onOpenLink) },
                    tag = "TermsPrivacy",
                )
                TermsRow(
                    title = stringResource(R.string.terms_age),
                    isOn = state.isAgreed(TermsItem.AGE),
                    onToggle = { onAction(TermsAction.Toggle(TermsItem.AGE)) },
                    onView = null,
                    tag = "TermsAge",
                )
            }
            Text(
                text = stringResource(R.string.terms_under14),
                style = AppType.caption,
                color = colors.hint,
                modifier = Modifier.padding(top = Space.s8, bottom = Space.s16),
            )
        }
        BottomCTA {
            AppButton(
                text = stringResource(R.string.terms_continue),
                onClick = { onAction(TermsAction.Continue) },
                enabled = state.canContinue,
                modifier = Modifier.testTag("TermsContinue"),
            )
        }
    }
}

/** soft 면 위의 `모두 동의해요` */
@Composable
private fun AllAgreeRow(
    isOn: Boolean,
    onToggle: () -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .pressScale(interactionSource)
                .background(colors.soft, AppShapes.card)
                .toggleable(value = isOn, interactionSource = interactionSource, indication = null, role = Role.Checkbox) {
                    haptic(Haptic.Selection)
                    onToggle()
                }.padding(Space.s16)
                .testTag("TermsAll"),
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundCheck(isOn = isOn, size = StartLayout.allAgreeCheck)
        Text(stringResource(R.string.terms_all), style = AppType.sectionTitle, color = colors.text, modifier = Modifier.weight(1f))
    }
}

/** `[필수] 이용약관 … 보기` 한 줄. [onView]가 null이면 `보기`가 없다. */
@Composable
private fun TermsRow(
    title: String,
    isOn: Boolean,
    onToggle: () -> Unit,
    onView: (() -> Unit)?,
    tag: String,
) {
    val colors = YakTheme.colors
    val toggleSource = remember { MutableInteractionSource() }
    val viewSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    val required = stringResource(R.string.terms_required)
    val label =
        remember(required, title, colors) {
            buildAnnotatedString {
                withStyle(SpanStyle(color = colors.accent)) { append(required) }
                append(" ")
                append(title)
            }
        }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s8), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = Sizes.touch)
                    .pressScale(toggleSource)
                    .toggleable(value = isOn, interactionSource = toggleSource, indication = null, role = Role.Checkbox) {
                        haptic(Haptic.Selection)
                        onToggle()
                    }.testTag(tag),
            horizontalArrangement = Arrangement.spacedBy(Space.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundCheck(isOn = isOn, size = Sizes.check)
            Text(label, style = AppType.bodyStrong, color = colors.text, modifier = Modifier.weight(1f))
        }
        if (onView != null) {
            val viewLabel = stringResource(R.string.terms_view)
            Box(
                modifier =
                    Modifier
                        .defaultMinSize(minWidth = Sizes.touch, minHeight = Sizes.touch)
                        .pressScale(viewSource)
                        .clickable(interactionSource = viewSource, indication = null, role = Role.Button, onClick = onView)
                        .semantics { contentDescription = "$title $viewLabel" },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(viewLabel, style = AppType.sub14.copy(textDecoration = TextDecoration.Underline), color = colors.sub)
            }
        }
    }
}

/** A1의 둥근 체크. 켜짐 accent 원 + 흰 체크, 꺼짐 line 2 테두리. 장식이라 읽지 않는다(줄이 상태를 읽는다). */
@Composable
private fun RoundCheck(
    isOn: Boolean,
    size: Dp,
) {
    val colors = YakTheme.colors
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (isOn) {
            Canvas(Modifier.size(size)) { drawCircle(colors.accent) }
            Icon(
                painter = painterResource(AppIcons.check),
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(size * StartLayout.CHECK_MARK_RATIO),
            )
        } else {
            Canvas(Modifier.size(size)) {
                val stroke = Strokes.checkOff.toPx()
                drawCircle(colors.line, radius = (this.size.minDimension - stroke) / 2, style = Stroke(stroke))
            }
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun TermsLightPreview() {
    YakTheme(darkTheme = false) { TermsContent(TermsUiState(termsAgreed = true), LegalLinks(null, null), {}, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun TermsDarkPreview() {
    YakTheme(darkTheme = true) { TermsContent(TermsUiState.all(true), LegalLinks(null, null), {}, {}, {}) }
}
