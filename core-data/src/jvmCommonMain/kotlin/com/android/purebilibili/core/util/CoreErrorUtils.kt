package com.android.purebilibili.core.util

import java.io.EOFException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object ApiErrorCodes {
    const val SUCCESS = 0
    const val NOT_LOGIN = -101
    const val ACCOUNT_BANNED = -102
    const val CSRF_ERROR = -111
    const val NOT_MODIFIED = -304
    const val BAD_REQUEST = -400
    const val NOT_FOUND = -404
    const val TOO_MANY_REQUESTS = -412
    const val RISK_CONTROL = -352
    const val VIDEO_NOT_EXIST = 62002
    const val VIDEO_REVIEWING = 62004

    fun isLoginRequired(code: Int): Boolean = code == NOT_LOGIN
    fun isRateLimited(code: Int): Boolean = code == TOO_MANY_REQUESTS
    fun isRiskControlled(code: Int): Boolean = code == RISK_CONTROL
}

fun getApiErrorMessage(code: Int, defaultMessage: String? = null): String {
    return when (code) {
        ApiErrorCodes.SUCCESS -> "成功"
        ApiErrorCodes.NOT_LOGIN -> "请先登录"
        ApiErrorCodes.ACCOUNT_BANNED -> "账号已被封禁"
        ApiErrorCodes.CSRF_ERROR -> "CSRF 验证失败，请重新登录"
        ApiErrorCodes.BAD_REQUEST -> "请求参数错误"
        ApiErrorCodes.NOT_FOUND -> "内容不存在"
        ApiErrorCodes.TOO_MANY_REQUESTS -> "请求过于频繁，请稍后重试"
        ApiErrorCodes.RISK_CONTROL -> "触发风控，请稍后重试"
        ApiErrorCodes.VIDEO_NOT_EXIST -> "视频不存在或已删除"
        ApiErrorCodes.VIDEO_REVIEWING -> "视频审核中"
        else -> defaultMessage ?: "未知错误 ($code)"
    }
}

private val CJK_CHAR_REGEX = Regex("[\\u4E00-\\u9FFF]")

fun Throwable.toUserFriendlyMessage(fallback: String = "操作失败，请稍后重试"): String {
    val raw = message?.trim().orEmpty()
    val lower = raw.lowercase()
    return when {
        this is UnknownHostException || "unable to resolve host" in lower ->
            "网络未连接，请检查网络设置"
        this is SocketTimeoutException || "timeout" in lower || "timed out" in lower ->
            "网络请求超时，请稍后重试"
        this is ConnectException || "failed to connect" in lower || "connection refused" in lower ->
            "无法连接服务器，请稍后重试"
        this is SSLException || ("ssl" in lower && "handshake" in lower) ->
            "安全连接失败，请检查网络环境"
        this is EOFException || "connection reset" in lower || "stream was reset" in lower ->
            "网络连接已中断，请重试"
        raw.isNotBlank() && CJK_CHAR_REGEX.containsMatchIn(raw) -> raw
        else -> fallback
    }
}
