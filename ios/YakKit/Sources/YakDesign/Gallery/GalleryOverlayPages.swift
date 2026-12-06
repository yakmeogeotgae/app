#if DEBUG
    import SwiftUI

    /// Z1 다이얼로그를 카드로 늘어놓고, 실제 다이얼로그를 띄워 본다.
    struct GalleryDialogsPage: View {
        @State private var dialog: AppDialogContent?
        @State private var lastEvent = "-"

        var body: some View {
            GalleryScaffold(title: "다이얼로그") {
                AppButton("다이얼로그 열기", kind: .dark) {
                    dialog = Self.cancelRecord { lastEvent = $0 }
                }
                Text(verbatim: lastEvent)
                    .appFont(AppFont.caption)
                    .foregroundStyle(AppColor.hint)
                    .accessibilityIdentifier("GalleryLastEvent")
                ForEach(Self.samples) { sample in
                    AppDialogCard(content: sample) { _ in }
                }
            }
            .appDialog(item: $dialog)
            .onAppear {
                if GalleryLaunch.opensOverlay {
                    dialog = Self.cancelRecord { lastEvent = $0 }
                }
            }
        }

        private static func cancelRecord(_ record: @escaping (String) -> Void) -> AppDialogContent {
            AppDialogContent(
                title: "기록을 취소할까요?",
                message: "콩이 심장약 1정 (오전 8:00) 기록을 지워요. 가족에게 기록이 취소됐다고 알려요.",
                actions: .pair(
                    cancel: AppDialogButton("그만두기", kind: .secondary) { record("cancel") },
                    confirm: AppDialogButton("기록 취소", kind: .dark) { record("confirm") }
                )
            )
        }

        private static let samples: [AppDialogContent] = [
            cancelRecord { _ in },
            AppDialogContent(
                title: "취소하면 놓침이 돼요",
                message: "예정 시각에서 1시간이 지났어요. 취소한 뒤 밤 12시 전까지는 다시 기록하거나 건너뛸 수 있어요.",
                actions: .pair(
                    cancel: AppDialogButton("그만두기", kind: .secondary),
                    confirm: AppDialogButton("기록 취소", kind: .dark)
                )
            ),
            AppDialogContent(
                icon: .member(.sun),
                title: "이미 누나가 기록했어요",
                message: "오후 8:09에 먹였다고 남겼어요. 두 번 먹이지 않게 확인해 주세요.",
                actions: .single(AppDialogButton("확인", kind: .primary))
            ),
            AppDialogContent(
                icon: .symbol(.clock),
                title: "기록할 수 있는 시간이 지났어요",
                message: "어제 약은 밤 12시까지만 기록할 수 있어요. 화면을 새로 불러올게요.",
                actions: .single(AppDialogButton("확인", kind: .primary))
            ),
            AppDialogContent(
                icon: .pet(.dog1),
                title: "콩이를 삭제할까요?",
                message: "잘못 등록한 반려동물을 지워요. 걸어 둔 처방도 함께 지워지고 되돌릴 수 없어요.",
                actions: .pair(
                    cancel: AppDialogButton("그만두기", kind: .secondary),
                    confirm: AppDialogButton("삭제", kind: .dangerSolid)
                )
            ),
        ]
    }

    /// Z4 토스트를 늘어놓고, 실제 토스트를 띄워 본다.
    struct GalleryToastsPage: View {
        @State private var center = ToastCenter()
        @State private var undone = 0

        var body: some View {
            GalleryScaffold(title: "토스트 (Z4)") {
                HStack(spacing: Space.s10) {
                    AppButton("되돌리기 토스트", size: .small) { showUndoToast() }
                    AppButton("새 토스트로 바꾸기", kind: .dark, size: .small) {
                        center.show(AppToastItem(icon: .copy, message: "초대 코드를 복사했어요"))
                    }
                }
                Text(verbatim: "undo \(undone)")
                    .appFont(AppFont.caption)
                    .foregroundStyle(AppColor.hint)
                    .accessibilityIdentifier("GalleryUndoCount")
                ForEach(Self.samples) { item in
                    AppToast(item: item) {}
                }
            }
            .toastHost(center)
            .onAppear {
                if GalleryLaunch.opensOverlay {
                    showUndoToast()
                }
            }
        }

        private func showUndoToast() {
            center.show(AppToastItem(
                icon: .check,
                message: "콩이 심장약을 먹였어요. 가족에게 알렸어요",
                action: AppToastAction(title: "되돌리기", isUndo: true) { undone += 1 }
            ))
        }

        private static let samples: [AppToastItem] = [
            AppToastItem(icon: .copy, message: "초대 코드를 복사했어요"),
            AppToastItem(icon: .check, message: "콩이 심장약을 먹였어요. 가족에게 알렸어요", action: AppToastAction(title: "되돌리기") {}),
            AppToastItem(icon: .check, message: "오후 7:00 약을 늦게 기록했어요"),
            AppToastItem(icon: .skip, message: "건너뛰었어요. 가족에게 알렸어요"),
            AppToastItem(icon: .undo, message: "기록을 취소했어요"),
            AppToastItem(icon: .send, message: "누나, 엄마에게 잔소리를 보냈어요"),
            AppToastItem(icon: .hourglass, message: "엄마에게 보냈어요. 아빠는 6분 뒤에 보낼 수 있어요"),
            AppToastItem(icon: .clock, message: "오후 9:00부터 기록할 수 있어요"),
            AppToastItem(icon: .cloudOff, message: "인터넷 연결을 확인해 주세요", action: AppToastAction(title: "다시 시도") {}),
        ]
    }

    /// 앱 바, 제목, 목록 줄, 카드, 시트, 아래 고정 행동
    struct GalleryFramesPage: View {
        @State private var isSheetPresented = false

        var body: some View {
            GalleryScaffold(title: "틀", background: AppColor.page) {
                AppTopBar(title: "약 등록", actionTitle: "저장")
                AppTopBar(title: "콩이 심장약", subtitle: "매일 오전 8:00", leading: .close)
                PageTitle("함께 돌볼 가족을 만들어요", message: "가족을 만들거나 초대 코드로 참여해요.")
                SectionTitle("반려동물", trailing: "2마리")
                VStack(spacing: 0) {
                    ListRow(title: "콩이", subtitle: "강아지 · 약 2개", action: {}) {
                        PetAvatar(icon: .dog1)
                    }
                    ListRow(title: "누나", subtitle: "가족장", action: {}) {
                        MemberAvatar(icon: .sun, size: Size.petAvatarRow)
                    } trailing: {
                        StatusBadge("가족장", kind: .accent, icon: .crown)
                    }
                    ListRow(title: "로그아웃", showsChevron: false, showsDivider: false, action: {}) {
                        AppIcon.logout.image()
                            .foregroundStyle(AppColor.sub)
                    }
                }
                AppCard {
                    VStack(alignment: .leading, spacing: Space.s8) {
                        SectionTitle("가족을 초대해요")
                        Text(verbatim: "코드를 만들면 24시간 동안 여러 명이 같은 코드로 참여할 수 있어요.")
                            .appFont(AppFont.sub13_5)
                            .foregroundStyle(AppColor.sub)
                    }
                }
            }
            .safeAreaInset(edge: .bottom, spacing: 0) {
                BottomCTA {
                    AppButton("시트 열기") { isSheetPresented = true }
                }
            }
            .appSheet(isPresented: $isSheetPresented) {
                VStack(alignment: .leading, spacing: Space.s12) {
                    Text(verbatim: "이번 약을 건너뛸까요?")
                        .appFont(AppFont.sheetTitle)
                        .foregroundStyle(AppColor.text)
                    Text(verbatim: "건너뛰면 놓침으로 보지 않고, 가족에게 알려요.")
                        .appFont(AppFont.body)
                        .foregroundStyle(AppColor.sub)
                    ListRow(title: "병원에서 쉬래요", showsChevron: false, action: {})
                    AppButton("건너뛰기", kind: .dark) { isSheetPresented = false }
                }
                .accessibilityIdentifier("GallerySheet")
            }
            .onAppear {
                if GalleryLaunch.opensOverlay {
                    isSheetPresented = true
                }
            }
        }
    }

    #Preview("화이트") {
        GalleryDialogsPage()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        GalleryToastsPage()
            .preferredColorScheme(.dark)
    }
#endif
