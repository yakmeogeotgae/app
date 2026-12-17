package app.yakmeogeotgae.feature.today

import android.content.res.Resources
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.component.AppToastAction
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.ToastState

/** 오늘 화면 뷰모델의 토스트 요청을 앱의 [ToastState]에 띄운다. 뷰모델과 토스트를 함께 가진 `MainHost`가 부른다. */
fun showTodayToast(
    toast: TodayToast,
    state: ToastState,
    resources: Resources,
    onAction: (TodayAction) -> Unit,
) {
    when (toast) {
        is TodayToast.Given ->
            state.show(
                AppToastItem(
                    AppIcons.check,
                    toast.message,
                    AppToastAction(resources.getString(R.string.today_undo), isUndo = true) {
                        onAction(TodayAction.Undo(toast.doseId))
                    },
                ),
            )
        is TodayToast.Nudged -> state.show(AppToastItem(AppIcons.send, toast.message))
        is TodayToast.AlreadyRecorded -> state.show(AppToastItem(AppIcons.check, toast.message))
        TodayToast.Deleted -> state.show(AppToastItem(AppIcons.warn, resources.getString(R.string.rx_deleted_toast)))
        TodayToast.Canceled -> state.show(AppToastItem(AppIcons.undo, resources.getString(R.string.today_canceled_toast)))
        TodayToast.Skipped -> state.show(AppToastItem(AppIcons.skip, resources.getString(R.string.today_skipped_toast)))
        is TodayToast.Failed ->
            state.show(
                AppToastItem(
                    AppIcons.cloudOff,
                    resources.getString(R.string.today_record_failed_toast),
                    AppToastAction(resources.getString(R.string.common_retry)) { onAction(TodayAction.RetryRecord(toast.retry)) },
                ),
            )
        TodayToast.Dismiss -> state.dismiss()
    }
}
