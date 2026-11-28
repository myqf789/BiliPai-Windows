package com.android.purebilibili.core.util

import android.net.Uri

/** Android Uri overload for [BilibiliUrlParser]. */
fun BilibiliUrlParser.parseUri(uri: Uri?): BilibiliUrlParser.ParseResult {
    if (uri == null) return BilibiliUrlParser.ParseResult()
    return parseDeepLink(uri.toString())
}
