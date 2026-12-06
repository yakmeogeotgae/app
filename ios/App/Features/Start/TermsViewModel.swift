import Observation

/// A1-Terms의 필수 동의 3개(MEM-13).
enum TermsItem: CaseIterable {
    case terms
    case privacy
    case age
}

/// A1-Terms. 필수 3개에 모두 동의해야 계속한다(MEM-13).
@Observable
@MainActor
final class TermsViewModel {
    private(set) var agreed: Set<TermsItem> = []

    @ObservationIgnored private let onContinue: @MainActor () -> Void

    init(onContinue: @escaping @MainActor () -> Void) {
        self.onContinue = onContinue
    }

    var allAgreed: Bool {
        agreed.count == TermsItem.allCases.count
    }

    var canContinue: Bool {
        allAgreed
    }

    func isAgreed(_ item: TermsItem) -> Bool {
        agreed.contains(item)
    }

    func toggle(_ item: TermsItem) {
        if agreed.contains(item) {
            agreed.remove(item)
        } else {
            agreed.insert(item)
        }
    }

    /// 모두 켜져 있으면 모두 끄고, 아니면 모두 켠다.
    func toggleAll() {
        agreed = allAgreed ? [] : Set(TermsItem.allCases)
    }

    func continueTapped() {
        guard canContinue else { return }
        onContinue()
    }
}
