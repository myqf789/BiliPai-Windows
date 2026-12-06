package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.DynamicFeedData
import com.android.purebilibili.data.model.response.DynamicFeedResponse
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopDynamicFeedRecoveryTest {

    @Test
    fun `shouldRefreshWebRiskForDynamicError triggers once for logged-in risk or auth codes`() {
        assertTrue(shouldRefreshWebRiskForDynamicError(attempt = 1, code = -352, message = "", isLoggedIn = true))
        assertTrue(shouldRefreshWebRiskForDynamicError(attempt = 1, code = -412, message = "", isLoggedIn = true))
        assertTrue(shouldRefreshWebRiskForDynamicError(attempt = 1, code = -101, message = "", isLoggedIn = true))
        assertFalse(shouldRefreshWebRiskForDynamicError(attempt = 2, code = -352, message = "", isLoggedIn = true))
        assertFalse(shouldRefreshWebRiskForDynamicError(attempt = 1, code = -352, message = "", isLoggedIn = false))
    }

    @Test
    fun `shouldRefreshWebRiskForDynamicException triggers once on 403 or 412 HttpException when logged in`() {
        val err412 = HttpException(Response.error<String>(412, "precondition".toResponseBody("text/plain".toMediaType())))
        val err403 = HttpException(Response.error<String>(403, "forbidden".toResponseBody("text/plain".toMediaType())))
        val err404 = HttpException(Response.error<String>(404, "not found".toResponseBody("text/plain".toMediaType())))

        assertTrue(shouldRefreshWebRiskForDynamicException(attempt = 1, error = err412, isLoggedIn = true))
        assertTrue(shouldRefreshWebRiskForDynamicException(attempt = 1, error = err403, isLoggedIn = true))
        assertFalse(shouldRefreshWebRiskForDynamicException(attempt = 2, error = err412, isLoggedIn = true))
        assertFalse(shouldRefreshWebRiskForDynamicException(attempt = 1, error = err404, isLoggedIn = true))
        assertFalse(shouldRefreshWebRiskForDynamicException(attempt = 1, error = err412, isLoggedIn = false))
    }

    @Test
    fun `DynamicFeedPageDataSource maps non-retryable risk error to friendly message when guest`() = runBlocking {
        val result = DynamicFeedPageDataSource.fetch {
            DynamicFeedResponse(code = -352, message = "风控拦截", data = DynamicFeedData())
        }
        assertTrue(result.isFailure)
        assertEquals("触发风控，请稍后重试", result.exceptionOrNull()?.message)
    }
}
