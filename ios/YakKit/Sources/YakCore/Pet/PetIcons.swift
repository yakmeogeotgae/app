/// 반려동물 아이콘 코드(14-components 9절). 화면은 YakDesign의 `PetIcon(rawValue:)`로 바꾼다.
/// 백엔드는 임시로 `ICON_1~3`이다. 실제 API 연결(#44)에서 맞춘다.
public enum PetIcons {
    public static func icons(for species: PetSpecies) -> [String] {
        switch species {
        case .dog: ["dog1", "dog2", "dog3", "dog4"]
        case .cat: ["cat1", "cat2", "cat3", "cat4"]
        }
    }

    public static var all: [String] {
        PetSpecies.allCases.flatMap(icons(for:))
    }
}
