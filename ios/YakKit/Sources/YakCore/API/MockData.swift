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

        public static let rxHeart = "rx-heart-kongi"
        public static let rxJoint = "rx-joint-kongi"
        public static let rxKidney = "rx-kidney-kongi"
        public static let rxEyeDrop = "rx-eye-drop-bori"
        public static let rxEarDrop = "rx-ear-drop-bori"

        /// 오늘 복용
        public static let doseHeartAM = "dose-heart-0800"
        public static let doseEyeDrop = "dose-eye-drop-0800"
        public static let doseJoint = "dose-joint-1300"
        public static let doseEarDrop = "dose-ear-drop-1900"
        public static let doseHeartPM = "dose-heart-2000"
        public static let doseKidney = "dose-kidney-2200"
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

    static func seed(now: Date) -> Seed {
        let today = LocalDate(now)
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
                icon: "dog2",
                starredAt: today.adding(days: -60).at(LocalTime(hour: 10, minute: 0))
            ),
            Pet(id: ID.nabi, familyId: ID.studio, species: .cat, name: "나비", icon: "cat2", starredAt: nil),
        ]
        let medications = [
            Medication(id: ID.heart, familyId: ID.family, name: "심장약", unit: .tablet, memo: nil),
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
        let prescriptions = [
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

        func dose(
            _ id: String,
            _ rx: Prescription,
            _ hour: Int,
            givenBy: String? = nil,
            at recorded: Date? = nil
        ) -> Dose {
            let amount = rx.times.first { $0.time.hour == hour }?.amount ?? 0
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
                scheduledAt: at(hour, 0), amount: amount, status: record == nil ? .pending : .given,
                recordedBy: record?.memberId, recordedAt: record?.recordedAt, givenAt: nil, skipReason: nil,
                history: record.map { [$0] } ?? []
            )
        }
        let doses = [
            dose(ID.doseHeartAM, prescriptions[0], 8, givenBy: ID.mom, at: at(8, 3)),
            dose(ID.doseEyeDrop, prescriptions[3], 8, givenBy: ID.mom, at: at(8, 4)),
            dose(ID.doseJoint, prescriptions[1], 13, givenBy: ID.sister, at: at(13, 10)),
            dose(ID.doseEarDrop, prescriptions[4], 19),
            dose(ID.doseHeartPM, prescriptions[0], 20),
            dose(ID.doseKidney, prescriptions[2], 22),
        ]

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
