/// 화면을 불러오는 상태.
enum LoadState: Equatable {
    case loading
    case loaded
    /// 전체 화면 오류(spec #33 AC-23)
    case failed
}
