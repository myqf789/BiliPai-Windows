package com.android.purebilibili.core.player.audio

/** 蓝牙/线控耳机下一曲、上一曲按键在播放器中的语义策略。 */
enum class BluetoothMediaButtonBehavior(
    val storageKey: String,
    val label: String,
    val description: String,
) {
    QUEUE_TRACK(
        storageKey = "queue",
        label = "切集 / 切曲（默认）",
        description = "双击下一集、三击上一集，保持系统默认习惯",
    ),
    SMART_VIDEO_SEEK(
        storageKey = "smart_seek",
        label = "智能适配（长视频快进退 15 秒）",
        description = "多 P / 播单内切曲，单视频播放时改为快进 / 后退 15 秒",
    ),
    SEEK_15S(
        storageKey = "seek_15s",
        label = "始终快进 / 后退 15 秒",
        description = "耳机上下曲按键统一改为 15 秒步进，避免听播客误切视频",
    );

    companion object {
        fun fromStorageKey(raw: String?): BluetoothMediaButtonBehavior =
            entries.firstOrNull { it.storageKey == raw } ?: QUEUE_TRACK
    }
}

const val BLUETOOTH_AV_SYNC_MIN_OFFSET_MS = -300
const val BLUETOOTH_AV_SYNC_MAX_OFFSET_MS = 300
const val BLUETOOTH_AV_SYNC_STEP_MS = 25
const val BLUETOOTH_CALIBRATOR_BEAT_PERIOD_MS = 800L

fun clampBluetoothAvSyncOffsetMs(offsetMs: Int): Int =
    offsetMs.coerceIn(BLUETOOTH_AV_SYNC_MIN_OFFSET_MS, BLUETOOTH_AV_SYNC_MAX_OFFSET_MS)
