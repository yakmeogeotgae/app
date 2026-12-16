package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.domain.model.WithdrawDraft
import kotlinx.serialization.Serializable

/**
 * 설정과 그 위에 쌓는 화면(spec #36 "AI가 정한 것"). 가족 탭과 가족 시작의 `NavHost`가 함께 쓴다.
 * 경로 값에는 닉네임과 가족 이름을 담지 않는다. 그 값은 `AppFlow`가 메모리에 든다. iOS `SettingsRoute`와 같다.
 */
@Serializable
sealed interface SettingsRoute {
    /** G1-Settings */
    @Serializable
    data object Settings : SettingsRoute

    /** G4-MyProfile */
    @Serializable
    data object MyProfile : SettingsRoute

    /** G5-NextLeader. [step]번째 가족을 고른다 */
    @Serializable
    data class NextLeader(
        val step: Int,
    ) : SettingsRoute

    /** G6-Withdraw */
    @Serializable
    data object Withdraw : SettingsRoute
}

/** 뷰모델이 정한 설정 화면의 이동. 호스트가 받는다. */
sealed interface SettingsNavRequest {
    data object ShowMyProfile : SettingsNavRequest

    data object ProfileSaved : SettingsNavRequest

    data class ShowWithdraw(
        val draft: WithdrawDraft,
    ) : SettingsNavRequest

    data class RestartWithdraw(
        val draft: WithdrawDraft,
    ) : SettingsNavRequest
}

/** 아직 고르지 않은 가족이 있으면 그 가족의 G5, 없으면 G6이다. */
internal val WithdrawDraft.route: SettingsRoute
    get() = if (pendingChoice != null) SettingsRoute.NextLeader(nextLeaders.size) else SettingsRoute.Withdraw
