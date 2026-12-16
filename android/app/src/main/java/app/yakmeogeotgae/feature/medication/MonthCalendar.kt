package app.yakmeogeotgae.feature.medication

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private const val DAYS_PER_WEEK = 7

/** 일요일부터 세는 칸 */
private val weekdayOrder =
    listOf(
        R.string.weekday_sun,
        R.string.weekday_mon,
        R.string.weekday_tue,
        R.string.weekday_wed,
        R.string.weekday_thu,
        R.string.weekday_fri,
        R.string.weekday_sat,
    )

/** 날짜 고르기 달력. [minimum]보다 앞인 날은 고르지 못한다(RX-12, RX-14). 시스템 달력은 쓰지 않는다(04 3절). */
@Composable
fun MonthCalendar(
    selected: LocalDate?,
    minimum: LocalDate,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var month by remember { mutableStateOf(YearMonth.from(maxOf(selected ?: minimum, minimum))) }
    val colors = YakTheme.colors
    val canGoBack = month > YearMonth.from(minimum)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s8)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canGoBack) {
                Arrow(AppIcons.chevL, stringResource(R.string.rx_prev_month)) { month = month.minusMonths(1) }
            } else {
                Spacer(Modifier.size(Sizes.touch))
            }
            Text(
                text = stringResource(R.string.rx_year_month, month.year, month.monthValue),
                style = AppType.sectionTitle,
                color = colors.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Arrow(AppIcons.chevR, stringResource(R.string.rx_next_month)) { month = month.plusMonths(1) }
        }
        Row {
            weekdayOrder.forEach {
                Text(
                    text = stringResource(it),
                    style = AppType.label,
                    color = colors.sub,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val weeks =
            remember(month) {
                val blanks = month.atDay(1).dayOfWeek.value % DayOfWeek.entries.size
                (List<Int?>(blanks) { null } + (1..month.lengthOfMonth()).toList()).chunked(DAYS_PER_WEEK)
            }
        Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            weeks.forEach { week ->
                Row {
                    week.forEach { number ->
                        if (number == null) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val day = month.atDay(number)
                            DayCell(
                                number = number,
                                label = stringResource(R.string.med_month_day, day.monthValue, number),
                                isSelected = day == selected,
                                isEnabled = day >= minimum,
                                onClick = { onPick(day) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    repeat(DAYS_PER_WEEK - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Arrow(
    icon: Int,
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(Sizes.touch)
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), label, tint = YakTheme.colors.text, modifier = Modifier.size(Sizes.iconButton))
    }
}

/** 날짜 한 칸. 달력과 `매달` 칸이 함께 쓴다. */
@Composable
internal fun DayCell(
    number: Int,
    label: String,
    isSelected: Boolean,
    isEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = AppType.rowTitle,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val color =
        when {
            isSelected -> colors.accent
            isEnabled -> colors.text
            else -> colors.hint
        }
    Box(
        modifier
            .defaultMinSize(minHeight = Sizes.touch)
            .pressScale(interactionSource)
            .background(if (isSelected) colors.tint else colors.surface.copy(alpha = 0f), CircleShape)
            .clickable(
                enabled = isEnabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ).clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                selected = isSelected
                if (!isEnabled) disabled()
                onClick {
                    if (isEnabled) onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = number.toString(), style = textStyle, color = color)
    }
}

@Composable
private fun MonthCalendarPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        val today = LocalDate.of(2026, 12, 4)
        MonthCalendar(today, today, {}, Modifier.background(YakTheme.colors.page))
    }
}

@Preview(name = "화이트")
@Composable
private fun MonthCalendarLightPreview() = MonthCalendarPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun MonthCalendarDarkPreview() = MonthCalendarPreview(darkTheme = true)
