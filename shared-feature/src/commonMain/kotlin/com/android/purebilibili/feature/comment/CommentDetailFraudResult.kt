package com.android.purebilibili.feature.comment

import com.android.purebilibili.data.model.CommentFraudStatus

data class CommentDetailFraudResult(
    val rpid: Long,
    val oid: Long,
    val type: Int,
    val message: String,
    val status: CommentFraudStatus,
)
