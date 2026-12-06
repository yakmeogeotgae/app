/// 복용의 상태(04 9절). 취소는 상태가 아니라 기록에 남는 흔적이다.
public enum DoseStatus: String, Sendable, Codable, CaseIterable {
    /// 아직 먹이지 않음
    case pending = "PENDING"
    /// 먹임
    case given = "GIVEN"
    /// 건너뜀
    case skipped = "SKIPPED"
    /// 놓침
    case missed = "MISSED"
}
