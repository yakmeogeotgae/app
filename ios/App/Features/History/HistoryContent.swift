import Foundation
import YakCore
import YakDesign

/// 기록 화면에 그릴 값(#31). 읽은 값이 지금 고른 것과 다르면 nil을 받아 그 부분을 비워 둔다.
struct HistoryContent: Equatable {
    struct Chip: Identifiable, Equatable {
        /// nil이면 `전체`
        let petId: String?
        let name: String
        let icon: PetIcon?
        let isSelected: Bool

        var id: String {
            petId ?? "all"
        }
    }

    struct Day: Identifiable, Equatable {
        let date: LocalDate
        let mark: DoseMark?
        let isSelected: Bool
        let isFuture: Bool
        let accessibilityText: String

        var id: LocalDate {
            date
        }
    }

    /// 반려동물 하나를 골랐을 때의 카드
    struct Summary: Equatable {
        let icon: PetIcon
        let title: String
        let detail: String
    }

    struct DayList: Equatable {
        let title: String
        let rows: [DoseRowItem]
    }

    let chips: [Chip]
    let monthTitle: String
    let leadingBlanks: Int
    let days: [Day]
    let summary: Summary?
    let list: DayList?

    struct Selection: Equatable {
        let month: YearMonth
        let date: LocalDate?
        let petId: String?
    }

    /// - Parameters:
    ///   - pets: 가족의 반려동물. 별로 보낸 반려동물은 뺀다(PET-10)
    ///   - marks: 고른 달과 반려동물의 표시. 아직 읽지 못했으면 nil
    ///   - snapshot: 고른 날의 값. 아직 읽지 못했으면 nil
    init(selection: Selection, pets: [Pet], marks: [DoseDayMark]?, snapshot: TodaySnapshot?, now: Date) {
        let active = pets.filter { $0.starredAt == nil }
        let today = LocalDate(now)
        chips = [Chip(petId: nil, name: HistoryText.all, icon: nil, isSelected: selection.petId == nil)]
            + active.map {
                Chip(
                    petId: $0.id,
                    name: $0.name,
                    icon: PetIcon(rawValue: $0.icon) ?? .dog1,
                    isSelected: selection.petId == $0.id
                )
            }
        monthTitle = HistoryText.month(selection.month)
        leadingBlanks = selection.month.leadingBlanks
        let markByDate = Dictionary((marks ?? []).map { ($0.date, $0.mark) }, uniquingKeysWith: { first, _ in first })
        days = selection.month.days.map { date in
            let mark = markByDate[date]
            return Day(
                date: date,
                mark: mark,
                isSelected: date == selection.date,
                isFuture: date > today,
                accessibilityText: HistoryText.dayLabel(date, mark: mark)
            )
        }
        summary = active.first { $0.id == selection.petId }.map { pet in
            Summary(
                icon: PetIcon(rawValue: pet.icon) ?? .dog1,
                title: HistoryText.summaryTitle(pet: pet.name, month: selection.month.month),
                detail: marks.map { marks in
                    HistoryText.summaryDetail(
                        missed: marks.count { $0.mark == .missed },
                        completed: marks.count { $0.mark == .completed }
                    )
                } ?? ""
            )
        }
        list = if let date = selection.date, let snapshot, snapshot.day == date {
            DayList(title: KoreanTime.date(date), rows: Self.rows(snapshot, petId: selection.petId, now: now))
        } else {
            nil
        }
    }

    private static func rows(_ snapshot: TodaySnapshot, petId: String?, now: Date) -> [DoseRowItem] {
        let pets = Dictionary(
            snapshot.pets.filter { $0.starredAt == nil }.map { ($0.id, $0) },
            uniquingKeysWith: { first, _ in first }
        )
        return snapshot.doses
            .filter { pets[$0.petId] != nil && (petId == nil || $0.petId == petId) }
            .sorted { $0.scheduledAt < $1.scheduledAt }
            .map { dose in
                let pet = pets[dose.petId]
                return DoseRowItem(
                    id: dose.id,
                    petIcon: pet.flatMap { PetIcon(rawValue: $0.icon) } ?? .dog1,
                    petName: pet?.name ?? "",
                    medicineName: snapshot.doseTitle(dose),
                    timeText: KoreanTime.time(dose.scheduledAt),
                    state: state(dose, snapshot: snapshot, now: now)
                )
            }
    }

    private static func state(_ dose: Dose, snapshot: TodaySnapshot, now: Date) -> DoseRowState {
        guard let record = dose.activeRecord else {
            switch TimeRules.rowTiming(scheduledAt: dose.scheduledAt, now: now) {
            case .miss, .closed: return .closed
            case .wait, .ready, .due: return .upcoming
            }
        }
        let recorder = snapshot.recorder(record)
        switch record.kind {
        case .skipped:
            return .skip(
                memberIcon: recorder.icon,
                memberName: recorder.name,
                timeText: KoreanTime.time(record.recordedAt),
                reason: record.skipReason
            )
        case .given:
            let time = KoreanTime.time(record.givenAt ?? record.recordedAt)
            let isLate = TimeRules.rowTiming(scheduledAt: dose.scheduledAt, now: record.recordedAt) == .miss
            return .done(
                memberIcon: recorder.icon,
                memberName: recorder.name,
                timeText: isLate ? HistoryText.late(time) : time
            )
        }
    }
}
