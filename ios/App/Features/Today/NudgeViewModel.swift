import Foundation
import Observation
import os
import YakCore
import YakDesign

/// 잔소리 시트(C2)의 상태(#29). 받는 사람의 선택, 대기 시간, 고른 문구를 가진다.
/// 보내기와 그 결과는 `TodayViewModel`이 맡는다.
@MainActor
@Observable
final class NudgeViewModel {
    struct Recipient: Identifiable, Equatable {
        let id: String
        let name: String
        let icon: MemberIcon?
        let isSelected: Bool
        /// 대기 중이면 남은 분(NOTI-16)
        let waitMinutes: Int?
    }

    private struct Member: Equatable {
        let id: String
        let name: String
        let icon: MemberIcon?
    }

    let doseId: String
    /// 준비된 문구(NOTI-17)
    let messages: [String]
    private(set) var selectedMessage = 0
    var isSending = false
    /// 서버가 받았다. 햅틱과 종이비행기(M6)를 시작한다
    var isSent = false
    /// 대기 시간이 새로 생길 때마다 커진다. 화면이 카운트다운을 다시 시작한다
    private(set) var waitVersion = 0

    private let members: [Member]
    private var deselected: Set<String> = []
    private var waitsUntil: [String: Date] = [:]
    private var now: Date
    /// 429로 거절된 사람과, 그때 고른 사람이 모두 대기 중이었는지
    private var rejected: (ids: [String], allChosen: Bool)?

    @ObservationIgnored private let familyId: String
    @ObservationIgnored private let repository: TodayRepository
    @ObservationIgnored private let clock: AppClock
    @ObservationIgnored private let sleep: @Sendable (Duration) async throws -> Void

    init(
        dose: Dose,
        snapshot: TodaySnapshot,
        familyId: String,
        repository: TodayRepository,
        clock: AppClock,
        sleep: @escaping @Sendable (Duration) async throws -> Void
    ) {
        doseId = dose.id
        self.familyId = familyId
        self.repository = repository
        self.clock = clock
        self.sleep = sleep
        now = clock.now
        members = snapshot.members.compactMap { member in
            guard member.id != snapshot.meId, let nickname = member.nickname else { return nil }
            return Member(id: member.id, name: nickname, icon: member.icon.flatMap(MemberIcon.init(rawValue:)))
        }
        let pet = snapshot.pets.first { $0.id == dose.petId }?.name ?? ""
        messages = [TodayText.nudgeMessageTime, TodayText.nudgeMessagePet(pet), TodayText.nudgeMessageRecord]
    }

    var message: String {
        messages[selectedMessage]
    }

    var recipients: [Recipient] {
        members.map { member in
            let wait = waitMinutes(member.id)
            return Recipient(
                id: member.id,
                name: member.name,
                icon: member.icon,
                isSelected: wait == nil && !deselected.contains(member.id),
                waitMinutes: wait
            )
        }
    }

    var selectedIds: [String] {
        recipients.filter(\.isSelected).map(\.id)
    }

    var sendCount: Int {
        selectedIds.count
    }

    var canSend: Bool {
        !isSending && !selectedIds.isEmpty
    }

    /// 다른 구성원이 모두 대기 중이거나, 보내기가 429로 거절되었을 때의 안내
    var banner: String? {
        let waiting = recipients.filter { $0.waitMinutes != nil }
        let allWaiting = !waiting.isEmpty && waiting.count == members.count
        let shown = allWaiting ? waiting : waiting.filter { rejected?.ids.contains($0.id) == true }
        guard !shown.isEmpty else { return nil }
        let sentences = shown.map { TodayText.nudgeBannerWait($0.name, minutes: $0.waitMinutes ?? 0) }
        let lead = allWaiting || rejected?.allChosen == true ? [TodayText.nudgeBannerAll] : []
        return (lead + sentences).joined(separator: " ")
    }

    func toggle(_ memberId: String) {
        guard waitMinutes(memberId) == nil else { return }
        if deselected.remove(memberId) == nil {
            deselected.insert(memberId)
        }
    }

    func select(message index: Int) {
        guard messages.indices.contains(index) else { return }
        selectedMessage = index
    }

    /// 대기 시간을 읽는다. 읽지 못하면 대기 줄 없이 두고, 보낼 때 서버가 거절한다
    func load() async {
        do {
            try await apply(repository.nudgeWaits(familyId: familyId))
        } catch {
            Logger(subsystem: "Yakmeogeotgae", category: "nudge")
                .error("nudge waits failed: \(String(describing: error), privacy: .public)")
        }
    }

    /// 429 응답(NOTI-16). 대기 중인 사람의 선택을 푼다
    func reject(_ waits: [NudgeWait], chosen: [String]) {
        let ids = waits.map(\.memberId)
        rejected = (ids, chosen.allSatisfy(ids.contains))
        apply(waits)
    }

    func tick() {
        now = clock.now
    }

    /// 남은 분이 바뀌는 때마다 다시 그린다. 대기가 모두 끝나거나 화면이 작업을 취소하면 끝난다
    func countDown() async {
        while !Task.isCancelled {
            tick()
            let remaining = waitsUntil.values.map { $0.timeIntervalSince(now) }.filter { $0 > 0 }
            guard let next = remaining.map({ $0.truncatingRemainder(dividingBy: 60) }).map({ $0 > 0 ? $0 : 60 }).min()
            else { return }
            do {
                try await sleep(.milliseconds(Int64((next * 1000).rounded(.up))))
            } catch {
                return
            }
        }
    }

    private func apply(_ waits: [NudgeWait]) {
        now = clock.now
        for wait in waits {
            waitsUntil[wait.memberId] = now.addingTimeInterval(TimeInterval(wait.remainingSeconds))
            deselected.insert(wait.memberId)
        }
        waitVersion += 1
    }

    private func waitMinutes(_ memberId: String) -> Int? {
        guard let until = waitsUntil[memberId] else { return nil }
        let seconds = until.timeIntervalSince(now)
        return seconds > 0 ? Int((seconds / 60).rounded(.up)) : nil
    }
}
