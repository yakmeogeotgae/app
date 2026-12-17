package app.yakmeogeotgae.core.data.push

/** 이 기기의 FCM 토큰. 구현은 앱 모듈의 Firebase다. iOS `PushTokens`와 같다. */
interface PushTokens {
    /** 받지 못하면 null이다 */
    suspend fun currentToken(): String?

    /** 로그아웃과 탈퇴 뒤에 이 토큰으로는 푸시가 오지 않게 한다(NOTI-8) */
    suspend fun deleteToken()
}

/** Firebase가 없는 곳(테스트)이 쓴다 */
object NoPushTokens : PushTokens {
    override suspend fun currentToken(): String? = null

    override suspend fun deleteToken() = Unit
}
