import SwiftUI

/// 큰 제목 (14-components.md 8절). 26/800 자간 -4%, 아래 설명 15 sub.
public struct PageTitle: View {
    private let title: String
    private let message: String?

    public init(_ title: String, message: String? = nil) {
        self.title = title
        self.message = message
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: Space.s8) {
            Text(title)
                .appFont(AppFont.largeTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
            if let message {
                Text(message)
                    .appFont(AppFont.body)
                    .foregroundStyle(AppColor.sub)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// 섹션 제목 (14-components.md 8절). 17/800 + 오른쪽 13/700 sub(선택).
public struct SectionTitle: View {
    private let title: String
    private let trailing: String?

    public init(_ title: String, trailing: String? = nil) {
        self.title = title
        self.trailing = trailing
    }

    public var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: Space.s8) {
            Text(title)
                .appFont(AppFont.sectionTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
            if let trailing {
                Text(trailing)
                    .appFont(AppFont.label)
                    .foregroundStyle(AppColor.sub)
            }
        }
    }
}

#Preview("화이트") {
    TitlePreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    TitlePreview()
        .preferredColorScheme(.dark)
}

private struct TitlePreview: View {
    var body: some View {
        VStack(spacing: Space.s24) {
            PageTitle("함께 돌볼 가족을 만들어요", message: "가족을 만들거나 초대 코드로 참여해요.")
            SectionTitle("반려동물", trailing: "2마리")
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
