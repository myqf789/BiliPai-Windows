package com.android.purebilibili.core.player.mpv

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Pointer
import com.sun.jna.StringArray
import com.sun.jna.Structure

object MpvFormat {
    const val NONE = 0
    const val STRING = 1
    const val OSD_STRING = 2
    const val FLAG = 3
    const val INT64 = 4
    const val DOUBLE = 5
}

object MpvEventId {
    const val NONE = 0
    const val SHUTDOWN = 1
    const val LOG_MESSAGE = 2
    const val GET_PROPERTY_REPLY = 3
    const val SET_PROPERTY_REPLY = 4
    const val COMMAND_REPLY = 5
    const val START_FILE = 6
    const val END_FILE = 7
    const val FILE_LOADED = 8
    const val IDLE = 11
    const val TICK = 14
    const val VIDEO_RECONFIG = 17
    const val AUDIO_RECONFIG = 18
    const val SEEK = 20
    const val PLAYBACK_RESTART = 21
    const val PROPERTY_CHANGE = 22
}

object MpvEndFileReason {
    const val EOF = 0
    const val STOP = 2
    const val QUIT = 3
    const val ERROR = 4
    const val REDIRECT = 5
}

@Structure.FieldOrder("event_id", "error", "reply_userdata", "data")
class MpvEvent(pointer: Pointer? = null) : Structure(pointer) {
    @JvmField var event_id: Int = 0
    @JvmField var error: Int = 0
    @JvmField var reply_userdata: Long = 0L
    @JvmField var data: Pointer? = null

    init {
        if (pointer != null) read()
    }
}

@Structure.FieldOrder("name", "format", "data")
class MpvEventProperty(pointer: Pointer? = null) : Structure(pointer) {
    @JvmField var name: String? = null
    @JvmField var format: Int = MpvFormat.NONE
    @JvmField var data: Pointer? = null

    init {
        if (pointer != null) read()
    }
}

@Structure.FieldOrder("reason", "error", "playlist_entry_id", "playlist_insert_id", "playlist_insert_num_entries")
class MpvEventEndFile(pointer: Pointer? = null) : Structure(pointer) {
    @JvmField var reason: Int = 0
    @JvmField var error: Int = 0
    @JvmField var playlist_entry_id: Long = 0L
    @JvmField var playlist_insert_id: Long = 0L
    @JvmField var playlist_insert_num_entries: Int = 0

    init {
        if (pointer != null) read()
    }
}

@Structure.FieldOrder("prefix", "level", "text", "log_level")
class MpvEventLogMessage(pointer: Pointer? = null) : Structure(pointer) {
    @JvmField var prefix: String? = null
    @JvmField var level: String? = null
    @JvmField var text: String? = null
    @JvmField var log_level: Int = 0

    init {
        if (pointer != null) read()
    }
}

fun interface MpvWakeupCallback : Callback {
    fun invoke(d: Pointer?)
}

@Suppress("FunctionName")
interface LibMpvNative : Library {
    fun mpv_client_api_version(): Long

    fun mpv_error_string(error: Int): String?

    fun mpv_create(): Pointer?

    fun mpv_initialize(ctx: Pointer): Int

    fun mpv_destroy(ctx: Pointer)

    fun mpv_terminate_destroy(ctx: Pointer)

    fun mpv_wakeup(ctx: Pointer)

    fun mpv_set_wakeup_callback(ctx: Pointer, cb: MpvWakeupCallback?, d: Pointer?)

    fun mpv_set_option_string(ctx: Pointer, name: String, data: String): Int

    fun mpv_set_property_string(ctx: Pointer, name: String, data: String): Int

    fun mpv_get_property_string(ctx: Pointer, name: String): Pointer?

    fun mpv_free(data: Pointer?)

    fun mpv_set_property(ctx: Pointer, name: String, format: Int, data: Pointer): Int

    fun mpv_get_property(ctx: Pointer, name: String, format: Int, data: Pointer): Int

    fun mpv_command(ctx: Pointer, args: StringArray): Int

    fun mpv_command_async(ctx: Pointer, replyUserdata: Long, args: StringArray): Int

    fun mpv_observe_property(ctx: Pointer, replyUserdata: Long, name: String, format: Int): Int

    fun mpv_unobserve_property(ctx: Pointer, registeredReplyUserdata: Long): Int

    fun mpv_wait_event(ctx: Pointer, timeout: Double): Pointer?

    fun mpv_request_log_messages(ctx: Pointer, minLevel: String): Int
}

internal fun utf8CommandArgs(vararg args: String): StringArray = StringArray(args, "UTF-8")
