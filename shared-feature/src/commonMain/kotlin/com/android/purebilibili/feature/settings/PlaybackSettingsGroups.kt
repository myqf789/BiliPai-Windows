package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.components.AppPreferenceGroupSegment

enum class PlaybackSettingsPage(val title: String) {
    PLAYBACK(settingsDestinationCopy(SettingsSearchTarget.PLAYBACK).title),
    FULLSCREEN("全屏与手势"),
    COMMENTS("评论与内容"),
    DECODER("视频解码"),
    DIAGNOSTICS("播放器诊断"),
}

internal enum class PlaybackMiniPlayerGroup(
    val segment: AppPreferenceGroupSegment,
    private vararg val settingIds: String,
) {
    BACKGROUND(
        AppPreferenceGroupSegment.FIRST,
        "playback.stop_playback_on_exit",
        "playback.background_playback_enabled",
        "playback.audio_focus_enabled",
        "playback.super_island_media_share_enabled",
        "playback.mini_player_mode",
    ),
    NOW_PLAYING_BAR(
        AppPreferenceGroupSegment.MIDDLE,
        "playback.audio_now_playing_bar_enabled",
        "playback.audio_now_playing_bar_opens_audio_mode",
        "playback.audio_now_playing_bar_delete_button",
        "playback.audio_now_playing_bar_immersive_enabled",
    ),
    AUDIO(
        AppPreferenceGroupSegment.MIDDLE,
        "playback.loudness_normalization_enabled",
        "playback.sleep_timer_fade_out_enabled",
        "playback.sleep_timer_fade_duration_sec",
        "playback.audio_spectrum_enabled",
        "playback.startup_auto_play_enabled",
        "playback.music_player_ui_style",
        "playback.music_lyrics_ui_style",
        "playback.music_theme_color_mode",
    ),
    PICTURE_IN_PICTURE(
        AppPreferenceGroupSegment.LAST,
        "playback.pip_no_danmaku_enabled",
        "playback.audio_mode_auto_pip_enabled",
    );

    val itemKey: String
        get() = if (this == BACKGROUND) SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER
        else "${SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER}_${name.lowercase()}"

    companion object {
        fun forSetting(settingId: String?): PlaybackMiniPlayerGroup =
            entries.firstOrNull { settingId != null && settingId in it.settingIds } ?: BACKGROUND
    }
}

internal enum class PlaybackFullscreenGroup(private vararg val settingIds: String) {
    DOUBLE_TAP(
        "playback.seek_forward_seconds",
        "playback.seek_backward_seconds",
        "playback.double_tap_jump_ahead_enabled",
        "playback.two_finger_chapter_skip_enabled",
    ),
    PORTRAIT(
        "playback.portrait_player_collapse_mode",
        "playback.video_detail_chrome_scroll_hide_enabled",
        "playback.pause_on_player_collapse_enabled",
        "playback.portrait_swipe_to_fullscreen_enabled",
        "playback.direct_portrait_story_entry",
        "playback.fullscreen_button_opens_portrait_feed",
        "playback.portrait_only_vertical_recommendations",
        "playback.launch_to_portrait_feed_on_startup",
        "playback.portrait_swipe_down_minimize_enabled",
    ),
    SWIPE(
        "playback.center_swipe_to_fullscreen_enabled",
        "playback.slide_volume_brightness_enabled",
        "playback.set_system_brightness_enabled",
        "playback.fullscreen_swipe_seek_enabled",
        "playback.swipe_seek_seconds",
        "playback.fullscreen_swipe_up_more_enabled",
        "playback.pinch_zoom_snap_and_badge_enabled",
    ),
    ORIENTATION(
        "playback.auto_rotate_enabled",
        "playback.landscape_hold_enabled",
        "playback.horizontal_adaptation_enabled",
        "playback.landscape_back_shows_comments",
    ),
    CONTROLS(
        "playback.player_control_visibility.show_cast_button",
        "playback.player_control_visibility.show_follow_button",
        "playback.player_control_visibility.compact_player_chrome",
        ContentDisplaySetting.REMEMBER_PLAYER_ADJUSTMENTS,
        ContentDisplaySetting.ROTATION_SENSITIVITY,
        ContentDisplaySetting.PLAYER_CONTROLS_TIMEOUT,
    ),
    LAYOUT(
        "playback.tablet_comment_panel_width_preset",
        "playback.tablet_secondary_default_tab",
        "playback.fullscreen_mode",
        "playback.fullscreen_aspect_ratio",
        "playback.fullscreen_gesture_reverse",
    ),
    AMBIENT_AND_AUTO_FULLSCREEN(
        "playback.video_ambient_settings.enabled",
        "playback.video_ambient_settings.strength",
        "playback.video_ambient_settings.power_saving",
        "playback.portrait_letterbox_ambient_haze",
        "playback.immersive_video_page_status_bar",
        "playback.auto_enter_fullscreen",
        "playback.auto_exit_fullscreen_mode",
    ),
    BUTTONS_AND_SCREENSHOT(
        "playback.show_center_playback_button",
        "playback.show_fullscreen_lock_button",
        "playback.show_fullscreen_screenshot_button",
        "playback.app_gesture_screenshot_enabled",
        "playback.app_screenshot_gesture_mode",
        "playback.app_screenshot_capture_mode",
        "playback.app_screenshot_watermark_enabled",
        "playback.global_screenshot_share_overlay_enabled",
    ),
    PLAYBACK_INFO(
        "playback.show_online_count",
        "playback.show_fullscreen_battery_level",
        "playback.show_fullscreen_time",
        "playback.fullscreen_action_counts",
        "playback.show_fullscreen_action_items",
    ),
    PROGRESS(
        "playback.chapter_display_mode",
        "playback.bottom_progress_behavior",
        "playback.progress_peak_danmaku_enabled",
        "playback.progress_fine_scrubbing_enabled",
        "playback.progress_snap_and_origin_cancel_enabled",
        "playback.progress_relative_drag_enabled",
    );

    val itemKey: String
        get() = if (this == DOUBLE_TAP) SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
        else "${SettingsSearchFocusIds.PLAYBACK_FULLSCREEN}_${name.lowercase()}"

    companion object {
        fun forSetting(settingId: String?): PlaybackFullscreenGroup =
            entries.firstOrNull { settingId != null && settingId in it.settingIds } ?: DOUBLE_TAP
    }
}
