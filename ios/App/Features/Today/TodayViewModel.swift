import Foundation
import Observation
import YakCore
import YakDesign

/// 오늘 화면의 상태(#21). 서버 값을 불러오고, 먹였어요와 되돌리기를 누른 즉시 반영한 뒤 서버 결과로 맞춘다.
/// 실패하면 누르기 전으로 되돌린다(architecture.md 상태와 데이터 흐름). 오프라인의 기록은 쌓아 두지 않는다(DOSE-3).
@MainActor
@Observable
final class TodayViewModel {
    enum Phase: Equatable {
        case loading
        /// 처음 불러오기가 실패함. 전체 화면 오류(AC-27)
        case failed
        case loaded
    }

    /// 기록 실패 토스트의 `다시 시도`가 다시 할 일
    enum Retry: Equatable {
        case give(String)
        case undo(String)
        case skip(String, reason: String?)
    }

    enum Toast: Equatable {
        /// 먹였어요·늦은 기록. `되돌리기`가 그 복용의 기록을 취소한다
        case given(message: String, doseId: String)
        case canceled
        case skipped
        /// 그사이 지워진 복용(404)
        case deleted
        /// `누나, 엄마에게 잔소리를 보냈어요`
        case nudged(String)
        /// 누른 푸시의 복용을 이미 처리했다(#43 AC-7)
        case alreadyRecorded(nickname: String)
        case failed(Retry)
        /// 앞의 토스트를 닫는다(409 등으로 다시 불러올 때)
        case dismiss
    }

    struct ToastRequest: Equatable {
        let id: Int
        let toast: Toast
    }

    struct DialogRequest: Equatable {
        let id: Int
        let kind: TodayDialog
    }

    /// 건너뛰기 사유의 최대 글자 수(DOSE-15)
    static let skipReasonLimit = 200

    /// 먹였어요의 완료 효과: 평소 발도장(M3b), 그날 마지막 약이면 마스코트(M3c)
    enum CelebrationKind: Equatable {
        case paw
        case mascot
    }

    struct Celebration: Equatable {
        let id: Int
        let doseId: String
        let kind: CelebrationKind
    }

    /// 지금 가족. 같은 가족의 값(이름, 구성원)이 바뀌면 화면이 갱신한다
    var family: Family
    private(set) var phase: Phase = .loading
    private(set) var content: TodayContent?
    private(set) var toast: ToastRequest?
    private(set) var celebration: Celebration?
    /// 열린 복용 시트. 다시 불러올 때마다 새 값으로 만든다(AC-22)
    private(set) var sheet: DoseSheetContent?
    private(set) var dialog: DialogRequest?
    /// 잔소리 시트의 상태. 시트를 열 때 새로 만들고, 닫히는 동안에도 그릴 수 있게 남긴다
    private(set) var nudge: NudgeViewModel?
    /// 저장에 실패한 잔소리. `다시 시도`는 시트를 그사이 바꿔도 이 요청을 그대로 보낸다
    @ObservationIgnored private var failedNudge: NudgeRequest?
    /// 누른 푸시가 열라고 한 시각 묶음. 화면이 스크롤하면 비운다(#43 AC-5)
    private(set) var scrollTarget: Date?
    /// 새로 불러온 값으로 열 푸시
    @ObservationIgnored private var pendingPush: PushPayload?
    /// 건너뛰기 시트에 적는 사유
    var skipReason = ""

    @ObservationIgnored private let repository: TodayRepository
    @ObservationIgnored private let clock: AppClock
    @ObservationIgnored private let sleep: @Sendable (Duration) async throws -> Void
    @ObservationIgnored private var snapshot: TodaySnapshot?
    /// 누른 즉시 보인 복용. 요청이 끝나면 지운다
    @ObservationIgnored private var overrides: [String: Dose] = [:]
    /// 취소 확인을 받는 복용. 확인하는 사이에 날짜가 바뀌어 목록에서 빠질 수 있다
    @ObservationIgnored private var cancelTarget: Dose?
    @ObservationIgnored private var openSheet: (kind: DoseSheetContent.Kind, doseId: String)?
    @ObservationIgnored private var display = TodayContent.Display()
    @ObservationIgnored private var gives: [String: Task<Void, Never>] = [:]
    @ObservationIgnored private var undoing: Set<String> = []
    @ObservationIgnored private var recentTask: Task<Void, Never>?
    /// 버튼과 토스트가 시작한 작업(다시 불러오기, 되돌리기, 다시 시도). 뷰모델은 MainView가 가족마다 들어,
    /// 탭을 바꿔도 기록 결과를 끝까지 받는다. 작업은 `self`를 약하게 잡고 끝나면 지운다
    @ObservationIgnored private var actionTasks: [Int: Task<Void, Never>] = [:]
    @ObservationIgnored private var actionId = 0
    @ObservationIgnored private let loads = LatestLoad()
    /// 서버가 돌려준 기록·취소 결과와 그 순번. 늦게 온 불러오기가 기록 전의 값을 읽었어도 이 값으로 덮는다
    @ObservationIgnored private var saved: [String: (dose: Dose, order: Int)] = [:]
    @ObservationIgnored private var saveOrder = 0
    @ObservationIgnored private var eventId = 0

    init(
        family: Family,
        repository: TodayRepository,
        clock: AppClock,
        sleep: @escaping @Sendable (Duration) async throws -> Void = { try await Task.sleep(for: $0) }
    ) {
        self.family = family
        self.repository = repository
        self.clock = clock
        self.sleep = sleep
    }

    // MARK: - 화면의 시작

    /// 화면이 앞에 있으면 불러오고 경계 시각마다 다시 불러온다. 뒤로 가면 아무것도 하지 않는다(AC-22, AC-23).
    /// 화면의 `.task(id:)`가 앱 상태가 바뀔 때마다 다시 부르고, 앞의 것은 취소된다.
    func run(isActive: Bool) async {
        guard isActive else { return }
        await load()
        await refreshAtBoundaries()
    }

    /// 오류 화면의 `다시 시도`(AC-27)
    func retryLoad() {
        start { await $0.load() }
    }

    /// 토스트의 `되돌리기`(AC-14)
    func undoTapped(_ doseId: String) {
        start { await $0.undo(doseId) }
    }

    /// 기록 실패 토스트의 `다시 시도`(AC-15, AC-17)
    func retryTapped(_ retry: Retry) {
        start { await $0.retry(retry) }
    }

    /// 누른 푸시의 복용 메뉴나 시각 묶음을 연다(#43 AC-5~AC-8). 서버에서 다시 읽은 값으로 연다.
    /// 화면의 불러오기와 겹치면 늦게 시작한 쪽만 반영되므로, 어느 쪽이든 읽은 뒤에 연다.
    func openPush(_ push: PushPayload) {
        closeSheet()
        dialog = nil
        pendingPush = push
        start { await $0.load() }
    }

    func scrolled() {
        scrollTarget = nil
    }

    private func openPendingPush() {
        guard let push = pendingPush, let snapshot else { return }
        pendingPush = nil
        guard push.kind != .doseGiven, push.kind != .other else { return }
        guard let doseId = push.doseId, push.kind != .doseMissed else {
            scrollTarget = push.scheduledAt
            return
        }
        guard let dose = current(doseId) else { return }
        if let record = dose.activeRecord {
            show(.alreadyRecorded(nickname: snapshot.recorder(record).nickname))
        } else {
            show(sheet: .actions, doseId: doseId)
        }
    }

    private func start(_ work: @escaping @MainActor (TodayViewModel) async -> Void) {
        actionId += 1
        let id = actionId
        actionTasks[id] = Task { [weak self] in
            guard let self else { return }
            await work(self)
            actionTasks[id] = nil
        }
    }

    // MARK: - 불러오기

    /// 서버 값으로 다시 그린다. 실패하면 처음이면 오류 화면, 아니면 보던 목록을 둔다(AC-27).
    @discardableResult
    func load() async -> Bool {
        await loads.run { await self.load(isLatest: $0) }
    }

    private func load(isLatest: @MainActor () -> Bool) async -> Bool {
        let startOrder = saveOrder
        do {
            var loaded = try await repository.load(family: family, now: clock.now)
            guard isLatest() else { return false }
            // 불러오는 사이에 받은 기록 결과는 읽은 값보다 새것이다. 그 전의 결과는 읽은 값에 들어 있다(리뷰 #21).
            for entry in saved.values where entry.order > startOrder {
                loaded = loaded.replacing(entry.dose)
            }
            saved = saved.filter { $0.value.order > startOrder }
            snapshot = loaded
            phase = .loaded
            rebuild()
            openPendingPush()
            return true
        } catch {
            // 화면이 작업을 취소한 것은 실패가 아니다. 다음에 다시 불러온다
            guard isLatest(), !Task.isCancelled else { return false }
            if snapshot == nil {
                phase = .failed
            }
            // 만료가 아닌 실패면 누른 푸시를 버린다. 남기면 나중의 새로고침에서 메뉴가 갑자기 뜬다
            if error != .unauthorized {
                pendingPush = nil
            }
            return false
        }
    }

    /// 다음 경계 시각(복용의 경계, 밤 11시, 자정)마다 다시 불러온다(AC-22). 화면의 `.task`가 부르고, 사라지면 취소된다.
    func refreshAtBoundaries() async {
        while !Task.isCancelled {
            do {
                try await sleep(nextRefreshDelay())
            } catch {
                return
            }
            await load()
        }
    }

    /// 다음 경계 시각까지 남은 시간
    func nextRefreshDelay() -> Duration {
        let now = clock.now
        let scheduled = (snapshot?.doses ?? []) + (snapshot?.tomorrowDoses ?? [])
        let next = TimeRules.nextRefresh(scheduledAts: scheduled.map(\.scheduledAt), now: now)
        return .milliseconds(Int64((next.timeIntervalSince(now) * 1000).rounded(.up)))
    }

    // MARK: - 먹였어요

    /// 확인 없이 바로 기록한다(AC-11). 요청이 진행 중이거나 기록이 있거나 기록할 수 없는 때면 무시한다(AC-13).
    func give(_ doseId: String) {
        guard gives[doseId] == nil, !undoing.contains(doseId), let snapshot,
              let dose = current(doseId), dose.activeRecord == nil
        else { return }
        let now = clock.now
        guard !expiresNow(dose), TimeRules.canRecord(scheduledAt: dose.scheduledAt, now: now) else { return }
        let isLate = TimeRules.rowTiming(scheduledAt: dose.scheduledAt, now: now) == .miss
        let isToday = snapshot.doses.contains { $0.id == doseId }
        let isLast = isToday && snapshot.doses.allSatisfy { $0.id == doseId || current($0.id)?.activeRecord != nil }

        overrides[doseId] = dose.recorded(.given, by: snapshot.meId, at: now)
        showRecent(doseId, isLast: isLast)
        eventId += 1
        celebration = Celebration(id: eventId, doseId: doseId, kind: isLast ? .mascot : .paw)
        show(.given(message: givenMessage(dose, isLate: isLate, snapshot: snapshot), doseId: doseId))
        rebuild()

        gives[doseId] = Task { [weak self] in
            guard let self else { return }
            do {
                let saved = try await repository.give(doseId: doseId)
                apply(saved)
            } catch {
                overrides[doseId] = nil
                endRecent(doseId)
                await fail(error, dose: dose, retry: .give(doseId))
            }
            gives[doseId] = nil
        }
    }

    /// 토스트의 `되돌리기`: 확인 없이 내 기록을 취소한다(AC-14). 기록 요청이 진행 중이면 끝난 뒤에 한다.
    func undo(_ doseId: String) async {
        await gives[doseId]?.value
        guard !undoing.contains(doseId), let snapshot,
              let dose = current(doseId), let record = dose.activeRecord, record.memberId == snapshot.meId
        else { return }
        let now = clock.now
        guard !expiresNow(dose) else { return }
        undoing.insert(doseId)
        endRecent(doseId)
        overrides[doseId] = dose.canceled(at: now)
        show(.canceled)
        rebuild()
        do {
            let saved = try await repository.cancel(doseId: doseId)
            apply(saved)
        } catch {
            overrides[doseId] = nil
            rebuild()
            await fail(error, dose: dose, retry: .undo(doseId))
        }
        undoing.remove(doseId)
    }

    /// 기록 실패 토스트의 `다시 시도`(AC-15, AC-17)
    func retry(_ retry: Retry) async {
        switch retry {
        case let .give(doseId): give(doseId)
        case let .undo(doseId): await undo(doseId)
        case let .skip(doseId, reason): skip(doseId, reason: reason)
        }
    }

    // MARK: - 시트

    /// 줄의 버튼 밖을 누름. 기록이 있으면 기록 시트, 없으면 복용 시트다(AC-1, AC-10)
    func rowTapped(_ doseId: String) {
        guard let dose = current(doseId) else { return }
        show(sheet: dose.activeRecord == nil ? .actions : .record, doseId: doseId)
    }

    func giveFromSheet() {
        guard let doseId = sheet?.doseId else { return }
        closeSheet()
        give(doseId)
    }

    func openSkip() {
        guard let doseId = sheet?.doseId else { return }
        skipReason = ""
        show(sheet: .skip, doseId: doseId)
    }

    func closeSheet() {
        openSheet = nil
        sheet = nil
    }

    /// 보내는 값(앞뒤 공백을 뺀 값)을 서버처럼 코드 포인트로 센다(DOSE-15)
    var skipReasonCount: Int {
        skipReason.trimmingCharacters(in: .whitespacesAndNewlines).unicodeScalars.count
    }

    var canConfirmSkip: Bool {
        skipReasonCount <= Self.skipReasonLimit
    }

    func confirmSkip() {
        guard canConfirmSkip, let doseId = sheet?.doseId else { return }
        let reason = skipReason.trimmingCharacters(in: .whitespacesAndNewlines)
        closeSheet()
        skip(doseId, reason: reason.isEmpty ? nil : reason)
    }

    /// `기록 취소하기`. 시트를 닫고 확인을 받는다(AC-12~AC-14)
    func requestCancel() {
        guard let doseId = sheet?.doseId else { return }
        closeSheet()
        guard let snapshot, let dose = current(doseId), let record = dose.activeRecord, !expiresNow(dose),
              TimeRules.canCancel(
                  scheduledAt: dose.scheduledAt,
                  now: clock.now,
                  isRecorder: record.memberId == snapshot.meId
              )
        else { return }
        cancelTarget = dose
        show(dialog: .cancel(dose, record: record, snapshot: snapshot, now: clock.now))
    }

    func confirmCancel(_ doseId: String) {
        dialog = nil
        if let cancelTarget, cancelTarget.id == doseId, expiresNow(cancelTarget) {
            return
        }
        start { await $0.undo(doseId) }
    }

    func closeDialog() {
        dialog = nil
    }

    // MARK: - 건너뛰기

    /// 누른 즉시 건너뜀으로 보이고 요청을 보낸다(AC-8). 요청이 진행 중이거나 기록이 있으면 무시한다.
    func skip(_ doseId: String, reason: String?) {
        guard gives[doseId] == nil, !undoing.contains(doseId), let snapshot,
              let dose = current(doseId), dose.activeRecord == nil
        else { return }
        let now = clock.now
        guard !expiresNow(dose), TimeRules.canSkip(scheduledAt: dose.scheduledAt, now: now) else { return }

        overrides[doseId] = dose.recorded(.skipped, by: snapshot.meId, at: now, reason: reason)
        show(.skipped)
        rebuild()

        gives[doseId] = Task { [weak self] in
            guard let self else { return }
            do {
                let saved = try await repository.skip(doseId: doseId, reason: reason)
                apply(saved)
            } catch {
                overrides[doseId] = nil
                await fail(error, dose: dose, retry: .skip(doseId, reason: reason))
            }
            gives[doseId] = nil
        }
    }

    // MARK: - 잔소리

    /// 줄의 종 버튼과 복용 시트의 `잔소리하기`. 예정 시각 전이거나 처리한 복용이면 무시한다(NOTI-4)
    func openNudge(_ doseId: String) {
        guard let snapshot, let dose = current(doseId), dose.activeRecord == nil, !expiresNow(dose),
              TimeRules.canNudge(scheduledAt: dose.scheduledAt, now: clock.now)
        else { return }
        nudge = NudgeViewModel(
            dose: dose, snapshot: snapshot, familyId: family.id,
            repository: repository, clock: clock, sleep: sleep
        )
        show(sheet: .nudge, doseId: doseId)
    }

    func openNudgeFromSheet() {
        guard let doseId = sheet?.doseId else { return }
        openNudge(doseId)
    }

    /// 보내기(#29 AC-9~AC-14). 보내는 중이면 무시한다. `flies`면 종이비행기가 날아간 뒤 닫는다
    func confirmNudge(flies: Bool) {
        guard openSheet?.kind == .nudge, let nudge, nudge.canSend,
              let dose = current(nudge.doseId), !expiresNow(dose)
        else { return }
        let chosen = nudge.recipients.filter(\.isSelected)
        send(NudgeRequest(
            nudge: nudge, dose: dose, recipientIds: chosen.map(\.id), recipientNames: chosen.map(\.name),
            message: nudge.message, flies: flies
        ))
    }

    /// 저장 실패 다이얼로그의 `다시 시도`
    func retryNudge() {
        guard let request = failedNudge, !request.nudge.isSending else { return }
        failedNudge = nil
        let dose = current(request.dose.id) ?? request.dose
        guard !expiresNow(dose) else { return }
        send(request)
    }

    private func send(_ request: NudgeRequest) {
        let nudge = request.nudge
        nudge.isSending = true
        start { viewModel in
            do {
                try await viewModel.repository.nudge(
                    doseId: request.dose.id, recipientIds: request.recipientIds, message: request.message
                )
                nudge.isSent = true
                // M6: 비행기 출발. 시트가 바로 닫혀도 울리게 여기서 울린다
                Haptic.light.play()
                if request.flies {
                    // 취소되면 기다리지 않고 닫는다
                    try? await viewModel.sleep(.seconds(ComponentMotion.planeFlight))
                }
                viewModel.closeNudge(nudge)
                viewModel.show(.nudged(TodayText.nudgedToast(request.recipientNames)))
            } catch {
                await viewModel.fail(error, request: request)
            }
            nudge.isSending = false
        }
    }

    private func closeNudge(_ target: NudgeViewModel) {
        guard target === nudge, openSheet?.kind == .nudge else { return }
        closeSheet()
    }

    private func fail(_ error: any Error, request: NudgeRequest) async {
        let nudge = request.nudge
        let dose = request.dose
        switch AppError(error) {
        case let .cooldown(waits):
            nudge.reject(waits, chosen: request.recipientIds)
            // 보내는 중에 닫은 시트는 다시 열어 보내지 못했음을 알린다
            if openSheet == nil, nudge === self.nudge {
                show(sheet: .nudge, doseId: dose.id)
            }
        case .offline, .server:
            failedNudge = request
            show(dialog: .nudgeFailed)
        case let .conflict(conflict):
            // 그사이 기록했거나 마감이 지났다. 409의 기록을 먼저 쓰고, 없으면 다시 불러온 값을 본다(AC-12)
            closeNudge(nudge)
            if case .alreadyRecorded = conflict {
                explain(conflict, dose: dose)
                rebuild()
                await load()
                return
            }
            await load()
            let latest = current(dose.id)
            if let latest, let record = latest.activeRecord {
                explain(.alreadyRecorded(record), dose: latest)
                rebuild()
            } else {
                explain(.stale, dose: dose)
            }
        default:
            closeNudge(nudge)
            await load()
        }
    }

    // MARK: - 내부

    private func show(sheet kind: DoseSheetContent.Kind, doseId: String) {
        openSheet = (kind, doseId)
        rebuild()
    }

    /// 예정한 날의 밤 12시가 지났으면 안내하고 다시 불러온다(AC-20). 지났는지를 돌려준다.
    private func expiresNow(_ dose: Dose) -> Bool {
        guard TimeRules.deadline(of: dose.scheduledAt) <= clock.now else { return false }
        closeSheet()
        show(dialog: .timePassed)
        start { await $0.load() }
        return true
    }

    private func show(dialog kind: TodayDialog) {
        eventId += 1
        dialog = DialogRequest(id: eventId, kind: kind)
    }

    private func current(_ doseId: String) -> Dose? {
        overrides[doseId] ?? snapshot.flatMap { snapshot in
            (snapshot.doses + snapshot.tomorrowDoses).first { $0.id == doseId }
        }
    }

    private func apply(_ saved: Dose) {
        saveOrder += 1
        self.saved[saved.id] = (saved, saveOrder)
        snapshot = snapshot?.replacing(saved)
        overrides[saved.id] = nil
        rebuild()
    }

    /// 오프라인과 5xx는 기록 실패 토스트다. 409는 다이얼로그로 알리고, 그 밖의 거절과 함께 다시 불러온다
    /// (#21 AC-15~AC-17, #22 AC-17~AC-21).
    private func fail(_ error: any Error, dose: Dose, retry: Retry) async {
        switch AppError(error) {
        case .offline, .server:
            show(.failed(retry))
            rebuild()
        case let .conflict(conflict):
            show(.dismiss)
            explain(conflict, dose: dose)
            rebuild()
            await load()
        case .notFound:
            show(.deleted)
            rebuild()
            await load()
        default:
            show(.dismiss)
            rebuild()
            await load()
        }
    }

    /// `dose`는 요청 전의 값이다. 그사이 날짜가 바뀌어 목록에서 빠져도 안내한다.
    private func explain(_ conflict: ApiConflict, dose: Dose) {
        guard let snapshot else { return }
        closeSheet()
        switch conflict {
        case let .alreadyRecorded(record):
            // 다시 불러오기가 실패해도 줄은 서버의 기록이다(AC-17).
            apply(dose.applying(record))
            // 앞 요청의 응답만 잃은 내 기록이면 알릴 것이 없다.
            guard record.memberId != snapshot.meId else { return }
            show(dialog: .alreadyRecorded(record, dose: dose, snapshot: snapshot))
        case .stale:
            show(dialog: TimeRules.deadline(of: dose.scheduledAt) <= clock.now ? .timePassed : .stale)
        }
    }

    /// 먹였어요 뒤: cheer와 그 묶음을 펼친 채로 둔다. 마지막 약이면 마스코트(M3c) 동안 다 챙김(M7)을 미룬다.
    private func showRecent(_ doseId: String, isLast: Bool) {
        recentTask?.cancel()
        display = TodayContent.Display(cheer: true, heldDoseIds: [doseId], holdsAllDone: isLast)
        let wait: Duration = isLast ? .seconds(ComponentMotion.donePop) : .seconds(Motion.undoWindow)
        let sleep = sleep
        recentTask = Task { [weak self] in
            do {
                try await sleep(wait)
            } catch {
                return
            }
            self?.endRecent(doseId)
        }
    }

    private func endRecent(_ doseId: String) {
        guard display.heldDoseIds.contains(doseId) else { return }
        recentTask?.cancel()
        recentTask = nil
        display = TodayContent.Display()
        rebuild()
    }

    private func show(_ toast: Toast) {
        eventId += 1
        self.toast = ToastRequest(id: eventId, toast: toast)
    }

    private func givenMessage(_ dose: Dose, isLate: Bool, snapshot: TodaySnapshot) -> String {
        if isLate {
            return TodayText.lateToast(time: KoreanTime.time(dose.scheduledAt))
        }
        let pet = snapshot.pets.first { $0.id == dose.petId }?.name ?? ""
        let medication = snapshot.medications.first { $0.id == dose.medicationId }?.name ?? ""
        return TodayText.givenToast(pet: pet, medication: medication)
    }

    private func rebuild() {
        guard var shown = snapshot else { return }
        for dose in overrides.values {
            shown = shown.replacing(dose)
        }
        content = TodayContent(snapshot: shown, now: clock.now, display: display)
        sheet = openSheet.flatMap {
            DoseSheetContent(kind: $0.kind, doseId: $0.doseId, snapshot: shown, now: clock.now)
        }
        if sheet == nil {
            openSheet = nil
        }
    }
}

/// 보낸 잔소리 하나. 다시 시도가 같은 값을 보낸다
private struct NudgeRequest {
    let nudge: NudgeViewModel
    let dose: Dose
    let recipientIds: [String]
    let recipientNames: [String]
    let message: String
    let flies: Bool
}

private extension Dose {
    /// 누른 즉시 보일 먹임이나 건너뜀. 서버 값이 오면 바뀐다.
    func recorded(_ kind: DoseRecordKind, by memberId: String, at now: Date, reason: String? = nil) -> Dose {
        let record = DoseRecord(
            kind: kind, memberId: memberId, recordedAt: now, givenAt: nil, skipReason: reason, canceledAt: nil
        )
        return Dose(
            id: id, prescriptionId: prescriptionId, petId: petId, medicationId: medicationId,
            scheduledAt: scheduledAt, amount: amount, status: kind == .given ? .given : .skipped,
            recordedBy: memberId, recordedAt: now, givenAt: nil, skipReason: reason,
            history: history + [record]
        )
    }

    /// 서버가 알려 준 다른 기록을 담은 값(409 이미 기록됨)
    func applying(_ record: DoseRecord) -> Dose {
        Dose(
            id: id, prescriptionId: prescriptionId, petId: petId, medicationId: medicationId,
            scheduledAt: scheduledAt, amount: amount, status: record.kind == .given ? .given : .skipped,
            recordedBy: record.memberId, recordedAt: record.recordedAt, givenAt: record.givenAt,
            skipReason: record.skipReason, history: history + [record]
        )
    }

    /// 누른 즉시 보일 취소. 상태는 취소한 시각으로 정한다(DOSE-8).
    func canceled(at now: Date) -> Dose {
        let history = history.map { record in
            guard record.canceledAt == nil else { return record }
            return DoseRecord(
                kind: record.kind, memberId: record.memberId, recordedAt: record.recordedAt,
                givenAt: record.givenAt, skipReason: record.skipReason, canceledAt: now
            )
        }
        return Dose(
            id: id, prescriptionId: prescriptionId, petId: petId, medicationId: medicationId,
            scheduledAt: scheduledAt, amount: amount,
            status: TimeRules.statusAfterCancel(scheduledAt: scheduledAt, canceledAt: now),
            recordedBy: nil, recordedAt: nil, givenAt: nil, skipReason: nil, history: history
        )
    }
}
