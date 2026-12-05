package com.android.purebilibili.feature.audio.player

import android.os.Bundle

fun BackgroundAudioSnapshot.toAudioBundle(): Bundle = Bundle().apply {
    val json = backgroundAudioJson.encodeToString(BackgroundAudioSnapshot.serializer(), this@toAudioBundle)
    require(json.toByteArray(Charsets.UTF_8).size <= 256 * 1024) { "Audio queue exceeds transfer budget" }
    putString(AUDIO_PAYLOAD, json)
}

fun Bundle.audioSnapshot(): BackgroundAudioSnapshot? = getString(AUDIO_PAYLOAD)?.let {
    runCatching { backgroundAudioJson.decodeFromString(BackgroundAudioSnapshot.serializer(), it) }.getOrNull()
}
