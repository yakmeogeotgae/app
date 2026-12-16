package app.yakmeogeotgae.launch

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import java.time.Instant

/** 스크린샷용 시작 상태를 목에 만든다. 목이 아니면 아무것도 하지 않는다. */
suspend fun ApiClient.simulateSampleRemoval() {
    (this as? MockApiClient)?.simulateRemoval(MockData.ID.FAMILY)
}

suspend fun ApiClient.simulateSampleFreshFamily() {
    (this as? MockApiClient)?.simulateFreshFamily()
}

suspend fun ApiClient.simulateSampleInvite(expiresAt: Instant) {
    (this as? MockApiClient)?.simulateInvite(MockData.ID.FAMILY, MockData.Code.PARENTS, expiresAt)
}
