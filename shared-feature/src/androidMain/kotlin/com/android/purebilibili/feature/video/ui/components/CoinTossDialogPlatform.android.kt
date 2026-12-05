package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.DialogWindowProvider
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.settingsDataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val coinWithLikePreference = booleanPreferencesKey("coin_with_like")

@Composable
internal actual fun ApplyCoinTossDialogDim() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val originalDim = window?.attributes?.dimAmount
        window?.setDimAmount(0.5f)
        onDispose { if (originalDim != null) window?.setDimAmount(originalDim) }
    }
}

@Composable
internal actual fun rememberCoinWithLikePreferenceState(): Pair<State<Boolean>, (Boolean) -> Unit> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember(context) {
        context.settingsDataStore.data.map { it[coinWithLikePreference] ?: false }
    }.collectAsStateWithLifecycle(initialValue = false)
    val update: (Boolean) -> Unit = { value ->
        scope.launch { context.settingsDataStore.edit { it[coinWithLikePreference] = value } }
    }
    return state to update
}

@Composable
internal actual fun CoinTossAssetImage(
    asset: CoinTossAsset,
    contentDescription: String?,
    modifier: Modifier,
    colorFilter: ColorFilter?,
) {
    val resId = when (asset) {
        CoinTossAsset.THUNDER_1 -> R.drawable.coin_toss_thunder_1
        CoinTossAsset.THUNDER_2 -> R.drawable.coin_toss_thunder_2
        CoinTossAsset.THUNDER_3 -> R.drawable.coin_toss_thunder_3
        CoinTossAsset.LEFT_DISABLE -> R.drawable.coin_toss_left_disable
        CoinTossAsset.LEFT -> R.drawable.coin_toss_left
        CoinTossAsset.RIGHT_DISABLE -> R.drawable.coin_toss_right_disable
        CoinTossAsset.RIGHT -> R.drawable.coin_toss_right
        CoinTossAsset.NOT_ENOUGH_PAY -> R.drawable.coin_toss_22_not_enough_pay
        CoinTossAsset.MARIO_22 -> R.drawable.coin_toss_22_mario
        CoinTossAsset.GUN_SISTER_22 -> R.drawable.coin_toss_22_gun_sister
        CoinTossAsset.PANEL_CLOSE -> R.drawable.coin_toss_panel_close
        CoinTossAsset.PAY_COINS_BOX -> R.drawable.coin_toss_pay_coins_box
        CoinTossAsset.COINS_ONE -> R.drawable.coin_toss_coins_one
        CoinTossAsset.COINS_TWO -> R.drawable.coin_toss_coins_two
    }
    Image(
        painter = painterResource(resId),
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = colorFilter,
    )
}
