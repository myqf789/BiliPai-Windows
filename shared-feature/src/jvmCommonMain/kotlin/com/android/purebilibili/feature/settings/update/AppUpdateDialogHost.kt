package com.android.purebilibili.feature.settings

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import kotlinx.coroutines.launch
import java.io.File

internal fun currentGithubReleaseDownloadUrl(): String =
    "https://github.com/${CoreFeatureRuntime.githubRepoSlug}/releases/latest"

internal fun currentGithubTestDownloadUrl(): String =
    "https://github.com/${CoreFeatureRuntime.githubRepoSlug}/releases"

/** Owns update state and delegates rendering to the active theme's native dialog. */
@Composable
fun AppUpdateDialogHost(
    update: AppUpdateCheckResult,
    showReleaseNotesOnly: Boolean = false,
    onDismissRequest: () -> Unit,
) {
    val context = LocalPlatformContext.current
    val uriHandler = LocalUriHandler.current
    val preferredAsset = remember(update.assets) { selectPreferredAppUpdateAsset(update.assets) }
    val expectedSha256 = remember(preferredAsset, update.buildMetadata) {
        preferredAsset?.let { resolveAppUpdateExpectedSha256(it, update.buildMetadata) }
    }
    val downloadState by remember(context, update.latestVersion, expectedSha256) {
        AppUpdateDownloadCoordinator.observeState(
            context = context,
            releaseVersion = update.latestVersion,
            checksumProvided = expectedSha256 != null,
        )
    }.collectAsStateWithLifecycle(initialValue = AppUpdateDownloadState())
    val mirrorPreference = rememberAppUpdateMirrorPreference()
    var mirrorSource by remember(mirrorPreference.source) { mutableStateOf(mirrorPreference.source) }
    var editCustomMirror by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val contentScrollState = rememberScrollState()

    fun installIfReady(): Boolean {
        val completedFile = downloadState.filePath
            ?.takeIf { downloadState.status == AppUpdateDownloadStatus.COMPLETED }
            ?.let(::File)
            ?.takeIf(File::exists)
            ?: return false
        val action = installDownloadedAppUpdate(context, completedFile)
        if (action == AppUpdateInstallAction.OPEN_UNKNOWN_SOURCES_SETTINGS) {
            PlatformToastBridge.show(context, "请先允许安装未知来源应用")
        }
        return true
    }

    fun startMirrorDownload(customPrefix: String) {
        val asset = preferredAsset ?: return
        val mirrorUrl = resolveAppUpdateMirrorUrl(mirrorSource, customPrefix, asset.downloadUrl)
        if (mirrorUrl == null || !isAppUpdateSha256(expectedSha256)) {
            PlatformToastBridge.show(context, "此版本无法校验镜像下载，请使用 GitHub 下载")
            return
        }
        AppUpdateDownloadCoordinator.enqueue(
            context = context,
            asset = asset,
            releaseVersion = update.latestVersion,
            expectedSha256 = expectedSha256,
            mirrorUrl = mirrorUrl,
        )
        scope.launch { contentScrollState.animateScrollTo(0) }
    }

    val onPrimaryAction: () -> Unit = {
        if (!installIfReady()) {
            if (preferredAsset != null) {
                val primaryMirrorUrl = resolvePrimaryAppUpdateMirrorUrl(
                    mirrorEnabled = mirrorPreference.enabled,
                    source = mirrorSource,
                    customPrefix = mirrorPreference.customPrefix,
                    assetUrl = preferredAsset.downloadUrl,
                    expectedSha256 = expectedSha256,
                )
                AppUpdateDownloadCoordinator.enqueue(
                    context = context,
                    asset = preferredAsset,
                    releaseVersion = update.latestVersion,
                    expectedSha256 = expectedSha256,
                    mirrorUrl = primaryMirrorUrl,
                )
            } else {
                uriHandler.openUri(update.releaseUrl)
            }
        }
    }
    val dialogState = AppUpdateDialogState(
        update = update,
        downloadState = downloadState,
        preferredAssetName = preferredAsset?.name,
        hasAsset = preferredAsset != null,
        showReleaseNotesOnly = showReleaseNotesOnly,
        mirrorEnabled = mirrorPreference.enabled,
        mirrorSource = mirrorSource,
    )
    val actions = AppUpdateDialogActions(
        onPrimaryAction = onPrimaryAction,
        onCancelDownload = { AppUpdateDownloadCoordinator.cancel(context) },
        onOpenRelease = { uriHandler.openUri(currentGithubReleaseDownloadUrl()) },
        onOpenTestRelease = { uriHandler.openUri(currentGithubTestDownloadUrl()) },
        onMirrorSelect = { mirrorSource = it },
        onMirrorAction = {
            if (mirrorSource == AppUpdateMirror.CUSTOM && mirrorPreference.customPrefix.isEmpty()) {
                editCustomMirror = true
            } else {
                startMirrorDownload(mirrorPreference.customPrefix)
            }
        },
        onDismissRequest = onDismissRequest,
    )

    when (LocalAppUiStyle.current) {
        AppUiStyle.MATERIAL3 -> Material3AppUpdateDialog(dialogState, actions, contentScrollState)
        AppUiStyle.MIUIX -> MiuixAppUpdateDialog(dialogState, actions, contentScrollState)
    }
    if (editCustomMirror) {
        AppUpdateCustomMirrorDialog(
            initialPrefix = mirrorPreference.customPrefix,
            onConfirm = { prefix ->
                editCustomMirror = false
                scope.launch { SettingsManager.setAppUpdateCustomMirror(context, prefix, useAsDefault = false) }
                startMirrorDownload(prefix)
            },
            onDismiss = { editCustomMirror = false },
        )
    }
}
