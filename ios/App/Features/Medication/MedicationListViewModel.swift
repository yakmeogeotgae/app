import Foundation
import Observation
import YakCore

enum MedicationRoute: Hashable {
    case add
    case edit(String)
    case detail(String)
    case prescribe(String)
    case editPrescription(String)
}

private extension MedicationRoute {
    var isPrescribe: Bool {
        if case .prescribe = self {
            return true
        }
        return false
    }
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
    case prescriptionSaved
    case prescriptionEnded(pet: String, prescriptionId: String)
    case prescriptionNotFound
    case petNotFound
    case prescriptionStale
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
    /// 처방을 건 뒤. 알림 권한을 묻는 데 쓴다(#37 AC-7)
    @ObservationIgnored var onPrescribed: () -> Void = {}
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
    @ObservationIgnored private let sleep: @Sendable (TimeInterval) async throws -> Void

    init(
        familyId: String,
        familyName: String,
        repository: MedicationRepository,
        clock: AppClock,
        sleep: @escaping @Sendable (TimeInterval) async throws -> Void = { try await Task.sleep(for: .seconds($0)) }
    ) {
        self.sleep = sleep
        self.familyId = familyId
        self.familyName = familyName
        self.repository = repository
        self.clock = clock
    }

    var today: LocalDate {
        LocalDate(clock.now)
    }

    var activeSegmentTitle: String {
        String(localized: "med_segment_active \(activeCount)")
    }

    var allSegmentTitle: String {
        String(localized: "med_segment_all \(totalCount)")
    }

    func load() async {
        loadCount += 1
        let current = loadCount
        do {
            let loaded = try await repository.load(familyId: familyId, today: today)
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

    /// 불러온 뒤 0시(가족 시간대)마다 다시 불러온다. 약 화면의 `.task`가 부르고, 사라지면 취소된다.
    func run() async {
        await load()
        while !Task.isCancelled {
            let now = clock.now
            let midnight = LocalDate(now).adding(days: 1).startOfDay
            do {
                try await sleep(midnight.timeIntervalSince(now))
            } catch {
                return
            }
            // 불러오기가 실패해도 보던 목록은 새 날짜를 따른다
            rebuild()
            await load()
        }
    }

    func retry() async {
        phase = .loading
        await load()
    }

    func add() {
        push(.add)
    }

    func open(_ medicationId: String) {
        push(.detail(medicationId))
    }

    func edit(_ medicationId: String) {
        push(.edit(medicationId))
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
                path = [.detail(medication.id), .prescribe(medication.id)]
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

    func prescribe(_ medicationId: String) {
        push(.prescribe(medicationId))
    }

    func editPrescription(_ prescriptionId: String) {
        push(.editPrescription(prescriptionId))
    }

    /// RX-17 다이얼로그의 `처방 보기`
    func showPrescription(_ prescriptionId: String) {
        if case .prescribe = path.last {
            path.removeLast()
        }
        push(.editPrescription(prescriptionId))
    }

    /// 처방을 건 뒤 그 약의 상세로 간다(AC-8).
    func prescribed(from route: MedicationRoute) async {
        onPrescribed()
        if path.last == route {
            pop()
        }
        await load()
    }

    func prescriptionChanged(_ notice: MedicationNotice?, from route: MedicationRoute) async {
        if path.last == route {
            pop()
        }
        self.notice = notice
        await load()
    }

    /// 끝낸 처방을 바로 다시 먹인다(토스트의 `되돌리기`).
    func restart(_ prescriptionId: String) async {
        guard let prescription = snapshot?.prescription(prescriptionId) else { return }
        let start = today.adding(days: 1)
        let endDate = prescription.endDate.flatMap { $0 >= start ? $0 : nil }
        do {
            let outcome = try await repository.reactivatePrescription(prescriptionId, endDate: endDate)
            if outcome == .alreadyActive {
                notice = .prescriptionStale
            }
        } catch {
            switch error {
            case .forbidden: notice = .forbidden
            case .notFound: notice = .prescriptionNotFound
            case .conflict: notice = .prescriptionStale
            default: notice = .saveFailed
            }
        }
        await load()
    }

    /// 403·404·409로 거절되면 알리고 다시 불러온다(AC-16). 지워진 약이면 목록으로 돌아간다.
    func rejected(_ error: AppError, from route: MedicationRoute) async {
        let isPrescription = switch route {
        case .prescribe, .editPrescription: true
        default: false
        }
        switch error {
        case .forbidden:
            notice = .forbidden
        case .notFound where route.isPrescribe:
            // 걸기의 404는 약이나 반려동물이 없어진 것이다. 약이면 아래의 다시 불러오기가 알린다.
            notice = .petNotFound
            if path.last == route {
                pop()
            }
        case .notFound where isPrescription:
            notice = .prescriptionNotFound
            if path.last == route {
                pop()
            }
        case .conflict where isPrescription:
            notice = .prescriptionStale
            if path.last == route {
                pop()
            }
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
        if route.isPrescribe, case .notFound = error, case let .prescribe(id) = route,
           snapshot?.medication(id) == nil
        {
            path = []
            notice = .notFound
        }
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
        case let .prescribe(id):
            guard snapshot.medication(id) == nil else { return }
            path = []
            notice = .notFound
        case let .editPrescription(id):
            guard snapshot.prescription(id) == nil else { return }
            pop()
            notice = .prescriptionNotFound
        case .add, nil:
            return
        }
    }

    func consumeNotice() -> MedicationNotice? {
        defer { notice = nil }
        return notice
    }

    /// 빠르게 두 번 눌러도 같은 화면은 한 번만 쌓는다.
    private func push(_ route: MedicationRoute) {
        guard path.last != route else { return }
        path.append(route)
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
