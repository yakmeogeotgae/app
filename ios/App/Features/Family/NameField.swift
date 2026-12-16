import Observation
import YakCore

/// 가족 이름과 반려동물 이름의 칸. 규칙은 닉네임과 같다(FAM-10, PET-8, MEM-7, MEM-8).
/// 오류는 입력을 멈추고 0.4초 뒤에 보여 준다(10-exceptions 0절). 빈 이름의 문구는 문구 문서에 없어 보여 주지 않는다.
@Observable
@MainActor
final class NameField {
    var text: String = "" {
        didSet { textChanged() }
    }

    /// 칸 아래에 보이는 형식 오류
    private(set) var visibleError: NicknameError?

    @ObservationIgnored private let errorDelay: @Sendable () async throws -> Void
    @ObservationIgnored private var validationTask: Task<Void, Never>?

    init(errorDelay: @escaping @Sendable () async throws -> Void) {
        self.errorDelay = errorDelay
    }

    /// 줄인 이름의 글자 수(MEM-7)
    var count: Int {
        NicknameRules.count(text)
    }

    var maxLength: Int {
        NicknameRules.maxLength
    }

    var isValid: Bool {
        NicknameRules.validate(text) == nil
    }

    var normalized: String {
        NicknameRules.normalize(text)
    }

    /// 칸 아래의 빨간 문구(10-exceptions 2절·3절)
    var errorMessage: String? {
        switch visibleError {
        case .tooLong: String(localized: "name_error_too_long")
        case .invalidCharacters: String(localized: "name_error_invalid")
        case .empty, nil: nil
        }
    }

    func cancel() {
        validationTask?.cancel()
    }

    private func textChanged() {
        validationTask?.cancel()
        guard let error = NicknameRules.validate(text), error != .empty else {
            visibleError = nil
            return
        }
        // lint: task-ok 필드가 작업을 들고, 다시 입력하면 취소한다
        validationTask = Task { [weak self, errorDelay] in
            do {
                try await errorDelay()
            } catch {
                return // 다음 입력이 와서 취소됨
            }
            guard !Task.isCancelled else { return }
            self?.visibleError = error
        }
    }
}
