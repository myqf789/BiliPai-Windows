package com.android.purebilibili.feature.message

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.foldable.foldableHingePaneParallax
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.WindowHeightSizeClass
import com.android.purebilibili.core.util.WindowWidthSizeClass
import com.android.purebilibili.navigation3.BiliPaiNavKey

private sealed interface MessageRoute {
    data object Inbox : MessageRoute
    data class Conversation(
        val talkerId: Long,
        val sessionType: Int,
        val userName: String,
    ) : MessageRoute
}

@Composable
internal fun MessageCenterScreen(
    onBack: () -> Unit,
    onConversationVisibilityChanged: (Boolean) -> Unit,
    onTopItemClick: (MessageCenterDestination) -> Unit,
    onNavigateToVideo: (String) -> Unit,
    onOpenBilibiliLink: (String) -> Unit,
    onOpenConversationWindow: (BiliPaiNavKey.Chat, () -> Unit) -> Boolean,
) {
    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val latestConversationVisibilityChanged by rememberUpdatedState(onConversationVisibilityChanged)
    DisposableEffect(Unit) {
        onDispose { latestConversationVisibilityChanged(false) }
    }
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val hingeOrientation = adaptiveInfo.foldingFeature.hingeOrientation
    val windowSizeClass = LocalWindowSizeClass.current
    val compactHeight = windowSizeClass.heightSizeClass == WindowHeightSizeClass.Compact
    val isTabletop = adaptiveInfo.posture == AppFoldPosture.Tabletop
    val singlePane = compactHeight || isTabletop || windowSizeClass.widthSizeClass < WindowWidthSizeClass.Expanded

    key(accountIdentity) {
        val backStack = remember { mutableStateListOf<MessageRoute>(MessageRoute.Inbox) }
        val activeConversation = backStack.lastOrNull() as? MessageRoute.Conversation
        val hasConversation = activeConversation != null
        SideEffect { latestConversationVisibilityChanged(hasConversation) }
        val closeConversation: () -> Unit = {
            if (backStack.lastOrNull() is MessageRoute.Conversation) {
                backStack.removeAt(backStack.lastIndex)
            }
        }
        val openSession: (Long, Int, String) -> Unit = { talkerId, sessionType, userName ->
            val openInPane: () -> Unit = {
                val current = backStack.lastOrNull()
                val conversation = MessageRoute.Conversation(talkerId, sessionType, userName)
                if (current is MessageRoute.Conversation) {
                    if (current.talkerId != talkerId || current.sessionType != sessionType) {
                        backStack[backStack.lastIndex] = conversation
                    }
                } else {
                    backStack.add(conversation)
                }
            }
            if (!singlePane || !onOpenConversationWindow(
                    BiliPaiNavKey.Chat(talkerId, sessionType, userName),
                    openInPane,
                )
            ) {
                openInPane()
            }
        }

        if (singlePane) {
            val current = backStack.lastOrNull() ?: MessageRoute.Inbox
            if (current is MessageRoute.Conversation) {
                ChatScreen(
                    talkerId = current.talkerId,
                    sessionType = current.sessionType,
                    userName = current.userName.ifBlank { "用户${current.talkerId}" },
                    onBack = closeConversation,
                    onNavigateToVideo = onNavigateToVideo,
                    onOpenBilibiliLink = onOpenBilibiliLink,
                    showCloseButton = false,
                )
            } else {
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .focusGroup()
                ) {
                    InboxScreen(
                        onBack = onBack,
                        onTopItemClick = onTopItemClick,
                        onOpenLink = onOpenBilibiliLink,
                        paneWidth = maxWidth,
                        conversationWindowEnabled = true,
                        onSessionClick = openSession,
                    )
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                BoxWithConstraints(
                    Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                        .foldableHingePaneParallax(
                            side = com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide.Start,
                            isDualPane = true,
                            hingeOrientation = hingeOrientation,
                        )
                        .focusGroup()
                ) {
                    InboxScreen(
                        onBack = onBack,
                        onTopItemClick = onTopItemClick,
                        onOpenLink = onOpenBilibiliLink,
                        paneWidth = maxWidth,
                        conversationWindowEnabled = false,
                        onSessionClick = openSession,
                    )
                }
                AppHorizontalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .foldableHingePaneParallax(
                            side = com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide.End,
                            isDualPane = true,
                            hingeOrientation = hingeOrientation,
                        )
                        .focusGroup(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeConversation != null) {
                        ChatScreen(
                            talkerId = activeConversation.talkerId,
                            sessionType = activeConversation.sessionType,
                            userName = activeConversation.userName.ifBlank { "用户${activeConversation.talkerId}" },
                            onBack = closeConversation,
                            onNavigateToVideo = onNavigateToVideo,
                            onOpenBilibiliLink = onOpenBilibiliLink,
                            showCloseButton = true,
                        )
                    } else {
                        AppText(
                            text = com.android.purebilibili.feature.common.featureString("message_select_conversation", "选择一个会话"),
                            tapToCopyEnabled = false,
                        )
                    }
                }
            }
        }
    }
}
