package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.CardTransitionMethod

internal const val CARD_TRANSITION_METHOD_SETTING_ID = "animation.card_transition_method"

internal fun cardTransitionMethodLabelKey(method: CardTransitionMethod): String = when (method) {
    CardTransitionMethod.AUTO -> "animation_card_transition_method_auto"
    CardTransitionMethod.OFFICIAL -> "animation_card_transition_method_official"
    CardTransitionMethod.OPLUS_LEGACY -> "animation_card_transition_method_oplus"
    CardTransitionMethod.VIVO_ONESHOT -> "animation_card_transition_method_vivo"
    CardTransitionMethod.XIAOMI_ROUNDED -> "animation_card_transition_method_xiaomi"
    CardTransitionMethod.ANDROID_SHARED -> "animation_card_transition_method_android_shared"
    CardTransitionMethod.STANDARD -> "animation_card_transition_method_standard"
}

internal fun cardTransitionMethodLabel(method: CardTransitionMethod): String =
    featureString(cardTransitionMethodLabelKey(method))
