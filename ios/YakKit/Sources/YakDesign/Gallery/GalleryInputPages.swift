#if DEBUG
    import SwiftUI

    /// Z5, Z5b의 입력 칸과 수량, 코드, 체크, 시각 고르기
    struct GalleryInputsPage: View {
        @State private var nickname = "누나!"
        @State private var emptyNickname = ""
        @State private var longNickname = "콩이를 세상에서 제일 사랑하는 우리 집 막내 누나 최고"
        @State private var medicine = ""
        @State private var memo = String(repeating: "가", count: 201)
        @State private var normal = "심장약"
        @State private var code = "KG4A"
        @State private var codeError = false
        @State private var completed = "-"
        @State private var agreed = true
        @State private var species = 0
        @State private var time = Date(timeIntervalSince1970: 0)

        var body: some View {
            GalleryScaffold(title: "입력", background: AppColor.page) {
                AppTextField(label: "닉네임", text: $nickname, error: "한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요", limit: 30)
                AppTextField(label: "닉네임", text: $emptyNickname, error: "닉네임을 1자 이상 적어 주세요", limit: 30)
                AppTextField(label: "닉네임", text: $longNickname, error: "30자까지 쓸 수 있어요", limit: 30)
                AppTextField(label: "약 이름", text: $normal, placeholder: "약 이름", hint: "가족이 함께 쓰는 약 목록에 들어가요", limit: 30)
                AppTextField(label: "약 이름", text: $medicine, placeholder: "약 이름", error: "약 이름을 적어 주세요", limit: 30)
                AppTextField(label: "메모", text: $memo, limit: 200, isMultiline: true)
                AppTextField(
                    text: .constant(""),
                    placeholder: "9분 32초 뒤에 다시 입력할 수 있어요",
                    error: "코드를 5번 틀려서 10분 동안 입력을 막았어요",
                    isLocked: true
                )

                SectionTitle("처방")
                DoseStepper(
                    timeText: "오전 8:00",
                    amountText: "1정",
                    decrementLabel: "양 줄이기",
                    incrementLabel: "양 늘리기",
                    removeLabel: "오전 8:00 지우기",
                    onDecrement: {},
                    onIncrement: {},
                    onRemove: {}
                )

                SectionTitle("초대 코드")
                CodeInput(label: "초대 코드", code: $code, isError: codeError) { completed = $0 }
                    .accessibilityIdentifier("GalleryCodeInput")
                HStack {
                    AppButton(codeError ? "오류 풀기" : "오류 보기", kind: .secondary, size: .small, width: .hug) {
                        codeError.toggle()
                    }
                    Text(verbatim: completed)
                        .appFont(AppFont.caption)
                        .foregroundStyle(AppColor.hint)
                        .accessibilityIdentifier("GalleryCodeCompleted")
                }

                SectionTitle("체크·라디오")
                AppCheck("위 내용을 확인했어요", isOn: $agreed)
                AppRadio("강아지", isSelected: species == 0) { species = 0 }
                AppRadio("고양이", isSelected: species == 1) { species = 1 }

                SectionTitle("시각 고르기")
                TimeWheel("먹인 시각", selection: $time, timeZone: TimeZone(identifier: "Asia/Seoul") ?? .gmt)
            }
            .onAppear {
                if GalleryLaunch.opensOverlay {
                    codeError = true
                }
            }
        }
    }

    #Preview("화이트") {
        GalleryInputsPage()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        GalleryInputsPage()
            .preferredColorScheme(.dark)
    }
#endif
