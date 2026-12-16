package app.yakmeogeotgae.feature.medication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.TimeWheel
import app.yakmeogeotgae.core.domain.Josa
import app.yakmeogeotgae.core.domain.medication.DoseAmount
import app.yakmeogeotgae.core.domain.medication.PrescriptionRules
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.core.domain.time.KoreanTime
import app.yakmeogeotgae.label
import java.time.LocalTime

/** D5·D6에서 시각, 양, 날짜를 고르는 시트 내용 */
@Composable
fun PrescriptionSheet(
    sheet: PrescriptionSheetKind,
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    when (sheet) {
        is PrescriptionSheetKind.Time -> TimeContent(sheet.old, state, onAction)
        is PrescriptionSheetKind.Amount -> AmountContent(sheet.time, state, onAction)
        PrescriptionSheetKind.StartDate ->
            MonthCalendar(state.startDate, state.today, { onAction(PrescriptionFormAction.PickStart(it)) })
        PrescriptionSheetKind.EndDate ->
            Column(verticalArrangement = Arrangement.spacedBy(Space.s8)) {
                MonthCalendar(state.endDate, state.endMinimum, { onAction(PrescriptionFormAction.PickEnd(it)) })
                AppButton(
                    text = stringResource(R.string.rx_end_none),
                    onClick = { onAction(PrescriptionFormAction.PickEnd(null)) },
                    kind = ButtonKind.Ghost,
                )
            }
        PrescriptionSheetKind.NextDate ->
            Column(verticalArrangement = Arrangement.spacedBy(Space.s8)) {
                Text(text = stringResource(R.string.rx_next_hint), style = AppType.sub13_5, color = YakTheme.colors.sub)
                MonthCalendar(
                    state.nextDoseDate,
                    state.today.plusDays(1),
                    { onAction(PrescriptionFormAction.PickNextDate(it)) },
                )
            }
    }
}

@Composable
private fun TimeContent(
    old: LocalTime?,
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    var time by rememberSaveable(old) { mutableStateOf(old ?: state.suggestedTime) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s10)) {
        TimeWheel(stringResource(R.string.rx_time_label), time, { time = it })
        state.timeError?.let {
            val duplicate = KoreanTime.time(FamilyCalendar.instant(state.today, it))
            Text(
                text = stringResource(R.string.rx_error_same_time, Josa.attach(duplicate, Josa.Particle.I_GA)),
                style = AppType.sub13,
                color = YakTheme.colors.miss,
            )
        }
        AppButton(
            text = stringResource(R.string.common_ok),
            onClick = { onAction(PrescriptionFormAction.ConfirmTime(time, old)) },
            modifier = Modifier.testTag("PrescriptionTimeConfirm"),
        )
    }
}

@Composable
private fun AmountContent(
    time: LocalTime,
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    var text by rememberSaveable(time.toString()) {
        mutableStateOf(DoseAmount.text(state.slots.firstOrNull { it.time == time }?.amount ?: 1.0))
    }
    val result = PrescriptionRules.validate(text)
    val isNotPositive = result == PrescriptionRules.AmountResult.Invalid(PrescriptionRules.AmountError.NOT_POSITIVE)
    Column(verticalArrangement = Arrangement.spacedBy(Space.s10)) {
        AppTextField(
            value = text,
            onValueChange = { text = it },
            label = stringResource(R.string.rx_amount_label, stringResource(state.unit.label)),
            error = if (isNotPositive && text.isNotEmpty()) stringResource(R.string.rx_error_amount) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.testTag("PrescriptionAmountField"),
        )
        AppButton(
            text = stringResource(R.string.common_ok),
            onClick = {
                if (result is PrescriptionRules.AmountResult.Valid) {
                    onAction(PrescriptionFormAction.SetAmount(time, result.amount))
                }
            },
            enabled = result is PrescriptionRules.AmountResult.Valid,
        )
    }
}
