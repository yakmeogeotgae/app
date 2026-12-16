import Foundation
import Testing
import YakCore
import YakDesign
@testable import Yakmeogeotgae

private typealias ID = MockData.ID
private let day = LocalDate(year: 2026, month: 12, day: 4)

private func at(_ hour: Int, _ minute: Int, on date: LocalDate = day) -> Date {
    date.at(LocalTime(hour: hour, minute: minute))
}

/// 목 시나리오의 스냅숏. `now`에 읽는다.
private func snapshot(_ scenario: MockScenario, now: Date, member: String = ID.taepung) async throws -> TodaySnapshot {
    let api = MockApiClient(clock: FixedClock(now), currentMemberId: member, scenario: scenario)
    let family = try #require(try await api.families().first { $0.id == ID.family })
    return try await TodayRepository(api: api).load(family: family, now: now)
}

struct TodayContentHeaderTests {
    @Test("시안 시각의 머리 영역은 12월 4일 금요일, 오늘 3/6, 챙겼어요, 진행 절반이다 [#21 AC-1, AC-2, App-2-Home]")
    func designHeader() async throws {
        let now = at(20, 10)
        let content = try await TodayContent(snapshot: snapshot(.design, now: now), now: now)

        #expect(content.header.dateText == "12월 4일 금요일")
        #expect(content.header.countText == "오늘 3/6")
        #expect(content.header.statusText == "챙겼어요")
        #expect(content.header.progress == 0.5)
    }

    @Test("챙긴 복용이 없으면 아직 못 챙겼어요이고 놓침이 있어 sad다 [#21 AC-2, AC-3, C1-HomeMissed]")
    func noneDone() async throws {
        let now = at(9, 5)
        let content = try await TodayContent(snapshot: snapshot(.missed, now: now), now: now)

        #expect(content.header.countText == "오늘 0/6")
        #expect(content.header.statusText == "아직 못 챙겼어요")
        #expect(content.header.progress == 0)
        #expect(content.header.mood == .sad)
    }

    @Test("모두 챙기면 다 챙겼어요이고 sleep이다 [#21 AC-2, AC-3, H4-AllDone]")
    func allDone() async throws {
        let now = at(22, 30)
        let content = try await TodayContent(snapshot: snapshot(.allDone, now: now), now: now)

        #expect(content.header.countText == "오늘 6/6")
        #expect(content.header.statusText == "다 챙겼어요")
        #expect(content.header.progress == 1)
        #expect(content.header.mood == .sleep)
    }

    @Test("놓침이 없으면 happy, 먹였어요 뒤에는 cheer, 다 챙김이 cheer보다 먼저다 [#21 AC-3]")
    func moodOrder() async throws {
        let beforeMiss = at(19, 30)
        let happy = try await TodayContent(snapshot: snapshot(.design, now: beforeMiss), now: beforeMiss)
        let cheer = try await TodayContent(
            snapshot: snapshot(.design, now: at(20, 10)),
            now: at(20, 10),
            display: .init(cheer: true)
        )
        let allDone = try await TodayContent(
            snapshot: snapshot(.allDone, now: at(22, 30)),
            now: at(22, 30),
            display: .init(cheer: true)
        )

        #expect(happy.header.mood == .happy)
        #expect(cheer.header.mood == .cheer)
        #expect(allDone.header.mood == .sleep)
    }

    @Test("마지막 약의 완료 효과 동안은 다 챙김을 미루고 cheer다 [#21 AC-20, M3c·M7]")
    func holdsAllDone() async throws {
        let now = at(22, 30)
        let content = try await TodayContent(
            snapshot: snapshot(.allDone, now: now),
            now: now,
            display: .init(heldDoseIds: [ID.doseKidney], holdsAllDone: true)
        )

        #expect(content.header.countText == "오늘 6/6")
        #expect(content.header.statusText == "챙겼어요")
        #expect(content.header.mood == .cheer)
        #expect(content.finished == nil)
        #expect(content.groups.map { $0.rows.map(\.id) } == [[ID.doseKidney]])
    }
}

struct TodayContentListTests {
    @Test("다 챙긴 오전 8시·낮 1시는 접힌 줄 하나이고, 남은 시각이 순서대로 펼쳐진다 [#21 AC-4, AC-7, App-2-Home]")
    func foldAndGroups() async throws {
        let now = at(20, 10)
        let content = try await TodayContent(snapshot: snapshot(.design, now: now), now: now)

        let fold = try #require(content.fold)
        #expect(fold.title == "3개 모두 챙겼어요")
        #expect(fold.detail == "오전 8:00 · 오후 1:00")
        #expect(fold.groups.map(\.rows.count) == [2, 1])
        #expect(content.groups.map(\.title) == ["오후 7:00", "오후 8:00 · 지금", "오후 10:00"])
    }

    @Test("모인 시각이 셋 이상이면 접힌 줄은 첫 시각부터 끝 시각까지다 [#21 AC-7, H4-AllDone]")
    func foldRange() async throws {
        let now = at(22, 30)
        let content = try await TodayContent(snapshot: snapshot(.allDone, now: now), now: now)

        #expect(content.fold?.title == "6개 모두 챙겼어요")
        #expect(content.fold?.detail == "오전 8:00부터 오후 10:00까지")
        #expect(content.groups.isEmpty)
    }

    @Test("모인 시각이 정확히 셋이면 범위이고 둘이면 가운뎃점으로 잇는다 [#21 AC-7]")
    func foldThreshold() async throws {
        let now = at(22, 30)
        let snap = try await snapshot(.allDone, now: now)

        let three = TodayContent(snapshot: snap, now: now, display: .init(heldDoseIds: [ID.doseHeartPM, ID.doseKidney]))
        let two = TodayContent(
            snapshot: snap,
            now: now,
            display: .init(heldDoseIds: [ID.doseEarDrop, ID.doseHeartPM, ID.doseKidney])
        )

        #expect(three.fold?.detail == "오전 8:00부터 오후 7:00까지")
        #expect(two.fold?.detail == "오전 8:00 · 오후 1:00")
    }

    @Test("줄의 약 이름에는 양과 단위가, 보조 줄에는 반려동물과 예정 시각이 있다 [#21 AC-5, App-2-Home]")
    func rowTexts() async throws {
        let now = at(20, 10)
        let content = try await TodayContent(snapshot: snapshot(.design, now: now), now: now)

        let rows = content.groups.flatMap(\.rows)
        #expect(rows.map(\.medicineName) == ["귀약 3방울", "심장약 0.5정", "신장 영양제 2ml"])
        #expect(rows.map(\.petName) == ["보리", "콩이", "콩이"])
        #expect(rows.map(\.timeText) == ["오후 7:00", "오후 8:00", "오후 10:00"])
        #expect(rows.map(\.petIcon) == [.cat1, .dog1, .dog1])
    }

    @Test("줄 상태는 놓침, 예정 지남, 기록 전이고 기록 전에는 1시간 전 시각을 보인다 [#21 AC-5, DOSE-5, DOSE-12]")
    func rowStates() async throws {
        let now = at(20, 10)
        let content = try await TodayContent(snapshot: snapshot(.design, now: now), now: now)

        #expect(content.groups.flatMap(\.rows).map(\.state) == [.miss, .due, .wait(availableFromText: "오후 9:00")])
    }

    @Test("기록 가능 시각과 낮 12시대의 기록 전 시각 [#21 AC-5, C1-HomeMissed, DOSE-12]")
    func readyAndNoon() async throws {
        let now = at(9, 5)
        let ready = at(19, 30)
        let missed = try await TodayContent(snapshot: snapshot(.missed, now: now), now: now)
        let design = try await TodayContent(snapshot: snapshot(.design, now: ready), now: ready)

        #expect(missed.groups[1].rows[0].state == .wait(availableFromText: "낮 12:00"))
        #expect(design.groups.first { $0.id == at(20, 0) }?.rows.first?.state == .ready)
    }

    @Test("먹임 줄은 기록한 회원과 시각이고, 나면 (나)를 붙인다 [#21 AC-5, AC-6, H2-DoseDone]")
    func doneRows() async throws {
        let now = at(20, 10)
        let api = MockApiClient(clock: FixedClock(now))
        _ = try await api.give(doseId: ID.doseHeartPM, givenAt: nil)
        let family = try #require(try await api.families().first { $0.id == ID.family })
        let snapshot = try await TodayRepository(api: api).load(family: family, now: now)

        let content = TodayContent(snapshot: snapshot, now: now, display: .init(heldDoseIds: [ID.doseHeartPM]))

        let heart = content.groups.first { $0.id == at(20, 0) }
        #expect(heart?.title == "오후 8:00")
        #expect(heart?.rows.first?.state == .done(memberIcon: .cloud, memberName: "태풍 (나)", timeText: "오후 8:10"))
        #expect(content.fold?.groups.first?.rows.first?.state == .done(
            memberIcon: .flower,
            memberName: "엄마",
            timeText: "오전 8:03"
        ))
    }

    @Test("가족에 없는 회원의 기록은 탈퇴한 회원과 빈 아이콘이다 [#21 AC-6, MEM-15]")
    func withdrawnMember() async throws {
        let now = at(20, 10)
        let base = try await snapshot(.design, now: now)
        let withoutMom = TodaySnapshot(
            day: base.day,
            doses: base.doses,
            tomorrowDoses: base.tomorrowDoses,
            pets: base.pets,
            medications: base.medications,
            members: base.members.filter { $0.id != ID.mom },
            meId: base.meId
        )

        let content = TodayContent(snapshot: withoutMom, now: now)

        let first = content.fold?.groups.first?.rows.first?.state
        #expect(first == .done(memberIcon: nil, memberName: "탈퇴한 회원", timeText: "오전 8:03"))
    }

    @Test("다 챙긴 묶음이어도 먹였어요 직후에는 접지 않는다 [#21 AC-7, H2-DoseDone]")
    func heldGroupStaysOpen() async throws {
        let now = at(22, 30)
        let held = try await TodayContent(
            snapshot: snapshot(.allDone, now: now),
            now: now,
            display: .init(heldDoseIds: [ID.doseHeartPM])
        )

        #expect(held.groups.map(\.id) == [at(20, 0)])
        #expect(held.fold?.title == "5개 모두 챙겼어요")
    }
}

struct TodayContentMissedTests {
    @Test("놓친 줄이 있으면 배너와 묶음의 늦은 기록 안내가 있다 [#21 AC-9, AC-10, C1-HomeMissed, DOSE-5]")
    func missedBanner() async throws {
        let now = at(9, 5)
        let content = try await TodayContent(snapshot: snapshot(.missed, now: now), now: now)

        #expect(content.missedBanner == "오전 8:00 약 2개를 놓쳤어요. 먹였다면 밤 12시 전까지 기록해 주세요.")
        #expect(content.groups[0].missedNote == "밤 12시까지 늦게 기록할 수 있어요")
        #expect(content.groups[1].missedNote == nil)
    }

    @Test("놓친 시각이 여럿이면 배너는 시각을 쉼표로 잇고 수를 모두 센다 [#21 AC-10]")
    func severalMissedTimes() async throws {
        let now = at(20, 10)
        let content = try await TodayContent(snapshot: snapshot(.missed, now: now), now: now)

        #expect(content.missedBanner == "오전 8:00, 오후 1:00, 오후 7:00 약 4개를 놓쳤어요. 먹였다면 밤 12시 전까지 기록해 주세요.")
    }

    @Test("놓침 경계 직전 9:00:59에는 놓침이 없고 9:01에 놓침이다 [#21 AC-10, DOSE-5]")
    func missedBoundary() async throws {
        let before = day.at(LocalTime(hour: 9, minute: 0)).addingTimeInterval(59)
        let atBoundary = at(9, 1)
        let snap = try await snapshot(.missed, now: before)

        #expect(TodayContent(snapshot: snap, now: before).missedBanner == nil)
        #expect(TodayContent(snapshot: snap, now: atBoundary).missedBanner != nil)
    }
}

struct TodayContentEndOfDayTests {
    @Test("밤 11시 뒤에는 내일 새벽 구역과 날짜 뒤의 지금 시각이 있고 끝 안내는 없다 [#21 AC-24, H5-LateNight]")
    func lateNight() async throws {
        let now = at(23, 40)
        let content = try await TodayContent(snapshot: snapshot(.lateNight, now: now), now: now)

        let dawn = try #require(content.dawn)
        #expect(dawn.dateText == "12월 5일 토요일")
        #expect(dawn.rows.map(\.medicineName) == ["갑상선약 1정"])
        #expect(dawn.rows.first?.timeText == "오전 0:30")
        #expect(dawn.rows.first?.state == .ready)
        #expect(content.header.dateText == "12월 4일 금요일 · 오후 11:40")
        #expect(content.header.countText == "오늘 6/6")
        #expect(content.finished == nil)
    }

    @Test("밤 11시 전에는 내일 새벽 구역이 없다 [#21 AC-24, DOSE-12]")
    func beforeLateNight() async throws {
        let now = at(22, 59)
        let content = try await TodayContent(snapshot: snapshot(.lateNight, now: now), now: now)

        #expect(content.dawn == nil)
        #expect(content.header.dateText == "12월 4일 금요일")
    }

    @Test("다 챙긴 날은 오늘 약은 끝났어요와 내일 첫 약 시각이다 [#21 AC-25, H4-AllDone]")
    func finished() async throws {
        let now = at(22, 30)
        let content = try await TodayContent(snapshot: snapshot(.allDone, now: now), now: now)

        #expect(content.finished == .init(title: "오늘 약은 끝났어요", detail: "내일 첫 약은 오전 8:00이에요"))
    }

    @Test("내일 복용이 없으면 끝 안내의 둘째 줄이 없다 [#21 AC-25]")
    func finishedWithoutTomorrow() async throws {
        let now = at(22, 30)
        let base = try await snapshot(.allDone, now: now)
        let noTomorrow = TodaySnapshot(
            day: base.day, doses: base.doses, tomorrowDoses: [], pets: base.pets,
            medications: base.medications, members: base.members, meId: base.meId
        )

        #expect(TodayContent(snapshot: noTomorrow, now: now).finished?.detail == nil)
    }

    @Test("오늘 복용이 없으면 빈 상태이고 머리 영역은 0/0, 다 챙겼어요, sleep이다 [#21 AC-26]")
    func empty() async throws {
        let now = at(20, 10)
        let base = try await snapshot(.design, now: now)
        let empty = TodaySnapshot(
            day: base.day, doses: [], tomorrowDoses: [], pets: base.pets,
            medications: base.medications, members: base.members, meId: base.meId
        )

        let content = TodayContent(snapshot: empty, now: now)

        #expect(content.empty != nil)
        #expect(content.header.countText == "오늘 0/0")
        #expect(content.header.statusText == "다 챙겼어요")
        #expect(content.header.mood == .sleep)
        #expect(content.finished == nil)
    }
}

struct TodayContentSkipTests {
    @Test("건너뛴 복용은 건너뜀 배지와 사유이고 챙긴 수에 든다 [#21 AC-2, AC-5]")
    func skipped() async throws {
        let now = at(20, 10)
        let api = MockApiClient(clock: FixedClock(now), scenario: .design)
        _ = try await api.skip(doseId: ID.doseHeartPM, reason: "병원에서 쉬래요")
        let family = try #require(try await api.families().first { $0.id == ID.family })
        let snapshot = try await TodayRepository(api: api).load(family: family, now: now)

        let content = TodayContent(snapshot: snapshot, now: now)

        let rows = (content.groups + (content.fold?.groups ?? [])).flatMap(\.rows)
        #expect(rows.first { $0.id == ID.doseHeartPM }?.state == .skip(
            memberIcon: .cloud, memberName: "태풍 (나)", timeText: "오후 8:10", reason: "병원에서 쉬래요"
        ))
        #expect(content.header.countText == "오늘 4/6")
    }
}

struct TodayMotionRuleTests {
    @Test("동작 줄이기가 켜지면 놓침 배너는 페이드로만 나온다 [#21 AC-21]")
    func bannerFadesWhenReduced() {
        #expect(BannerEntrance.of(reduceMotion: true) == .fade)
    }

    @Test("동작 줄이기가 꺼져 있으면 놓침 배너는 위에서 펼치며 나온다 [#21 AC-22, M8]")
    func bannerSlides() {
        #expect(BannerEntrance.of(reduceMotion: false) == .slide)
    }
}

struct TodayContentEmptyTests {
    @Test("함께 있는 반려동물이 없으면 반려동물 등록을 안내하고, 있으면 약 등록을 안내한다 [#37 AC-9, AC-10]")
    func kinds() async throws {
        let now = at(20, 10)
        let base = try await snapshot(.design, now: now)
        let empty = { (pets: [Pet]) in
            TodayContent(
                snapshot: TodaySnapshot(
                    day: base.day, doses: [], tomorrowDoses: [], pets: pets,
                    medications: base.medications, members: base.members, meId: base.meId
                ),
                now: now
            ).empty
        }

        #expect(empty([]) == .noPet)
        #expect(empty(base.pets) == .noPrescription)
    }
}
