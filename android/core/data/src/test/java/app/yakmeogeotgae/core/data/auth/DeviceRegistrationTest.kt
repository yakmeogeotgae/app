package app.yakmeogeotgae.core.data.auth

import app.yakmeogeotgae.core.data.account.AccountRepository
import app.yakmeogeotgae.core.data.account.InMemoryLoginProviderStore
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.data.push.PushTokens
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.model.NextLeader
import app.yakmeogeotgae.core.domain.push.PushPayload
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceRegistrationTest {
    private val saved = AuthTokens("a", "saved-refresh")

    @Test
    fun `로그인한 기기는 리프레시 토큰과 FCM 토큰을 등록한다 #43 AC-1`() =
        runTest {
            val api = MockApiClient()

            AuthRepository(api, InMemoryTokenStore(saved)).registerDevice("fcm-1")
            AuthRepository(api, InMemoryTokenStore(null)).registerDevice("fcm-2")

            assertEquals(listOf("saved-refresh" to "fcm-1"), api.registeredDevices)
        }

    @Test
    fun `로그아웃하면 서버가 실패해도 이 기기의 FCM 토큰을 지운다 #43 AC-2`() =
        runTest {
            val api = MockApiClient(failure = ApiError.Server)
            var deleted = 0
            val push =
                object : PushTokens {
                    override suspend fun currentToken() = "fcm-1"

                    override suspend fun deleteToken() {
                        deleted += 1
                    }
                }

            AccountRepository(api, InMemoryTokenStore(saved), InMemoryLastFamilyStore(null), InMemoryLoginProviderStore(null), push)
                .signOut()

            assertEquals(1, deleted)
        }

    @Test
    fun `탈퇴하면 FCM 토큰을 지우고 실패하면 지우지 않는다 #43 AC-2`() =
        runTest {
            var deleted = 0
            val push =
                object : PushTokens {
                    override suspend fun currentToken() = "fcm-1"

                    override suspend fun deleteToken() {
                        deleted += 1
                    }
                }

            fun repository(api: MockApiClient) =
                AccountRepository(api, InMemoryTokenStore(saved), InMemoryLastFamilyStore(null), InMemoryLoginProviderStore(null), push)

            runCatching { repository(MockApiClient(failure = ApiError.Server)).withdraw(emptyList()) }
            assertEquals(0, deleted)
            repository(MockApiClient()).withdraw(listOf(NextLeader(ID.FAMILY, ID.SISTER)))
            assertEquals(1, deleted)
        }

    @Test
    fun `푸시의 데이터를 읽고 familyId가 없으면 읽지 않는다 #43 AC-9`() {
        val payload = PushPayload.of(mapOf("type" to "NUDGE", "familyId" to "3", "doseId" to "41"))

        assertEquals(PushPayload(PushPayload.Kind.NUDGE, "3", doseId = "41"), payload)
        assertEquals(PushPayload.Kind.OTHER, PushPayload.of(mapOf("type" to "X", "familyId" to "3"))?.kind)
        assertNull(PushPayload.of(mapOf("type" to "NUDGE")))
    }
}
