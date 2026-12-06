import SwiftUI

/// 글자 수 표시 (`3/30`). 최대를 넘어도 입력은 막지 않고 넘음으로 보인다(10-exceptions-and-copy.md 1절).
struct FieldCounter: Equatable {
    let count: Int
    let limit: Int

    init(text: String, limit: Int) {
        self.init(count: text.count, limit: limit)
    }

    /// 화면이 정책대로 센 글자 수(예: 닉네임은 줄인 값의 코드 포인트, MEM-7)
    init(count: Int, limit: Int) {
        self.count = count
        self.limit = limit
    }

    var text: String {
        "\(count)/\(limit)"
    }

    var isOver: Bool {
        count > limit
    }

    /// 글자 수를 빨강으로 보일지. 최대를 넘었을 때만이다. 다른 입력 오류(빈 값, 문자)는 글자 수 색을 바꾸지 않는다(10-exceptions 1절).
    func isWarning(hasError _: Bool) -> Bool {
        isOver
    }
}

/// 입력 칸 (14-components.md 6절, Z5, Z5b).
/// field 바탕, 모서리 14, 높이 54(여러 줄 최소 96), 좌우 14, 16/600.
/// 위 라벨 13/700 sub, 아래 힌트 또는 오류(경고 아이콘 14 + 13 miss)와 글자 수 12.
/// 테두리: 기본 없음, 포커스 accent 1.5, 오류 miss 1.5. 잠김이면 자물쇠와 sub 글자.
/// `count`를 주면 글자 수를 그 값으로 보여 준다. 없으면 입력의 글자 수다.
public struct AppTextField: View {
    private let label: String?
    @Binding private var text: String
    private let placeholder: String
    private let hint: String?
    private let error: String?
    private let limit: Int?
    private let count: Int?
    private let isLocked: Bool
    private let isMultiline: Bool
    @FocusState private var isFocused: Bool

    public init(
        label: String? = nil,
        text: Binding<String>,
        placeholder: String = "",
        hint: String? = nil,
        error: String? = nil,
        limit: Int? = nil,
        count: Int? = nil,
        isLocked: Bool = false,
        isMultiline: Bool = false
    ) {
        self.label = label
        _text = text
        self.placeholder = placeholder
        self.hint = hint
        self.error = error
        self.limit = limit
        self.count = count
        self.isLocked = isLocked
        self.isMultiline = isMultiline
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: Space.s8) {
            if let label {
                Text(label)
                    .appFont(AppFont.label)
                    .foregroundStyle(AppColor.sub)
                    .accessibilityHidden(true)
            }
            field
            footer
        }
    }

    private var field: some View {
        HStack(alignment: isMultiline ? .top : .center, spacing: Space.s8) {
            TextField(
                "",
                text: $text,
                prompt: Text(placeholder).foregroundStyle(AppColor.hint),
                axis: isMultiline ? .vertical : .horizontal
            )
            .appFont(AppFont.field)
            .lineLimit(3 ... 5) // 여러 줄 칸만 3~5줄로 자란다. 한 줄 칸(가로 축)에는 영향이 없다.
            .foregroundStyle(isLocked ? AppColor.sub : AppColor.text)
            .tint(AppColor.accent)
            .focused($isFocused)
            .disabled(isLocked)
            .accessibilityLabel(label ?? placeholder)
            .accessibilityHint(error ?? hint ?? "")
            if isLocked {
                AppIcon.lock.image(size: Size.iconButton)
                    .foregroundStyle(AppColor.hint)
                    .accessibilityHidden(true)
            }
        }
        .padding(.horizontal, Space.s14)
        .padding(.vertical, Space.s14)
        .frame(
            minHeight: isMultiline ? Size.fieldMultiline : Size.field,
            alignment: isMultiline ? .topLeading : .leading
        )
        .background(AppColor.field, in: shape)
        .overlay {
            if let borderColor {
                shape.strokeBorder(borderColor, lineWidth: Stroke.outline)
            }
        }
        .contentShape(shape)
        .onTapGesture { isFocused = true }
    }

    @ViewBuilder
    private var footer: some View {
        let counter = limit.map { limit in
            count.map { FieldCounter(count: $0, limit: limit) } ?? FieldCounter(text: text, limit: limit)
        }
        if error != nil || hint != nil || counter != nil {
            HStack(alignment: .firstTextBaseline, spacing: Space.s4) {
                if let error {
                    AppIcon.warn.image(size: ComponentSize.fieldErrorIcon)
                        .foregroundStyle(AppColor.miss)
                        .accessibilityHidden(true)
                    Text(error)
                        .appFont(AppFont.waitNote)
                        .foregroundStyle(AppColor.miss)
                } else if let hint {
                    Text(hint)
                        .appFont(AppFont.sub13)
                        .foregroundStyle(AppColor.sub)
                }
                Spacer(minLength: Space.s8)
                if let counter {
                    Text(counter.text)
                        .appFont(AppFont.badge)
                        .foregroundStyle(counter.isWarning(hasError: error != nil) ? AppColor.miss : AppColor.hint)
                }
            }
            .accessibilityElement(children: .combine)
        }
    }

    private var borderColor: Color? {
        if error != nil {
            return AppColor.miss
        }
        if isFocused {
            return AppColor.accent
        }
        return nil
    }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: Radius.field, style: .continuous)
    }
}

#Preview("화이트") {
    TextFieldPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    TextFieldPreview()
        .preferredColorScheme(.dark)
}

private struct TextFieldPreview: View {
    @State private var name = "누나!"
    @State private var memo = ""

    var body: some View {
        VStack(spacing: Space.s16) {
            AppTextField(label: "닉네임", text: $name, error: "한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요", limit: 30)
            AppTextField(label: "메모", text: $memo, placeholder: "메모", limit: 200, isMultiline: true)
            AppTextField(text: .constant(""), placeholder: "9분 32초 뒤에 다시 입력할 수 있어요", isLocked: true)
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
