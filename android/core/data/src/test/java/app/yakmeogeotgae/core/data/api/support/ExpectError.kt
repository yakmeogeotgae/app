package app.yakmeogeotgae.core.data.api.support

import app.yakmeogeotgae.core.data.api.ApiError
import org.junit.Assert.assertEquals
import org.junit.Assert.fail

/** `block`이 `expected`와 같은 [ApiError]를 던지는지 본다. */
suspend fun expectError(
    expected: ApiError,
    block: suspend () -> Unit,
) {
    try {
        block()
    } catch (e: ApiError) {
        assertEquals(expected, e)
        return
    }
    fail("$expected 를 던지지 않았다")
}
