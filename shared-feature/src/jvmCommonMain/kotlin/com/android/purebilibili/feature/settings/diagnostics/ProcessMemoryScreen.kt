package com.android.purebilibili.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.store.ProcessMemoryOverlayPreferences
import com.android.purebilibili.core.ui.AdaptivePlainTooltipBox
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appTabularNumberTextStyle
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.resolveBottomSafeAreaPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.nav.core.LocalNavEntryContentVisible

private val memoryLegendColumnsMinWidth = 250.dp

private val lightCategoryColors = listOf(
    Color(0xFF2A78D6), Color(0xFFEB6834), Color(0xFF1BAF7A), Color(0xFFEDA100),
    Color(0xFFE87BA4), Color(0xFF6250D6), Color(0xFF008300),
)
private val darkCategoryColors = listOf(
    Color(0xFF3987E5), Color(0xFFD95926), Color(0xFF199E70), Color(0xFFC98500),
    Color(0xFFD55181), Color(0xFF9085E9), Color(0xFF008300),
)

@Composable
fun ProcessMemoryScreen(onBack: () -> Unit) {
    var sample by remember { mutableStateOf<SettingsProcessMemorySnapshot?>(null) }
    var showGlossary by rememberSaveable { mutableStateOf(false) }
    val active = rememberVisualWorkActive() && LocalNavEntryContentVisible.current && !showGlossary
    val hasHostOverride = SettingsPlatformHostBridge.processMemorySection != null
    LaunchedEffect(active, hasHostOverride) {
        if (active && !hasHostOverride) {
            while (true) {
                sample = withContext(Dispatchers.IO) { samplePlatformProcessMemorySnapshot() }
                delay(1_000L)
            }
        }
    }

    SettingsPageScaffold(
        title = rememberFeatureString("process_memory_title"),
        onBack = onBack,
        backContentDescription = rememberFeatureString("common_back"),
        bottomContentPadding = resolveBottomSafeAreaPadding(
            navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            extraBottomPadding = 24.dp,
        ),
        actions = {
            val label = rememberFeatureString("process_memory_glossary")
            AdaptivePlainTooltipBox(
                text = label,
                modifier = Modifier.padding(end = 8.dp),
            ) {
                AppIconButton(onClick = { showGlossary = true }) {
                    AppIcon(
                        imageVector = rememberSettingsVector("ph_info_24", "ms_info_24"),
                        contentDescription = label,
                    )
                }
            }
        },
    ) {
        SettingsPlatformHostBridge.processMemorySection?.let { hostSection ->
            hostSection()
            return@SettingsPageScaffold
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val snapshot = sample
            if (snapshot == null) {
                AppCard(Modifier.fillMaxWidth()) {
                    AppText(
                        text = rememberFeatureString("process_memory_sampling"),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                MemoryTotals(snapshot, Modifier.fillMaxWidth())
            }
            MemoryOverlayPreference(Modifier.fillMaxWidth())
            if (snapshot != null) {
                MemoryBreakdown(snapshot, Modifier.fillMaxWidth())
            }
        }
    }
    if (showGlossary) {
        MemoryGlossaryDialog(onDismiss = { showGlossary = false })
    }
}

@Composable
private fun MemoryOverlayPreference(modifier: Modifier = Modifier) {
    val context = LocalPlatformContext.current.appScopeContext()
    val enabledFlow = remember(context) { ProcessMemoryOverlayPreferences.observeEnabled(context) }
    val enabled by enabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    AppCard(modifier) {
        AppSwitchPreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.PROCESS_MEMORY),
            title = rememberFeatureString("process_memory_overlay_title"),
            subtitle = rememberFeatureString("process_memory_overlay_summary"),
            checked = enabled,
            onCheckedChange = { checked ->
                scope.launch { ProcessMemoryOverlayPreferences.setEnabled(context, checked) }
            },
        )
    }
}

@Composable
private fun MemoryGlossaryDialog(onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(rememberFeatureString("process_memory_glossary")) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppText(
                    text = rememberFeatureString("process_memory_scope_description"),
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.bodySmall,
                )
                MemoryTerm("process_memory_pss", "process_memory_pss_description")
                MemoryTerm("process_memory_rss", "process_memory_rss_description")
                MemoryTerm("process_memory_swap", "process_memory_swap_description")
                AppText(
                    text = rememberFeatureString("process_memory_breakdown"),
                    modifier = Modifier.padding(top = 4.dp),
                    fontWeight = FontWeight.SemiBold,
                )
                for (category in SettingsProcessMemoryCategory.entries) {
                    MemoryTerm(category.labelKey, category.descriptionKey)
                }
                AppText(
                    text = rememberFeatureString("process_memory_units_description"),
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) { AppText(rememberFeatureString("common_close")) }
        },
    )
}

@Composable
private fun MemoryTerm(labelKey: String, descriptionKey: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText(rememberFeatureString(labelKey), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        AppText(
            text = rememberFeatureString(descriptionKey),
            color = AppContentColors.secondaryText(),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun processMemoryReading(kib: Int?): Pair<String, String> = when {
    kib == null || kib < 0 -> rememberFeatureString("process_memory_unavailable") to ""
    kib < 1024 -> rememberFeatureString("process_memory_whole", kib) to "KiB"
    else -> rememberFeatureString("process_memory_decimal", kib / 1024.0) to "MiB"
}

@Composable
private fun processMemorySizeLabel(kib: Int?): String {
    val (value, unit) = processMemoryReading(kib)
    return if (unit.isEmpty()) value else rememberFeatureString("process_memory_value_with_unit", value, unit)
}

@Composable
private fun MemoryTotals(snapshot: SettingsProcessMemorySnapshot, modifier: Modifier = Modifier) {
    val metrics = snapshot.summaryMetrics()
    AppCard(modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppText(
                text = rememberFeatureString("process_memory_scope"),
                color = AppContentColors.secondaryText(),
                style = MaterialTheme.typography.bodySmall,
                tapToCopyEnabled = false,
            )
            AppHorizontalDivider()
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = 8.dp
                if (maxWidth >= 264.dp * LocalDensity.current.fontScale + gap * 2f) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for ((labelKey, kib) in metrics) {
                            val (value, unit) = processMemoryReading(kib)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                AppText(rememberFeatureString(labelKey), style = MaterialTheme.typography.bodySmall)
                                AppText(
                                    text = value,
                                    style = appTabularNumberTextStyle(),
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 26.sp,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 22.sp),
                                    maxLines = 1,
                                )
                                if (unit.isNotEmpty()) {
                                    AppText(unit, color = AppContentColors.secondaryText(), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((labelKey, kib) in metrics) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppText(rememberFeatureString(labelKey), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                AppText(
                                    text = processMemorySizeLabel(kib),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium.merge(appTabularNumberTextStyle()),
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryBreakdown(snapshot: SettingsProcessMemorySnapshot, modifier: Modifier = Modifier) {
    val colors = if (isAppInDarkTheme()) darkCategoryColors else lightCategoryColors
    val categories = SettingsProcessMemoryCategory.entries
    val amounts = categories.map { snapshot.breakdownKiB[it] }
    val total = snapshot.pssKiB
    val partition = amounts.filterNotNull().takeIf { values ->
        total > 0 && values.size == categories.size && values.all { it >= 0 } && values.sum() == total
    }
    val locale = remember { Locale.getDefault() }
    val percentFormat = remember(locale) {
        NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }
    }
    AppCard(modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppText(
                rememberFeatureString("process_memory_breakdown"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            val legend: @Composable (Modifier) -> Unit = { legendModifier ->
                MemoryLegend(
                    amounts = amounts,
                    colors = colors,
                    total = total.takeIf { partition != null },
                    percentFormat = percentFormat,
                    modifier = legendModifier,
                )
            }
            if (partition == null) {
                legend(Modifier.fillMaxWidth())
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 228.dp + memoryLegendColumnsMinWidth * LocalDensity.current.fontScale) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            MemoryPieChart(partition, total, colors, Modifier.size(204.dp))
                            legend(Modifier.weight(1f))
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MemoryPieChart(
                                partition, total, colors,
                                Modifier
                                    .widthIn(max = 168.dp)
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                            )
                            legend(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryPieChart(
    amounts: List<Int>,
    total: Int,
    colors: List<Color>,
    modifier: Modifier,
) {
    Canvas(modifier) {
        var start = -90f
        amounts.forEachIndexed { index, amount ->
            if (amount > 0) {
                val sweep = 360f * (amount.toFloat() / total)
                val gap = if (amount == total) 0f else minOf(1.6f, sweep * 0.12f)
                drawArc(
                    color = colors[index],
                    startAngle = start + gap / 2f,
                    sweepAngle = sweep - gap,
                    useCenter = true,
                )
                start += sweep
            }
        }
    }
}

@Composable
private fun MemoryLegend(
    amounts: List<Int?>,
    colors: List<Color>,
    total: Int?,
    percentFormat: NumberFormat,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val fontScale = LocalDensity.current.fontScale
        val useColumns = maxWidth >= memoryLegendColumnsMinWidth * fontScale
        val amountWidth = 96.dp * fontScale
        val percentWidth = 48.dp * fontScale
        val gap = 8.dp
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (useColumns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    AppText(
                        text = rememberFeatureString("process_memory_category_column"),
                        modifier = Modifier.weight(1f).padding(start = 16.dp),
                        color = AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    MemoryLegendValue(
                        rememberFeatureString("process_memory_amount_column"),
                        Modifier.width(amountWidth),
                        secondary = true,
                    )
                    if (total != null) {
                        MemoryLegendValue(
                            rememberFeatureString("process_memory_percent_column"),
                            Modifier.width(percentWidth),
                            secondary = true,
                        )
                    }
                }
                AppHorizontalDivider()
            }
            SettingsProcessMemoryCategory.entries.forEachIndexed { index, category ->
                val amount = amounts[index]
                val size = processMemorySizeLabel(amount)
                val percent = if (total != null && amount != null) {
                    percentFormat.format(amount.toDouble() / total)
                } else null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).background(colors[index], CircleShape))
                        AppText(rememberFeatureString(category.labelKey), style = MaterialTheme.typography.bodySmall)
                    }
                    if (useColumns) {
                        MemoryLegendValue(size, Modifier.width(amountWidth))
                        if (percent != null) {
                            MemoryLegendValue(
                                percent,
                                Modifier.width(percentWidth),
                                secondary = true,
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End,
                        ) {
                            MemoryLegendValue(size)
                            if (percent != null) MemoryLegendValue(percent, secondary = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryLegendValue(text: String, modifier: Modifier = Modifier, secondary: Boolean = false) {
    AppText(
        text = text,
        modifier = modifier,
        style = appTabularNumberTextStyle(),
        color = if (secondary) AppContentColors.secondaryText() else AppContentColors.primaryText(),
        fontSize = if (secondary) 12.sp else 13.sp,
        textAlign = TextAlign.End,
    )
}

private val SettingsProcessMemoryCategory.labelKey: String
    get() = when (this) {
        SettingsProcessMemoryCategory.JAVA_HEAP -> "process_memory_java_heap"
        SettingsProcessMemoryCategory.NATIVE_HEAP -> "process_memory_native_heap"
        SettingsProcessMemoryCategory.CODE -> "process_memory_code"
        SettingsProcessMemoryCategory.STACK -> "process_memory_stack"
        SettingsProcessMemoryCategory.GRAPHICS -> "process_memory_graphics"
        SettingsProcessMemoryCategory.PRIVATE_OTHER -> "process_memory_private_other"
        SettingsProcessMemoryCategory.SYSTEM -> "process_memory_system"
    }

private val SettingsProcessMemoryCategory.descriptionKey: String
    get() = when (this) {
        SettingsProcessMemoryCategory.JAVA_HEAP -> "process_memory_java_heap_description"
        SettingsProcessMemoryCategory.NATIVE_HEAP -> "process_memory_native_heap_description"
        SettingsProcessMemoryCategory.CODE -> "process_memory_code_description"
        SettingsProcessMemoryCategory.STACK -> "process_memory_stack_description"
        SettingsProcessMemoryCategory.GRAPHICS -> "process_memory_graphics_description"
        SettingsProcessMemoryCategory.PRIVATE_OTHER -> "process_memory_private_other_description"
        SettingsProcessMemoryCategory.SYSTEM -> "process_memory_system_description"
    }
