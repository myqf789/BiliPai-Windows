package com.android.purebilibili.feature.download

fun selectAllBatchDownloadCandidates(
    candidates: List<BatchDownloadCandidate>
): List<BatchDownloadCandidate> = candidates.map { it.copy(selected = true) }

fun invertBatchDownloadCandidateSelection(
    candidates: List<BatchDownloadCandidate>
): List<BatchDownloadCandidate> = candidates.map { it.copy(selected = !it.selected) }

fun selectOnlyUndownloadedBatchCandidates(
    candidates: List<BatchDownloadCandidate>,
    downloadedIds: Set<String>
): List<BatchDownloadCandidate> {
    return candidates.map { candidate ->
        candidate.copy(selected = candidate.id !in downloadedIds)
    }
}

fun canConfirmBatchDownload(
    candidates: List<BatchDownloadCandidate>
): Boolean = candidates.any { it.selected }
