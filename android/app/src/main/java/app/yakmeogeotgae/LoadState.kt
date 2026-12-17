package app.yakmeogeotgae

/** 화면을 불러오는 상태. 가족 탭과 설정이 함께 쓴다. */
enum class LoadState {
    LOADING,
    LOADED,

    /** 전체 화면 오류(#35 AC-23) */
    FAILED,
}
