import Foundation
import YakCore
import YakDesign

/// 복용 시트(R0), 건너뛰기 시트(R2), 기록 시트(#22), 잔소리 시트(#29)에 그릴 값. 시간 판정은 `TimeRules`가 한다.
struct DoseSheetContent: Equatable {
    /// 어느 시트를 열었는지
    enum Kind: Equatable {
        case actions, skip, record, nudge
    }

    enum Body: Equatable {
        case actions(Actions)
        /// `콩이 심장약 0.5정 · 오후 8:00`
        case skip(summary: String)
        case record(Record)
        /// `콩이 심장약 0.5정 · 오후 8:00`
        case nudge(summary: String)
    }

    enum Give: Equatable {
        case available
        /// `오후 9:00부터 기록할 수 있어요`
        case from(String)
        case none
    }

    struct Actions: Equatable {
        let give: Give
        let canSkip: Bool
        let canNudge: Bool
    }

    struct Record: Equatable {
        let isSkip: Bool
        let recorderIcon: MemberIcon?
        let recorderName: String
        let timeText: String
        /// `태풍 (나) · 오후 8:10`
        let recorderLine: String
        let reason: String?
        let canCancel: Bool
        /// 남의 기록이면 누가 취소할 수 있는지(DOSE-7)
        let othersNote: String?
    }

    let doseId: String
    let petIcon: PetIcon
    let title: String
    let subtitle: String
    let isMissed: Bool
    let body: Body

    /// 그 복용이 없거나 시트의 종류가 지금 기록 여부와 맞지 않으면 nil이다. 뷰모델이 시트를 닫는다.
    init?(kind: Kind, doseId: String, snapshot: TodaySnapshot, now: Date) {
        guard let dose = (snapshot.doses + snapshot.tomorrowDoses).first(where: { $0.id == doseId }) else {
            return nil
        }
        let record = dose.activeRecord
        guard (record != nil) == (kind == .record) else { return nil }
        let pet = snapshot.pets.first { $0.id == dose.petId }
        let time = KoreanTime.time(dose.scheduledAt)
        self.doseId = doseId
        petIcon = pet.flatMap { PetIcon(rawValue: $0.icon) } ?? .dog1
        title = snapshot.doseTitle(dose)
        let timing = TimeRules.rowTiming(scheduledAt: dose.scheduledAt, now: now)
        isMissed = record == nil && timing == .miss
        let plain = TodayText.sheetSubtitle(pet: pet?.name ?? "", time: time)
        subtitle = isMissed ? TodayText.sheetMissed(plain) : plain

        switch kind {
        case .actions:
            let give: Give = if TimeRules.canRecord(scheduledAt: dose.scheduledAt, now: now) {
                .available
            } else if timing == .wait {
                .from(TodayText.sheetWait(KoreanTime.time(TimeRules.recordableFrom(dose.scheduledAt))))
            } else {
                .none
            }
            body = .actions(Actions(
                give: give,
                canSkip: TimeRules.canSkip(scheduledAt: dose.scheduledAt, now: now),
                canNudge: TimeRules.canNudge(scheduledAt: dose.scheduledAt, now: now)
            ))
        case .nudge:
            guard TimeRules.canNudge(scheduledAt: dose.scheduledAt, now: now) else { return nil }
            body = .nudge(summary: TodayText.skipSummary(name: snapshot.petDoseName(dose), time: time))
        case .skip:
            body = .skip(summary: TodayText.skipSummary(name: snapshot.petDoseName(dose), time: time))
        case .record:
            guard let record else { return nil }
            let recorder = snapshot.recorder(record)
            let isMine = record.memberId == snapshot.meId
            let recordTime = KoreanTime.time(record.givenAt ?? record.recordedAt)
            body = .record(Record(
                isSkip: record.kind == .skipped,
                recorderIcon: recorder.icon,
                recorderName: recorder.name,
                timeText: recordTime,
                recorderLine: TodayText.sheetSubtitle(pet: recorder.name, time: recordTime),
                reason: record.skipReason,
                canCancel: TimeRules.canCancel(scheduledAt: dose.scheduledAt, now: now, isRecorder: isMine),
                othersNote: isMine ? nil : TodayText.recordOthers(recorder.nickname)
            ))
        }
    }
}

extension TodaySnapshot {
    /// `심장약 0.5정`
    func doseTitle(_ dose: Dose) -> String {
        medications.first { $0.id == dose.medicationId }.map {
            TodayText.doseTitle(medication: $0.name, amount: dose.amount, unit: $0.unit)
        } ?? ""
    }

    /// `콩이 심장약 0.5정`
    func petDoseName(_ dose: Dose) -> String {
        "\(pets.first { $0.id == dose.petId }?.name ?? "") \(doseTitle(dose))"
    }

    /// 기록한 사람. 가족에 없거나 닉네임을 지운 회원은 탈퇴한 회원이다(MEM-15).
    /// `name`은 나면 ` (나)`를 붙이고, `nickname`은 붙이지 않는다.
    func recorder(_ record: DoseRecord) -> (icon: MemberIcon?, name: String, nickname: String) {
        let member = members.first { $0.id == record.memberId }
        guard let nickname = member?.nickname else {
            return (nil, TodayText.withdrawnMember, TodayText.withdrawnMember)
        }
        return (
            member?.icon.flatMap(MemberIcon.init(rawValue:)),
            TodayText.memberName(nickname, isMe: record.memberId == meId),
            nickname
        )
    }
}
