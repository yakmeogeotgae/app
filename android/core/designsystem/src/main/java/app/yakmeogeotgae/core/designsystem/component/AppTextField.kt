package app.yakmeogeotgae.core.designsystem.component

import android.icu.text.BreakIterator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 글자 수 표시 (`3/30`). 최대를 넘어도 입력은 막지 않고 넘음으로 보인다(10-exceptions-and-copy.md 1절). */
@Immutable
data class FieldCounter(
    val count: Int,
    val limit: Int,
) {
    val text: String get() = "$count/$limit"

    /** 최대를 넘었는지. 넘었을 때만 글자 수가 빨강이다. 다른 입력 오류(빈 값, 문자)는 글자 수 색을 바꾸지 않는다(10-exceptions 1절). */
    val isOver: Boolean get() = count > limit

    companion object {
        /**
         * 글자 수는 보이는 글자(자소 묶음)로 센다. iOS `String.count`와 같다.
         * 피부색이 붙은 이모지, ZWJ 이모지, 국기, 풀어 쓴(NFD) 한글도 한 글자다.
         */
        fun of(
            text: String,
            limit: Int,
        ): FieldCounter = FieldCounter(graphemeCount(text), limit)

        private fun graphemeCount(text: String): Int {
            val iterator = BreakIterator.getCharacterInstance()
            iterator.setText(text)
            var count = 0
            while (iterator.next() != BreakIterator.DONE) count++
            return count
        }
    }
}

/**
 * 입력 칸 (14-components.md 6절, Z5, Z5b). Material `TextField` 대신 `BasicTextField`로 그린다(12절).
 * field 바탕, 모서리 14, 높이 54(여러 줄 최소 96), 좌우 14, 16/600.
 * 위 라벨 13/700 sub, 아래 힌트 또는 오류(경고 아이콘 14 + 13 miss)와 글자 수 12.
 * 테두리: 기본 없음, 포커스 accent 1.5, 오류 miss 1.5. 잠김이면 자물쇠와 sub 글자.
 * [count]를 주면 글자 수를 그 값으로 보여 준다(예: 닉네임은 줄인 값의 코드 포인트, MEM-7). 없으면 입력의 글자 수다.
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    hint: String? = null,
    error: String? = null,
    limit: Int? = null,
    count: Int? = null,
    isLocked: Boolean = false,
    isMultiline: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    readOnly: Boolean = false,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val border =
        when {
            error != null -> colors.miss
            isFocused -> colors.accent
            else -> null
        }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s8)) {
        if (label != null) {
            Text(text = label, style = AppType.label, color = colors.sub, modifier = Modifier.clearAndSetSemantics {})
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = !isLocked,
            readOnly = readOnly,
            keyboardOptions = keyboardOptions,
            singleLine = !isMultiline,
            minLines = if (isMultiline) 3 else 1,
            maxLines = if (isMultiline) 5 else 1,
            textStyle = AppType.field.copy(color = if (isLocked) colors.sub else colors.text),
            cursorBrush = SolidColor(colors.accent),
            interactionSource = interactionSource,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = label ?: placeholder
                        if (error != null) error(error)
                    },
            decorationBox = { inner ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = if (isMultiline) Sizes.fieldMultiline else Sizes.field)
                            .background(colors.field, AppShapes.field)
                            .then(if (border != null) Modifier.border(Strokes.outline, border, AppShapes.field) else Modifier)
                            .padding(Space.s14),
                    horizontalArrangement = Arrangement.spacedBy(Space.s8),
                    verticalAlignment = if (isMultiline) Alignment.Top else Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(text = placeholder, style = AppType.field, color = colors.hint)
                        }
                        inner()
                    }
                    if (isLocked) {
                        Icon(painterResource(AppIcons.lock), null, tint = colors.hint, modifier = Modifier.size(Sizes.iconButton))
                    }
                }
            },
        )
        Footer(value, hint, error, limit, count)
    }
}

@Composable
private fun Footer(
    value: String,
    hint: String?,
    error: String?,
    limit: Int?,
    count: Int?,
) {
    val colors = YakTheme.colors
    val counter = limit?.let { if (count != null) FieldCounter(count, it) else FieldCounter.of(value, it) }
    if (error == null && hint == null && counter == null) return
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Space.s4),
        verticalAlignment = Alignment.Top,
    ) {
        if (error != null) {
            Icon(
                painter = painterResource(AppIcons.warn),
                contentDescription = null,
                tint = colors.miss,
                modifier = Modifier.padding(top = ComponentSize.hairlineGap).size(ComponentSize.fieldErrorIcon),
            )
            Text(text = error, style = AppType.waitNote, color = colors.miss, modifier = Modifier.weight(1f))
        } else if (hint != null) {
            Text(text = hint, style = AppType.sub13, color = colors.sub, modifier = Modifier.weight(1f))
        } else {
            Box(Modifier.weight(1f))
        }
        if (counter != null) {
            Text(
                text = counter.text,
                style = AppType.badge,
                color = if (counter.isOver) colors.miss else colors.hint,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(start = Space.s4),
            )
        }
    }
}

@Composable
private fun AppTextFieldPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        var name by remember { mutableStateOf("누나!") }
        var memo by remember { mutableStateOf("") }
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s16),
        ) {
            AppTextField(name, { name = it }, label = "닉네임", error = "한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요", limit = 30)
            AppTextField(memo, { memo = it }, label = "메모", placeholder = "메모", limit = 200, isMultiline = true)
            AppTextField("", {}, placeholder = "9분 32초 뒤에 다시 입력할 수 있어요", isLocked = true)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppTextFieldLightPreview() = AppTextFieldPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppTextFieldDarkPreview() = AppTextFieldPreview(darkTheme = true)
