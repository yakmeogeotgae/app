package app.yakmeogeotgae.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.domain.model.DoseMark
import java.time.LocalDate

private val weekdays =
    listOf(
        R.string.weekday_sun,
        R.string.weekday_mon,
        R.string.weekday_tue,
        R.string.weekday_wed,
        R.string.weekday_thu,
        R.string.weekday_fri,
        R.string.weekday_sat,
    )

/** 월 달력(App-4-History)을 7칸 격자에 넣는다. 날짜마다 표시는 하나다(DOSE-10). 가로로 밀면 이전·다음 달이다. */
internal fun LazyGridScope.historyCalendar(
    content: HistoryContent,
    onDay: (LocalDate) -> Unit,
    onMonth: (Long) -> Unit,
) {
    item(key = "month", span = { GridItemSpan(maxLineSpan) }) {
        MonthRow(content.monthTitle, onMonth, Modifier.padding(top = Space.s10).monthSwipe(onMonth))
    }
    items(weekdays, key = { "weekday$it" }) { weekday ->
        Box(Modifier.monthSwipe(onMonth).padding(vertical = Space.s4), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(weekday),
                style = AppType.badge,
                color = YakTheme.colors.hint,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
    items(content.leadingBlanks, key = { "blank$it" }) {
        Box(Modifier.defaultMinSize(minHeight = ComponentSize.calendarDay).monthSwipe(onMonth))
    }
    items(content.days, key = { it.date.toEpochDay() }) { day ->
        DayCell(day, onClick = { onDay(day.date) }, modifier = Modifier.monthSwipe(onMonth))
    }
}

/** 가로로 [Sizes.touch]보다 많이 밀면 왼쪽은 다음 달, 오른쪽은 이전 달이다(12-motion 2절). */
@Composable
private fun Modifier.monthSwipe(onMonth: (Long) -> Unit): Modifier {
    val latest by rememberUpdatedState(onMonth)
    val haptic by rememberUpdatedState(rememberHaptic())
    return pointerInput(Unit) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                if (total > Sizes.touch.toPx() || total < -Sizes.touch.toPx()) {
                    haptic(Haptic.Selection)
                    latest(if (total < 0) 1L else -1L)
                }
            },
        ) { _, amount -> total += amount }
    }
}

/** 달 이름과 이전·다음 버튼, 범례. 한 줄에 다 들어가지 않으면 범례가 아래 줄로 간다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthRow(
    title: String,
    onMonth: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Arrow(AppIcons.chevL, stringResource(R.string.history_prev_month), "HistoryPrevMonth") { onMonth(-1L) }
            Text(text = title, style = AppType.sheetTitle, color = colors.text, modifier = Modifier.semantics { heading() })
            Arrow(AppIcons.chevR, stringResource(R.string.history_next_month), "HistoryNextMonth") { onMonth(1L) }
        }
        Row(
            modifier = Modifier.defaultMinSize(minHeight = Sizes.touch),
            horizontalArrangement = Arrangement.spacedBy(Space.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendItem(stringResource(R.string.history_legend_completed), colors.done)
            LegendItem(stringResource(R.string.history_legend_missed), colors.miss)
        }
    }
}

@Composable
private fun Arrow(
    icon: Int,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(Sizes.touch)
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), label, tint = YakTheme.colors.sub, modifier = Modifier.size(Sizes.iconButton))
    }
}

@Composable
private fun LegendItem(
    title: String,
    color: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s4), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(ComponentSize.legendDot).background(color, CircleShape))
        Text(text = title, style = AppType.note12_5, color = YakTheme.colors.sub)
    }
}

@Composable
private fun DayCell(
    day: HistoryContent.Day,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val numberColor =
        when {
            day.isSelected -> colors.page
            day.isFuture -> colors.hint
            else -> colors.text
        }
    Column(
        modifier =
            modifier
                .defaultMinSize(minHeight = Sizes.touch)
                .pressScale(interactionSource)
                .clickable(
                    enabled = !day.isFuture,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ).testTag("HistoryDay${day.date.dayOfMonth}")
                .clearAndSetSemantics {
                    contentDescription = day.accessibilityText
                    role = Role.Button
                    selected = day.isSelected
                    if (day.isFuture) disabled()
                    onClick {
                        if (!day.isFuture) onClick()
                        true
                    }
                }.padding(bottom = Space.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        Box(
            Modifier
                .defaultMinSize(minWidth = ComponentSize.calendarDay, minHeight = ComponentSize.calendarDay)
                .background(if (day.isSelected) colors.text else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = day.date.dayOfMonth.toString(), style = AppType.bodyStrong, color = numberColor)
        }
        Mark(day)
    }
}

@Composable
private fun Mark(day: HistoryContent.Day) {
    val colors = YakTheme.colors
    val size = Modifier.size(ComponentSize.calendarMark)
    when (day.mark) {
        DoseMark.COMPLETED ->
            Box(size.background(colors.doneBg, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(AppIcons.check), null, tint = colors.done, modifier = Modifier.size(ComponentSize.badgeIcon))
            }
        DoseMark.MISSED ->
            Box(size.background(colors.missBg, CircleShape), contentAlignment = Alignment.Center) {
                Text(text = "!", style = AppType.badge, color = colors.miss)
            }
        null -> Box(size)
    }
}
