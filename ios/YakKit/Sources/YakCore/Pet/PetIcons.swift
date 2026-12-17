/// 반려동물 아이콘 코드(14-components 9절). 화면은 YakDesign의 `PetIcon(rawValue:)`로 바꾼다.
/// 백엔드는 `ICON_1~3`만 받아 종류별 넷째 아이콘은 저장하지 못한다(spec #44 "백엔드에 없는 것").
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
