package com.android.purebilibili.feature.dynamic.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.purebilibili.core.ui.components.AppListItem
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.SessionItem
import com.android.purebilibili.feature.message.InboxUserInfoResolver
import com.android.purebilibili.feature.message.UserBasicInfo

internal data class DynamicShareSessionPresentation(
    val name: String,
    val avatarUrl: String,
    val resolvingUserInfo: Boolean,
)

internal fun resolveDynamicShareSessionPresentation(
    session: SessionItem,
    userInfo: UserBasicInfo?,
    resolvingUserInfo: Boolean,
): DynamicShareSessionPresentation {
    if (session.session_type != 1) {
        return DynamicShareSessionPresentation(
            name = session.group_name.trim().ifBlank { "群聊 ${session.talker_id}" },
            avatarUrl = session.group_cover,
            resolvingUserInfo = false,
        )
    }
    return DynamicShareSessionPresentation(
        name = if (resolvingUserInfo) {
            session.account_info?.name.orEmpty().trim().ifBlank { "正在获取用户资料…" }
        } else {
            InboxUserInfoResolver.resolveDisplayName(userInfo, session)
        },
        avatarUrl = InboxUserInfoResolver.resolveDisplayAvatar(userInfo, session),
        resolvingUserInfo = resolvingUserInfo,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
actual fun DynamicShareToMessageDialog(
    item: DynamicItem,
    onDismiss: () -> Unit,
    onResult: (Boolean, String) -> Unit,
) {
    com.android.purebilibili.feature.share.ContentMessageShareSheet(
        payload = com.android.purebilibili.feature.share.buildDynamicContentSharePayload(item),
        onDismiss = onDismiss,
        onSuccess = { onResult(true, "已分享给 $it 人") },
    )
}

@Composable
internal fun DynamicShareSessionRow(
    presentation: DynamicShareSessionPresentation,
    sending: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AppListItem(
        headlineContent = { AppText(presentation.name) },
        supportingContent = when {
            sending -> ({ AppText("发送中…") })
            presentation.resolvingUserInfo -> ({ AppText("昵称和头像加载中") })
            else -> null
        },
        leadingContent = presentation.avatarUrl.takeIf(String::isNotBlank)?.let { avatar ->
            {
                AsyncImage(
                    model = avatar,
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            }
        },
        modifier = Modifier.appActionClickable(enabled = enabled, onClick = onClick),
    )
}
