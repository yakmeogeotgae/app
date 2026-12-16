import SwiftUI

/// 초대 코드 거르기 (10-exceptions-and-copy.md 2절, 12-motion M12)
enum CodeFilter {
    static let length = 6

    /// 소문자는 대문자로 바꾸고, 영문과 숫자만 남기고, 6자까지 자른다.
    static func filter(_ raw: String) -> String {
        let allowed = raw.uppercased().unicodeScalars.filter { scalar in
            ("A" ... "Z").contains(scalar) || ("0" ... "9").contains(scalar)
        }
        return String(String.UnicodeScalarView(allowed).prefix(length))
    }

    /// 6칸이 이번에 처음 찼으면 그 코드를 준다.
    static func completedCode(old: String, new: String) -> String? {
        guard new.count == length, old != new else { return nil }
        return new
    }

    /// 입력 칸의 값이 old에서 new로 바뀌었을 때 할 일.
    /// `replacement`는 칸에 다시 넣을 값(거른 값이 다를 때만), `completed`는 이번에 처음 찬 코드다.
    /// 거른 값을 다시 넣으면 한 번 더 불리지만, 그때는 old를 거른 값이 new와 같아 다시 완료되지 않는다.
    static func change(old: String, new: String) -> (replacement: String?, completed: String?) {
        let filtered = filter(new)
        return (
            replacement: filtered == new ? nil : filtered,
            completed: completedCode(old: filter(old), new: filtered)
        )
    }
}

/// 반복하거나 이동·크기가 바뀌는 움직임을 켤지 정한다. 동작 줄이기면 끈다(12-motion 0절).
public enum MotionRule {
    public static func moves(reduceMotion: Bool) -> Bool {
        !reduceMotion
    }
}

/// 초대 코드 글자가 들어오는 모양(M12). 동작 줄이기면 페이드만 한다.
enum CodePop: Equatable {
    case scale
    case fade

    static func of(reduceMotion: Bool) -> CodePop {
        reduceMotion ? .fade : .scale
    }

    var transition: AnyTransition {
        switch self {
        case .scale: .asymmetric(
                insertion: .scale(scale: ComponentMotion.codePopScale).combined(with: .opacity),
                removal: .identity
            )
        case .fade: .opacity
        }
    }
}

/// 초대 코드 칸의 오류 신호. 오류가 될 때만 세기를 올려 흔들림과 햅틱을 한 번씩 일으킨다(12-motion M12).
enum CodeErrorTrigger {
    static func next(count: Int, isError: Bool) -> Int {
        isError ? count + 1 : count
    }
}

/// 초대 코드 칸 하나의 테두리 (14-components 6절, M12). 오류면 miss, 지금 칸이면 accent, 아니면 없음.
enum CodeCellStyle {
    static func border(isError: Bool, isCurrent: Bool) -> Color? {
        isError ? AppColor.miss : (isCurrent ? AppColor.accent : nil)
    }
}

/// 초대 코드 입력 (14-components.md 6절, 12절). 숨긴 입력 하나 + 칸 6개 그림.
/// 칸 높이 58, 모서리 14, 글자 24/800, 포커스 accent, 오류 miss + 흔들림(M12).
/// 초대 코드라서 `.oneTimeCode`를 쓰지 않는다.
public struct CodeInput: View {
    private let label: String
    @Binding private var code: String
    private let isError: Bool
    private let isLocked: Bool
    private let focusesOnAppear: Bool
    private let onComplete: (String) -> Void
    @FocusState private var isFocused: Bool
    /// 오류가 될 때마다 1씩 늘려 흔들림과 햅틱을 한 번씩 일으킨다.
    @State private var errorCount = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// - Parameters:
    ///   - isLocked: 입력을 막는다(FAM-21 잠금, 다이얼로그). 막는 동안 키보드를 내리고 칸을 꺼진 모양으로 그린다. 풀리면 다시 올린다.
    ///   - focusesOnAppear: 화면이 열리면 바로 키보드를 올린다(B2-JoinCode).
    public init(
        label: String,
        code: Binding<String>,
        isError: Bool,
        isLocked: Bool = false,
        focusesOnAppear: Bool = false,
        onComplete: @escaping (String) -> Void
    ) {
        self.label = label
        _code = code
        self.isError = isError
        self.isLocked = isLocked
        self.focusesOnAppear = focusesOnAppear
        self.onComplete = onComplete
    }

    public var body: some View {
        ZStack {
            TextField("", text: $code)
                .keyboardType(.asciiCapable)
                .textInputAutocapitalization(.characters)
                .autocorrectionDisabled()
                .focused($isFocused)
                // opacity 0이면 VoiceOver 트리에서 빠진다. 글자와 커서만 투명하게 해 입력 칸을 남긴다.
                .foregroundStyle(.clear)
                .tint(.clear)
                .accessibilityLabel(label)
                .accessibilityValue(code)
                .onChange(of: code) { old, new in
                    let change = CodeFilter.change(old: old, new: new)
                    if let replacement = change.replacement {
                        code = replacement
                    }
                    if let completed = change.completed {
                        onComplete(completed)
                    }
                }
            HStack(spacing: Space.s8) {
                ForEach(0 ..< CodeFilter.length, id: \.self) { index in
                    cell(index)
                }
            }
            .shake(trigger: errorCount)
            .sensoryFeedback(Haptic.error.feedback, trigger: errorCount)
            .contentShape(Rectangle())
            .onTapGesture { isFocused = true }
            .accessibilityHidden(true)
        }
        .disabled(isLocked)
        .onAppear { isFocused = focusesOnAppear && !isLocked }
        .onChange(of: isLocked) { _, locked in
            isFocused = !locked
        }
        .onChange(of: isError) { _, new in
            errorCount = CodeErrorTrigger.next(count: errorCount, isError: new)
        }
    }

    private func cell(_ index: Int) -> some View {
        let characters = Array(code)
        let isCurrent = isFocused && index == min(characters.count, CodeFilter.length - 1)
        let border = CodeCellStyle.border(isError: isError, isCurrent: isCurrent)
        let shape = RoundedRectangle(cornerRadius: Radius.field, style: .continuous)
        let character = index < characters.count ? String(characters[index]) : ""
        // M12: 채운 글자는 0.12초에 0.8→1배로 들어온다
        return ZStack {
            Text(character)
                .id(character)
                .transition(CodePop.of(reduceMotion: reduceMotion).transition)
        }
        .animation(Motion.resolve(Motion.enter(ComponentMotion.codePop), reduceMotion: reduceMotion), value: character)
        .appFont(AppFont.code)
        .foregroundStyle(isLocked ? AppColor.sub : AppColor.text)
        .frame(maxWidth: .infinity, minHeight: Size.codeCell)
        .background(AppColor.field, in: shape)
        .overlay {
            if let border {
                shape.strokeBorder(border, lineWidth: Stroke.outline)
            }
        }
    }
}

#Preview("화이트") {
    CodeInputPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    CodeInputPreview()
        .preferredColorScheme(.dark)
}

private struct CodeInputPreview: View {
    @State private var code = "KG4A"
    var body: some View {
        VStack(spacing: Space.s16) {
            CodeInput(label: "초대 코드", code: $code, isError: false) { _ in }
            CodeInput(label: "초대 코드", code: .constant("KG4A2X"), isError: true) { _ in }
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
