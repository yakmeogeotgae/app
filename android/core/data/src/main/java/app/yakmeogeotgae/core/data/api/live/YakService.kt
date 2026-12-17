package app.yakmeogeotgae.core.data.api.live

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Url

/**
 * `shared/openapi.yaml`의 요청. 경로와 본문은 [LiveApiClient]가 만든다.
 * 응답의 모양과 오류는 한곳에서 읽으므로 본문을 그대로 받는다.
 */
internal interface YakService {
    @GET
    suspend fun get(
        @Url path: String,
        @Header("Authorization") authorization: String?,
    ): Response<ResponseBody>

    @POST
    suspend fun post(
        @Url path: String,
        @Header("Authorization") authorization: String?,
        @Body body: RequestBody,
    ): Response<ResponseBody>

    @PUT
    suspend fun put(
        @Url path: String,
        @Header("Authorization") authorization: String?,
        @Body body: RequestBody,
    ): Response<ResponseBody>

    @PATCH
    suspend fun patch(
        @Url path: String,
        @Header("Authorization") authorization: String?,
        @Body body: RequestBody,
    ): Response<ResponseBody>

    @HTTP(method = "DELETE", hasBody = true)
    suspend fun delete(
        @Url path: String,
        @Header("Authorization") authorization: String?,
        @Body body: RequestBody,
    ): Response<ResponseBody>
}
