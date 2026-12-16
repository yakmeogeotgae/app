import Foundation

/// 목 API의 시드: 시안의 가족 콩이네(App-2-Home, D1-MedList)와 가족 바꾸기(B7)의 자취방, 참여해 볼 본가.
/// 날짜는 목 시계의 오늘에 맞춘다.
public enum MockData {
    public enum ID {
        public static let family = "family-kongine"
        /// 태풍과 엄마. 가족장 엄마(B7-FamilySwitch)
        public static let studio = "family-studio"
        /// 아빠 혼자. 태풍이 참여해 볼 가족
        public static let parents = "family-parents"

        public static let taepung = "member-taepung"
        public static let sister = "member-sister"
        public static let mom = "member-mom"
        public static let dad = "member-dad"
        /// 콩이네에서 내보내진 회원(G8-Blocked)
        public static let minsu = "member-minsu"
        /// 목에서 가입으로 생기는 회원
        public static let newMember = "m-new"
        /// 지난 기록에만 남은 탈퇴한 회원(MEM-15)
        public static let withdrawn = "member-withdrawn"
        /// 별로 보낸 초코에게 남은 지난 복용
        public static let doseChocoLeft = "dose-choco-left"

        public static let kongi = "pet-kongi"
        public static let bori = "pet-bori"
        public static let choco = "pet-choco"
        public static let nabi = "pet-nabi"

        public static let heart = "med-heart"
        public static let joint = "med-joint"
        public static let kidney = "med-kidney"
        public static let eyeDrop = "med-eye-drop"
        public static let earDrop = "med-ear-drop"
        public static let apoquel = "med-apoquel"
        /// 내일 새벽 시나리오(H5-LateNight)에만 있다
        public static let thyroid = "med-thyroid"

        public static let rxHeartEnded = "rx-heart-ended"
        public static let rxHeart = "rx-heart-kongi"
        public static let rxJoint = "rx-joint-kongi"
        public static let rxKidney = "rx-kidney-kongi"
        public static let rxEyeDrop = "rx-eye-drop-bori"
        public static let rxEarDrop = "rx-ear-drop-bori"
        /// 내일 새벽 시나리오에만 있다. 내일부터 오전 0:30
        public static let rxThyroid = "rx-thyroid-bori"

        /// 오늘 복용
        public static let doseHeartAM = "dose-heart-0800"
        public static let doseEyeDrop = "dose-eye-drop-0800"
        public static let doseJoint = "dose-joint-1300"
        public static let doseEarDrop = "dose-ear-drop-1900"
        public static let doseHeartPM = "dose-heart-2000"
        public static let doseKidney = "dose-kidney-2200"
        /// 내일 새벽 시나리오의 내일 오전 0:30 복용
        public static let doseThyroid = "dose-thyroid-d1-0030"

        /// 내일 복용. 매일 처방만 있고 귀약(2일마다)은 없다
        public static func tomorrow(_ todayId: String) -> String {
            "\(todayId)-d1"
        }
    }

    /// 시안을 찍은 시각: 2026-12-04 오후 8:10 (서울)
    public static let designTime: Date = LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(hour: 20, minute: 10))

    /// 초대 코드. 콩이네는 쓸 수 있고, 자취방은 만료됐고, 본가는 쓸 수 있다(FAM-5)
    public enum Code {
        public static let kongine = "K7Q2MX"
        public static let studioExpired = "OLD123"
        public static let parents = "KG4A2P"
    }

    struct Seed {
        var members: [Member]
        /// 첫 가족이 콩이네다. 약, 처방, 복용은 콩이네에만 있다
        var families: [Family]
        var pets: [Pet]
        var medications: [Medication]
        var prescriptions: [Prescription]
        var doses: [Dose]
        /// 가족 ID별 초대 코드
        var invites: [String: Invite]
        /// 가족 ID별, 회원 ID별 참여 시각
        var joinedAt: [String: [String: Date]]
        /// 가족 ID별 차단된 회원. 내보낸 순서다(FAM-14)
        var bans: [String: [Ban]]
    }

    struct Ban: Equatable {
        let memberId: String
        let bannedAt: Date
    }

    /// 지난 3일의 복용(App-4-History, App-4-HistoryPet). 그저께의 신장 영양제만 놓쳤다.
    private static func pastDoses(today: LocalDate, prescriptions: [Prescription]) -> [Dose] {
        struct Plan {
            let id: String
            let prescription: Int
            let hour: Int
            var member: String? = ID.mom
            var minute = 5
            var recordHour: Int?
            var reason: String?
        }
        let heartAM = Plan(id: ID.doseHeartAM, prescription: 0, hour: 8, member: ID.taepung, minute: 6)
        let eyeDrop = Plan(id: ID.doseEyeDrop, prescription: 3, hour: 8, minute: 15)
        let joint = Plan(id: ID.doseJoint, prescription: 1, hour: 13, member: ID.sister)
        let earDrop = Plan(id: ID.doseEarDrop, prescription: 4, hour: 19, member: ID.sister)
        let heartPM = Plan(id: ID.doseHeartPM, prescription: 0, hour: 20, member: ID.sister)
        let kidney = Plan(id: ID.doseKidney, prescription: 2, hour: 22, member: ID.dad)
        var missedKidney = kidney
        missedKidney.member = nil
        var skippedJoint = joint
        skippedJoint.member = ID.dad
        skippedJoint.reason = "병원에서 쉬래요"
        var lateHeart = heartPM
        lateHeart.recordHour = 21
        lateHeart.minute = 20
        var withdrawnKidney = kidney
        withdrawnKidney.member = ID.withdrawn
        withdrawnKidney.minute = 2
        let days: [(Int, [Plan])] = [
            (3, [heartAM, eyeDrop, joint, heartPM, kidney]),
            (2, [heartAM, eyeDrop, joint, earDrop, heartPM, missedKidney]),
            (1, [heartAM, eyeDrop, skippedJoint, lateHeart, withdrawnKidney]),
        ]
        let past = days.flatMap { ago, plans in
            let day = today.adding(days: -ago)
            return plans.map { plan in
                let rx = prescriptions[plan.prescription]
                let record = plan.member.map { member in
                    DoseRecord(
                        kind: plan.reason == nil ? .given : .skipped,
                        memberId: member,
                        recordedAt: day.at(LocalTime(hour: plan.recordHour ?? plan.hour, minute: plan.minute)),
                        givenAt: nil,
                        skipReason: plan.reason,
                        canceledAt: nil
                    )
                }
                return Dose(
                    id: "\(plan.id)-p\(ago)",
                    // 신장 영양제는 지금 처방에 기록이 없어 삭제할 수 있어야 한다(RX-20). 지난 기록은 다른 처방의 것이다.
                    prescriptionId: rx.id == ID.rxKidney ? "rx-kidney-past" : rx.id, petId: rx.petId,
                    medicationId: rx.medicationId, scheduledAt: day.at(LocalTime(hour: plan.hour, minute: 0)),
                    amount: rx.times.first { $0.time.hour == plan.hour }?.amount ?? 0,
                    status: record.map { $0.kind == .given ? .given : .skipped } ?? .pending,
                    recordedBy: record?.memberId, recordedAt: record?.recordedAt, givenAt: nil,
                    skipReason: record?.skipReason, history: record.map { [$0] } ?? []
                )
            }
        }
        // 별로 보낸 초코의 남은 복용. 목록과 표시에 나오지 않는다(PET-10, AC-7)
        let left = today.adding(days: -3)
        return past + [Dose(
            id: ID.doseChocoLeft, prescriptionId: "rx-choco-left", petId: ID.choco, medicationId: ID.heart,
            scheduledAt: left.at(LocalTime(hour: 8, minute: 0)), amount: 1, status: .pending,
            recordedBy: nil, recordedAt: nil, givenAt: nil, skipReason: nil, history: []
        )]
    }

    static func seed(now: Date, scenario: MockScenario = .design) -> Seed {
        let today = LocalDate(now)
        let tomorrow = today.adding(days: 1)
        func at(_ hour: Int, _ minute: Int) -> Date {
            today.at(LocalTime(hour: hour, minute: minute))
        }

        // 아이콘은 App-5-Family 시안의 것이다.
        let members = [
            Member(id: ID.taepung, nickname: "태풍", icon: "cloud"),
            Member(id: ID.sister, nickname: "누나", icon: "sun"),
            Member(id: ID.mom, nickname: "엄마", icon: "flower"),
            Member(id: ID.dad, nickname: "아빠", icon: "leaf"),
        ]
        let minsu = Member(id: ID.minsu, nickname: "민수", icon: "star")
        func daysAgo(_ days: Int) -> Date {
            today.adding(days: -days).at(LocalTime(hour: 10, minute: 0))
        }
        let family = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: members)
        let studio = Family(id: ID.studio, name: "자취방", leaderId: ID.mom, members: [members[2], members[0]])
        let parents = Family(id: ID.parents, name: "본가", leaderId: ID.dad, members: [members[3]])
        let pets = [
            Pet(id: ID.kongi, familyId: ID.family, species: .dog, name: "콩이", icon: "dog1", starredAt: nil),
            Pet(id: ID.bori, familyId: ID.family, species: .cat, name: "보리", icon: "cat1", starredAt: nil),
            Pet(
                id: ID.choco,
                familyId: ID.family,
                species: .dog,
                name: "초코",
                icon: "dog3",
                starredAt: today.adding(days: -60).at(LocalTime(hour: 10, minute: 0))
            ),
            Pet(id: ID.nabi, familyId: ID.studio, species: .cat, name: "나비", icon: "cat2", starredAt: nil),
        ]
        var medications = [
            Medication(id: ID.heart, familyId: ID.family, name: "심장약", unit: .tablet, memo: "밥 먹고 30분 뒤에 먹여요"),
            Medication(id: ID.joint, familyId: ID.family, name: "관절 영양제", unit: .piece, memo: nil),
            Medication(id: ID.kidney, familyId: ID.family, name: "신장 영양제", unit: .ml, memo: nil),
            Medication(id: ID.eyeDrop, familyId: ID.family, name: "눈약", unit: .drop, memo: nil),
            Medication(id: ID.earDrop, familyId: ID.family, name: "귀약", unit: .drop, memo: nil),
            Medication(id: ID.apoquel, familyId: ID.family, name: "아포퀠 5.4mg", unit: .tablet, memo: nil),
        ]
        let started = today.adding(days: -30)
        func time(_ hour: Int, _ amount: Double) -> DoseTime {
            DoseTime(time: LocalTime(hour: hour, minute: 0), amount: amount)
        }
        var prescriptions = [
            Prescription(
                id: ID.rxHeart,
                petId: ID.kongi,
                medicationId: ID.heart,
                repeat: .daily,
                times: [time(8, 0.5), time(20, 0.5)],
                startDate: started,
                endDate: nil,
                endedAt: nil
            ),
            Prescription(
                id: ID.rxJoint,
                petId: ID.kongi,
                medicationId: ID.joint,
                repeat: .daily,
                times: [time(13, 1)],
                startDate: started,
                endDate: nil,
                endedAt: nil
            ),
            Prescription(
                id: ID.rxKidney,
                petId: ID.kongi,
                medicationId: ID.kidney,
                repeat: .daily,
                times: [time(22, 2)],
                startDate: started,
                endDate: nil,
                endedAt: nil
            ),
            Prescription(
                id: ID.rxEyeDrop,
                petId: ID.bori,
                medicationId: ID.eyeDrop,
                repeat: .daily,
                times: [time(8, 1)],
                startDate: started,
                endDate: nil,
                endedAt: nil
            ),
            Prescription(
                id: ID.rxEarDrop,
                petId: ID.bori,
                medicationId: ID.earDrop,
                repeat: .everyNDays(2),
                times: [time(19, 3)],
                startDate: started,
                endDate: today.adding(days: 6),
                endedAt: nil
            ),
        ]
        // D2-MedDetail의 끝난 처방. 올해의 10월 1일부터 14일까지다
        let pastStart = LocalDate(year: today.year, month: 10, day: 1)
        let pastEnd = LocalDate(year: today.year, month: 10, day: 14)
        prescriptions.append(Prescription(
            id: ID.rxHeartEnded,
            petId: ID.bori,
            medicationId: ID.heart,
            repeat: .daily,
            times: [time(9, 1)],
            startDate: pastStart,
            endDate: pastEnd,
            endedAt: pastEnd.adding(days: 1).at(LocalTime(hour: 0, minute: 0))
        ))

        func dose(
            _ id: String,
            _ rx: Prescription,
            _ hour: Int,
            minute: Int = 0,
            on day: LocalDate? = nil,
            givenBy: String? = nil,
            at recorded: Date? = nil
        ) -> Dose {
            let amount = rx.times.first { $0.time.hour == hour && $0.time.minute == minute }?.amount ?? 0
            let record = givenBy.flatMap { member in
                recorded.map {
                    DoseRecord(
                        kind: .given,
                        memberId: member,
                        recordedAt: $0,
                        givenAt: nil,
                        skipReason: nil,
                        canceledAt: nil
                    )
                }
            }
            return Dose(
                id: id, prescriptionId: rx.id, petId: rx.petId, medicationId: rx.medicationId,
                scheduledAt: (day ?? today).at(LocalTime(hour: hour, minute: minute)), amount: amount,
                status: record == nil ? .pending : .given,
                recordedBy: record?.memberId, recordedAt: record?.recordedAt, givenAt: nil, skipReason: nil,
                history: record.map { [$0] } ?? []
            )
        }
        // 시나리오가 정한 오늘의 기록. 없으면 기록 전이다
        func given(_ member: String, _ hour: Int, _ minute: Int) -> (String, Date)? {
            switch scenario {
            case .missed: nil
            case .design, .conflictGiven, .conflictSkipped, .nudgeWaiting: hour < 19 ? (member, at(hour, minute)) : nil
            case .allDone, .lateNight: (member, at(hour, minute))
            }
        }
        let records = [
            given(ID.mom, 8, 3), given(ID.mom, 8, 4), given(ID.sister, 13, 10),
            given(ID.sister, 19, 20), given(ID.taepung, 20, 5), given(ID.dad, 21, 50),
        ]
        let todayPlan = [
            (ID.doseHeartAM, prescriptions[0], 8), (ID.doseEyeDrop, prescriptions[3], 8),
            (ID.doseJoint, prescriptions[1], 13), (ID.doseEarDrop, prescriptions[4], 19),
            (ID.doseHeartPM, prescriptions[0], 20), (ID.doseKidney, prescriptions[2], 22),
        ]
        var doses = zip(todayPlan, records).map { plan, record in
            dose(plan.0, plan.1, plan.2, givenBy: record?.0, at: record?.1)
        }
        // 내일: 매일 처방만 있다. 귀약은 2일마다라 내일은 없다.
        doses += todayPlan.filter { $0.1.repeat == .daily }.map { plan in
            dose(ID.tomorrow(plan.0), plan.1, plan.2, on: tomorrow)
        }
        doses += pastDoses(today: today, prescriptions: prescriptions)
        if scenario == .lateNight {
            medications.append(Medication(id: ID.thyroid, familyId: ID.family, name: "갑상선약", unit: .tablet, memo: nil))
            let thyroid = Prescription(
                id: ID.rxThyroid,
                petId: ID.bori,
                medicationId: ID.thyroid,
                repeat: .daily,
                times: [DoseTime(time: LocalTime(hour: 0, minute: 30), amount: 1)],
                startDate: tomorrow,
                endDate: nil,
                endedAt: nil
            )
            prescriptions.append(thyroid)
            doses.append(dose(ID.doseThyroid, thyroid, 0, minute: 30, on: tomorrow))
        }

        return Seed(
            members: members + [minsu],
            families: [family, studio, parents],
            pets: pets,
            medications: medications,
            prescriptions: prescriptions,
            doses: doses,
            invites: [
                ID.family: Invite(code: Code.kongine, expiresAt: now.addingTimeInterval(18 * 3600)),
                ID.studio: Invite(code: Code.studioExpired, expiresAt: now.addingTimeInterval(-3600)),
                ID.parents: Invite(code: Code.parents, expiresAt: now.addingTimeInterval(20 * 3600)),
            ],
            // 아빠의 콩이네 참여는 G9-MemberMenu 시안의 11월 20일(시안 시각의 14일 전)이다.
            joinedAt: [
                ID.family: [ID.taepung: daysAgo(60), ID.sister: daysAgo(45), ID.mom: daysAgo(30), ID.dad: daysAgo(14)],
                ID.studio: [ID.mom: daysAgo(90), ID.taepung: daysAgo(80)],
                ID.parents: [ID.dad: daysAgo(100)],
            ],
            // 민수는 G8-Blocked 시안의 12월 1일(시안 시각의 3일 전)에 내보내졌다.
            bans: [ID.family: [Ban(memberId: ID.minsu, bannedAt: daysAgo(3))]]
        )
    }
}
