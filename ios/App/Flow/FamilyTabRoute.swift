/// 가족 탭에서 쌓는 화면(spec #33 "AI가 정한 것").
enum FamilyTabRoute: Hashable {
    /// G8-Blocked
    case blocked
    /// B3-PetRegister. 뒤로 가기가 있다
    case petRegister
    /// G3-PetProfile. 별이 된 아이의 프로필은 읽기만 한다(#64 AC-14)
    case petProfile(id: String, readOnly: Bool)
    /// G7-StarPets
    case starPets
    /// 가족 이름 바꾸기(#65)
    case rename
    /// 설정과 그 위의 화면(#34)
    case settings(SettingsRoute)
}
