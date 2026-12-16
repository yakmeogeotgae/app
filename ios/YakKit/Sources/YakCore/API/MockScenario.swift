import Foundation

/// 목 API의 시작 상태. 오늘 화면의 시안을 재현한다(#21 spec "데이터와 API").
public enum MockScenario: String, Sendable, CaseIterable {
    /// 시안의 콩이네(App-2-Home): 오전 8시·낮 1시 먹임, 오후 7시 놓침, 오후 8시 지금, 오후 10시 기록 전
    case design
    /// 오전 9:05, 오늘 기록 없음(C1-HomeMissed)
    case missed
    /// 오늘 복용을 모두 먹임(H4-AllDone)
    case allDone
    /// 오후 11:40, 오늘 모두 먹임, 내일 오전 0:30 보리의 갑상선약(H5-LateNight)
    case lateNight
    /// design과 같고, 내가 누르기 직전에 누나가 먼저 먹였다고 기록한 것처럼 409다(App-6-AlreadyGiven)
    case conflictGiven
    /// design과 같고, 누나가 먼저 건너뛴 것처럼 409다(App-6-AlreadySkipped)
    case conflictSkipped
    /// design과 같고, 아빠가 4분 전에 잔소리를 받았다(C2-NudgeSheet)
    case nudgeWaiting

    /// 시나리오를 여는 오늘의 시각 (서울)
    public var startTime: LocalTime {
        switch self {
        case .design, .conflictGiven, .conflictSkipped, .nudgeWaiting: LocalTime(hour: 20, minute: 10)
        case .missed: LocalTime(hour: 9, minute: 5)
        case .allDone: LocalTime(hour: 22, minute: 30)
        case .lateNight: LocalTime(hour: 23, minute: 40)
        }
    }
}
