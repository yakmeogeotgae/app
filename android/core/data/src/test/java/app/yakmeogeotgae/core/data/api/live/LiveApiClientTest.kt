package app.yakmeogeotgae.core.data.api.live

import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.data.auth.LoginResult
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.member.ProfileIcons
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class LiveApiClientTest {
    private data class Sent(
        val route: String,
        val body: String,
        val token: String?,
    )

    private val sent = CopyOnWriteArrayList<Sent>()
    private val routes = ConcurrentHashMap<String, ArrayDeque<MockResponse>>()
    private val server =
        MockWebServer().apply {
            dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        val route = "${request.method} ${request.path}"
                        sent.add(Sent(route, request.body.readUtf8(), request.getHeader("Authorization")))
                        val queue = routes[route] ?: return MockResponse().setResponseCode(599)
                        return synchronized(queue) { if (queue.size > 1) queue.removeFirst() else queue.first() }
                    }
                }
            start()
        }

    private val tokens = InMemoryTokenStore(AuthTokens("a1", "r1"))
    private val today = LocalDate.of(2026, 12, 17)
    private val now = LocalDateTime.of(2026, 12, 17, 8, 0).atZone(FamilyCalendar.zone).toInstant()
    private val client = LiveApiClient(server.url("/").toString(), tokens, Clock.fixed(now, FamilyCalendar.zone))

    @After
    fun tearDown() = server.shutdown()

    private fun on(
        route: String,
        data: String = "null",
        status: Int = 200,
    ) = add(route, status, """{"result":"SUCCESS","data":$data,"error":null}""")

    private fun fail(
        route: String,
        status: Int,
        code: String,
        data: String = "null",
    ) = add(route, status, """{"result":"ERROR","data":null,"error":{"status":$status,"code":"$code","message":"","data":$data}}""")

    private fun add(
        route: String,
        status: Int,
        body: String,
    ) {
        routes.getOrPut(route) { ArrayDeque() }.add(MockResponse().setResponseCode(status).setBody(body))
    }

    private val dose =
        """[{"id":7,"petId":1,"medicineId":3,"amount":0.5,"scheduledAt":"2026-12-17T08:00:00","progressStatus":"PENDING"}]"""

    private fun errorOf(block: suspend () -> Unit): ApiError? =
        runBlocking {
            try {
                block()
                null
            } catch (error: ApiError) {
                error
            }
        }

    @Test
    fun `가족은 구성원을 더 읽어 가족장과 아이콘을 채운다 AC-2`() =
        runBlocking {
            on("GET /v1/families", """[{"id":1,"name":"콩이네","leader":false}]""")
            on("GET /v1/families/1/members", """[{"id":2,"nickname":"태풍","profileIcon":"ICON_2","leader":true}]""")

            val families = client.families()

            assertEquals(listOf(Family("1", "콩이네", "2", listOf(Member("2", "태풍", ProfileIcons.all[1])))), families)
            assertEquals("Bearer a1", sent.first().token)
        }

    @Test
    fun `401이면 재발급하고 새 토큰으로 다시 보낸다 AC-3`() =
        runBlocking {
            fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
            on("GET /v1/members/me", """{"id":2}""")
            on("POST /v1/auth/reissue", """{"accessToken":"a2","refreshToken":"r2"}""")

            assertEquals("2", client.me().id)

            assertEquals(AuthTokens("a2", "r2"), tokens.load())
            assertEquals("Bearer a2", sent.last().token)
        }

    @Test
    fun `동시에 온 401은 재발급 하나를 같이 쓴다 AC-3`() =
        runBlocking {
            fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
            fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
            on("GET /v1/members/me", """{"id":2}""")
            on("POST /v1/auth/reissue", """{"accessToken":"a2","refreshToken":"r2"}""")

            List(2) { async { client.me() } }.awaitAll()

            assertEquals(1, sent.count { it.route == "POST /v1/auth/reissue" })
        }

    @Test
    fun `재발급이 401이면 토큰을 지우고 만료를 알린다 AC-3`() {
        fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
        fail("POST /v1/auth/reissue", 401, "DEFAULT_UNAUTHENTICATED")

        assertEquals(ApiError.Unauthorized, errorOf { client.me() })

        runBlocking {
            assertNull(tokens.load())
            client.sessionExpiry.events().first()
        }
    }

    @Test
    fun `재발급이 서버 오류면 토큰을 남긴다 AC-3`() {
        fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
        fail("POST /v1/auth/reissue", 500, "DEFAULT_INTERNAL_ERROR")

        assertEquals(ApiError.Server, errorOf { client.me() })

        runBlocking { assertNotNull(tokens.load()) }
    }

    @Test
    fun `가입하지 않은 계정의 로그인은 가입으로 간다 AC-4`() =
        runBlocking {
            fail("POST /v1/auth/login", 404, "MEMBER_NOT_SIGNED_UP")

            assertEquals(LoginResult.NeedsSignup, client.login(SocialProvider.KAKAO, "t"))

            assertNull(sent.first().token)
        }

    @Test
    fun `이미 기록한 복용은 다시 읽어 먼저 한 기록을 담는다 AC-5 DOSE-4`() {
        val route = "GET /v1/families/1/doses?date=2026-12-17"
        on(route, dose)
        on(
            route,
            """[{"id":7,"petId":1,"medicineId":3,"amount":0.5,"scheduledAt":"2026-12-17T08:00:00","progressStatus":"GIVEN",
            "record":{"type":"GIVEN","recorder":{"memberId":5},"recordedAt":"2026-12-17T08:01:00"}}]""",
        )
        fail("POST /v1/families/1/doses/7/record", 409, "DOSE_ALREADY_RECORDED")

        val error =
            errorOf {
                client.doses("1", today)
                client.give("7", null)
            }

        val record = ((error as ApiError.Conflict).conflict as ApiConflict.AlreadyRecorded).record
        assertEquals("5", record.memberId)
    }

    @Test
    fun `먹였어요는 서버의 기록을 담은 복용을 준다 AC-2`() =
        runBlocking {
            on("GET /v1/families/1/doses?date=2026-12-17", dose)
            on(
                "POST /v1/families/1/doses/7/record",
                """{"type":"GIVEN","recorder":{"memberId":2},"recordedAt":"2026-12-17T08:00:05"}""",
                status = 201,
            )
            client.doses("1", today)

            val given = client.give("7", null)

            assertEquals("2", given.recordedBy)
            assertEquals("""{"type":"GIVEN"}""", sent.last().body)
        }

    @Test
    fun `잔소리는 문구를 서버의 값으로 바꿔 보낸다 AC-2`() =
        runBlocking {
            on("GET /v1/families/1/doses?date=2026-12-17", dose)
            on("POST /v1/families/1/doses/7/nudges", status = 201)
            client.doses("1", today)

            listOf("약 먹일 시간이에요", "콩이 약 챙겨 주세요", "먹였으면 기록해 주세요").forEach { client.nudge("7", listOf("2"), it) }

            assertEquals(
                listOf("TIME_TO_GIVE", "TAKE_CARE", "RECORD_IF_GIVEN").map { """{"receiverIds":[2],"phrase":"$it"}""" },
                sent.takeLast(3).map { it.body },
            )
        }

    @Test
    fun `초대 코드 제한은 풀리는 시각을 담는다 AC-5 FAM-21`() {
        fail("POST /v1/invite-code-checks", 429, "FAMILY_INVITE_ATTEMPT_LIMITED", """{"blockedUntil":"2026-12-17T08:10:00"}""")

        assertEquals(ApiError.InviteLimited(now.plusSeconds(600)), errorOf { client.checkInvite("AAAAAA") })
    }

    @Test
    fun `오류 코드를 ApiError로 바꾼다 AC-5`() {
        val cases =
            listOf(
                Triple(409, "PET_NAME_DUPLICATED", ApiError.PetNameDuplicated),
                Triple(409, "PET_HAS_RECORDS", ApiError.PetHasRecords),
                Triple(409, "MEDICINE_NAME_DUPLICATED", ApiError.MedicationNameDuplicated),
                Triple(409, "PRESCRIPTION_ALREADY_ACTIVE", ApiError.PrescriptionAlreadyActive),
                Triple(409, "FAMILY_NEXT_LEADER_REQUIRED", ApiError.NextLeaderRequired),
                Triple(409, "DOSE_RECORD_CLOSED", ApiError.Conflict(ApiConflict.Stale)),
                Triple(403, "FAMILY_BANNED", ApiError.FamilyBanned),
                Triple(403, "DEFAULT_FORBIDDEN", ApiError.Forbidden),
                Triple(404, "DEFAULT_NOT_FOUND", ApiError.NotFound),
                Triple(400, "DEFAULT_VALIDATION_FAILED", ApiError.BadRequest),
                Triple(503, "AUTH_PROVIDER_UNAVAILABLE", ApiError.Server),
            )

        cases.forEach { (status, code, expected) ->
            routes.clear()
            fail("GET /v1/members/me", status, code)
            assertEquals(code, expected, errorOf { client.me() })
        }
    }

    @Test
    fun `디코딩하지 못한 응답은 서버 오류다 AC-6`() {
        on("GET /v1/members/me", """{"id":"비밀"}""")

        assertEquals(ApiError.Server, errorOf { client.me() })
    }

    @Test
    fun `별이 된 아이와 끝난 처방은 시각 없이 가린다 AC-2`() =
        runBlocking {
            on("GET /v1/families/1/pets", "[]")
            on("GET /v1/families/1/star-pets", """[{"id":4,"type":"CAT","name":"나비","icon":"ICON_2"}]""")
            on(
                "GET /v1/families/1/pets/4/prescriptions",
                """[{"id":9,"petId":4,"medicineId":3,"progressStatus":"ENDED","repeatType":"MONTHLY","dayOfMonth":3,
                "doseTimes":[{"time":"08:00","amount":1}],"startDate":"2026-10-01","endDate":"2026-12-31"}]""",
            )

            val pet = client.pets("1").single()
            val prescription = client.prescriptions("1").single()

            assertEquals(true, pet.isStarred)
            assertEquals("cat2", pet.icon)
            assertEquals(true, prescription.isEnded)
            assertNull(prescription.endDate)
            assertEquals(RepeatRule.MonthlyDay(3), prescription.repeat)
        }

    @Test
    fun `잔소리 대기는 남은 초로 바꾼다 AC-2 NOTI-16`() =
        runBlocking {
            on(
                "GET /v1/families/1/nudge-receivers",
                """[{"memberId":2,"availableAt":"2026-12-17T08:05:00"},{"memberId":3,"availableAt":"2026-12-17T07:59:00"},
                {"memberId":4}]""",
            )

            assertEquals(listOf("2" to 300), client.nudgeWaits("1").map { it.memberId to it.remainingSeconds })
        }
}
