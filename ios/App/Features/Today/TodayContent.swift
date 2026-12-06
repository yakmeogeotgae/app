import Foundation
import YakCore
import YakDesign

/// 오늘 화면에 그릴 값. 서버 값(`TodaySnapshot`)과 지금 시각, 잠깐의 표시 상태로 만드는 순수 값이다(#21 AC-1~AC-10, AC-24~AC-26).
/// 시간 판정은 `TimeRules`, 글자는 `TodayText`가 한다.
struct TodayContent: Equatable {
    struct Header: Equatable {
        let dateText: String
        let countText: String
        let statusText: String
        let progress: Double
        let mood: MascotMood
        let done: Int
        let total: Int
    }

    /// 예정 시각이 같은 복용의 묶음
    struct Group: Identifiable, Equatable {
        let id: Date
        let title: String
        /// 놓친 줄이 있으면 `밤 12시까지 늦게 기록할 수 있어요`
        let missedNote: String?
        let rows: [DoseRowItem]
    }

    /// 다 챙긴 묶음을 모은 접힌 줄
    struct Fold: Equatable {
        let title: String
        let detail: String
        let groups: [Group]
    }

    /// 밤 11시 뒤의 내일 새벽 구역
    struct Dawn: Equatable {
        let dateText: String
        let rows: [DoseRowItem]
    }

    /// 다 챙긴 날의 끝 안내
    struct Finished: Equatable {
        let title: String
        let detail: String?
    }

    /// 잠깐의 표시 상태. 뷰모델이 먹였어요 뒤에 정한다.
    struct Display: Equatable {
        /// 먹였어요를 누른 뒤 5초 동안 cheer(14-components 3절)
        var cheer = false
        /// 이 복용이 든 묶음은 다 챙겼어도 접지 않는다(H2-DoseDone, 되돌리기 시간과 완료 효과 동안)
        var heldDoseIds: Set<String> = []
        /// 마지막 약의 마스코트(M3c)가 끝날 때까지 다 챙김(M7)을 미룬다
        var holdsAllDone = false
    }

    let header: Header
    let missedBanner: String?
    let fold: Fold?
    let groups: [Group]
    let dawn: Dawn?
    let finished: Finished?
    let isEmpty: Bool

    var isAllDone: Bool {
        header.done == header.total
    }

    init(snapshot: TodaySnapshot, now: Date, display: Display = Display()) {
        let builder = RowBuilder(snapshot: snapshot, now: now)
        let doses = snapshot.doses.sorted { $0.scheduledAt < $1.scheduledAt }
        let done = doses.count { $0.activeRecord != nil }
        let total = doses.count
        let showsAllDone = done == total && !display.holdsAllDone

        // 시각 묶음: 다 챙긴 묶음은 접힌 줄로 모은다(11-ux A-1).
        let grouped = Dictionary(grouping: doses, by: \.scheduledAt).sorted { $0.key < $1.key }
        var folded: [Group] = []
        var open: [Group] = []
        var missedTimes: [String] = []
        var missedCount = 0
        for (scheduledAt, members) in grouped {
            let rows = members.map(builder.row)
            let timeText = KoreanTime.time(scheduledAt)
            let missed = rows.count { $0.state == .miss }
            if missed > 0 {
                missedTimes.append(timeText)
                missedCount += missed
            }
            // 기록하지 않은 복용이 예정 시각과 놓침 사이면 `지금`(App-2-Home). 다 챙긴 묶음은 아니다(H2-DoseDone).
            let isNow = TimeRules.rowTiming(scheduledAt: scheduledAt, now: now) == .due
                && members.contains { $0.activeRecord == nil }
            let group = Group(
                id: scheduledAt,
                title: isNow ? TodayText.timeNow(timeText) : timeText,
                missedNote: missed > 0 ? TodayText.missedNote : nil,
                rows: rows
            )
            let handled = members.allSatisfy { $0.activeRecord != nil }
            let held = members.contains { display.heldDoseIds.contains($0.id) }
            if handled, !held {
                folded.append(group)
            } else {
                open.append(group)
            }
        }

        let dawnDoses = snapshot.tomorrowDoses
            .filter { TimeRules.isTomorrowDawn(scheduledAt: $0.scheduledAt, now: now) }
            .sorted { $0.scheduledAt < $1.scheduledAt }
        dawn = dawnDoses.isEmpty ? nil : Dawn(
            dateText: KoreanTime.date(snapshot.day.adding(days: 1)),
            rows: dawnDoses.map(builder.row)
        )

        let dateText = KoreanTime.date(snapshot.day)
        let mood: MascotMood = if showsAllDone {
            .sleep
        } else if display.cheer || display.holdsAllDone {
            .cheer
        } else if missedCount > 0 {
            .sad
        } else {
            .happy
        }
        header = Header(
            dateText: dawn == nil ? dateText : TodayText.dateWithTime(dateText, KoreanTime.time(now)),
            countText: TodayText.count(done: done, total: total),
            statusText: showsAllDone ? TodayText.status(done: total, total: total)
                : display.holdsAllDone ? TodayText.statusSome : TodayText.status(done: done, total: total),
            progress: total == 0 ? 1 : Double(done) / Double(total),
            mood: mood,
            done: done,
            total: total
        )
        missedBanner = missedCount > 0 ? TodayText.missedBanner(times: missedTimes, count: missedCount) : nil
        fold = folded.isEmpty ? nil : Fold(
            title: TodayText.foldTitle(folded.reduce(0) { $0 + $1.rows.count }),
            detail: TodayText.foldDetail(folded.map { KoreanTime.time($0.id) }),
            groups: folded
        )
        groups = open
        isEmpty = total == 0
        finished = total > 0 && showsAllDone && dawn == nil ? Finished(
            title: TodayText.finishedTitle,
            detail: snapshot.tomorrowDoses.map(\.scheduledAt).min().map { TodayText.finishedNext(KoreanTime.time($0)) }
        ) : nil
    }
}

/// 복용 하나를 줄의 값으로 바꾼다(14-components 2절).
private struct RowBuilder {
    let snapshot: TodaySnapshot
    let now: Date

    func row(_ dose: Dose) -> DoseRowItem {
        let pet = snapshot.pets.first { $0.id == dose.petId }
        let medication = snapshot.medications.first { $0.id == dose.medicationId }
        return DoseRowItem(
            id: dose.id,
            petIcon: pet.flatMap { PetIcon(rawValue: $0.icon) } ?? .dog1,
            petName: pet?.name ?? "",
            medicineName: medication.map {
                TodayText.doseTitle(medication: $0.name, amount: dose.amount, unit: $0.unit)
            } ?? "",
            timeText: KoreanTime.time(dose.scheduledAt),
            state: state(dose)
        )
    }

    private func state(_ dose: Dose) -> DoseRowState {
        if let record = dose.activeRecord {
            switch record.kind {
            case .skipped:
                return .skip(reason: record.skipReason)
            case .given:
                // 가족에 없거나 닉네임을 지운 회원은 탈퇴한 회원이다(MEM-15).
                let member = snapshot.members.first { $0.id == record.memberId }
                let nickname = member?.nickname
                return .done(
                    memberIcon: nickname == nil ? nil : member?.icon.flatMap(MemberIcon.init(rawValue:)),
                    memberName: nickname.map { TodayText.memberName($0, isMe: record.memberId == snapshot.meId) }
                        ?? TodayText.withdrawnMember,
                    timeText: KoreanTime.time(record.givenAt ?? record.recordedAt)
                )
            }
        }
        switch TimeRules.rowTiming(scheduledAt: dose.scheduledAt, now: now) {
        case .wait: return .wait(availableFromText: KoreanTime.time(TimeRules.recordableFrom(dose.scheduledAt)))
        case .ready: return .ready
        case .due: return .due
        case .miss: return .miss
        case .closed: return .closed
        }
    }
}
