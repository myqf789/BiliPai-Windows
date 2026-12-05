package com.android.purebilibili.feature.home.components

import android.view.ViewTreeObserver

private class SharedReadabilityDrawObserver : ViewTreeObserver.OnDrawListener {
    val consumers = mutableSetOf<() -> Unit>()

    override fun onDraw() {
        consumers.forEach { it() }
    }
}

private val readabilityDrawObservers = mutableMapOf<ViewTreeObserver, SharedReadabilityDrawObserver>()

fun observeLiquidGlassReadabilityDraws(
    observer: ViewTreeObserver,
    onDraw: () -> Unit,
): () -> Unit {
    val shared = readabilityDrawObservers.getOrPut(observer) {
        SharedReadabilityDrawObserver().also(observer::addOnDrawListener)
    }
    shared.consumers.add(onDraw)
    return {
        shared.consumers.remove(onDraw)
        if (shared.consumers.isEmpty()) {
            if (observer.isAlive) observer.removeOnDrawListener(shared)
            readabilityDrawObservers.remove(observer)
        }
    }
}
