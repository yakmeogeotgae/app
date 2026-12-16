package app.yakmeogeotgae.core.data.family

/**
 * 마지막으로 본 가족의 ID(05-prompts 3-Android). 앱을 다시 열면 이 가족을 먼저 연다.
 * 앱은 설정 DataStore에 둔다(`DataStoreLastFamilyStore`, ADR-0010). 값은 가족 ID 하나다. 가족 이름은 남기지 않는다.
 * 구현은 실패를 던지지 않는다. 읽지 못하면 null이고, 쓰지 못하면 넘어간다. iOS `LastFamilyStore`와 같다.
 */
interface LastFamilyStore {
    /**
     * [clear]할 때마다 하나 는다. 로그아웃하거나 탈퇴하기 전에 시작한 요청이 늦게 끝나도
     * 마지막 가족을 다시 쓰지 않게 [FamilyRepository]가 요청 앞뒤의 값을 견준다(spec #36 AC-15).
     */
    val generation: Int

    suspend fun load(): String?

    suspend fun save(familyId: String)

    suspend fun clear()

    companion object {
        /** iOS `UserDefaultsLastFamilyStore.key`와 같다 */
        const val KEY = "lastFamilyId"
    }
}

/** 테스트와 프리뷰용. */
class InMemoryLastFamilyStore(
    @Volatile private var familyId: String? = null,
) : LastFamilyStore {
    @Volatile
    override var generation: Int = 0
        private set

    override suspend fun load(): String? = familyId

    override suspend fun save(familyId: String) {
        this.familyId = familyId
    }

    override suspend fun clear() {
        generation += 1
        familyId = null
    }
}
