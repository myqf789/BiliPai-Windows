package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.BuvidManager
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.DynamicFeedResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

object DynamicFeedPageDataSource {
    suspend fun fetch(
        request: suspend () -> DynamicFeedResponse
    ): Result<DynamicFeedResponse> {
        TokenManager.awaitRestore()
        val isLoggedIn = !TokenManager.sessDataCache.isNullOrBlank()
        if (isLoggedIn) {
            try {
                BuvidManager.ensureWebRiskCookies(forceRefresh = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
        var lastError: Throwable? = null
        for (attempt in 1..DYNAMIC_FETCH_MAX_ATTEMPTS) {
            try {
                val response = request()
                if (response.code == 0) {
                    return Result.success(response)
                }
                if (shouldRefreshWebRiskForDynamicError(attempt, response.code, response.message, isLoggedIn)) {
                    refreshWebRiskBeforeRetry()
                    delay(resolveDynamicRetryDelayMs(attempt))
                    continue
                }
                val shouldRetry = attempt < DYNAMIC_FETCH_MAX_ATTEMPTS &&
                    isRetryableDynamicApiError(response.code, response.message)
                if (shouldRetry) {
                    delay(resolveDynamicRetryDelayMs(attempt))
                    continue
                }
                val message = resolveBiliApiFriendlyErrorMessage(response.code, response.message)
                return Result.failure(ContentRequestException(response.code, message))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                lastError = error
                if (shouldRefreshWebRiskForDynamicException(attempt, error, isLoggedIn)) {
                    refreshWebRiskBeforeRetry()
                    delay(resolveDynamicRetryDelayMs(attempt))
                    continue
                }
                val shouldRetry = attempt < DYNAMIC_FETCH_MAX_ATTEMPTS &&
                    isRetryableDynamicException(error)
                if (shouldRetry) {
                    delay(resolveDynamicRetryDelayMs(attempt))
                    continue
                }
                val message = resolveBiliApiFriendlyErrorMessage(code = -1, message = error.message.orEmpty())
                return Result.failure(Exception(message, error))
            }
        }
        val message = resolveBiliApiFriendlyErrorMessage(code = -1, message = lastError?.message.orEmpty())
        return Result.failure(Exception(message, lastError))
    }

    private suspend fun refreshWebRiskBeforeRetry() {
        WbiKeyManager.invalidateCache()
        try {
            WbiKeyManager.refreshKeys()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
        }
        try {
            BuvidManager.ensureWebRiskCookies(forceRefresh = true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
        }
    }
}
