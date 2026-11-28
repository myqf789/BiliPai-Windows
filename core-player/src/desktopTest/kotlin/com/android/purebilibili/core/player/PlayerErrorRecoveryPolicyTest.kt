package com.android.purebilibili.core.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlayerErrorRecoveryPolicyTest {

    @Test
    fun `network error prefers CDN switch when alternatives remain`() {
        assertTrue(isNetworkPlaybackError(PlaybackErrorCode.IO_NETWORK_CONNECTION_TIMEOUT))
        assertTrue(isNetworkPlaybackError(PlaybackErrorKind.NETWORK))
        assertFalse(isNetworkPlaybackError(PlaybackErrorCode.DECODER_INIT_FAILED))

        val action = decidePlayerErrorRecovery(
            errorCode = PlaybackErrorCode.IO_BAD_HTTP_STATUS,
            hasCdnAlternatives = true,
            retryCount = 0,
            maxRetries = 3,
            cdnSwitchCount = 0,
            maxCdnSwitches = 2,
            isDecoderLikeFailure = false,
        )
        assertEquals(PlayerErrorRecoveryAction.SWITCH_CDN, action)
    }

    @Test
    fun `network error retries with backoff budget when CDN alternatives exhausted`() {
        val retry = decidePlayerErrorRecovery(
            errorKind = PlaybackErrorKind.NETWORK,
            hasCdnAlternatives = true,
            retryCount = 1,
            maxRetries = 3,
            cdnSwitchCount = 2,
            maxCdnSwitches = 2,
        )
        val exhausted = decidePlayerErrorRecovery(
            errorKind = PlaybackErrorKind.NETWORK,
            hasCdnAlternatives = true,
            retryCount = 3,
            maxRetries = 3,
            cdnSwitchCount = 2,
            maxCdnSwitches = 2,
        )
        assertEquals(PlayerErrorRecoveryAction.RETRY_NETWORK, retry)
        assertEquals(PlayerErrorRecoveryAction.GIVE_UP, exhausted)
    }

    @Test
    fun `detects desktop d3d11va and hwdec failures as decoder-like and falls back`() {
        assertTrue(isDecoderLikeFailure("hwdec d3d11va initialization failed", null))
        assertTrue(isDecoderLikeFailure("dxva2 decoder error", null))

        val fallback = decidePlayerErrorRecovery(
            errorKind = PlaybackErrorKind.DECODER,
            hasCdnAlternatives = false,
            retryCount = 0,
            maxRetries = 3,
            cdnSwitchCount = 0,
            maxCdnSwitches = 2,
        )
        assertEquals(PlayerErrorRecoveryAction.RETRY_DECODER_FALLBACK, fallback)
    }

    @Test
    fun `premium audio failure immediately falls back to standard audio`() {
        val action = decidePlayerErrorRecovery(
            errorCode = PlaybackErrorCode.AUDIO_TRACK_INIT_FAILED,
            hasCdnAlternatives = true,
            retryCount = 0,
            maxRetries = 3,
            cdnSwitchCount = 0,
            maxCdnSwitches = 2,
            isDecoderLikeFailure = false,
            isPremiumAudioFailure = true,
        )
        assertEquals(PlayerErrorRecoveryAction.FALLBACK_PREMIUM_AUDIO, action)
    }
}
