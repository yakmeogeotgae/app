/// 가족 탭에서 쌓는 화면(spec #33 "AI가 정한 것"). 반려동물 프로필과 별이 된 아이들은 #64에서 더한다.
enum FamilyTabRoute: Hashable {
    /// G8-Blocked
    case blocked
    /// B3-PetRegister. 뒤로 가기가 있다
    case petRegister
    /// 가족 이름 바꾸기(#65)
    case rename
    /// 설정과 그 위의 화면(#34)
    case settings(SettingsRoute)
}
