#if DEBUG
    import SwiftUI

    /// App-2-Home의 탭 바 위 부분을 부품으로 다시 그린 쪽
    struct GalleryTodayPage: View {
        @Environment(\.dismiss) private var dismiss
        @Environment(\.colorScheme) private var colorScheme

        var body: some View {
            ScrollView {
                VStack(spacing: 0) {
                    TodayHeader(
                        familyName: "콩이네",
                        dateText: "12월 4일 금요일",
                        countText: "오늘 3/6",
                        statusText: "챙겼어요",
                        progress: 0.5,
                        mood: .happy
                    ) {}
                    VStack(spacing: 0) {
                        DoneFold(title: "3개 모두 챙겼어요", detail: "오전 8:00 · 오후 1:00") {
                            GallerySamples.row(.done(memberIcon: .sun, memberName: "누나", timeText: "오전 8:02"))
                        }
                        .padding(.bottom, Space.s4)
                        TimeHeader("오후 7:00", note: "밤 12시까지 늦게 기록할 수 있어요", isMissed: true)
                        DoseRow(
                            dose: DoseRowItem(
                                id: "miss",
                                petIcon: .cat1,
                                petName: "보리",
                                medicineName: "귀약 3방울",
                                timeText: "오후 7:00",
                                state: .miss
                            ),
                            onTap: {},
                            onGive: {},
                            onNudge: {}
                        )
                        TimeHeader("오후 8:00 · 지금")
                        GallerySamples.row(.due)
                        TimeHeader("오후 10:00")
                        DoseRow(
                            dose: DoseRowItem(
                                id: "wait",
                                petIcon: .dog1,
                                petName: "콩이",
                                medicineName: "신장 영양제 2ml",
                                timeText: "오후 10:00",
                                state: .wait(availableFromText: "오후 9:00")
                            ),
                            onTap: {},
                            onGive: {},
                            onNudge: {}
                        )
                    }
                    .padding(.horizontal, Space.screen)
                }
            }
            .background {
                // 화이트의 accent 면이 상태 막대 뒤까지 올라간다(App-2-Home). 화면(#21)도 같게 한다.
                VStack(spacing: 0) {
                    (colorScheme == .dark ? AppColor.page : AppColor.accent).frame(height: Size.mascotHeader)
                    AppColor.page
                }
                .ignoresSafeArea()
            }
            .overlay(alignment: .bottomTrailing) {
                AppButton("뒤로", kind: .secondary, size: .small, width: .hug) { dismiss() }
                    .padding(Space.screen)
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    /// 복용 줄 상태 7개와 누름 확인
    struct GalleryDoseRowPage: View {
        @State private var lastEvent = "-"

        var body: some View {
            GalleryScaffold(title: "복용 줄", background: AppColor.page) {
                ForEach(GallerySamples.states, id: \.name) { sample in
                    VStack(alignment: .leading, spacing: 0) {
                        TimeHeader(sample.name)
                        DoseRow(
                            dose: GallerySamples.item(sample.state, id: sample.name),
                            onTap: { lastEvent = "\(sample.name) tap" },
                            onGive: { lastEvent = "\(sample.name) give" },
                            onNudge: { lastEvent = "\(sample.name) nudge" }
                        )
                    }
                }
                Text(verbatim: lastEvent)
                    .appFont(AppFont.caption)
                    .foregroundStyle(AppColor.hint)
                    .accessibilityIdentifier("GalleryLastEvent")
            }
        }
    }

    enum GallerySamples {
        struct StateSample {
            let name: String
            let state: DoseRowState
        }

        static let states: [StateSample] = [
            StateSample(name: "wait", state: .wait(availableFromText: "오후 9:00")),
            StateSample(name: "ready", state: .ready),
            StateSample(name: "due", state: .due),
            StateSample(name: "miss", state: .miss),
            StateSample(name: "done", state: .done(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09")),
            StateSample(name: "skip", state: .skip(
                memberIcon: .sun, memberName: "누나", timeText: "오후 8:09", reason: "병원에서 쉬래요"
            )),
            StateSample(name: "closed", state: .closed),
        ]

        static func item(_ state: DoseRowState, id: String = "sample") -> DoseRowItem {
            DoseRowItem(
                id: id,
                petIcon: .dog1,
                petName: "콩이",
                medicineName: "심장약 0.5정",
                timeText: "오후 8:00",
                state: state
            )
        }

        @MainActor
        static func row(_ state: DoseRowState) -> some View {
            DoseRow(dose: item(state), onTap: {}, onGive: {}, onNudge: {})
        }
    }

    #Preview("화이트") {
        GalleryTodayPage()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        GalleryDoseRowPage()
            .preferredColorScheme(.dark)
    }
#endif
