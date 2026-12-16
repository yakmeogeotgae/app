import Foundation
import Observation
import YakCore

enum MedicationRoute: Hashable {
    case add
    case edit(String)
    case detail(String)
}

enum MedicationSegment: Hashable {
    case active
    case all
}

/// D1의 한 줄
struct MedicationItem: Identifiable, Equatable {
    struct PetLine: Identifiable, Equatable {
        let id: String
        let petIcon: String
        let text: String
    }

    let id: String
    let name: String
    let unit: String
    let lines: [PetLine]
}

/// 약 저장과 삭제의 거절을 알리는 것(10-exceptions 7절)
enum MedicationNotice: Equatable {
    /// 저장 화면을 떠난 뒤에 저장이 실패했다
    case saveFailed
    case forbidden
    case notFound
    case stale
}

/// D1-MedList. 지금 가족의 약 목록과 약 탭의 화면 경로를 든다. 상세와 수정 화면도 이 목록을 읽는다.
@Observable
@MainActor
final class MedicationListViewModel {
    enum Phase: Equatable {
        case loading
        case loaded
        case failed
    }

    let familyId: String
    var familyName: String
    var path: [MedicationRoute] = []
    var segment: MedicationSegment = .active {
        didSet { rebuild() }
    }

    private(set) var phase = Phase.loading
    private(set) var snapshot: MedicationSnapshot?
    private(set) var items: [MedicationItem] = []
    /// 약 ID별 상세(D2). `body`가 계산하지 않게 스냅샷이 바뀔 때 만든다
    private(set) var details: [String: MedicationDetail] = [:]
    private(set) var activeCount = 0
    private(set) var totalCount = 0
    private(set) var notice: MedicationNotice?

    @ObservationIgnored let repository: MedicationRepository
    @ObservationIgnored private let clock: AppClock
    @ObservationIgnored private var loadCount = 0

    init(familyId: String, familyName: String, repository: MedicationRepository, clock: AppClock) {
        self.familyId = familyId
        self.familyName = familyName
        self.repository = repository
        self.clock = clock
    }

    var today: LocalDate {
        LocalDate(clock.now)
    }

    func load() async {
        loadCount += 1
        let current = loadCount
        do {
            let loaded = try await repository.load(familyId: familyId)
            // 더 늦게 시작한 불러오기가 있으면 앞의 결과는 버린다.
            guard current == loadCount else { return }
            snapshot = loaded
            phase = .loaded
            rebuild()
            leaveMissingMedication()
        } catch {
            guard current == loadCount, !Task.isCancelled, snapshot == nil else { return }
            phase = .failed
        }
    }

    func retry() async {
        phase = .loading
        await load()
    }

    func add() {
        path.append(.add)
    }

    func open(_ medicationId: String) {
        path.append(.detail(medicationId))
    }

    func edit(_ medicationId: String) {
        path.append(.edit(medicationId))
    }

    func pop() {
        guard !path.isEmpty else { return }
        path.removeLast()
    }

    /// 저장한 약을 목록에 바로 반영하고 화면을 옮긴 뒤 다시 불러온다(AC-7, AC-8, AC-11).
    /// 그사이 뒤로 밀어 `route`를 떠났으면 화면은 옮기지 않는다.
    func saved(_ medication: Medication, from route: MedicationRoute, opensDetail: Bool) async {
        snapshot = snapshot?.saving(medication)
        rebuild()
        if path.last == route {
            if route != .add {
                pop()
            } else if opensDetail {
                path = [.detail(medication.id)]
            } else {
                segment = .all
                path = []
            }
        }
        await load()
    }

    func deleted(_ medicationId: String) async {
        snapshot = snapshot?.removing(medicationId)
        rebuild()
        if path.last == .detail(medicationId) {
            pop()
        }
        await load()
    }

    /// 403·404·409로 거절되면 알리고 다시 불러온다(AC-16). 지워진 약이면 목록으로 돌아간다.
    func rejected(_ error: AppError, from route: MedicationRoute) async {
        switch error {
        case .forbidden:
            notice = .forbidden
        case .notFound:
            notice = .notFound
            if path.last == route {
                path = []
            }
        default:
            notice = .stale
            if path.last == route, case .edit = route {
                pop()
            }
        }
        await load()
    }

    func saveFailedAfterLeaving() {
        notice = .saveFailed
    }

    /// 다른 가족이 지운 약의 화면에 있으면 목록으로 돌아가 알린다(10-exceptions 7절).
    private func leaveMissingMedication() {
        guard let snapshot else { return }
        switch path.last {
        case let .detail(id), let .edit(id):
            guard snapshot.medication(id) == nil else { return }
            path = []
            notice = .notFound
        case .add, nil:
            return
        }
    }

    func consumeNotice() -> MedicationNotice? {
        defer { notice = nil }
        return notice
    }

    private func rebuild() {
        guard let snapshot else { return }
        let today = today
        let all = snapshot.medications.map { medication in
            let lines = snapshot.prescriptions
                .filter { $0.medicationId == medication.id && snapshot.isActive($0, today: today) }
                .compactMap { prescription in
                    snapshot.pet(prescription.petId).map { pet in
                        MedicationItem.PetLine(
                            id: prescription.id,
                            petIcon: pet.icon,
                            text: MedicationText.summary(pet: pet.name, prescription: prescription)
                        )
                    }
                }
            return MedicationItem(
                id: medication.id,
                name: medication.name,
                unit: MedicationText.unit(medication.unit),
                lines: lines
            )
        }
        let active = all.filter { !$0.lines.isEmpty }
        totalCount = all.count
        activeCount = active.count
        items = segment == .active ? active : all
        details = Dictionary(
            snapshot.medications.map { ($0.id, MedicationDetail(medication: $0, snapshot: snapshot, today: today)) },
            uniquingKeysWith: { first, _ in first }
        )
    }
}
