package app.yakmeogeotgae.feature.family

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestCoroutineScheduler
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** 테스트 디스패처의 가상 시간을 따라가는 시계. `delay`로 1초를 넘기면 시계도 1초 간다. */
class SchedulerClock(
    private val scheduler: TestCoroutineScheduler,
    private val start: Instant,
) : Clock() {
    override fun instant(): Instant = start.plusMillis(scheduler.currentTime)

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this
}

/**
 * 목 API를 감싸 가족 요청을 센다. [gate]를 주면 만들기, 확인, 참여, 등록이 풀릴 때까지 기다린다.
 * 요청이 한 번만 가는지(AC-9, AC-20, AC-28) 확인한다.
 */
class CountingApi(
    val mock: MockApiClient,
    var gate: CompletableDeferred<Unit>? = null,
) : ApiClient by mock {
    var creates = 0
        private set
    var checks = 0
        private set
    var joins = 0
        private set
    var registers = 0
        private set
    val createdNames = mutableListOf<String>()
    val checkedCodes = mutableListOf<String>()

    override suspend fun createFamily(name: String): Family {
        creates += 1
        createdNames += name
        gate?.await()
        return mock.createFamily(name)
    }

    override suspend fun checkInvite(code: String): InviteCheck {
        checks += 1
        checkedCodes += code
        gate?.await()
        return mock.checkInvite(code)
    }

    override suspend fun joinFamily(
        familyId: String,
        code: String,
    ): Family {
        joins += 1
        gate?.await()
        return mock.joinFamily(familyId, code)
    }

    override suspend fun registerPet(
        familyId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): Pet {
        registers += 1
        gate?.await()
        return mock.registerPet(familyId, species, name, icon)
    }
}

/** 목 API를 감싸 초대 코드 만들기를 센다. 요청이 한 번만 가는지(#35 AC-6) 확인한다. */
class CountingInviteApi(
    val mock: MockApiClient,
) : ApiClient by mock {
    var creates = 0
        private set

    override suspend fun createInvite(familyId: String): Invite {
        creates += 1
        return mock.createInvite(familyId)
    }
}
