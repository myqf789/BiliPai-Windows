package com.android.purebilibili.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.ForwardToInbox
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.ui.AppIcons
import com.android.purebilibili.core.platform.PlatformContext
import java.io.File
import kotlin.system.exitProcess

actual object FeatureResourceBridge {
    /**
     * Maps Android drawable resource names (ms_, ph_, ic_settings_) to Material Icons best-fit equivalents.
     * Custom bitmaps (avatars, QR codes, launcher icons) return null.
     */
    @Composable
    actual fun rememberDrawableVector(drawableName: String): ImageVector? = resolveDesktopVector(drawableName)

    actual fun loadDrawableBytes(context: PlatformContext, drawableName: String, defType: String): ByteArray? = null

    actual fun availableStorageBytes(path: String): Long = runCatching {
        File(path).usableSpace
    }.getOrDefault(0L)

    actual fun exitApplicationProcess() {
        exitProcess(0)
    }

    actual fun platformSdkLevel(): Int = 0

    // Best-effort drawable name → Material Icon mapping for desktop
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    fun resolveDesktopVector(name: String): ImageVector? = when (name) {
        // ms_ Material Symbols → Material Icons
        "ms_color_lens_24", "ms_palette_24", "ms_colorize_24", "ms_format_color_text_24",
        "ms_colors_24", "ms_invert_colors_24" -> Icons.Outlined.Palette
        "ms_home_24" -> Icons.Outlined.Home
        "ms_dashboard_24" -> Icons.Outlined.GridView
        "ms_high_quality_24" -> Icons.Outlined.HighQuality
        "ms_touch_app_24", "ms_touch_app_fill_24" -> Icons.Outlined.TouchApp
        "ms_content_copy_24" -> Icons.Outlined.ContentCopy
        "ms_chat_bubble_outline_24" -> Icons.Outlined.ChatBubbleOutline
        "ms_backup_24" -> Icons.Outlined.FolderCopy
        "ms_lock_24", "ms_lock_fill_24" -> Icons.Outlined.Lock
        "ms_terminal_24" -> Icons.Outlined.Code
        "ms_animation_24" -> Icons.Outlined.Animation
        "ms_play_circle_24", "ms_play_circle_fill_24" -> Icons.Outlined.PlayCircle
        "ms_play_circle_outline_24" -> Icons.Outlined.PlayCircleOutline
        "ms_widgets_24" -> Icons.Filled.Widgets
        "ms_security_24" -> Icons.Outlined.Shield
        "ms_visibility_24" -> Icons.Outlined.Visibility
        "ms_visibility_off_24" -> Icons.Outlined.VisibilityOff
        "ms_notifications_24", "ms_notifications_fill_24" -> Icons.Outlined.NotificationsNone
        "ms_cloud_done_24" -> Icons.Outlined.Cloud
        "ms_cloud_upload_24" -> Icons.Outlined.Cloud
        "ms_cloud_download_24" -> Icons.Outlined.Download
        "ms_folder_24", "ms_folder_fill_24" -> Icons.Outlined.Folder
        "ms_photo_24" -> Icons.Outlined.Photo
        "ms_delete_outline_24", "ms_delete_24" -> Icons.Outlined.DeleteOutline
        "ms_auto_delete_24" -> Icons.Outlined.DeleteOutline
        "ms_storage_fill_24" -> Icons.Outlined.BarChart
        "ms_extension_24", "ms_extension_fill_24" -> Icons.Outlined.Extension
        "ms_article_24" -> Icons.AutoMirrored.Outlined.MenuBook
        "ms_gavel_24" -> Icons.Outlined.Policy
        "ms_open_in_new_24" -> Icons.Outlined.OpenInNew
        "ms_system_update_24" -> Icons.Outlined.Download
        "ms_newspaper_24" -> Icons.Outlined.Newspaper
        "ms_replay_24" -> Icons.Outlined.Restore
        "ms_lightbulb_24", "ms_lightbulb_fill_24" -> Icons.Outlined.Lightbulb
        "ms_keyboard_24" -> Icons.Outlined.Keyboard
        "ms_sports_esports_24" -> Icons.Filled.SportsEsports
        "ms_link_24" -> Icons.Outlined.Link
        "ms_card_giftcard_24", "ms_card_giftcard_fill_24" -> Icons.Outlined.CardGiftcard
        "ms_warning_amber_24", "ms_warning_fill_24" -> Icons.Outlined.WarningAmber
        "ms_rocket_24" -> Icons.Outlined.PlayCircle
        "ms_bug_report_24" -> Icons.Outlined.BugReport
        "ms_analytics_24" -> Icons.Outlined.BarChart
        "ms_speed_24" -> Icons.Outlined.Speed
        "ms_share_24", "ms_share_fill_24" -> Icons.Outlined.Share
        "ms_update_24", "ms_system_update_alt_24" -> Icons.Outlined.Download
        "ms_tag_24" -> Icons.Outlined.Tag
        "ms_fingerprint_24" -> Icons.Outlined.Lock
        "ms_verified_user_24", "ms_verified_24" -> Icons.Outlined.Shield
        "ms_water_drop_24" -> Icons.Outlined.Visibility
        "ms_grid_view_24", "ms_grid_view_fill_24" -> Icons.Outlined.GridView
        "ms_format_color_fill_24" -> Icons.Outlined.FormatColorFill
        "ms_language_24" -> Icons.Outlined.Translate
        "ms_font_download_24" -> Icons.Outlined.TextFormat
        "ms_wallpaper_24" -> Icons.Outlined.Wallpaper
        "ms_shuffle_24" -> Icons.Outlined.Shuffle
        "ms_view_carousel_24", "ms_view_day_24", "ms_view_carousel_fill_24" -> Icons.Outlined.ViewAgenda
        "ms_opacity_24" -> Icons.Outlined.Visibility
        "ms_timer_24" -> Icons.Outlined.Timer
        "ms_badge_24" -> Icons.Outlined.Tag
        "ms_image_24" -> Icons.Outlined.Image
        "ms_blur_on_24", "ms_blur_linear_24", "ms_blur_circular_24" -> Icons.Outlined.Visibility
        "ms_bottom_panel_open_24", "ms_bottom_panel_close_24" -> Icons.Outlined.VerticalAlignBottom
        "ms_workspace_premium_24" -> Icons.Outlined.WorkspacePremium
        "ms_history_24", "ms_history_fill_24" -> Icons.Outlined.History
        "ms_undo_24" -> Icons.AutoMirrored.Outlined.Sort
        "ms_music_note_24" -> Icons.Outlined.MusicNote
        "ms_library_music_24", "ms_library_music_fill_24" -> Icons.Outlined.LibraryMusic
        "ms_refresh_24", "ms_refresh_fill_24" -> Icons.Outlined.Refresh
        "ms_rss_feed_24" -> Icons.Outlined.DynamicFeed
        "ms_text_snippet_24" -> Icons.Outlined.TextFormat
        "ms_auto_awesome_24" -> Icons.Outlined.AutoAwesome
        "ms_account_circle_24", "ms_person_24", "ms_person_fill_24" -> Icons.Outlined.PersonOutline
        "ms_search_24", "ms_search_fill_24" -> Icons.Outlined.History
        "ms_memory_24" -> Icons.Outlined.Memory
        "ms_smart_toy_24", "ms_smart_toy_fill_24" -> Icons.Filled.SmartToy
        "ms_music_note_simple_24" -> Icons.Outlined.MusicNote
        "ms_headphones_24" -> Icons.Outlined.Headphones
        "ms_cast_24" -> Icons.Outlined.Cast
        "ms_info_24", "ms_info_fill_24" -> Icons.Outlined.Info
        "ms_check_circle_fill_24" -> Icons.Outlined.CheckCircle
        "ms_edit_note_24" -> Icons.Outlined.EditNote
        "ms_mail_24" -> Icons.Outlined.MailOutline
        "ms_live_tv_24", "ms_live_tv_fill_24" -> Icons.Outlined.LiveTv
        "ms_smart_display_24" -> Icons.Outlined.SmartDisplay
        "ms_trending_up_24", "ms_trending_up_fill_24" -> Icons.AutoMirrored.Outlined.TrendingUp
        "ms_watch_later_24", "ms_watch_later_fill_24" -> Icons.Outlined.WatchLater
        "ms_collections_bookmark_24", "ms_collections_bookmark_fill_24" -> Icons.Outlined.CollectionsBookmark
        "ms_thumb_up_off_alt_24", "ms_thumb_up_fill_24" -> Icons.Outlined.ThumbUpOffAlt
        "ms_alternate_email_24" -> Icons.Outlined.AlternateEmail
        "ms_campaign_24" -> Icons.Outlined.Campaign
        "ms_reply_24" -> Icons.AutoMirrored.Outlined.Reply
        "ms_desktop_24", "ms_monitor_24" -> Icons.Outlined.Tv
        "ms_filter_list_24" -> Icons.Outlined.FilterList
        "ms_format_size_24" -> Icons.Outlined.TextFormat
        "ms_text_format_24" -> Icons.Outlined.TextFormat
        "ms_aspect_ratio_24" -> Icons.Outlined.AspectRatio
        "ms_fullscreen_24" -> Icons.Outlined.Fullscreen
        "ms_fullscreen_exit_24" -> Icons.Outlined.FullscreenExit
        "ms_open_in_full_24" -> Icons.Outlined.OpenInFull
        "ms_screen_rotation_24" -> Icons.Outlined.Shuffle
        "ms_subtitles_24", "ms_closed_caption_24" -> Icons.Outlined.Subtitles
        "ms_groups_24" -> Icons.Outlined.Groups
        "ms_swipe_right_24", "ms_swipe_24", "ms_swipe_vertical_24", "ms_swipe_up_24" -> Icons.Outlined.TouchApp
        "ms_view_stream_24", "ms_view_sidebar_24" -> Icons.Outlined.ViewSidebar
        "ms_pause_24" -> Icons.Outlined.Pause
        "ms_format_paint_24" -> Icons.Outlined.FormatColorFill
        "ms_dark_mode_24" -> Icons.Outlined.DarkMode
        "ms_light_mode_24" -> Icons.Outlined.LightMode
        "ms_volume_down_24" -> Icons.Outlined.VolumeDown
        "ms_volume_up_24" -> Icons.Outlined.VolumeUp
        "ms_access_time_24", "ms_calendar_clock_24" -> Icons.Outlined.AccessTime
        "ms_location_on_24" -> Icons.Outlined.MyLocation
        "ms_person_add_24" -> Icons.Outlined.PersonAdd
        "ms_star_border_24" -> Icons.Outlined.StarBorder
        "ms_view_agenda_24" -> Icons.Outlined.ViewAgenda
        "ms_photo_library_24" -> Icons.Outlined.Photo
        "ms_add_circle_24" -> Icons.Outlined.AddCircleOutline
        "ms_remove_circle_24" -> Icons.Outlined.Remove
        "ms_hub_24" -> Icons.Outlined.SettingsInputComponent
        "ms_lan_24" -> Icons.Outlined.Wifi
        "ms_data_object_fill_24" -> Icons.Outlined.Code
        "ms_numbers_24" -> Icons.Outlined.BarChart
        "ms_format_list_bulleted_24" -> Icons.Outlined.FormatListBulleted
        "ms_playlist_play_24", "ms_playlist_play_fill_24" -> Icons.Outlined.PlaylistPlay
        "ms_next_plan_24" -> Icons.Outlined.SkipNext
        "ms_skip_next_24", "ms_skip_next_fill_24" -> Icons.Outlined.SkipNext
        "ms_replay_10_24" -> Icons.Outlined.Restore
        "ms_forward_10_24" -> Icons.Outlined.FastForward
        "ms_more_horiz_24" -> Icons.Outlined.MoreHoriz
        "ms_picture_in_picture_24" -> Icons.Outlined.PictureInPicture
        "ms_star_24" -> Icons.Outlined.Stars
        "ms_check_24" -> Icons.Outlined.CheckCircle
        "ms_add_photo_alternate_24" -> Icons.Outlined.AddPhotoAlternate
        "ms_add_to_home_screen_24" -> Icons.Outlined.AddToHomeScreen
        "ms_public_24" -> Icons.Outlined.Public
        "ms_dns_24" -> Icons.Outlined.Dns
        "ms_clear_all_24" -> Icons.Outlined.ClearAll
        "ms_delete_sweep_24" -> Icons.Outlined.DeleteSweep
        "ms_file_download_24", "ms_download_fill_24" -> Icons.Outlined.Download
        "ms_file_upload_24", "ms_upload_file_fill_24" -> Icons.Outlined.Share
        "ms_restore_24" -> Icons.Outlined.Restore
        "ms_pending_fill_24" -> Icons.Outlined.HourglassTop
        "ms_task_alt_24" -> Icons.Outlined.CheckCircle
        "ms_report_24" -> Icons.Outlined.Report
        "ms_arrow_back_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ms_keyboard_arrow_down_24" -> Icons.Outlined.KeyboardArrowDown
        "ms_keyboard_arrow_up_24" -> Icons.Outlined.KeyboardArrowUp
        "ms_keyboard_arrow_right_24" -> Icons.Outlined.ChevronRight
        "ms_keyboard_double_arrow_up_24" -> Icons.Outlined.KeyboardDoubleArrowLeft
        "ms_drive_folder_upload_fill_24" -> Icons.Outlined.FolderOpen
        "ms_folder_copy_fill_24" -> Icons.Outlined.FolderCopy
        "ms_inventory2_fill_24" -> Icons.Outlined.FolderZip
        "ms_layers_24" -> Icons.Outlined.ViewAgenda
        "ms_settings_backup_restore_24" -> Icons.Outlined.Restore
        "ms_tune_24" -> Icons.Outlined.Tune
        "ms_cloud_fill_24" -> Icons.Outlined.Cloud
        "ms_data_saver_on_24" -> Icons.Outlined.BarChart
        "ms_network_wifi_24" -> Icons.Outlined.Wifi
        "ms_signal_cellular_alt_24" -> Icons.Outlined.Wifi
        "ms_speaker_24" -> Icons.Outlined.VolumeUp
        "ms_video_settings_24" -> Icons.Filled.OndemandVideo
        "ms_lyrics_24" -> Icons.Outlined.MusicNote
        "ms_view_column_2_24" -> Icons.AutoMirrored.Outlined.ViewList
        "ms_query_stats_24" -> Icons.Outlined.BarChart
        "ms_graphic_eq_24" -> Icons.Filled.Equalizer
        "ms_compare_arrows_24" -> Icons.Outlined.SwapHoriz
        "ms_text_fields_24" -> Icons.Outlined.TextFormat
        "ms_control_point_24" -> Icons.Outlined.AddCircleOutline
        "ms_new_releases_24" -> Icons.Outlined.Stars
        "ms_format_paint_roll_24" -> Icons.Outlined.FormatColorFill
        "ms_notification_settings_24" -> Icons.Outlined.NotificationsNone
        "ms_power_settings_new_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ms_vpn_lock_24" -> Icons.Outlined.Lock
        "ms_key_24" -> Icons.Outlined.Lock
        "ms_lock_open_24" -> Icons.Outlined.LockOpen
        "ms_verified_user_fill_24", "ms_shield_fill_24" -> Icons.Outlined.Shield
        "ms_lens_blur_24", "ms_deblur_24" -> Icons.Outlined.Visibility
        "ms_insert_chart_outlined_24" -> Icons.Outlined.BarChart
        "ms_local_fire_department_24" -> Icons.Outlined.Mood
        "ms_leaderboard_24" -> Icons.AutoMirrored.Outlined.TrendingUp
        "ms_history_toggle_off_24" -> Icons.Outlined.History
        "ms_account_circle_fill_24" -> Icons.Outlined.PersonOutline
        "ms_person_check_24" -> Icons.Outlined.PersonAddAlt1
        "ms_data_usage_24" -> Icons.Outlined.BarChart
        "ms_health_and_safety_24" -> Icons.Outlined.Shield
        "ms_screenshots_24" -> Icons.Outlined.PhotoCamera
        "ms_screenshot_24", "ms_screenshot_region_24", "ms_screenshot_monitor_24" -> Icons.Outlined.PhotoCamera
        "ms_flare_24" -> Icons.Outlined.AutoAwesome
        "ms_camera_24", "ms_cameraswitch_fill_24" -> Icons.Outlined.PhotoCamera
        "ms_qr_code_2_24" -> Icons.Outlined.QrCode2
        "ms_power_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ms_find_in_page_24" -> Icons.Outlined.Dns
        "ms_draw_fill_24" -> Icons.Outlined.EditNote
        "ms_picture_in_picture_fill_24" -> Icons.Outlined.PictureInPictureAlt
        "ms_label_24", "ms_label_fill_24" -> Icons.Outlined.Sell
        "ms_thumb_up_24" -> Icons.Outlined.ThumbUpOffAlt
        "ms_mail_fill_24" -> Icons.Outlined.MailOutline
        "ms_flag_24" -> Icons.Outlined.Flag
        "ms_report_problem_24" -> Icons.Outlined.ReportProblem
        "ms_notification_important_24" -> Icons.Filled.NotificationsActive
        "ms_format_list_bulleted_add_24" -> Icons.Outlined.FormatListBulleted
        "ms_web_24" -> Icons.Outlined.Public
        "ms_open_in_browser_24" -> Icons.Outlined.OpenInBrowser
        "ms_no_photography_24" -> Icons.Outlined.PhotoCamera
        "ms_location_off_24" -> Icons.Outlined.MyLocation
        "ms_vpn_key_24" -> Icons.Outlined.Lock
        "ms_fingerprint_fill_24" -> Icons.Outlined.Lock
        "ms_toggle_on_24" -> Icons.Outlined.CheckCircle
        "ms_vibration_24" -> Icons.Outlined.Mood
        "ms_view_headline_24" -> Icons.AutoMirrored.Outlined.ViewList
        "ms_star_fill_24", "ms_star_fill_alt_24" -> Icons.Outlined.Stars
        "ms_check_box_fill_24" -> Icons.Outlined.CheckBox
        "ms_check_box_outline_blank_24" -> Icons.Outlined.CheckBoxOutlineBlank
        "ms_folder_zip_24" -> Icons.Outlined.FolderZip
        "ms_folder_open_24" -> Icons.Outlined.FolderOpen
        "ms_edit_24" -> Icons.Outlined.EditNote
        "ms_move_down_24", "ms_move_up_24" -> Icons.Outlined.SwapVert
        "ms_view_list_24" -> Icons.AutoMirrored.Outlined.ViewList
        "ms_reorder_24" -> Icons.Outlined.DragHandle
        "ms_list_alt_24" -> Icons.Outlined.FormatListBulleted
        "ms_troubleshoot_24" -> Icons.Outlined.BugReport
        "ms_manage_search_24" -> Icons.Outlined.History
        "ms_view_sidebar_fill_24" -> Icons.Outlined.ViewSidebar
        "ms_facts_24" -> Icons.AutoMirrored.Outlined.MenuBook
        "ms_start_24" -> Icons.Outlined.PlayCircle
        "ms_lock_reset_24" -> Icons.Outlined.Lock
        "ms_no_accounts_24" -> Icons.Outlined.PersonOff
        "ms_chat_bubble_24" -> Icons.Outlined.ChatBubble
        "ms_chat_24" -> Icons.Outlined.ChatBubble
        "ms_sms_24" -> Icons.Outlined.Sms
        "ms_groups_fill_24" -> Icons.Outlined.People
        "ms_person_off_24" -> Icons.Outlined.PersonOff
        "ms_person_remove_24" -> Icons.Outlined.PersonRemove
        "ms_shuffle_on_24" -> Icons.Outlined.Shuffle
        "ms_repeat_24" -> Icons.Outlined.Repeat
        "ms_repeat_one_24" -> Icons.Outlined.RepeatOne
        "ms_cancel_24" -> Icons.Outlined.WarningAmber
        "ms_check_circle_24" -> Icons.Outlined.CheckCircle
        "ms_error_outline_24" -> Icons.Outlined.ErrorOutline
        "ms_move_to_inbox_24" -> Icons.AutoMirrored.Outlined.ForwardToInbox
        "ms_send_24" -> Icons.Outlined.Share
        "ms_hotel_class_24" -> Icons.Outlined.WorkspacePremium
        "ms_wechat_24" -> Icons.Outlined.ChatBubble
        "ms_alipay_24" -> Icons.Outlined.CardGiftcard
        "ms_telegram_24" -> AppIcons.Telegram
        "ms_twitter_24", "ms_x_24" -> Icons.Outlined.Public
        "ms_github_24" -> Icons.Outlined.Code
        "ms_bilibili_24" -> Icons.Outlined.PlayCircle
        "ms_buy_me_a_coffee_24" -> Icons.Outlined.CardGiftcard
        "ms_paypal_24" -> Icons.Outlined.CardGiftcard
        "ms_kofi_24" -> Icons.Outlined.CardGiftcard
        "ms_heart_24" -> Icons.Outlined.Mood
        "ms_devices_24" -> Icons.Outlined.Devices
        "ms_sd_card_24" -> Icons.Outlined.BarChart
        "ms_usb_24" -> Icons.Outlined.SettingsInputComponent
        "ms_laptop_24" -> Icons.Outlined.Devices
        "ms_phone_24", "ms_android_24", "ms_smartphone_24" -> Icons.Outlined.Devices
        "ms_tablet_24" -> Icons.Outlined.Devices
        "ms_tv_24" -> Icons.Outlined.Tv
        "ms_videogame_asset_24" -> Icons.Filled.SportsEsports
        "ms_contacts_24" -> Icons.Outlined.Contacts
        "ms_contact_mail_24" -> Icons.Outlined.AlternateEmail
        "ms_policy_24" -> Icons.Outlined.Policy
        "ms_rule_24" -> Icons.Outlined.CheckCircle
        "ms_manage_accounts_24" -> Icons.Outlined.ManageAccounts
        "ms_account_box_24" -> Icons.Outlined.PersonOutline
        "ms_switch_account_24" -> Icons.Outlined.SwapHoriz
        "ms_logout_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ms_login_24" -> Icons.Outlined.Lock
        "ms_key_off_24" -> Icons.Outlined.LockOpen
        "ms_vpn_lock_fill_24" -> Icons.Outlined.Lock
        "ms_cell_wifi_24" -> Icons.Outlined.Wifi
        "ms_signal_wifi_off_24" -> Icons.Outlined.Wifi
        "ms_no_sim_24" -> Icons.Outlined.Devices
        "ms_battery_full_24" -> Icons.Outlined.Bolt
        "ms_battery_low_24" -> Icons.Outlined.Bolt
        "ms_battery_charging_full_24" -> Icons.Outlined.Bolt
        "ms_fast_rewind_24" -> Icons.Outlined.Restore
        "ms_fast_forward_24" -> Icons.Outlined.FastForward
        "ms_stop_circle_24" -> Icons.Outlined.WarningAmber
        "ms_replay_circle_filled_24" -> Icons.Outlined.Restore
        "ms_volume_mute_24" -> Icons.Outlined.VolumeDown
        "ms_volume_off_24" -> Icons.Outlined.VolumeDown
        "ms_mic_24" -> Icons.Outlined.Mood
        "ms_mic_off_24" -> Icons.Outlined.Mood
        "ms_camera_alt_24" -> Icons.Outlined.PhotoCamera
        "ms_camera_front_24", "ms_camera_rear_24" -> Icons.Outlined.PhotoCamera
        "ms_video_camera_back_24" -> Icons.Filled.OndemandVideo
        "ms_videocam_24", "ms_videocam_off_24" -> Icons.Filled.OndemandVideo
        "ms_mic_none_24" -> Icons.Outlined.Mood
        "ms_hearing_24" -> Icons.Outlined.Headphones
        "ms_hearing_disabled_24" -> Icons.Outlined.Headphones
        "ms_speaker_phone_24" -> Icons.Outlined.VolumeUp
        "ms_volume_down_24" -> Icons.Outlined.VolumeDown
        "ms_chat_bubble_fill_24" -> Icons.Filled.ChatBubble
        "ms_insert_comment_24" -> Icons.Outlined.ChatBubbleOutline
        "ms_question_answer_24" -> Icons.Outlined.Forum
        "ms_forum_24" -> Icons.Outlined.Forum
        "ms_local_movies_24" -> Icons.Outlined.LocalMovies
        "ms_movie_24" -> Icons.Outlined.Movie
        "ms_theaters_24" -> Icons.Outlined.TheaterComedy
        "ms_theater_comedy_24" -> Icons.Outlined.TheaterComedy
        "ms_sports_esports_fill_24" -> Icons.Filled.SportsEsports
        "ms_sports_soccer_24" -> Icons.Filled.SportsSoccer
        "ms_restaurant_24" -> Icons.Outlined.Restaurant
        "ms_fitness_center_24" -> Icons.Outlined.Mood
        "ms_directions_car_24" -> Icons.Outlined.DirectionsCar
        "ms_directions_run_24" -> Icons.Outlined.DirectionsRun
        "ms_pets_24" -> Icons.Outlined.Pets
        "ms_child_care_24" -> Icons.Outlined.Mood
        "ms_family_restroom_24" -> Icons.Outlined.People
        "ms_elderly_24" -> Icons.Outlined.PersonOutline
        "ms_accessible_24" -> Icons.Outlined.PersonOutline
        "ms_flag_circle_24" -> Icons.Outlined.Flag
        "ms_public_off_24" -> Icons.Outlined.Public
        "ms_emergency_24" -> Icons.Outlined.WarningAmber
        "ms_local_hospital_24" -> Icons.Outlined.WarningAmber
        "ms_medical_services_24" -> Icons.Outlined.WarningAmber
        "ms_local_pharmacy_24" -> Icons.Outlined.WarningAmber
        "ms_local_police_24" -> Icons.Outlined.Shield
        "ms_verified_fill_24" -> Icons.Outlined.CheckCircle
        "ms_workspace_premium_fill_24" -> Icons.Outlined.WorkspacePremium

        // ph_ Phosphor Icons → Material Icons best-fit
        "ph_palette_24" -> Icons.Outlined.Palette
        "ph_house_24" -> Icons.Outlined.Home
        "ph_compass_24" -> Icons.Outlined.MyLocation
        "ph_high_definition_24" -> Icons.Outlined.HighQuality
        "ph_hand_tap_24" -> Icons.Outlined.TouchApp
        "ph_copy_24", "ph_copy_simple_24" -> Icons.Outlined.ContentCopy
        "ph_chat_circle_24" -> Icons.Outlined.ChatBubbleOutline
        "ph_archive_24" -> Icons.Outlined.FolderZip
        "ph_lock_24" -> Icons.Outlined.Lock
        "ph_terminal_window_24" -> Icons.Outlined.Code
        "ph_film_strip_24" -> Icons.Outlined.Movie
        "ph_play_circle_24" -> Icons.Outlined.PlayCircle
        "ph_square_half_bottom_24" -> Icons.Outlined.ViewSidebar
        "ph_shield_check_24", "ph_shield_24" -> Icons.Outlined.Shield
        "ph_eye_24" -> Icons.Outlined.Visibility
        "ph_eye_closed_24", "ph_eye_slash_24" -> Icons.Outlined.VisibilityOff
        "ph_bell_24" -> Icons.Outlined.NotificationsNone
        "ph_bell_ringing_24" -> Icons.Filled.NotificationsActive
        "ph_cloud_check_24" -> Icons.Outlined.Cloud
        "ph_cloud_arrow_up_24" -> Icons.Outlined.Cloud
        "ph_cloud_arrow_down_24" -> Icons.Outlined.Download
        "ph_folder_24" -> Icons.Outlined.Folder
        "ph_image_24" -> Icons.Outlined.Image
        "ph_trash_24" -> Icons.Outlined.DeleteOutline
        "ph_puzzle_piece_24" -> Icons.Outlined.Extension
        "ph_file_text_24" -> Icons.AutoMirrored.Outlined.MenuBook
        "ph_scales_24" -> Icons.Outlined.Policy
        "ph_arrow_square_out_24" -> Icons.Outlined.OpenInNew
        "ph_download_24" -> Icons.Outlined.Download
        "ph_newspaper_24" -> Icons.Outlined.Newspaper
        "ph_arrow_counter_clockwise_24" -> Icons.Outlined.Restore
        "ph_lightbulb_24" -> Icons.Outlined.Lightbulb
        "ph_keyboard_24" -> Icons.Outlined.Keyboard
        "ph_link_24" -> Icons.Outlined.Link
        "ph_gift_24" -> Icons.Outlined.CardGiftcard
        "ph_warning_24", "ph_warning_circle_24" -> Icons.Outlined.WarningAmber
        "ph_rocket_launch_24" -> Icons.Outlined.PlayCircle
        "ph_bug_24" -> Icons.Outlined.BugReport
        "ph_chart_line_24" -> Icons.Outlined.BarChart
        "ph_pulse_24" -> Icons.Outlined.Speed
        "ph_file_arrow_up_24" -> Icons.Outlined.Share
        "ph_file_magnifying_glass_24", "ph_list_magnifying_glass_24" -> Icons.Outlined.Dns
        "ph_tag_24" -> Icons.Outlined.Tag
        "ph_fingerprint_24" -> Icons.Outlined.Lock
        "ph_shield_chevron_24" -> Icons.Outlined.Shield
        "ph_drop_24" -> Icons.Outlined.Visibility
        "ph_grid_four_24" -> Icons.Outlined.GridView
        "ph_text_a_underline_24" -> Icons.Outlined.TextFormat
        "ph_eyedropper_24" -> Icons.Outlined.FormatColorFill
        "ph_paint_brush_24", "ph_paint_brush_broad_24" -> Icons.Outlined.Palette
        "ph_magic_wand_24" -> Icons.Outlined.AutoAwesome
        "ph_translate_24" -> Icons.Outlined.Translate
        "ph_image_square_24" -> Icons.Outlined.Image
        "ph_shuffle_24" -> Icons.Outlined.Shuffle
        "ph_slideshow_24" -> Icons.Outlined.ViewAgenda
        "ph_drop_half_24" -> Icons.Outlined.Visibility
        "ph_timer_24" -> Icons.Outlined.Timer
        "ph_identification_badge_24" -> Icons.Outlined.Tag
        "ph_panorama_24" -> Icons.Outlined.Wallpaper
        "ph_corners_out_24" -> Icons.Outlined.OpenInFull
        "ph_medal_24" -> Icons.Outlined.WorkspacePremium
        "ph_clock_counter_clockwise_24" -> Icons.Outlined.History
        "ph_arrow_u_up_left_24", "ph_arrow_u_down_left_24" -> Icons.Outlined.Restore
        "ph_selection_all_24" -> Icons.Filled.SelectAll
        "ph_music_note_simple_24" -> Icons.Outlined.MusicNote
        "ph_music_notes_24" -> Icons.Outlined.MusicNote
        "ph_align_bottom_24" -> Icons.Outlined.VerticalAlignBottom
        "ph_backspace_24" -> Icons.Outlined.DeleteOutline
        "ph_sliders_24" -> Icons.Outlined.Tune
        "ph_play_pause_24" -> Icons.Outlined.PlayCircle
        "ph_eyes_24" -> Icons.Outlined.Visibility
        "ph_flag_24" -> Icons.Outlined.Flag
        "ph_robot_24" -> Icons.Filled.SmartToy
        "ph_chat_text_24" -> Icons.Outlined.ChatBubbleOutline
        "ph_rows_24" -> Icons.AutoMirrored.Outlined.ViewList
        "ph_arrows_in_simple_24" -> Icons.Outlined.FullscreenExit
        "ph_lightbulb_filament_24" -> Icons.Outlined.Lightbulb
        "ph_hand_grabbing_24" -> Icons.Outlined.TouchApp
        "ph_arrows_in_line_vertical_24" -> Icons.Outlined.FullscreenExit
        "ph_columns_24" -> Icons.AutoMirrored.Outlined.ViewList
        "ph_hash_24" -> Icons.Outlined.Tag
        "ph_list_checks_24" -> Icons.Outlined.CheckCircle
        "ph_arrows_clockwise_24" -> Icons.Outlined.Refresh
        "ph_arrows_left_right_24" -> Icons.Outlined.SwapHoriz
        "ph_clock_countdown_24" -> Icons.Outlined.Timer
        "ph_caret_up_24" -> Icons.Outlined.ExpandLess
        "ph_caret_down_24" -> Icons.Outlined.ExpandMore
        "ph_caret_right_24", "ph_caret_left_24" -> Icons.Outlined.ChevronRight
        "ph_check_24" -> Icons.Outlined.CheckCircle
        "ph_check_circle_24" -> Icons.Outlined.CheckCircle
        "ph_note_pencil_24" -> Icons.Outlined.EditNote
        "ph_sun_dim_24" -> Icons.Outlined.LightMode
        "ph_sun_24" -> Icons.Outlined.LightMode
        "ph_moon_24", "ph_moon_stars_24" -> Icons.Outlined.DarkMode
        "ph_arrows_down_up_24" -> Icons.Outlined.SwapVert
        "ph_chat_centered_text_24" -> Icons.Outlined.ChatBubble
        "ph_picture_in_picture_24" -> Icons.Outlined.PictureInPicture
        "ph_chart_bar_24", "ph_chart_bar_horizontal_24" -> Icons.Outlined.BarChart
        "ph_cpu_24" -> Icons.Outlined.Memory
        "ph_gauge_24" -> Icons.Outlined.Speed
        "ph_app_window_24" -> Icons.Outlined.Dns
        "ph_arrows_in_24" -> Icons.Outlined.FullscreenExit
        "ph_arrows_out_24" -> Icons.Outlined.OpenInFull
        "ph_arrows_out_cardinal_24" -> Icons.Outlined.OpenInFull
        "ph_device_rotate_24" -> Icons.Outlined.Shuffle
        "ph_arrows_vertical_24" -> Icons.Outlined.SwapVert
        "ph_corners_in_24" -> Icons.Outlined.FullscreenExit
        "ph_lock_key_24" -> Icons.Outlined.Lock
        "ph_selection_24" -> Icons.Outlined.PhotoCamera
        "ph_tree_structure_24" -> Icons.Outlined.SettingsInputComponent
        "ph_fire_24" -> Icons.Outlined.Mood
        "ph_ranking_24" -> Icons.AutoMirrored.Outlined.TrendingUp
        "ph_drop_half_bottom_24" -> Icons.Outlined.Visibility
        "ph_screencast_24" -> Icons.Outlined.Cast
        "ph_waveform_24" -> Icons.Filled.Equalizer
        "ph_cube_24" -> Icons.Outlined.AspectRatio
        "ph_text_h_24", "ph_text_t_24", "ph_text_b_24" -> Icons.Outlined.TextFormat
        "ph_text_align_justify_24", "ph_text_align_left_24", "ph_text_align_right_24",
        "ph_text_indent_24" -> Icons.Outlined.TextFormat
        "ph_text_aa_24" -> Icons.Outlined.TextFormat
        "ph_paint_roller_24" -> Icons.Outlined.FormatColorFill
        "ph_swatches_24" -> Icons.Outlined.Palette
        "ph_first_aid_24" -> Icons.Outlined.WarningAmber
        "ph_chart_donut_24" -> Icons.Outlined.BarChart
        "ph_seal_24", "ph_seal_check_24" -> Icons.Outlined.Shield
        "ph_desktop_24" -> Icons.Outlined.Tv
        "ph_circle_half_tilt_24" -> Icons.Outlined.Visibility
        "ph_layout_24" -> Icons.Outlined.ViewAgenda
        "ph_device_mobile_24" -> Icons.Outlined.Devices
        "ph_grid_nine_24", "ph_squares_four_24" -> Icons.Outlined.GridView
        "ph_list_dashes_24" -> Icons.Outlined.FormatListBulleted
        "ph_toggle_right_24" -> Icons.Outlined.CheckCircle
        "ph_arrows_merge_24" -> Icons.Outlined.SwapHoriz
        "ph_crosshair_simple_24" -> Icons.Outlined.MyLocation
        "ph_funnel_simple_24" -> Icons.Outlined.FilterList
        "ph_user_check_24" -> Icons.Outlined.PersonAddAlt1
        "ph_sponsor_marker_24" -> Icons.Outlined.Tag
        "ph_shapes_24" -> Icons.Outlined.GridView
        "ph_app_window_fill_24" -> Icons.Outlined.Dns
        "ph_arrow_left_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ph_arrow_bend_up_left_24" -> Icons.AutoMirrored.Outlined.Reply
        "ph_megaphone_24" -> Icons.Outlined.Campaign
        "ph_broadcast_24" -> Icons.Outlined.LiveTv
        "ph_at_24" -> Icons.Outlined.AlternateEmail
        "ph_thumbs_up_24" -> Icons.Outlined.ThumbUpOffAlt
        "ph_thumbs_down_24" -> Icons.Outlined.ThumbDown
        "ph_thumbs_up_fill_24" -> Icons.Filled.ThumbUp
        "ph_file_video_24" -> Icons.Filled.OndemandVideo
        "ph_video_camera_24" -> Icons.Filled.OndemandVideo
        "ph_clock_afternoon_24" -> Icons.Outlined.AccessTime
        "ph_clock_clockwise_24" -> Icons.Outlined.Refresh
        "ph_bookmarks_24" -> Icons.Outlined.CollectionsBookmark
        "ph_folder_open_24" -> Icons.Outlined.FolderOpen
        "ph_folders_24" -> Icons.Outlined.FolderCopy
        "ph_hard_drives_24" -> Icons.Outlined.BarChart
        "ph_info_24" -> Icons.Outlined.Info
        "ph_package_24" -> Icons.Outlined.FolderZip
        "ph_user_24" -> Icons.Outlined.PersonOutline
        "ph_stack_24" -> Icons.Outlined.ViewAgenda
        "ph_cloud_24" -> Icons.Outlined.Cloud
        "ph_brackets_curly_24" -> Icons.Outlined.Code
        "ph_dots_three_circle_24" -> Icons.Outlined.MoreHoriz
        "ph_download_simple_24" -> Icons.Outlined.Download
        "ph_clock_24" -> Icons.Outlined.Timer
        "ph_dots_three_24" -> Icons.Outlined.MoreHoriz
        "ph_share_network_24" -> Icons.Outlined.Share
        "ph_lock_open_24" -> Icons.Outlined.LockOpen
        "ph_sign_in_24" -> Icons.Outlined.Lock
        "ph_history_24" -> Icons.Outlined.History
        "ph_bug_beetle_24" -> Icons.Outlined.BugReport
        "ph_graph_24", "ph_chart_line_up_24" -> Icons.Outlined.BarChart
        "ph_scales_balance_24" -> Icons.Outlined.Policy
        "ph_binoculars_24" -> Icons.Outlined.History
        "ph_half_tilt_24" -> Icons.Outlined.Visibility
        "ph_rectangle_dashed_24" -> Icons.Outlined.AspectRatio
        "ph_tag_simple_24", "ph_tag_chevron_24" -> Icons.Outlined.Sell
        "ph_list_bullets_24" -> Icons.Outlined.FormatListBulleted
        "ph_sidebar_simple_24" -> Icons.Outlined.ViewSidebar
        "ph_envelope_simple_24" -> Icons.Outlined.MailOutline
        "ph_gear_24" -> Icons.Outlined.Tune
        "ph_arrow_line_up_24" -> Icons.Outlined.VerticalAlignTop
        "ph_arrows_out_line_horizontal_24" -> Icons.Outlined.SwapHoriz
        "ph_images_24", "ph_images_square_24" -> Icons.Outlined.Photo
        "ph_magnifying_glass_24" -> Icons.Outlined.History
        "ph_magnifying_glass_plus_24" -> Icons.Outlined.History
        "ph_broom_24" -> Icons.Outlined.ClearAll
        "ph_file_arrow_down_24" -> Icons.Outlined.Download
        "ph_caret_double_up_24" -> Icons.Outlined.ExpandLess
        "ph_calendar_24" -> Icons.Outlined.AccessTime
        "ph_calendar_dots_24" -> Icons.Outlined.AccessTime
        "ph_skip_forward_24" -> Icons.Outlined.SkipNext
        "ph_arrow_u_up_right_24" -> Icons.Outlined.Restore
        "ph_film_slate_24" -> Icons.Outlined.Movie
        "ph_playlist_24", "ph_queue_24" -> Icons.Outlined.PlaylistPlay
        "ph_headphones_24" -> Icons.Outlined.Headphones
        "ph_arrows_out_cardinal_simple_24" -> Icons.Outlined.OpenInFull
        "ph_device_tablet_24" -> Icons.Outlined.Devices
        "ph_monitor_play_24" -> Icons.Outlined.Tv
        "ph_newspaper_24" -> Icons.Outlined.Newspaper
        "ph_text_align_center_24" -> Icons.Outlined.TextFormat
        "ph_arrows_in_line_horizontal_24" -> Icons.Outlined.FullscreenExit
        "ph_hand_arrow_up_24" -> Icons.Outlined.TouchApp
        "ph_hand_swipe_right_24", "ph_hand_swipe_left_24" -> Icons.Outlined.TouchApp
        "ph_arrows_horizontal_24" -> Icons.Outlined.SwapHoriz
        "ph_paint_brush_household_24" -> Icons.Outlined.Palette
        "ph_stack_simple_24" -> Icons.Outlined.ViewAgenda
        "ph_perspective_24" -> Icons.Outlined.AspectRatio
        "ph_lock_simple_24" -> Icons.Outlined.Lock
        "ph_cloud_x_24" -> Icons.Outlined.Cloud
        "ph_cloud_warning_24" -> Icons.Outlined.Cloud
        "ph_subtract_circle_24" -> Icons.Outlined.Remove
        "ph_plus_circle_24" -> Icons.Outlined.AddCircleOutline
        "ph_cell_signal_full_24" -> Icons.Outlined.Wifi
        "ph_wifi_high_24", "ph_wifi_medium_24" -> Icons.Outlined.Wifi
        "ph_speaker_high_24" -> Icons.Outlined.VolumeUp
        "ph_closed_captioning_24" -> Icons.Outlined.ClosedCaptionOff
        "ph_subtitles_24" -> Icons.Outlined.Subtitles
        "ph_chats_24" -> Icons.Outlined.ChatBubble
        "ph_chat_teardrop_24" -> Icons.Outlined.ChatBubbleOutline
        "ph_microphone_stage_24" -> Icons.Outlined.MusicNote
        "ph_circle_half_24" -> Icons.Outlined.Visibility
        "ph_aperture_24" -> Icons.Outlined.PhotoCamera
        "ph_stop_circle_24" -> Icons.Outlined.WarningAmber
        "ph_pause_24" -> Icons.Outlined.Pause
        "ph_play_24" -> Icons.Outlined.PlayArrow
        "ph_music_note_24" -> Icons.Outlined.MusicNote
        "ph_picture_in_picture_24" -> Icons.Outlined.PictureInPictureAlt
        "ph_vibrate_24" -> Icons.Outlined.Mood
        "ph_camera_rotate_24" -> Icons.Outlined.PhotoCamera
        "ph_pencil_line_24" -> Icons.Outlined.EditNote
        "ph_picture_in_picture_fill_24" -> Icons.Outlined.PictureInPicture
        "ph_thumb_up_24" -> Icons.Outlined.ThumbUpOffAlt
        "ph_skip_forward_circle_24" -> Icons.Outlined.SkipNext
        "ph_fast_forward_24" -> Icons.Outlined.FastForward
        "ph_arrows_counter_clockwise_24" -> Icons.Outlined.Restore
        "ph_trending_up_24" -> Icons.AutoMirrored.Outlined.TrendingUp
        "ph_rss_24" -> Icons.Outlined.DynamicFeed
        "ph_compass_tool_24" -> Icons.Outlined.MyLocation
        "ph_speaker_x_24" -> Icons.Outlined.VolumeDown
        "ph_clock_clockwise_24" -> Icons.Outlined.Refresh
        "ph_prohibit_24" -> Icons.Outlined.Block
        "ph_user_plus_24" -> Icons.Outlined.PersonAdd
        "ph_user_minus_24" -> Icons.Outlined.PersonRemove
        "ph_users_24" -> Icons.Outlined.People
        "ph_users_three_24" -> Icons.Outlined.Groups
        "ph_person_24" -> Icons.Outlined.PersonOutline
        "ph_users_four_24" -> Icons.Outlined.Groups
        "ph_star_24" -> Icons.Outlined.StarBorder
        "ph_star_fill_24" -> Icons.Outlined.Stars
        "ph_heart_24" -> Icons.Outlined.Mood
        "ph_heart_fill_24" -> Icons.Outlined.Mood
        "ph_chat_circle_24" -> Icons.Outlined.ChatBubbleOutline
        "ph_chats_circle_24" -> Icons.Outlined.ChatBubble
        "ph_text_code_24" -> Icons.Outlined.Code
        "ph_power_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ph_at_sign_24" -> Icons.Outlined.AlternateEmail
        "ph_cell_tower_24" -> Icons.Outlined.Wifi
        "ph_arrows_out_simple_24" -> Icons.Outlined.OpenInFull
        "ph_device_tablet_camera_24" -> Icons.Outlined.Devices
        "ph_presentation_chart_24" -> Icons.Outlined.BarChart
        "ph_chart_pie_slice_24" -> Icons.Outlined.BarChart
        "ph_browsers_24" -> Icons.Outlined.OpenInBrowser
        "ph_app_store_logo_24" -> Icons.Outlined.Public
        "ph_google_logo_24" -> Icons.Outlined.Public
        "ph_github_logo_24" -> Icons.Outlined.Code
        "ph_bilibili_logo_24" -> Icons.Outlined.PlayCircle
        "ph_wechat_logo_24" -> Icons.Outlined.ChatBubble
        "ph_qq_logo_24" -> Icons.Outlined.ChatBubble
        "ph_telegram_logo_24" -> AppIcons.Telegram
        "ph_twitter_logo_24", "ph_x_logo_24" -> Icons.Outlined.Public
        "ph_instagram_logo_24" -> Icons.Outlined.Photo
        "ph_youtube_logo_24" -> Icons.Outlined.PlayCircle
        "ph_spotify_logo_24" -> Icons.Outlined.MusicNote
        "ph_discord_logo_24" -> Icons.Outlined.ChatBubble
        "ph_facebook_logo_24" -> Icons.Outlined.Public
        "ph_apple_logo_24" -> Icons.Outlined.Devices
        "ph_microsoft_logo_24" -> Icons.Outlined.Devices
        "ph_linux_logo_24" -> Icons.Outlined.Devices
        "ph_android_logo_24" -> Icons.Outlined.Devices
        "ph_ios_logo_24" -> Icons.Outlined.Devices

        // ic_settings_* custom icons - best-fit Material
        "ic_settings_about_card_shape_24" -> Icons.Outlined.AspectRatio
        "ic_settings_action_counts_24" -> Icons.Outlined.BarChart
        "ic_settings_ai_comment_filter_24" -> Icons.Filled.SmartToy
        "ic_settings_ambient_power_saving_24" -> Icons.Outlined.LightMode
        "ic_settings_ambient_strength_24" -> Icons.Outlined.LightMode
        "ic_settings_block_goods_dynamic_24" -> Icons.Outlined.Block
        "ic_settings_block_goods_reply_24" -> Icons.Outlined.Block
        "ic_settings_bottom_bar_compact_24" -> Icons.Outlined.ViewSidebar
        "ic_settings_bottom_progress_24" -> Icons.Outlined.BarChart
        "ic_settings_card_removal_dissolve_24" -> Icons.Outlined.Animation
        "ic_settings_chapter_display_24" -> Icons.AutoMirrored.Outlined.ViewList
        "ic_settings_comment_avatar_push_24" -> Icons.Outlined.PersonAddAlt1
        "ic_settings_comment_check_history_24" -> Icons.Outlined.CheckCircle
        "ic_settings_comment_ip_location_24" -> Icons.Outlined.MyLocation
        "ic_settings_comment_keywords_24" -> Icons.Outlined.ChatBubbleOutline
        "ic_settings_cover_pulse_24" -> Icons.Outlined.BarChart
        "ic_settings_danmaku_tap_24" -> Icons.Outlined.TouchApp
        "ic_settings_dark_image_dim_24" -> Icons.Outlined.DarkMode
        "ic_settings_dark_theme_style_24" -> Icons.Outlined.DarkMode
        "ic_settings_display_scale_large_24" -> Icons.Outlined.AspectRatio
        "ic_settings_dynamic_up_list_24" -> Icons.AutoMirrored.Outlined.ViewList
        "ic_settings_dynamic_visibility_check_24" -> Icons.Outlined.Visibility
        "ic_settings_dynamic_warning_24" -> Icons.Outlined.WarningAmber
        "ic_settings_exit_direction_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ic_settings_exit_player_mode_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ic_settings_glass_bottom_dock_24" -> Icons.Outlined.ViewSidebar
        "ic_settings_grid_compact_24", "ic_settings_grid_share_24",
        "ic_settings_grid_wide_24", "ic_settings_grid_wide_portrait_24" -> Icons.Outlined.GridView
        "ic_settings_help_about_24" -> Icons.Outlined.Info
        "ic_settings_home_avatar_drawer_24" -> Icons.Outlined.PersonOutline
        "ic_settings_indicator_dynamic_length_24", "ic_settings_indicator_wobble_24" -> Icons.Outlined.BarChart
        "ic_settings_landscape_back_comments_24" -> Icons.AutoMirrored.Outlined.Comment
        "ic_settings_line_icon_color_24" -> Icons.Outlined.FormatColorFill
        "ic_settings_liquid_control_color_24" -> Icons.Outlined.FormatColorFill
        "ic_settings_list_image_quality_24" -> Icons.Outlined.HighQuality
        "ic_settings_login_activity_24" -> Icons.Outlined.History
        "ic_settings_maid_icon_24" -> Icons.Outlined.Mood
        "ic_settings_member_shop_24" -> Icons.Outlined.CardGiftcard
        "ic_settings_nearby_handoff_24" -> Icons.Outlined.Wifi
        "ic_settings_palette_swatches_24" -> Icons.Outlined.Palette
        "ic_settings_part_resume_24" -> Icons.Outlined.Restore
        "ic_settings_partition_rail_position_24" -> Icons.Outlined.ViewSidebar
        "ic_settings_performance_history_24" -> Icons.Outlined.History
        "ic_settings_performance_mark_24" -> Icons.Outlined.Timer
        "ic_settings_pinch_grid_24" -> Icons.Outlined.GridView
        "ic_settings_player_adjustments_24" -> Icons.Outlined.Tune
        "ic_settings_player_controls_timeout_24" -> Icons.Outlined.Timer
        "ic_settings_portrait_ambient_24" -> Icons.Outlined.LightMode
        "ic_settings_predictive_back_24" -> Icons.AutoMirrored.Outlined.ExitToApp
        "ic_settings_preview_image_quality_24" -> Icons.Outlined.HighQuality
        "ic_settings_process_memory_24" -> Icons.Outlined.Memory
        "ic_settings_progressive_blur_renderer_24" -> Icons.Outlined.Visibility
        "ic_settings_progressive_top_blur_24" -> Icons.Outlined.Visibility
        "ic_settings_progressive_top_fade_24" -> Icons.Outlined.Visibility
        "ic_settings_recommend_retention_24" -> Icons.Outlined.History
        "ic_settings_refresh_locator_duration_24" -> Icons.Outlined.Refresh
        "ic_settings_resilient_buffer_24" -> Icons.Outlined.BarChart
        "ic_settings_rotation_sensitivity_24" -> Icons.Outlined.Shuffle
        "ic_settings_scheduled_dark_mode_24" -> Icons.Outlined.DarkMode
        "ic_settings_screenshot_gesture_24" -> Icons.Outlined.PhotoCamera
        "ic_settings_scroll_feedback_24" -> Icons.Outlined.BarChart
        "ic_settings_skeleton_breathing_24" -> Icons.Outlined.Animation
        "ic_settings_splash_animation_24" -> Icons.Outlined.Animation
        "ic_settings_sponsor_marker_24" -> Icons.Outlined.Tag
        "ic_settings_sub_reply_likes_24" -> Icons.Outlined.ThumbUpOffAlt
        "ic_settings_swipe_seek_24" -> Icons.Outlined.TouchApp
        "ic_settings_theme_switch_transition_24" -> Icons.Outlined.Animation
        "ic_settings_top_search_24" -> Icons.Outlined.History
        "ic_settings_transition_method_24" -> Icons.Outlined.Animation
        "ic_settings_update_channel_24" -> Icons.Outlined.Download
        "ic_settings_video_split_24" -> Icons.Outlined.Devices
        "ic_settings_wallpaper_scope_24" -> Icons.Outlined.Wallpaper
        "ic_settings_comment_check_history_24" -> Icons.Outlined.CheckCircle
        "ic_settings_cover_pulse_24" -> Icons.Outlined.BarChart
        "ic_settings_partition_rail_position_24" -> Icons.Outlined.ViewSidebar
        "ic_settings_dynamic_up_list_24" -> Icons.AutoMirrored.Outlined.ViewList

        "ms_add_24", "ph_plus_24" -> Icons.Outlined.Add
        "ms_audio_file_24", "ph_file_audio_24" -> Icons.Outlined.QueueMusic
        "ms_backup_fill_24" -> Icons.Outlined.FolderCopy
        "ms_bar_chart_24" -> Icons.Outlined.BarChart
        "ms_brightness_medium_24" -> Icons.Filled.BrightnessMedium
        "ms_brush_fill_24" -> Icons.Outlined.FormatColorFill
        "ms_check_circle_outline_24" -> Icons.Outlined.CheckCircle
        "ms_folder_shared_24", "ph_folder_user_24" -> Icons.Outlined.FolderOpen
        "ms_gesture_24" -> Icons.Outlined.TouchApp
        "ms_pest_control_24" -> Icons.Outlined.BugReport
        "ms_router_24" -> Icons.Outlined.Wifi
        "ms_settings_24" -> Icons.Outlined.Settings
        "ms_swap_horiz_24" -> Icons.Outlined.SwapHoriz
        "ms_warning_24" -> Icons.Outlined.WarningAmber
        "ms_wifi_24" -> Icons.Outlined.Wifi
        "ph_detective_24" -> Icons.Outlined.Shield
        "ph_list_24" -> Icons.AutoMirrored.Outlined.ViewList
        "ph_scribble_loop_24" -> Icons.Outlined.EditNote
        "ph_sparkle_24" -> Icons.Outlined.AutoAwesome
        "ph_television_simple_24" -> Icons.Outlined.Tv
        "ph_x_circle_24" -> Icons.Outlined.NotInterested

        // Notification / launcher icons (bitmap, not vector)
        "ic_notification" -> Icons.Outlined.NotificationsNone
        "ic_bilipai_mark" -> Icons.Outlined.PlayCircle
        "ic_telegram_mono" -> AppIcons.Telegram

        // Launcher icons / avatars → null (bitmap, use FeatureResourceBridge.loadDrawableBytes)
        "ic_launcher_3d", "ic_launcher_3d_dark_round", "ic_launcher_3d_light_round",
        "ic_launcher_3d_round", "ic_launcher_bilipai_monet_round", "ic_launcher_bilipai_pink_round",
        "ic_launcher_bilipai_round", "ic_launcher_bilipai_white_round",
        "ic_launcher_blue_snow_maid_announcement_dark_round",
        "ic_launcher_blue_snow_maid_announcement_light_round",
        "ic_launcher_blue_snow_maid_announcement_round",
        "ic_launcher_blue_snow_maid_dark_round", "ic_launcher_blue_snow_maid_front_dark_round",
        "ic_launcher_blue_snow_maid_front_light_round", "ic_launcher_blue_snow_maid_front_round",
        "ic_launcher_blue_snow_maid_light_round", "ic_launcher_blue_snow_maid_round",
        "ic_bilipai_theme_017",
        "avatar_chenx_dust", "avatar_jay3_yy", "avatar_lekoowo", "avatar_mvanhorn",
        "avatar_qyo123oyq", "avatar_tanakalun", "avatar_usontong",
        "author_qr_alipay", "author_qr_wechat",
        "liquid_glass_preview_prismatic", "liquid_glass_preview_sky",
        "stat_sys_download" -> null

        else -> Icons.Outlined.Info
    }
}
