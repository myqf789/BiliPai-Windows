package com.android.purebilibili.feature.video

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.withResumed
import com.android.purebilibili.core.store.CardTransitionMethod
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.navigation.NavigationCardActivity
import com.android.purebilibili.navigation3.isPlaybackWindowKey
import com.android.purebilibili.navigation3.legacyRouteToBiliPaiNavKey
import com.itgsa.animation.sharedview.ViewAnimationManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.lang.ref.WeakReference
import java.util.UUID
import java.util.WeakHashMap

/** 独立窗口入口；Android `Activity` / 系统转场扩展保留在 `:app`。 */
private val openingJobs = WeakHashMap<ComponentActivity, Job>()
private const val EXTRA_PARENT_SESSION = "video_parent_window_session"
private val parentWindows = mutableMapOf<String, WeakReference<ComponentActivity>>()
private val keepLandscapeBack = WeakHashMap<Activity, Boolean>()

internal fun VideoActivityLauncher.keepLandscapeForBack(activity: Activity) {
    keepLandscapeBack[activity] = true
    activity.applyPlayerRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
    val parent = activity.intent?.getStringExtra(EXTRA_PARENT_SESSION)?.let { parentWindows[it]?.get() }
    if (parent != null && !parent.isFinishing && !parent.isDestroyed) {
        parent.applyPlayerRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
    }
}

internal fun VideoActivityLauncher.consumeLandscapeBack(activity: Activity): Boolean =
    keepLandscapeBack.remove(activity) == true

internal fun VideoActivityLauncher.releaseParent(activity: Activity) {
    activity.intent?.getStringExtra(EXTRA_PARENT_SESSION)?.let { parentWindows.remove(it) }
    keepLandscapeBack.remove(activity)
}

internal suspend fun VideoActivityLauncher.open(
    activity: ComponentActivity,
    request: VideoOpenRequest,
    transitionOptions: Bundle? = null,
    systemTransitionToken: String? = null,
    systemTransitionMethod: CardTransitionMethod? = null,
    canLaunch: () -> Boolean = { true },
): Boolean {
    val job = requireNotNull(currentCoroutineContext()[Job])
    val previous = openingJobs.put(activity, job)
    if (previous !== job) previous?.cancel()
    try {
        activity.lifecycle.withResumed { }
        currentCoroutineContext().ensureActive()
        if (!canLaunch()) return false
        val navigationCardWindow = systemTransitionToken != null && request.initialRoute.isNotBlank() &&
            !legacyRouteToBiliPaiNavKey(request.initialRoute).isPlaybackWindowKey()
        val windowClass = if (navigationCardWindow) NavigationCardActivity::class.java else VideoActivity::class.java
        val intent = Intent(activity, windowClass).putExtras(request.toBundle())
        if (navigationCardWindow) intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        systemTransitionToken?.let { intent.putExtra(SystemVideoCardTransition.EXTRA_SESSION, it) }
        val manager = if (navigationCardWindow) null else MiniPlayerManager.getInstance(activity)
        val playbackParent = (activity as? VideoActivity)?.takeIf { it.managesPlayback }
        if (manager != null) {
            manager.isNavigatingToVideo = true
            manager.haltForeignPlaybackForIncomingVideo(request.bvid)
            manager.exitMiniMode(animate = false)
            if (playbackParent != null) {
                intent.putExtra("video_parent_is_video", true)
                playbackParent.onOpeningVideoChild()
            }
        }
        val parentSession = UUID.randomUUID().toString()
        intent.putExtra(EXTRA_PARENT_SESSION, parentSession)
        parentWindows[parentSession] = WeakReference(activity)
        try {
            val launchIntent = if (systemTransitionMethod == CardTransitionMethod.OFFICIAL) {
                ViewAnimationManager.prepareViewAnimationIntent(intent)
            } else {
                intent
            }
            activity.startActivity(launchIntent, transitionOptions)
        } catch (error: SecurityException) {
            parentWindows.remove(parentSession)
            if (manager != null) {
                playbackParent?.onVideoChildLaunchRejected()
                manager.isNavigatingToVideo = false
            }
            throw error
        }
        return true
    } finally {
        if (openingJobs[activity] === job) openingJobs.remove(activity)
    }
}
