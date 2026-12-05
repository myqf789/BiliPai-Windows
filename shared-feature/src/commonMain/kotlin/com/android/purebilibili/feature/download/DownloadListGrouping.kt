package com.android.purebilibili.feature.download

sealed interface DownloadListEntry {
    val key: String
    val tasks: List<DownloadTask>

    data class Single(val task: DownloadTask) : DownloadListEntry {
        override val key: String get() = task.id
        override val tasks: List<DownloadTask> get() = listOf(task)
    }

    data class MultiPartGroup(
        val bvid: String,
        val groupTitle: String,
        override val tasks: List<DownloadTask>,
        val groupKey: String = bvid,
        val isCollectionGroup: Boolean = false,
        val groupTypeBadge: String = "分P",
    ) : DownloadListEntry {
        override val key: String get() = "group_$groupKey"
        val primaryTask: DownloadTask get() = tasks.first()
    }
}

fun resolveDownloadGroupBucketKey(task: DownloadTask): String? {
    val explicit = task.groupKey?.trim()?.takeIf { it.isNotEmpty() }
    val base = explicit ?: task.bvid.trim().takeIf { it.isNotEmpty() }?.let { "bvid:$it" } ?: return null
    return if (task.isAudioOnly && !base.endsWith(":audio") && !base.startsWith("bangumi-audio:")) {
        "$base:audio"
    } else {
        base
    }
}

fun resolveMultiPartGroupTitle(tasks: List<DownloadTask>): String {
    val explicit = tasks.firstNotNullOfOrNull { it.groupTitle?.trim()?.takeIf(String::isNotEmpty) }
    if (explicit != null) return explicit
    val first = tasks.firstOrNull() ?: return ""
    val rawTitle = first.title.trim()
    val label = first.episodeLabel?.trim().orEmpty()
    if (label.isNotEmpty()) {
        for (separator in listOf(" - ", " · ")) {
            val suffix = "$separator$label"
            if (rawTitle.endsWith(suffix) && rawTitle.length > suffix.length) {
                return rawTitle.removeSuffix(suffix).trim()
            }
        }
    }
    return rawTitle
}
