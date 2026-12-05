package com.android.purebilibili.feature.download

import java.text.Collator
import java.util.Locale

internal fun platformCompareDownloadTitles(a: String, b: String): Int {
    val collator = Collator.getInstance(Locale.CHINA)
    return collator.compare(a, b)
}
