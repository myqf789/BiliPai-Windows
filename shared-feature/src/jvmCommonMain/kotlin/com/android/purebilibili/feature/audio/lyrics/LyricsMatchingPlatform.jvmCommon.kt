package com.android.purebilibili.feature.audio.lyrics

import java.text.Normalizer

internal actual fun normalizeLyricUnicodeNfkc(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
