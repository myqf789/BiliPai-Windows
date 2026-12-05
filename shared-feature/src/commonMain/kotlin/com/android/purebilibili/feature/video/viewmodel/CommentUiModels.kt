package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.data.model.CommentFraudStatus
import com.android.purebilibili.data.model.response.CommentMainListContinuation
import com.android.purebilibili.data.model.response.ReplyData
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyPage
import com.android.purebilibili.data.model.response.ReplyPageControl
import com.android.purebilibili.data.model.response.ReplyVoteCard
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

const val VIDEO_COMMENT_TYPE = 1
internal const val SUB_REPLY_PAGE_SIZE = 20

// 评论排序模式：只保留最热和最新。
enum class CommentSortMode(val apiMode: Int, val label: String) {
    HOT(3, "最热"),
    NEWEST(2, "最新");

    companion object {
        fun fromApiMode(mode: Int): CommentSortMode = entries.find { it.apiMode == mode } ?: HOT
    }
}

data class CommentSubjectKey(
    val oid: Long,
    val type: Int = VIDEO_COMMENT_TYPE,
) {
    val isValid: Boolean get() = oid > 0L && type > 0
}

internal fun shouldApplyCommentSubjectResult(
    expectedSubject: CommentSubjectKey,
    currentSubject: CommentSubjectKey,
): Boolean {
    return expectedSubject.isValid && expectedSubject == currentSubject
}

internal fun shouldApplySubReplyResult(
    expectedSubject: CommentSubjectKey,
    expectedRootId: Long,
    currentSubject: CommentSubjectKey,
    activeRootId: Long?,
    conversationActive: Boolean,
): Boolean {
    return shouldApplyCommentSubjectResult(expectedSubject, currentSubject) &&
        expectedRootId > 0L &&
        activeRootId == expectedRootId &&
        !conversationActive
}

internal fun shouldApplyConversationReplyResult(
    expectedSubject: CommentSubjectKey,
    expectedRootId: Long,
    expectedDialogId: Long,
    currentSubject: CommentSubjectKey,
    activeRootId: Long?,
    activeDialogId: Long?,
): Boolean {
    return shouldApplyCommentSubjectResult(expectedSubject, currentSubject) &&
        expectedRootId > 0L &&
        expectedDialogId > 0L &&
        activeRootId == expectedRootId &&
        activeDialogId == expectedDialogId
}

// 评论状态
data class CommentUiState(
    val replies: ImmutableList<ReplyItem> = persistentListOf(),
    val voteCard: ReplyVoteCard? = null,
    val pageControl: ReplyPageControl? = null,
    val isRepliesLoading: Boolean = false,
    val isRepliesRefreshing: Boolean = false,
    val replyCount: Int = 0,
    // Null means unknown; a known zero is valid and must not fall back to stale detail metadata.
    val replyCountSubject: CommentSubjectKey? = null,
    val replyCountIsAuthoritative: Boolean = false,
    val repliesError: String? = null,
    val commentReadBlocked: Boolean = false,
    val isRepliesEnd: Boolean = false,
    val nextPage: Int = 1,
    // 排序状态
    val sortMode: CommentSortMode = CommentSortMode.HOT,
    val upMid: Long = 0,  // UP 主 mid，用于标识评论身份
    // [新增] 评论交互状态
    val isSending: Boolean = false,
    val replyTarget: ReplyItem? = null,  // 回复目标评论（为空则是一级评论）
    val composerDrafts: CommentComposerDraftState = CommentComposerDraftState(),
    val likedComments: ImmutableSet<Long> = persistentSetOf(),  // 已点赞的评论 rpid 集合
    val hatedComments: ImmutableSet<Long> = persistentSetOf(),   // 已点踩的评论 rpid 集合
    // [新增] 删除与动画状态
    val dissolvingIds: ImmutableSet<Long> = persistentSetOf(), // 正在播放消散动画的评论 ID
    // [新增] 当前登录用户 Mid (直接暴露以便 UI 判断是否显示删除按钮)
    val currentMid: Long = 0,
    // [新增] 评论输入控制
    val rootInputHint: String = "进来唠会嗑呗~",
    val childInputHint: String = "回复一下吧~",
    val canInputComment: Boolean = true,
    val showUpFlag: Boolean = false,
    val pinnedReplyIds: ImmutableSet<Long> = persistentSetOf(),
    val grpcNextOffset: String? = null,
    val mainListContinuation: CommentMainListContinuation? = null,
    // [新增] 评论反诈检测状态
    val isDetectingFraud: Boolean = false,
    val fraudDetectResult: CommentFraudStatus? = null,
    val fraudDetectRpid: Long = 0,  // 被检测的评论 rpid
)

// 二级评论状态 (从 VideoPlaybackViewModel 移过来)
data class SubReplyUiState(
    val sortMode: SubReplySortMode = SubReplySortMode.TIME,
    val visible: Boolean = false,
    val rootReply: ReplyItem? = null,
    val items: ImmutableList<ReplyItem> = persistentListOf(),
    val baseItems: ImmutableList<ReplyItem> = persistentListOf(),
    val totalCount: Int = 0,
    val isLoading: Boolean = false,
    val page: Int = 1,
    val isRefreshing: Boolean = false,
    val basePage: Int = 1,
    val isEnd: Boolean = false,
    val baseIsEnd: Boolean = false,
    val error: String? = null,
    val upMid: Long = 0,
    val grpcNextOffset: String? = null,
    val baseGrpcNextOffset: String? = null,
    val retryRequest: SubReplyPageRequest? = null,
    val conversationAnchor: ReplyItem? = null,
    val targetReplyId: Long = 0,
    // [新增] 消散动画状态
    val dissolvingIds: ImmutableSet<Long> = persistentSetOf(),
) {
    val threadRootId: Long
        get() = rootReply?.rpid?.takeIf { it > 0L }
            ?: items.firstOrNull { it.root > 0L }?.root
            ?: baseItems.firstOrNull { it.root > 0L }?.root
            ?: 0L
}

// 楼中楼计数与末页判定规则已下沉 core-data；原包入口保留为同签名委托。
internal fun resolveSubReplyRemoteTotalCount(
    data: ReplyData,
    rootReply: ReplyItem? = null,
): Int = com.android.purebilibili.data.repository.resolveSubReplyRemoteTotalCount(data, rootReply)

internal fun resolveSubReplyLoadedTotalCount(
    rootReply: ReplyItem?,
    loadedReplyCount: Int,
    remoteReplyCount: Int,
    previousTotalCount: Int = 0,
): Int = com.android.purebilibili.data.repository.resolveSubReplyLoadedTotalCount(
    rootReply, loadedReplyCount, remoteReplyCount, previousTotalCount,
)

internal fun resolveSubReplyPageEnd(
    cursorIsEnd: Boolean,
    fetchedReplyCount: Int,
    loadedReplyCount: Int,
    remoteReplyCount: Int,
    requestedPage: Int = 1,
    pageSize: Int = SUB_REPLY_PAGE_SIZE,
    restPage: ReplyPage = ReplyPage(),
): Boolean = com.android.purebilibili.data.repository.resolveSubReplyPageEnd(
    cursorIsEnd, fetchedReplyCount, loadedReplyCount, remoteReplyCount, requestedPage, pageSize, restPage,
)

internal fun resolveRoutedCommentRootReply(
    loadedReplies: List<ReplyItem>,
    remoteData: ReplyData?,
    rootReplyId: Long,
): ReplyItem? {
    if (rootReplyId <= 0L) return null
    return loadedReplies.firstOrNull { it.rpid == rootReplyId }
        ?: remoteData?.root?.takeIf { it.rpid == rootReplyId }
}

internal fun shouldStartRoutedSubReplyOpen(
    rootReplyId: Long,
    currentAid: Long,
): Boolean {
    return rootReplyId > 0L && currentAid > 0L
}

// [新增] 全量评论搜索加载状态
data class FullCommentSearchUiState(
    val isLoading: Boolean = false,
    val loadedCount: Int = 0,
    val totalCount: Int = 0,
    val isReady: Boolean = false,
    val error: String? = null,
    val isComplete: Boolean = false,
)
