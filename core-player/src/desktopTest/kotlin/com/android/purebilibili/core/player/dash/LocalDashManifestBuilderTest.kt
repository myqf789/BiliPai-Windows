package com.android.purebilibili.core.player.dash

import com.android.purebilibili.core.player.policy.PlaybackQualityMode
import com.android.purebilibili.data.model.response.DashAudio
import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.data.model.response.SegmentBase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LocalDashManifestBuilderTest {

    @Test
    fun `builds valid static MPD XML with pure Kotlin ISO duration and escaped URLs`() {
        val video = DashVideo(
            id = 80,
            baseUrl = "https://upos-sz-mirrorcos.bilivideo.com/v.m4s?a=1&b=2",
            bandwidth = 2_500_000,
            mimeType = "video/mp4",
            codecs = "avc1.640028",
            width = 1920,
            height = 1080,
            frameRate = "60",
            segmentBase = SegmentBase(initialization = "0-987", indexRange = "988-1450"),
        )
        val audio = DashAudio(
            id = 30280,
            baseUrl = "https://upos-sz-mirrorcos.bilivideo.com/a.m4s?x=\"1\"&y=<2>",
            bandwidth = 192_000,
            mimeType = "audio/mp4",
            codecs = "mp4a.40.2",
            segmentBase = SegmentBase(initialization = "0-712", indexRange = "713-1120"),
        )

        val manifest = buildLocalDashManifest(
            durationMs = 123_456L,
            minBufferTimeMs = 1_505L,
            videoTracks = listOf(video),
            audioTracks = listOf(audio),
        )

        assertTrue(manifest.contains("""mediaPresentationDuration="PT123.456S""""))
        assertTrue(manifest.contains("""minBufferTime="PT1.505S""""))
        assertTrue(manifest.contains("""<AdaptationSet contentType="video" mimeType="video/mp4">"""))
        assertTrue(manifest.contains("""<AdaptationSet contentType="audio" mimeType="audio/mp4">"""))
        assertTrue(manifest.contains("""<BaseURL>https://upos-sz-mirrorcos.bilivideo.com/v.m4s?a=1&amp;b=2</BaseURL>"""))
        assertTrue(manifest.contains("""<BaseURL>https://upos-sz-mirrorcos.bilivideo.com/a.m4s?x=&quot;1&quot;&amp;y=&lt;2&gt;</BaseURL>"""))
        assertTrue(manifest.contains("""<SegmentBase indexRange="988-1450">"""))
        assertTrue(manifest.contains("""<Initialization range="0-987"/>"""))
        assertFalse(manifest.contains("PT123,456S"))
    }

    @Test
    fun `handles zero or negative duration and omits empty adaptation sets`() {
        val manifest = buildLocalDashManifest(
            durationMs = -500L,
            minBufferTimeMs = 50L,
            videoTracks = emptyList(),
            audioTracks = emptyList(),
        )

        assertTrue(manifest.contains("""mediaPresentationDuration="PT0.000S""""))
        assertTrue(manifest.contains("""minBufferTime="PT0.050S""""))
        assertFalse(manifest.contains("<AdaptationSet"))
        assertEquals(PlaybackQualityMode.AUTO, PlaybackQualityMode.fromQualityId(0))
        assertEquals(PlaybackQualityMode.LOCKED(80), PlaybackQualityMode.fromQualityId(80))
    }
}
