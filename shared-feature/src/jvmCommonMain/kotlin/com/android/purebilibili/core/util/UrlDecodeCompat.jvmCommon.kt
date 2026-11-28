package com.android.purebilibili.core.util

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

actual fun decodeUrlComponentCompat(value: String): String =
    URLDecoder.decode(value, StandardCharsets.UTF_8.name())

actual fun encodeUrlComponentCompat(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

fun decodeUrlComponentCompat(value: String, charset: Charset): String =
    URLDecoder.decode(value, charset.name())

fun encodeUrlComponentCompat(value: String, charset: Charset): String =
    URLEncoder.encode(value, charset.name()).replace("+", "%20")
