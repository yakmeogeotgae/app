package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.yakmeogeotgae.core.designsystem.AppColors
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion

/** 초대 코드 거르기 (10-exceptions-and-copy.md 2절, 12-motion M12). iOS `CodeFilter`와 같다. */
object CodeFilter {
    const val LENGTH = 6

    /** 소문자는 대문자로 바꾸고, 영문과 숫자만 남기고, 6자까지 자른다. */
    fun filter(raw: String): String =
        raw
            .uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .take(LENGTH)

    /** 6칸이 이번에 처음 찼으면 그 코드를 준다. */
    fun completedCode(
        old: String,
        new: String,
    ): String? = new.takeIf { it.length == LENGTH && old != new }

    /** 입력 칸의 값이 old에서 new로 바뀌었을 때: 칸에 넣을 값과 이번에 처음 찬 코드. */
    fun change(
        old: String,
        new: String,
    ): Pair<String, String?> {
        val filtered = filter(new)
        return filtered to completedCode(filter(old), filtered)
    }
}

/** 흔들지 정한다. 동작 줄이기면 흔들지 않는다(M12). */
object ShakeRule {
    fun plays(reduceMotion: Boolean): Boolean = !reduceMotion
}

/** 초대 코드 글자가 들어오는 모양(M12). 동작 줄이기면 페이드만 한다. */
internal enum class CodePop {
    SCALE,
    FADE,
    ;

    companion object {
        fun of(reduceMotion: Boolean): CodePop = if (reduceMotion) FADE else SCALE
    }
}

/** 초대 코드 칸 하나의 테두리 (14-components 6절, M12). 오류면 miss, 지금 칸이면 accent, 아니면 없음. */
internal fun codeCellBorder(
    colors: AppColors,
    isError: Boolean,
    isCurrent: Boolean,
): Color? =
    when {
        isError -> colors.miss
        isCurrent -> colors.accent
        else -> null
    }

/**
 * 초대 코드 입력 (14-components.md 6절, 12절). 숨긴 입력 하나 + 칸 6개 그림.
 * 칸 높이 58, 모서리 14, 글자 24/800, 포커스 accent, 오류 miss + 흔들림 0.3초(M12, `Motion.shake`의 값은 dp)와 error 햅틱.
 *
 * @param isLocked 입력을 막는다(FAM-21 잠금, 다이얼로그). 막는 동안 키보드를 내리고 칸 글자를 sub로 그린다. 풀리면 다시 올린다.
 * @param focusesOnAppear 화면이 열리면 바로 키보드를 올린다(B2-JoinCode).
 */
@Composable
fun CodeInput(
    label: String,
    code: String,
    onCodeChange: (String) -> Unit,
    isError: Boolean,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    focusesOnAppear: Boolean = false,
) {
    val colors = YakTheme.colors
    val reduceMotion = rememberReduceMotion()
    val haptic = rememberHaptic()
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shake = remember { Animatable(0f) }
    val currentCode by rememberUpdatedState(code)
    var wasError by remember { mutableStateOf(isError) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var wasLocked by remember { mutableStateOf(isLocked) }
    LaunchedEffect(isLocked) {
        when {
            isLocked -> {
                focusManager.clearFocus()
                keyboard?.hide()
            }
            // 처음 열 때(바로 포커스를 줄 때)와 잠금이 풀릴 때 키보드를 올린다.
            focusesOnAppear || wasLocked -> {
                focusRequester.requestFocus()
                keyboard?.show()
            }
        }
        wasLocked = isLocked
    }
    LaunchedEffect(isError) {
        if (isError && !wasError) {
            haptic(Haptic.Error)
            if (ShakeRule.plays(reduceMotion)) {
                shake.snapTo(0f)
                shake.animateTo(0f, Motion.shake)
            }
        }
        wasError = isError
    }
    Box(modifier = modifier.fillMaxWidth()) {
        BasicTextField(
            value = code,
            onValueChange = { new ->
                val (filtered, completed) = CodeFilter.change(currentCode, new)
                if (filtered != currentCode) onCodeChange(filtered)
                if (completed != null) onComplete(completed)
            },
            singleLine = true,
            enabled = !isLocked,
            // 글자와 커서는 투명하게 해 TalkBack이 입력 칸을 읽게 남긴다.
            textStyle = TextStyle(color = Color.Transparent),
            cursorBrush = SolidColor(Color.Transparent),
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                ),
            interactionSource = interactionSource,
            modifier =
                Modifier
                    .matchParentSize()
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = label },
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                    .clickable(interactionSource = null, indication = null, enabled = !isLocked) { focusRequester.requestFocus() }
                    .testTag("CodeInputCells")
                    .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(Space.s8),
        ) {
            repeat(CodeFilter.LENGTH) { index ->
                val isCurrent = isFocused && index == minOf(code.length, CodeFilter.LENGTH - 1)
                val border = codeCellBorder(colors, isError, isCurrent)
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Sizes.codeCell)
                            .background(colors.field, AppShapes.field)
                            .then(if (border != null) Modifier.border(Strokes.outline, border, AppShapes.field) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    // M12: 채운 글자는 0.12초에 0.8→1배로 들어온다. 동작 줄이기면 페이드만 한다
                    AnimatedContent(
                        targetState = code.getOrNull(index)?.toString() ?: "",
                        transitionSpec = {
                            val fade = Motion.resolve(Motion.enter<Float>(ComponentMotion.CODE_POP), reduceMotion)
                            val enter =
                                when (CodePop.of(reduceMotion)) {
                                    CodePop.FADE -> fadeIn(fade)
                                    CodePop.SCALE -> fadeIn(fade) + scaleIn(fade, initialScale = ComponentMotion.CODE_POP_SCALE)
                                }
                            (enter togetherWith ExitTransition.None).using(SizeTransform(clip = false))
                        },
                        contentAlignment = Alignment.Center,
                        label = "codeCell",
                    ) { character ->
                        Text(
                            text = character,
                            style = AppType.code,
                            color = if (isLocked) colors.sub else colors.text,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeInputPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        var code by remember { mutableStateOf("KG4A") }
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s16),
        ) {
            CodeInput("초대 코드", code, { code = it }, isError = false, onComplete = {})
            CodeInput("초대 코드", "KG4A2X", {}, isError = true, onComplete = {})
            CodeInput("초대 코드", "", {}, isError = false, onComplete = {}, isLocked = true)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun CodeInputLightPreview() = CodeInputPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun CodeInputDarkPreview() = CodeInputPreview(darkTheme = true)
