package com.android.purebilibili.feature.nearby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 桌面端设备接力宿主：提供设备列表、配对二维码/文件选图扫码、远端正在播放提示与入站/出站接续流转界面。
 */
@Composable
fun NearbyHandoffHost(
    onOpenVideo: (NearbyVideo) -> Unit,
    readCurrentMedia: () -> NearbyVideo? = { null },
    pauseCurrentMedia: () -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val context = LocalPlatformContext.current
    val runtime = remember(context) { NearbyHandoffRuntime.getInstance(context) }
    val session = runtime.session
    val scope = rememberCoroutineScope()
    val state by session.state.collectAsStateWithLifecycle()
    val ready by runtime.ready.collectAsStateWithLifecycle()
    val enabled by runtime.enabled.collectAsStateWithLifecycle()
    val autoAcceptTrusted by runtime.autoAcceptTrusted.collectAsStateWithLifecycle()
    val dismissedRemoteKeys by runtime.dismissedRemoteKeys.collectAsStateWithLifecycle()
    val hostToken = remember { Any() }

    var panelOpen by remember { mutableStateOf(false) }
    var stagedSend by remember { mutableStateOf<Pair<NearbyPeer, NearbyVideo>?>(null) }
    var activePull by remember { mutableStateOf<NearbyPullSession?>(null) }
    var completedPill by remember { mutableStateOf<NearbyTransferPillState?>(null) }
    var outgoingPill by remember { mutableStateOf<NearbyTransferPillState?>(null) }
    var flight by remember { mutableStateOf<NearbyFlight?>(null) }
    var backdropBlurProvider by remember { mutableStateOf<(() -> Float)?>(null) }

    val reduceMotion = rememberSystemReduceMotion()
    val stageBackdropBlurEnabled = !reduceMotion && !isLowBlurBudgetForced()
    val latestOnOpenVideo by rememberUpdatedState(onOpenVideo)
    val latestReadMedia by rememberUpdatedState(readCurrentMedia)
    val latestPauseMedia by rememberUpdatedState(pauseCurrentMedia)

    DisposableEffect(runtime, hostToken) {
        runtime.attachForegroundHost(hostToken)
        onDispose {
            stagedSend = null
            runtime.detachForegroundHost(hostToken)
        }
    }

    DisposableEffect(session) {
        val provider = object : NearbyPullProvider {
            override suspend fun readCurrentMedia(): NearbyVideo? = latestReadMedia()
            override suspend fun pauseAfterHandoff(expected: NearbyVideo) {
                latestPauseMedia()
                session.updateLocalPresence(latestReadMedia())
            }
        }
        session.setPullProvider(provider)
        onDispose { session.setPullProvider(null) }
    }

    DisposableEffect(session, panelOpen) {
        session.setPairingVisible(panelOpen)
        onDispose { session.setPairingVisible(false) }
    }

    LaunchedEffect(state.pairingCode) {
        if (state.pairingCode != null) {
            delay(300_000)
            session.cancelPairing()
        }
    }

    val controller = remember(runtime, session) {
        NearbyHandoffController(
            openDevices = {
                val currentMedia = latestReadMedia()
                val snapshotState = session.state.value
                val directPeer = resolveDirectStageTargetPeer(
                    enabled = runtime.enabled.value && snapshotState.receiving,
                    peers = snapshotState.peers,
                    connectedPins = snapshotState.connectedPins,
                    localMedia = currentMedia,
                )
                if (directPeer != null && currentMedia != null) {
                    panelOpen = false
                    stagedSend = directPeer to currentMedia
                } else {
                    panelOpen = true
                }
            },
            openDeviceManager = {
                stagedSend = null
                panelOpen = true
            },
            status = runtime.status,
        )
    }

    val incoming = state.incoming
    LaunchedEffect(incoming?.id, autoAcceptTrusted) {
        val request = incoming ?: return@LaunchedEffect
        if (!autoAcceptTrusted || request.answer.isCompleted) return@LaunchedEffect
        panelOpen = false
        stagedSend = null
        val latest = runCatching { request.latest() }.getOrDefault(request.video)
        request.answer.complete(true)
        latestOnOpenVideo(latest)
    }

    LaunchedEffect(activePull?.transferId) {
        val pull = activePull ?: return@LaunchedEffect
        try {
            val latest = runCatching { pull.fetchLatest() }.getOrDefault(pull.initialMedia)
            pull.finish(true)
            latestOnOpenVideo(latest)
            val tag = nearbyToken()
            completedPill = NearbyTransferPillState(
                id = tag,
                peerName = pull.peer.name,
                media = latest,
                stageLabel = "完成",
                progress = 1f,
                outgoing = false,
                completed = true,
                onCancel = { completedPill = null },
            )
            delay(650)
            if (completedPill?.id == tag) completedPill = null
        } catch (cancelled: CancellationException) {
            runCatching { pull.finish(false) }
            throw cancelled
        } catch (_: Exception) {
            runCatching { pull.finish(false) }
        } finally {
            if (activePull?.transferId == pull.transferId) activePull = null
        }
    }

    val bannerCandidate = if (!panelOpen && stagedSend == null && state.approval == null && incoming == null) {
        selectNearbyBannerCandidate(
            remotePlaying = state.remotePlaying,
            localMedia = latestReadMedia(),
            dismissedKeys = dismissedRemoteKeys,
        )
    } else null

    val pendingIncoming = incoming?.takeIf { !autoAcceptTrusted && !it.answer.isCompleted }
    val stageVisualActive = stagedSend != null || pendingIncoming != null || flight != null

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (stageVisualActive && stageBackdropBlurEnabled) {
                        Modifier.nearbyBackdropBlur(
                            blurFractionProvider = { backdropBlurProvider?.invoke() ?: 0f },
                            maxBlurDp = 20.dp,
                            enabled = true,
                            steps = 12,
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            CompositionLocalProvider(LocalNearbyHandoff provides controller, content = content)
        }

        NearbyRemotePlaybackBanner(
            playback = bannerCandidate,
            busy = state.busy || activePull != null || outgoingPill != null,
            onPull = { peer ->
                scope.launch {
                    panelOpen = false
                    try {
                        activePull = session.requestPull(peer)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        session.status(nearbyConnectionHint(error, NearbyConnectionStage.CONFIRM))
                    }
                }
            },
            onDismiss = { dismissed ->
                runtime.dismissRemoteBanner(dismissed.peer.pin, dismissed.video)
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        NearbyTransferStatusPill(
            transfer = outgoingPill ?: completedPill,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        if (panelOpen) {
            NearbyDevicesPanel(
                state = state,
                ready = ready,
                enabled = enabled,
                autoAcceptTrusted = autoAcceptTrusted,
                onAutoAcceptTrustedChange = runtime::setAutoAcceptTrusted,
                onUpdateDeviceName = runtime::updateDeviceName,
                onDismiss = { panelOpen = false; session.cancelPairing() },
                onEnable = { runtime.setEnabled(true) },
                onDisable = { runtime.setEnabled(false) },
                onPairingCode = { host ->
                    scope.launch {
                        try { session.createPairingCode(host) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { session.status("无法生成配对码，请检查局域网地址") }
                    }
                },
                onPair = { code ->
                    scope.launch {
                        try { session.pair(code) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (error: Exception) { session.status(nearbyConnectionHint(error, NearbyConnectionStage.PREPARE)) }
                    }
                },
                onConnect = { peer ->
                    scope.launch {
                        try { session.connectTrusted(peer) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (error: Exception) { session.status(nearbyConnectionHint(error, NearbyConnectionStage.CONFIRM)) }
                    }
                },
                onForget = { peer ->
                    scope.launch {
                        try { session.forget(peer) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { session.status("未能解除配对，请重试") }
                    }
                },
                onNearbyPair = { peer ->
                    scope.launch {
                        try { session.pairNearby(peer) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (error: Exception) { session.status(nearbyConnectionHint(error, NearbyConnectionStage.PREPARE)) }
                    }
                },
                video = latestReadMedia(),
                onSend = { peer ->
                    val media = latestReadMedia()
                    if (media != null) {
                        panelOpen = false
                        stagedSend = peer to media
                    }
                },
                onPull = { peer ->
                    scope.launch {
                        panelOpen = false
                        try {
                            activePull = session.requestPull(peer)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            session.status(nearbyConnectionHint(error, NearbyConnectionStage.CONFIRM))
                        }
                    }
                },
            )
        }

        stagedSend?.let { (targetPeer, targetMedia) ->
            NearbySendStageOverlay(
                peer = targetPeer,
                video = targetMedia,
                canSwitchDevice = state.peers.size > 1,
                onBindBackdropBlurProvider = { provider -> backdropBlurProvider = provider },
                onSwitchDevice = {
                    stagedSend = null
                    panelOpen = true
                },
                onConfirmSend = {
                    val refreshed = latestReadMedia()?.takeIf { it.sameContentAs(targetMedia) } ?: targetMedia
                    stagedSend = null
                    scope.launch {
                        val tag = nearbyToken()
                        outgoingPill = NearbyTransferPillState(
                            id = tag,
                            peerName = targetPeer.name,
                            media = refreshed,
                            stageLabel = "等待对方确认",
                            progress = 0.5f,
                            outgoing = true,
                            onCancel = { outgoingPill = null },
                        )
                        try {
                            val accepted = session.send(targetPeer, refreshed) {
                                latestReadMedia()?.takeIf { it.sameContentAs(refreshed) } ?: refreshed
                            }
                            outgoingPill = null
                            if (accepted) {
                                latestPauseMedia()
                                session.updateLocalPresence(latestReadMedia())
                                session.status("已接续至 ${targetPeer.name}")
                            }
                        } catch (cancelled: CancellationException) {
                            outgoingPill = null
                            throw cancelled
                        } catch (error: Exception) {
                            outgoingPill = null
                            session.status(nearbyConnectionHint(error, NearbyConnectionStage.CONFIRM))
                        }
                    }
                },
                onCancel = { stagedSend = null },
            )
        }

        state.approval?.takeUnless { it.answer.isCompleted }?.let { approval ->
            val codeGroups = approval.verificationCode.split(" ").filter { it.isNotBlank() }
            AppAlertDialog(
                onDismissRequest = { approval.answer.complete(false) },
                title = { AppText("核对设备身份") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppText(
                            text = "请核对两端显示的 8 组校验码完全一致后再允许配对。",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText(),
                        )
                        AppText(
                            text = "${approval.peer.name}（${approval.peer.formFactor.label}）",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AppContentColors.primaryText(),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            codeGroups.chunked(4).forEach { rowGroups ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    rowGroups.forEach { group ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(AppSurfaceTokens.surfaceContainerHigh())
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AppText(
                                                text = group,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = AppContentColors.accent(),
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { AppDialogAction({ approval.answer.complete(true) }) { AppText("一致，允许配对") } },
                dismissButton = { AppDialogAction({ approval.answer.complete(false) }) { AppText("拒绝") } },
            )
        }

        pendingIncoming?.let { request ->
            NearbyReceiveStageOverlay(
                request = request,
                localDanmakuEnabled = true,
                onBindBackdropBlurProvider = { provider -> backdropBlurProvider = provider },
                onAccept = { _, openAsAudioOnly ->
                    panelOpen = false
                    scope.launch {
                        val latest = runCatching { request.latest() }.getOrDefault(request.video)
                        val mediaToOpen = if (latest.isVideo && openAsAudioOnly) {
                            latest.copy(audioOnly = true)
                        } else {
                            latest
                        }
                        request.answer.complete(true)
                        latestOnOpenVideo(mediaToOpen)
                    }
                },
                onReject = { request.answer.complete(false) },
            )
        }

        flight?.let {
            NearbyFlightOverlay(
                flight = it,
                onBindBackdropBlurProvider = { provider -> backdropBlurProvider = provider },
            )
        }
    }
}
