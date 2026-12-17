package app.yakmeogeotgae.core.data.api.live

import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.data.auth.LoginResult
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.member.ProfileIcons
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.NextLeader
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.model.Weekday
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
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
import java.time.LocalTime
import java.time.YearMonth
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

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
                        hold?.invoke(request)?.let { return it }
                        val queue = routes[route] ?: return MockResponse().setResponseCode(599)
                        return synchronized(queue) { if (queue.size > 1) queue.removeFirst() else queue.first() }
                    }
                }
            start()
        }

    /** 정한 요청을 붙잡거나 대신 답한다 */
    @Volatile
    private var hold: ((RecordedRequest) -> MockResponse?)? = null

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

    private fun unauthorized() = MockResponse().setResponseCode(401).setBody("{}")

    @Test
    fun `동시에 온 401은 재발급 하나를 같이 쓴다 AC-3`() =
        runBlocking {
            val both = CountDownLatch(2)
            hold = { request ->
                if (request.path == "/v1/auth/reissue") both.await(5, TimeUnit.SECONDS)
                if (request.getHeader("Authorization") == "Bearer a1") {
                    both.countDown()
                    unauthorized()
                } else {
                    null
                }
            }
            on("GET /v1/members/me", """{"id":2}""")
            on("POST /v1/auth/reissue", """{"accessToken":"a2","refreshToken":"r2"}""")

            List(2) { async { client.me() } }.awaitAll()

            assertEquals(1, sent.count { it.route == "POST /v1/auth/reissue" })
        }

    @Test
    fun `재발급을 기다리던 요청이 취소돼도 새 토큰을 저장한다 AC-3`() =
        runBlocking {
            val asked = CountDownLatch(1)
            val answer = CountDownLatch(1)
            hold = { request ->
                if (request.path == "/v1/auth/reissue") {
                    asked.countDown()
                    answer.await(5, TimeUnit.SECONDS)
                    null
                } else if (request.getHeader("Authorization") == "Bearer a1") {
                    unauthorized()
                } else {
                    null
                }
            }
            on("GET /v1/members/me", """{"id":2}""")
            on("POST /v1/auth/reissue", """{"accessToken":"a2","refreshToken":"r2"}""")
            val first = launch(Dispatchers.IO) { client.me() }
            asked.await(5, TimeUnit.SECONDS)

            first.cancelAndJoin()
            answer.countDown()
            client.me()

            assertEquals(AuthTokens("a2", "r2"), tokens.load())
            assertEquals(1, sent.count { it.route == "POST /v1/auth/reissue" })
        }

    @Test
    fun `재발급이 401이면 토큰을 지우고 만료를 알린다 AC-3`() {
        fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
        fail("POST /v1/auth/reissue", 401, "DEFAULT_UNAUTHENTICATED")

        assertEquals(ApiError.Unauthorized, errorOf { client.me() })

        runBlocking {
            assertNull(tokens.load())
            withTimeout(5_000) { client.sessionExpiry.events().first() }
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
            on("GET /v1/families/1/pets", """[{"id":5,"type":"DOG","name":"콩이","icon":"ICON_1"}]""")
            on("GET /v1/families/1/star-pets", """[{"id":4,"type":"CAT","name":"나비","icon":"ICON_2"}]""")
            on(
                "GET /v1/families/1/pets/5/prescriptions",
                """[{"id":9,"petId":5,"medicineId":3,"progressStatus":"ENDED","repeatType":"MONTHLY","dayOfMonth":3,
                "doseTimes":[{"time":"08:00","amount":1}],"startDate":"2026-10-01","endDate":"2026-12-31"}]""",
            )

            val pet = client.pets("1").last()
            val prescription = client.prescriptions("1").single()

            assertEquals(true, pet.isStarred)
            assertEquals("cat2", pet.icon)
            assertEquals(true, prescription.isEnded)
            assertEquals(LocalDate.of(2026, 12, 31), prescription.endDate)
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

    @Test
    fun `모든 요청의 메서드, 경로, 본문이 계약과 같다 AC-2`() =
        runBlocking {
            val pet = """{"id":5,"type":"CAT","name":"보리","icon":"ICON_3"}"""
            val medicine = """{"id":3,"name":"심장약","unit":"TABLET"}"""
            val rx =
                """{"id":9,"petId":5,"medicineId":3,"progressStatus":"ACTIVE","repeatType":"WEEKDAYS","weekdays":["MONDAY"],
                "doseTimes":[{"time":"08:00","amount":1}],"startDate":"2026-12-01"}"""
            val family = """{"id":1,"name":"콩이네"}"""
            val member = """{"id":2,"nickname":"태풍","profileIcon":"ICON_1"}"""
            on("POST /v1/members", """{"accessToken":"a2","refreshToken":"r2","member":$member}""")
            on("PATCH /v1/members/me", member)
            listOf("POST /v1/families", "PATCH /v1/families/1", "POST /v1/families/1/members").forEach { on(it, family) }
            on("GET /v1/families/1/members", "[$member]")
            on("POST /v1/families/1/pets", pet)
            on("PATCH /v1/families/1/pets/5", pet)
            on("POST /v1/families/1/medicines", medicine)
            on("PUT /v1/families/1/medicines/3", medicine)
            on("POST /v1/families/1/pets/5/prescriptions", rx)
            on("PUT /v1/families/1/pets/5/prescriptions/9", rx)
            on("GET /v1/families/1/dose-marks?month=2026-12&petId=5", "[]")
            on("GET /v1/families/1/doses?date=2026-12-17", dose)
            on("POST /v1/families/1/doses/7/skip", """{"type":"SKIPPED","recorder":{},"recordedAt":"2026-12-17T08:00:00"}""", 201)
            listOf(
                "POST /v1/auth/logout",
                "PUT /v1/device-token",
                "DELETE /v1/members/me",
                "DELETE /v1/families/1",
                "DELETE /v1/families/1/members/2",
                "DELETE /v1/families/1/bans/2",
                "DELETE /v1/removal-notices/1",
                "DELETE /v1/families/1/pets/5",
                "POST /v1/families/1/star-pets",
                "DELETE /v1/families/1/star-pets/5",
                "DELETE /v1/families/1/medicines/3",
                "POST /v1/families/1/pets/5/ended-prescriptions",
                "DELETE /v1/families/1/pets/5/ended-prescriptions/9",
                "DELETE /v1/families/1/pets/5/prescriptions/9",
                "DELETE /v1/families/1/doses/7/record",
            ).forEach { on(it) }
            val draft =
                PrescriptionDraft(RepeatRule.Weekdays(listOf(Weekday.MONDAY)), listOf(DoseTime(LocalTime.of(8, 0), 1.0)), today, null)

            client.signup(SignupRequest(SocialProvider.KAKAO, "t", "태풍", ProfileIcons.all[2], true, true, true))
            client.updateProfile("태풍", ProfileIcons.all[1])
            client.logout("r")
            client.registerDeviceToken("r", "d")
            client.withdraw(listOf(NextLeader("1", "2")))
            client.createFamily("콩이네")
            client.renameFamily("1", "콩이네")
            client.joinFamily("1", "C")
            client.deleteFamily("1")
            client.removeMember("1", "2")
            client.unban("1", "2")
            client.confirmRemovalNotice("1")
            client.registerPet("1", PetSpecies.CAT, "보리", "cat3")
            client.updatePet("1", "5", PetSpecies.CAT, "보리", "cat3")
            client.starPet("1", "5")
            client.unstarPet("1", "5")
            client.deletePet("1", "5")
            client.createMedication("1", "심장약", DoseUnit.TABLET, null)
            client.updateMedication("3", "심장약", DoseUnit.TABLET, "식후")
            client.deleteMedication("3")
            client.createPrescription("5", "3", draft)
            client.updatePrescription("9", draft, null)
            client.endPrescription("9")
            client.reactivatePrescription("9", null)
            client.deletePrescription("9")
            client.doseMarks("1", YearMonth.of(2026, 12), "5")
            client.doses("1", today)
            client.skip("7", "병원")
            client.cancelRecord("7")

            val pets = """{"type":"CAT","name":"보리","icon":"ICON_3"}"""
            val times = """"doseTimes":[{"time":"08:00","amount":1.0}]"""
            val weekly = """"repeatType":"WEEKDAYS","weekdays":["MONDAY"]"""
            val expected =
                listOf(
                    """POST /members {"provider":"KAKAO","providerToken":"t","nickname":"태풍","profileIcon":"ICON_3","termsAgreed":true,"privacyAgreed":true,"ageConfirmed":true}""",
                    """PATCH /members/me {"nickname":"태풍","profileIcon":"ICON_2"}""",
                    """POST /auth/logout {"refreshToken":"r"}""",
                    """PUT /device-token {"refreshToken":"r","deviceToken":"d"}""",
                    """DELETE /members/me {"nextLeaders":[{"familyId":1,"memberId":2}]}""",
                    """POST /families {"name":"콩이네"}""",
                    """PATCH /families/1 {"name":"콩이네"}""",
                    """POST /families/1/members {"code":"C"}""",
                    "DELETE /families/1 ",
                    "DELETE /families/1/members/2 ",
                    "DELETE /families/1/bans/2 ",
                    "DELETE /removal-notices/1 ",
                    "POST /families/1/pets $pets",
                    "PATCH /families/1/pets/5 $pets",
                    """POST /families/1/star-pets {"petId":5}""",
                    "DELETE /families/1/star-pets/5 ",
                    "DELETE /families/1/pets/5 ",
                    """POST /families/1/medicines {"name":"심장약","unit":"TABLET"}""",
                    """PUT /families/1/medicines/3 {"name":"심장약","unit":"TABLET","memo":"식후"}""",
                    "DELETE /families/1/medicines/3 ",
                    """POST /families/1/pets/5/prescriptions {"medicineId":3,$weekly,$times,"startDate":"2026-12-17"}""",
                    """PUT /families/1/pets/5/prescriptions/9 {$weekly,$times}""",
                    """POST /families/1/pets/5/ended-prescriptions {"prescriptionId":9}""",
                    "DELETE /families/1/pets/5/ended-prescriptions/9 ",
                    "DELETE /families/1/pets/5/prescriptions/9 ",
                    """POST /families/1/doses/7/skip {"reason":"병원"}""",
                    "DELETE /families/1/doses/7/record ",
                )
            // 본문은 필드 순서와 상관없이 견준다
            val actual =
                sent
                    .filterNot { it.route.startsWith("GET ") }
                    .map { canonical("${it.route.replace("/v1", "")} ${it.body}") }
            assertEquals(expected.map(::canonical), actual)
        }

    private fun canonical(line: String): Pair<String, JsonElement?> {
        val (method, path, body) = line.split(" ", limit = 3)
        return "$method $path" to body.takeIf { it.isNotEmpty() }?.let(Json::parseToJsonElement)
    }

    @Test
    fun `끝나는 날을 보내다 실패한 뒤 다시 시도하면 수정만 다시 보낸다 AC-2 RX-8`() {
        val rx =
            """[{"id":9,"petId":5,"medicineId":3,"progressStatus":"ENDED","repeatType":"DAILY","doseTimes":[],"startDate":"2026-12-01"}]"""
        val put = "PUT /v1/families/1/pets/5/prescriptions/9"
        on("GET /v1/families/1/pets", """[{"id":5,"type":"DOG","name":"콩이","icon":"ICON_1"}]""")
        on("GET /v1/families/1/pets/5/prescriptions", rx)
        on("DELETE /v1/families/1/pets/5/ended-prescriptions/9")
        fail(put, 500, "DEFAULT_INTERNAL_ERROR")
        on(put, rx.removePrefix("[").removeSuffix("]"))
        runBlocking { client.prescriptions("1") }
        val end = LocalDate.of(2026, 12, 31)

        assertEquals(ApiError.Server, errorOf { client.reactivatePrescription("9", end) })
        runBlocking { client.reactivatePrescription("9", end) }

        assertEquals(1, sent.count { it.route.startsWith("DELETE ") })
        assertEquals(2, sent.count { it.route == put })
    }

    @Test
    fun `취소한 뒤 다시 읽지 못해도 기록을 뺀 복용을 준다 AC-2`() =
        runBlocking {
            val route = "GET /v1/families/1/doses?date=2026-12-17"
            on(route, dose)
            fail(route, 500, "DEFAULT_INTERNAL_ERROR")
            on("DELETE /v1/families/1/doses/7/record")
            client.doses("1", today)

            val canceled = client.cancelRecord("7")

            assertEquals(DoseStatus.PENDING, canceled.status)
            assertNull(canceled.recordedBy)
        }

    @Test
    fun `잔소리를 받을 수 없는 사람이 있으면 대기를 담는다 AC-5 NOTI-16`() {
        on("GET /v1/families/1/doses?date=2026-12-17", dose)
        fail("POST /v1/families/1/doses/7/nudges", 429, "NUDGE_RECEIVER_WAITING")
        on("GET /v1/families/1/nudge-receivers", """[{"memberId":2,"availableAt":"2026-12-17T08:01:00"}]""")
        runBlocking { client.doses("1", today) }

        val error = errorOf { client.nudge("7", listOf("2"), "약 먹일 시간이에요") }

        assertEquals(listOf("2" to 60), (error as ApiError.NudgeCooldown).waits.map { it.memberId to it.remainingSeconds })
    }
}
