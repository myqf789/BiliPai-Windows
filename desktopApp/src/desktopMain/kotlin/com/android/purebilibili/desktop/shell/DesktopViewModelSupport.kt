package com.android.purebilibili.desktop.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import java.lang.reflect.Constructor
import kotlin.reflect.KClass

/**
 * Desktop JVM [ViewModelProvider.Factory] that mirrors Android's reflective creation for
 * [ViewModel] subclasses declared across `:shared-feature`, supporting:
 * 1) `(SavedStateHandle)` constructors
 * 2) Zero-argument constructors
 * 3) Kotlin default-argument synthetic constructors (`... , int mask, DefaultConstructorMarker`)
 */
object DesktopReflectiveViewModelFactory : ViewModelProvider.Factory {
    private val defaultMarkerClass: Class<*>? = runCatching {
        Class.forName("kotlin.jvm.internal.DefaultConstructorMarker")
    }.getOrNull()

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
        val jClass = modelClass.java
        val errors = mutableListOf<Throwable>()

        // 1. Prefer explicit (SavedStateHandle) constructor when present.
        runCatching {
            val ctor = jClass.getDeclaredConstructor(SavedStateHandle::class.java)
            ctor.isAccessible = true
            return ctor.newInstance(resolveSavedStateHandle(extras))
        }.onFailure { errors += it }

        // 2. Try zero-argument constructor.
        runCatching {
            val ctor = jClass.getDeclaredConstructor()
            ctor.isAccessible = true
            return ctor.newInstance()
        }.onFailure { errors += it }

        // 3. Try Kotlin synthetic default-argument constructor(s), setting all mask bits (-1) so
        // every parameter evaluates its Kotlin default expression (including SavedStateHandle defaults).
        val marker = defaultMarkerClass
        if (marker != null) {
            val defaultCtors = jClass.declaredConstructors.filter { ctor ->
                val params = ctor.parameterTypes
                params.size >= 2 && params.last() == marker
            }
            for (ctor in defaultCtors) {
                runCatching {
                    return invokeDefaultConstructor(ctor, marker, extras) as T
                }.onFailure { errors += it }
            }
        }

        // 4. Last fallback: single nullable Any? / Object parameter constructor.
        for (ctor in jClass.declaredConstructors) {
            val params = ctor.parameterTypes
            if (params.size == 1 && !params[0].isPrimitive && params[0] != marker) {
                runCatching {
                    ctor.isAccessible = true
                    val arg = if (params[0] == SavedStateHandle::class.java) {
                        resolveSavedStateHandle(extras)
                    } else {
                        null
                    }
                    return ctor.newInstance(arg) as T
                }.onFailure { errors += it }
            }
        }

        val rootCause = errors.firstOrNull { it !is NoSuchMethodException } ?: errors.lastOrNull()
        throw RuntimeException(
            "Cannot create ViewModel ${jClass.name} on Desktop",
            rootCause,
        )
    }

    private fun invokeDefaultConstructor(
        ctor: Constructor<*>,
        marker: Class<*>,
        extras: CreationExtras,
    ): Any {
        ctor.isAccessible = true
        val params = ctor.parameterTypes
        // Marker is always last. Preceding the marker are `maskCount = ceil(realParamCount / 32.0)` ints.
        // Finding where the trailing bitmask ints begin: realCount + maskCount == params.size - 1.
        var realCount = params.size - 2
        while (realCount > 0) {
            val expectedMasks = (realCount + 31) / 32
            if (realCount + expectedMasks == params.size - 1 &&
                (realCount until (params.size - 1)).all { params[it] == Int::class.javaPrimitiveType }
            ) {
                break
            }
            realCount--
        }
        val args = Array<Any?>(params.size) { index ->
            when {
                index == params.size - 1 -> null // DefaultConstructorMarker
                index >= realCount -> -1 // all default bits enabled
                params[index] == SavedStateHandle::class.java -> resolveSavedStateHandle(extras)
                else -> defaultPrimitiveOrNull(params[index])
            }
        }
        return ctor.newInstance(*args)
    }

    private fun resolveSavedStateHandle(extras: CreationExtras): SavedStateHandle {
        val hasSavedStateKeys = extras[SAVED_STATE_REGISTRY_OWNER_KEY] != null &&
            extras[VIEW_MODEL_STORE_OWNER_KEY] != null
        return if (hasSavedStateKeys) {
            runCatching { extras.createSavedStateHandle() }.getOrElse { SavedStateHandle() }
        } else {
            SavedStateHandle()
        }
    }

    private fun defaultPrimitiveOrNull(type: Class<*>): Any? = when (type) {
        java.lang.Boolean.TYPE -> false
        java.lang.Byte.TYPE -> 0.toByte()
        java.lang.Short.TYPE -> 0.toShort()
        java.lang.Character.TYPE -> '\u0000'
        java.lang.Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Float.TYPE -> 0f
        java.lang.Double.TYPE -> 0.0
        else -> null
    }
}

private class DesktopViewModelStoreOwner(
    private val delegateStore: ViewModelStore,
    private val delegateExtras: CreationExtras,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val viewModelStore: ViewModelStore
        get() = delegateStore

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = DesktopReflectiveViewModelFactory

    override val defaultViewModelCreationExtras: CreationExtras
        get() = delegateExtras
}

@Composable
fun ProvideDesktopViewModelOwner(content: @Composable () -> Unit) {
    val outerOwner = LocalViewModelStoreOwner.current
    if (outerOwner is DesktopViewModelStoreOwner) {
        content()
        return
    }
    val ownedStore = remember(outerOwner) {
        if (outerOwner == null) ViewModelStore() else null
    }
    val owner = remember(outerOwner, ownedStore) {
        val store = outerOwner?.viewModelStore ?: ownedStore!!
        val extras = (outerOwner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras
            ?: CreationExtras.Empty
        DesktopViewModelStoreOwner(
            delegateStore = store,
            delegateExtras = extras,
        )
    }
    if (ownedStore != null) {
        DisposableEffect(ownedStore) {
            onDispose { ownedStore.clear() }
        }
    }
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides owner,
        content = content,
    )
}
