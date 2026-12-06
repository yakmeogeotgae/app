package app.yakmeogeotgae.core.domain.json

import kotlinx.serialization.json.Json

/** 서버와 주고받는 JSON의 설정. 일시는 [ServerDateTimeSerializer]가 맡는다. */
object YakJSON {
    /** 없는 선택 필드는 null로 읽고 null인 필드는 쓰지 않는다. 모르는 키는 무시한다. */
    val json: Json =
        Json {
            explicitNulls = false
            ignoreUnknownKeys = true
        }
}
