package app.yakmeogeotgae.launch

import app.yakmeogeotgae.core.data.api.ApiClient
import java.time.Instant

/** 릴리스 빌드에는 시작 상태를 만드는 목이 없다(#56). */
@Suppress("UnusedReceiverParameter")
suspend fun ApiClient.simulateSampleRemoval() = Unit

@Suppress("UnusedReceiverParameter")
suspend fun ApiClient.simulateSampleFreshFamily() = Unit

@Suppress("UnusedReceiverParameter")
suspend fun ApiClient.simulateSampleInvite(
    @Suppress("UNUSED_PARAMETER") expiresAt: Instant,
) = Unit
