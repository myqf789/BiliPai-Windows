package com.android.purebilibili.plugin.sdk

/**
 * Opaque platform host context passed into plugin boundaries that need host environment handles.
 * On Android this aliases `android.content.Context` for 100% existing `:app` compatibility.
 */
expect abstract class PluginPlatformContext()
