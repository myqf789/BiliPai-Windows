package com.android.purebilibili.feature.live

fun liveMatchPlaybackBvid(url: String): String? =
    Regex("(?:^|/)BV[0-9A-Za-z]{10}(?=$|[/?#])").find(url)?.value?.substringAfterLast('/')

fun liveMatchImageUrl(url: String): String = when {
    url.startsWith("//") -> "https:$url"
    url.startsWith("/") -> "https://i0.hdslb.com$url"
    url.startsWith("http://") -> "https://" + url.removePrefix("http://")
    else -> url
}
