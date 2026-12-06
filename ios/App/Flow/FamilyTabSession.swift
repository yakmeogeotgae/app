import Observation

/// 지금 가족의 가족 탭 뷰모델들. 탭 바 위를 덮는 시트와 다이얼로그(`familyTabModals`)가
/// 탭 화면 밖에서 같은 뷰모델을 읽도록 `MainView`가 들고, 지금 가족이 바뀌면 새로 만든다(#33).
@Observable
@MainActor
final class FamilyTabSession {
    let familyId: String
    let family: FamilyViewModel
    /// 내보낸 사람(G8)이 경로에 있을 때만 있다
    private(set) var blocked: BlockedViewModel?
    @ObservationIgnored private let makeBlocked: @MainActor () -> BlockedViewModel

    init(familyId: String, family: FamilyViewModel, makeBlocked: @escaping @MainActor () -> BlockedViewModel) {
        self.familyId = familyId
        self.family = family
        self.makeBlocked = makeBlocked
    }

    /// 가족 탭의 경로에 맞춰 내보낸 사람 뷰모델을 만들거나 버린다.
    func sync(path: [FamilyTabRoute]) {
        if path.contains(.blocked) {
            if blocked == nil {
                blocked = makeBlocked()
            }
        } else if let blocked {
            blocked.cancel()
            self.blocked = nil
        }
    }
}
