package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** 휠 세 개(오전/오후, 시, 분)의 칸 번호와 시각을 서로 바꾼다. */
object TimeWheelIndex {
    /** 시 휠은 1, 2, …, 12 순서다. */
    val hours: List<Int> = (1..12).toList()
    val minutes: List<Int> = (0..59).toList()

    fun period(time: LocalTime): Int = if (time.hour < 12) 0 else 1

    fun hour(time: LocalTime): Int = hours.indexOf((time.hour % 12).let { if (it == 0) 12 else it })

    fun time(
        period: Int,
        hourIndex: Int,
        minute: Int,
    ): LocalTime = LocalTime.of(hours[hourIndex] % 12 + period * 12, minute)
}

/** 끝에서 처음으로 이어지는 휠. 같은 값을 여러 번 늘어놓고 가운데에서 시작한다(iOS 휠과 같다). */
object TimeWheelLoop {
    private const val TURNS = 1_000

    fun count(size: Int): Int = size * TURNS

    fun start(
        index: Int,
        size: Int,
    ): Int = size * (TURNS / 2) + index

    fun value(
        item: Int,
        size: Int,
    ): Int = item.mod(size)

    /** 시 휠이 [from] 칸에서 [to] 칸으로 가며 11시와 12시 사이를 홀수 번 지나면 오전/오후가 바뀐다(iOS 휠과 같다). */
    fun flipsPeriod(
        from: Int,
        to: Int,
    ): Boolean = (Math.floorDiv(to + 1, 12) - Math.floorDiv(from + 1, 12)).mod(2) == 1
}

private val periodNames: List<String> =
    listOf(LocalTime.of(0, 0), LocalTime.of(12, 0)).map { DateTimeFormatter.ofPattern("a", Locale.KOREAN).format(it) }

/**
 * 시각 고르기 (14-components.md 6절, 12절 "직접 만든 휠(`LazyColumn` + snap)"). 기본 `TimePicker`는 다이얼 모양이라 쓰지 않는다.
 * 오전/오후 · 시 · 분 휠, 가운데 줄 강조. 칸이 바뀔 때마다 selection 햅틱이 울린다.
 * 고를 수 있는 범위는 화면이 정한다(R1, #22).
 */
@Composable
fun TimeWheel(
    label: String,
    selection: LocalTime,
    onSelectionChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(selection)
    val onChange by rememberUpdatedState(onSelectionChange)
    val stateText = remember(selection) { DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN).format(selection) }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = false) {
                    contentDescription = label
                    stateDescription = stateText
                },
        contentAlignment = Alignment.Center,
    ) {
        // 가운데 줄 강조
        Box(
            Modifier
                .fillMaxWidth()
                .height(Sizes.touch)
                .background(YakTheme.colors.soft, AppShapes.field),
        )
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = Space.s16)) {
            Wheel(periodNames, TimeWheelIndex.period(selection), Modifier.weight(1f), loops = false) { it, _, _ ->
                onChange(TimeWheelIndex.time(it, TimeWheelIndex.hour(current), current.minute))
            }
            Wheel(
                remember { TimeWheelIndex.hours.map { "$it" } },
                TimeWheelIndex.hour(selection),
                Modifier.weight(1f).testTag("TimeWheelHour"),
            ) { hour, from, to ->
                val period = TimeWheelIndex.period(current)
                val flipped = if (TimeWheelLoop.flipsPeriod(from, to)) 1 - period else period
                onChange(TimeWheelIndex.time(flipped, hour, current.minute))
            }
            Wheel(
                remember { TimeWheelIndex.minutes.map { "%02d".format(it) } },
                selection.minute,
                Modifier.weight(1f).testTag("TimeWheelMinute"),
            ) { minute, _, _ ->
                onChange(TimeWheelIndex.time(TimeWheelIndex.period(current), TimeWheelIndex.hour(current), minute))
            }
        }
    }
}

@Composable
private fun Wheel(
    values: List<String>,
    selectedIndex: Int,
    modifier: Modifier,
    loops: Boolean = true,
    onSelect: (value: Int, fromItem: Int, toItem: Int) -> Unit,
) {
    val colors = YakTheme.colors
    val haptic = rememberHaptic()
    val initial = if (loops) TimeWheelLoop.start(selectedIndex, values.size) else selectedIndex
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val centered by remember { derivedStateOf { state.centeredIndex() } }
    val select by rememberUpdatedState(onSelect)
    var lastHaptic by remember { mutableStateOf(initial) }
    LaunchedEffect(state) {
        snapshotFlow { centered }.distinctUntilChanged().drop(1).collect {
            if (it != lastHaptic) haptic(Haptic.Selection)
            lastHaptic = it
        }
    }
    // 마지막으로 멈춘 칸. 여기서 다음 멈춘 칸까지 지난 거리로 오전/오후를 정한다.
    var settled by remember { mutableIntStateOf(initial) }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.distinctUntilChanged().filter { !it }.collect {
            val item = state.centeredIndex()
            val from = settled
            settled = item
            select(TimeWheelLoop.value(item, values.size), from, item)
        }
    }
    LaunchedEffect(selectedIndex) {
        if (state.isScrollInProgress) return@LaunchedEffect
        val item = state.centeredIndex()
        val shown = TimeWheelLoop.value(item, values.size)
        if (shown == selectedIndex) return@LaunchedEffect
        // 밖에서 바꾼 값으로 옮기는 것은 돌린 것이 아니라 오전/오후를 바꾸지 않는다.
        settled = item + selectedIndex - shown
        state.scrollToItem(settled)
    }
    val rows = ComponentSize.WHEEL_VISIBLE_ROWS
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Center),
        contentPadding = PaddingValues(vertical = Sizes.touch * (rows / 2)),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.height(Sizes.touch * rows),
    ) {
        items(if (loops) TimeWheelLoop.count(values.size) else values.size, key = { it }) { index ->
            Box(Modifier.height(Sizes.touch).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = values[TimeWheelLoop.value(index, values.size)],
                    style = if (index == centered) AppType.listTitle else AppType.body,
                    color = if (index == centered) colors.text else colors.hint,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 가운데 줄에 가장 가까운 칸 */
private fun LazyListState.centeredIndex(): Int {
    val info = layoutInfo
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index ?: firstVisibleItemIndex
}

@Composable
private fun TimeWheelPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        var time by remember { mutableStateOf(LocalTime.of(20, 0)) }
        Box(Modifier.background(YakTheme.colors.page).padding(Space.screen)) {
            TimeWheel("먹인 시각", time, { time = it })
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun TimeWheelLightPreview() = TimeWheelPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun TimeWheelDarkPreview() = TimeWheelPreview(darkTheme = true)
