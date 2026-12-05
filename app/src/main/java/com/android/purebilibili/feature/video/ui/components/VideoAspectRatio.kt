// Android PlayerView / SurfaceControl viewport refresh helpers (pure VideoAspectRatio & UI menus live in :shared-feature commonMain).
package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.R

/**
 * Media3 1.11.1's internal Compose surface sync workaround only runs on SDK 34 (`== 34`).
 * On Android 14–17+ (API 34+), resizing or reattaching a Compose-hosted [android.view.SurfaceView]
 * (e.g. tablet companion split-pane -> fullscreen) can leave the BLAST SurfaceControl transform
 * stuck at the previous pane bounds unless we synchronize Draw + RenderThread position updates
 * via [android.window.SurfaceSyncGroup] and explicitly invalidate the [android.view.SurfaceView].
 */
internal fun shouldRunComposeSurfaceSyncWorkaround(
    sdkInt: Int,
    isSurfaceView: Boolean,
): Boolean = sdkInt >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isSurfaceView

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun invalidatePlayerSurfaceHierarchy(playerView: androidx.media3.ui.PlayerView) {
    val contentFrame = playerView.findViewById<android.view.View>(
        androidx.media3.ui.R.id.exo_content_frame,
    )
    playerView.videoSurfaceView?.invalidate()
    contentFrame?.invalidate()
    playerView.invalidate()
    (playerView.parent as? android.view.View)?.invalidate()
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private class ComposeSurfaceSyncCoordinator(
    private val playerView: androidx.media3.ui.PlayerView,
) {
    private var pendingPost: Runnable? = null

    fun requestSync() {
        val surfaceView = playerView.videoSurfaceView as? android.view.SurfaceView ?: return
        if (!shouldRunComposeSurfaceSyncWorkaround(android.os.Build.VERSION.SDK_INT, true)) return
        if (!surfaceView.isAttachedToWindow) return

        invalidatePlayerSurfaceHierarchy(playerView)
        if (pendingPost != null) return
        val runnable = Runnable {
            pendingPost = null
            val currentSurface = playerView.videoSurfaceView as? android.view.SurfaceView ?: return@Runnable
            if (!playerView.isAttachedToWindow || !currentSurface.isAttachedToWindow) return@Runnable
            invalidatePlayerSurfaceHierarchy(playerView)
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return@Runnable
            val rootSurfaceControl = currentSurface.rootSurfaceControl ?: return@Runnable
            val syncGroup = android.window.SurfaceSyncGroup("bilipai-compose-surface-sync")
            if (syncGroup.add(rootSurfaceControl, Runnable {})) {
                rootSurfaceControl.applyTransactionOnDraw(android.view.SurfaceControl.Transaction())
                syncGroup.markSyncReady()
            }
        }
        pendingPost = runnable
        playerView.post(runnable)
    }

    fun completeAndClear() {
        pendingPost?.let(playerView::removeCallbacks)
        pendingPost = null
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun obtainComposeSurfaceSyncCoordinator(
    playerView: androidx.media3.ui.PlayerView,
): ComposeSurfaceSyncCoordinator {
    val tagId = R.id.video_player_viewport_refresh_controller
    return (playerView.getTag(tagId) as? PlayerViewportRefreshController)?.surfaceSyncCoordinator
        ?: ComposeSurfaceSyncCoordinator(playerView)
}

/**
 * Apply the selected ratio. Recovery runs after Compose layout: remeasure the native children
 * against the current viewport instead of relying on another AndroidView parent traversal.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun applyPlayerViewResizeMode(
    playerView: androidx.media3.ui.PlayerView,
    resizeMode: Int,
    forceRelayout: Boolean,
    expectedWidth: Int = 0,
    expectedHeight: Int = 0,
) {
    val current = playerView.resizeMode
    if (current == resizeMode && !forceRelayout) return
    if (current != resizeMode) {
        playerView.resizeMode = resizeMode
    }
    val contentFrame = playerView.findViewById<android.view.View>(
        androidx.media3.ui.R.id.exo_content_frame,
    )
    playerView.requestLayout()
    contentFrame?.requestLayout()
    val viewportWidth = if (expectedWidth > 0) expectedWidth else playerView.width
    val viewportHeight = if (expectedHeight > 0) expectedHeight else playerView.height
    if (forceRelayout && viewportWidth > 0 && viewportHeight > 0) {
        forcePlayerViewportLayout(playerView)
        playerView.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(
                viewportWidth, android.view.View.MeasureSpec.EXACTLY,
            ),
            android.view.View.MeasureSpec.makeMeasureSpec(
                viewportHeight, android.view.View.MeasureSpec.EXACTLY,
            ),
        )
        playerView.layout(
            playerView.left, playerView.top,
            playerView.left + viewportWidth, playerView.top + viewportHeight,
        )
        obtainComposeSurfaceSyncCoordinator(playerView).requestSync()
    } else {
        invalidatePlayerSurfaceHierarchy(playerView)
    }
}

private fun forcePlayerViewportLayout(view: android.view.View) {
    view.forceLayout()
    if (view is android.view.ViewGroup) {
        for (index in 0 until view.childCount) {
            forcePlayerViewportLayout(view.getChildAt(index))
        }
    }
}

/** Coalesce viewport recovery on the View, without retaining disposed players globally. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private class PlayerViewportRefreshController(
    private val playerView: androidx.media3.ui.PlayerView,
) : android.view.View.OnAttachStateChangeListener, android.view.View.OnLayoutChangeListener {
    private data class Request(
        val resizeMode: Int,
        val width: Int,
        val height: Int,
        val videoWidth: Int,
        val videoHeight: Int,
        val player: androidx.media3.common.Player?,
    )

    val surfaceSyncCoordinator = ComposeSurfaceSyncCoordinator(playerView)
    private var requested: Request? = null
    private var completed: Request? = null
    private var pending: Runnable? = null
    private var pendingPreDraw: androidx.core.view.OneShotPreDrawListener? = null
    private var observedSurfaceView: android.view.SurfaceView? = null
    private val surfaceLayoutListener = android.view.View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop ||
            left != oldLeft || top != oldTop
        ) {
            surfaceSyncCoordinator.requestSync()
        }
    }
    private val surfaceHolderCallback = object : android.view.SurfaceHolder.Callback {
        override fun surfaceCreated(holder: android.view.SurfaceHolder) {
            val req = requested
            if (req != null && playerView.isAttachedToWindow) {
                completed = null
                enqueue(req, retry = false)
            } else {
                surfaceSyncCoordinator.requestSync()
            }
        }

        override fun surfaceChanged(holder: android.view.SurfaceHolder, format: Int, width: Int, height: Int) {
            surfaceSyncCoordinator.requestSync()
        }

        override fun surfaceDestroyed(holder: android.view.SurfaceHolder) {
            surfaceSyncCoordinator.completeAndClear()
        }
    }

    init {
        playerView.addOnAttachStateChangeListener(this)
        playerView.addOnLayoutChangeListener(this)
        attachSurfaceObserverIfNeeded()
    }

    private fun attachSurfaceObserverIfNeeded() {
        val currentSurfaceView = playerView.videoSurfaceView as? android.view.SurfaceView
        if (observedSurfaceView === currentSurfaceView) return
        observedSurfaceView?.let { old ->
            old.removeOnLayoutChangeListener(surfaceLayoutListener)
            old.holder.removeCallback(surfaceHolderCallback)
        }
        observedSurfaceView = currentSurfaceView
        currentSurfaceView?.let { sv ->
            sv.addOnLayoutChangeListener(surfaceLayoutListener)
            sv.holder.addCallback(surfaceHolderCallback)
        }
    }

    fun schedule(
        mode: Int,
        width: Int,
        height: Int,
        videoWidth: Int,
        videoHeight: Int,
        force: Boolean = false,
    ) {
        attachSurfaceObserverIfNeeded()
        val request = Request(mode, width, height, videoWidth, videoHeight, playerView.player)
        if (!force && requested == request && (pending != null || pendingPreDraw != null)) return
        if (!force && completed == request && playerView.resizeMode == mode && !playerView.isLayoutRequested &&
            width > 0 && height > 0 && !shouldRefreshMeasuredPlayerViewport(
                width, height, playerView.width, playerView.height,
            )
        ) return
        cancelPending()
        if (force) {
            completed = null
        }
        requested = request
        applyPlayerViewResizeMode(playerView, mode, forceRelayout = false)
        if (playerView.isAttachedToWindow) enqueue(request, retry = false)
    }

    private fun enqueue(request: Request, retry: Boolean) {
        val callback = Runnable {
            pending = null
            if (requested != request || !playerView.isAttachedToWindow) return@Runnable
            applyPlayerViewResizeMode(
                playerView, request.resizeMode, forceRelayout = true,
                expectedWidth = request.width, expectedHeight = request.height,
            )
            pendingPreDraw = androidx.core.view.OneShotPreDrawListener.add(playerView) {
                pendingPreDraw = null
                if (requested == request && playerView.isAttachedToWindow) {
                    applyPlayerViewResizeMode(
                        playerView, request.resizeMode, forceRelayout = true,
                        expectedWidth = request.width, expectedHeight = request.height,
                    )
                }
            }
            if (!retry && request.width > 0 && request.height > 0 &&
                shouldRefreshMeasuredPlayerViewport(
                    request.width, request.height, playerView.width, playerView.height,
                )
            ) {
                enqueue(request, retry = true)
            } else {
                completed = request
            }
        }
        pending = callback
        playerView.postOnAnimation(callback)
    }

    private fun cancelPending() {
        pending?.let(playerView::removeCallbacks)
        pending = null
        pendingPreDraw?.removeListener()
        pendingPreDraw = null
        surfaceSyncCoordinator.completeAndClear()
    }

    fun cancel() {
        cancelPending()
        requested = null
        completed = null
    }

    override fun onLayoutChange(
        view: android.view.View,
        left: Int, top: Int, right: Int, bottom: Int,
        oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int,
    ) {
        attachSurfaceObserverIfNeeded()
        if (right - left == oldRight - oldLeft && bottom - top == oldBottom - oldTop) return
        surfaceSyncCoordinator.requestSync()
        val request = requested ?: return
        completed = null
        schedule(
            request.resizeMode,
            request.width, request.height,
            request.videoWidth, request.videoHeight,
        )
    }

    override fun onViewDetachedFromWindow(view: android.view.View) {
        cancelPending()
        completed = null
    }

    override fun onViewAttachedToWindow(view: android.view.View) {
        attachSurfaceObserverIfNeeded()
        requested?.let {
            completed = null
            enqueue(it, retry = false)
        }
    }
}

/** The latest viewport replaces queued recovery for older sizes or video formats. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun schedulePlayerViewViewportRefresh(
    playerView: androidx.media3.ui.PlayerView,
    resizeMode: Int,
    expectedWidth: Int = 0,
    expectedHeight: Int = 0,
    videoWidth: Int = 0,
    videoHeight: Int = 0,
    force: Boolean = false,
) {
    val tagId = R.id.video_player_viewport_refresh_controller
    val controller = playerView.getTag(tagId) as? PlayerViewportRefreshController
        ?: PlayerViewportRefreshController(playerView).also { playerView.setTag(tagId, it) }
    controller.schedule(resizeMode, expectedWidth, expectedHeight, videoWidth, videoHeight, force)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun cancelPlayerViewViewportRefresh(playerView: androidx.media3.ui.PlayerView) {
    (playerView.getTag(R.id.video_player_viewport_refresh_controller)
        as? PlayerViewportRefreshController)?.cancel()
}
