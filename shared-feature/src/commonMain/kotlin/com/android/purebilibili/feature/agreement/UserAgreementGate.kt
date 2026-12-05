package com.android.purebilibili.feature.agreement

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppCardShape
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.bridge.AnalyticsTelemetryHooks
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.feature.settings.FeatureResourceBridge
import com.android.purebilibili.feature.settings.SettingsPlatformHostBridge
import com.android.purebilibili.feature.settings.rememberFeatureString
import com.android.purebilibili.feature.settings.setPlatformCrashReportingEnabled
import kotlinx.coroutines.launch

@Composable
fun UserAgreementGate(
    onNewlyAgreed: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    var accepted by remember { mutableStateOf(UserAgreementStore.isAccepted(context)) }
    val initialChoice = remember { readInitialUserAgreementTelemetryChoice(context) }
    var crashTrackingEnabled by remember { mutableStateOf(initialChoice.crashTrackingEnabled) }
    var analyticsEnabled by remember { mutableStateOf(initialChoice.analyticsEnabled) }
    var isSaving by remember { mutableStateOf(false) }

    val reduceMotion = LocalSystemReduceMotion.current
    val enterSpec = AppMotionTokens.emphasizedSpec<Float>()
    val exitSpec = AppMotionTokens.expressiveSpec<Float>()

    AnimatedContent(
        targetState = accepted,
        transitionSpec = {
            if (reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(enterSpec) togetherWith fadeOut(exitSpec)
            }
        },
        label = "userAgreementGateTransition",
    ) { isAccepted ->
        if (isAccepted) {
            content()
        } else {
            UserAgreementGateScreen(
                crashTrackingEnabled = crashTrackingEnabled,
                onCrashTrackingChange = { crashTrackingEnabled = it },
                analyticsEnabled = analyticsEnabled,
                onAnalyticsChange = { analyticsEnabled = it },
                isSaving = isSaving,
                onAgree = {
                    if (isSaving) return@UserAgreementGateScreen
                    isSaving = true
                    scope.launch {
                        try {
                            UserAgreementStore.accept(context)
                            SettingsManager.setCrashTrackingEnabled(context, crashTrackingEnabled)
                            SettingsManager.setAnalyticsEnabled(context, analyticsEnabled)
                            SettingsManager.setCrashTrackingConsentShown(context, true)
                            setPlatformCrashReportingEnabled(crashTrackingEnabled)
                            AnalyticsTelemetryHooks.setEnabled(analyticsEnabled)
                            SettingsPlatformHostBridge.onAgreementAccepted?.invoke()
                            onNewlyAgreed()
                            accepted = true
                        } finally {
                            isSaving = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun UserAgreementGateScreen(
    crashTrackingEnabled: Boolean,
    onCrashTrackingChange: (Boolean) -> Unit,
    analyticsEnabled: Boolean,
    onAnalyticsChange: (Boolean) -> Unit,
    isSaving: Boolean,
    onAgree: () -> Unit,
) {
    val darkTheme = isAppInDarkTheme()
    val titleColor = if (darkTheme) MaterialTheme.colorScheme.onBackground else AppContentColors.primaryText()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrolledToEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            last.index == info.totalItemsCount - 1 &&
                last.offset + last.size <= info.viewportEndOffset + 1
        }
    }
    var reachedBottom by remember { mutableStateOf(false) }
    LaunchedEffect(scrolledToEnd) {
        if (scrolledToEnd) reachedBottom = true
    }
    AppSurface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppText(
                text = rememberFeatureString(UserAgreementText.TITLE_KEY),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(bottom = 16.dp),
            )
            AppCard(
                modifier = Modifier.widthIn(max = 560.dp).weight(1f).fillMaxWidth(),
                shape = AppCardShape.Semantic(ContainerLevel.Card),
            ) {
                UserAgreementBody(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    listState = listState,
                    telemetryContent = {
                        UserAgreementTelemetryChoices(
                            crashTrackingEnabled = crashTrackingEnabled,
                            onCrashTrackingChange = onCrashTrackingChange,
                            analyticsEnabled = analyticsEnabled,
                            onAnalyticsChange = onAnalyticsChange,
                        )
                    },
                )
            }
            if (!reachedBottom) {
                AppText(
                    text = rememberFeatureString("user_agreement_read_to_end"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppButton(
                    onClick = onAgree,
                    enabled = reachedBottom && !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppText(
                        rememberFeatureString(
                            if (reachedBottom) "user_agreement_agree_continue"
                            else "user_agreement_read_to_end_action",
                        ),
                    )
                }
                AppTextButton(
                    onClick = { FeatureResourceBridge.exitApplicationProcess() },
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppText(rememberFeatureString("user_agreement_decline_exit"))
                }
            }
        }
    }
}

@Composable
private fun UserAgreementTelemetryChoices(
    crashTrackingEnabled: Boolean,
    onCrashTrackingChange: (Boolean) -> Unit,
    analyticsEnabled: Boolean,
    onAnalyticsChange: (Boolean) -> Unit,
) {
    AppHorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppText(
            text = rememberFeatureString("user_agreement_telemetry_section_title"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        AppText(
            text = rememberFeatureString("user_agreement_telemetry_section_hint"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TelemetrySwitchRow(
            title = rememberFeatureString("user_agreement_crash_tracking_title"),
            subtitle = rememberFeatureString("user_agreement_crash_tracking_subtitle"),
            checked = crashTrackingEnabled,
            onCheckedChange = onCrashTrackingChange,
        )
        TelemetrySwitchRow(
            title = rememberFeatureString("user_agreement_analytics_title"),
            subtitle = rememberFeatureString("user_agreement_analytics_subtitle"),
            checked = analyticsEnabled,
            onCheckedChange = onAnalyticsChange,
        )
    }
}

@Composable
private fun TelemetrySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.container(ContainerLevel.Field))
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AppText(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            AppText(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        AppSwitch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun UserAgreementBody(
    modifier: Modifier = Modifier,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    telemetryContent: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        UserAgreementText.SECTIONS.forEach { section ->
            item(key = section.titleKey) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppText(
                        rememberFeatureString(section.titleKey),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    section.bodyLineKeys.forEach { lineKey ->
                        LinkifiedText(rememberFeatureString(lineKey), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (telemetryContent != null) {
            item(key = "telemetryChoices") { telemetryContent() }
        }
    }
}

private val urlPattern = Regex("""https?://[^\s,)，。]+""")

@Composable
private fun LinkifiedText(text: String, style: androidx.compose.ui.text.TextStyle) {
    val uriHandler = LocalUriHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated = remember(text, linkColor) {
        buildAnnotatedString {
            var cursor = 0
            for (match in urlPattern.findAll(text)) {
                append(text.substring(cursor, match.range.first))
                val url = match.value
                withLink(
                    LinkAnnotation.Url(
                        url = url,
                        styles = TextLinkStyles(
                            style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                        ),
                    ) { uriHandler.openUri(url) },
                ) { append(url) }
                cursor = match.range.last + 1
            }
            append(text.substring(cursor))
        }
    }
    AppText(text = annotated, style = style)
}

@Composable
fun UserAgreementDialog(onDismiss: () -> Unit) {
    com.android.purebilibili.core.ui.AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(rememberFeatureString(UserAgreementText.TITLE_KEY)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UserAgreementText.SECTIONS.forEach { section ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppText(
                            rememberFeatureString(section.titleKey),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        section.bodyLineKeys.forEach { lineKey ->
                            LinkifiedText(rememberFeatureString(lineKey), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(rememberFeatureString("common_close"))
            }
        },
    )
}

@Composable
fun UserAgreementReviewDialog(onDismiss: () -> Unit) = UserAgreementDialog(onDismiss = onDismiss)
