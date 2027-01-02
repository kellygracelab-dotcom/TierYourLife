package com.artiuillab.tieryourlife.feature.settings.presentation

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.settings.AppLinks
import com.artiuillab.tieryourlife.core.settings.ColourSetting
import com.artiuillab.tieryourlife.core.settings.ThemeChoice
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.color.ReadyColours
import com.artiuillab.tieryourlife.core.theme.layout.BarredScreen
import com.artiuillab.tieryourlife.core.theme.layout.CenteredContent
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.currentWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.topBarHeight
import com.artiuillab.tieryourlife.core.theme.layout.topBarTitleStyle
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.core.theme.preview.TierYourLifeDevicePreviews
import com.artiuillab.tieryourlife.core.theme.tips.LocalTipMemory
import com.artiuillab.tieryourlife.core.theme.type.TierYourLifeType
import com.artiuillab.tieryourlife.core.theme.ui.BackIcon
import com.artiuillab.tieryourlife.core.theme.ui.BellIcon
import com.artiuillab.tieryourlife.core.theme.ui.ChevronRightIcon
import com.artiuillab.tieryourlife.core.theme.ui.DeleteOutlineIcon
import com.artiuillab.tieryourlife.core.theme.ui.DeletedItemSnackbarHost
import com.artiuillab.tieryourlife.core.theme.ui.FileDownloadIcon
import com.artiuillab.tieryourlife.core.theme.ui.FlagIcon
import com.artiuillab.tieryourlife.core.theme.ui.HideIcon
import com.artiuillab.tieryourlife.core.theme.ui.IgdbNotice
import com.artiuillab.tieryourlife.core.theme.ui.OnResumeEffect
import com.artiuillab.tieryourlife.core.theme.ui.SettingsGroup
import com.artiuillab.tieryourlife.core.theme.ui.SettingsGroupDivider
import com.artiuillab.tieryourlife.core.theme.ui.TmdbNotice
import com.artiuillab.tieryourlife.core.theme.ui.WaitingBadge
import com.artiuillab.tieryourlife.core.theme.ui.waitingText
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.settings.presentation.components.AboutRows
import com.artiuillab.tieryourlife.feature.settings.presentation.components.AccountRow
import com.artiuillab.tieryourlife.feature.settings.presentation.components.BackupSection
import com.artiuillab.tieryourlife.feature.settings.presentation.components.ColourSection
import com.artiuillab.tieryourlife.feature.settings.presentation.components.HowItWorksSheet
import com.artiuillab.tieryourlife.feature.settings.presentation.components.LanguageRow
import com.artiuillab.tieryourlife.feature.settings.presentation.components.OpenOutsideIcon
import com.artiuillab.tieryourlife.feature.settings.presentation.components.StopBackingUpDialog
import com.artiuillab.tieryourlife.feature.settings.presentation.components.SwitchRow
import com.artiuillab.tieryourlife.feature.settings.presentation.components.ThemeSection
import com.artiuillab.tieryourlife.feature.settings.presentation.components.YourColourSheet
import com.artiuillab.tieryourlife.feature.settings.presentation.components.appVersion
import com.artiuillab.tieryourlife.feature.settings.presentation.components.rateTheApp
import com.artiuillab.tieryourlife.feature.settings.presentation.components.shareTheApp
import com.artiuillab.tieryourlife.feature.settings.presentation.components.startHueOf
import com.artiuillab.tieryourlife.feature.settings.presentation.components.writeToUs
import com.artiuillab.tieryourlife.feature.settings.presentation.notifications.NotificationsViewModel
import com.artiuillab.tieryourlife.feature.tier.domain.lists.TierListsExportStrings
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupSettings
import kotlinx.coroutines.launch
import timber.log.Timber
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onTrashClick: () -> Unit,
    onHiddenClick: () -> Unit,
    onModerationClick: () -> Unit,
    onAccountClick: () -> Unit,
    themeChoice: ThemeChoice,
    onThemeChoiceChange: (ThemeChoice) -> Unit,
    languageTag: String?,
    onLanguageTagChange: (String?) -> Unit,
    onNotificationsClick: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
    notifications: NotificationsViewModel = hiltViewModel(),
) {
    val push by notifications.state.collectAsStateWithLifecycle()
    OnResumeEffect(onResume = notifications::recheck)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colour by viewModel.colour.collectAsStateWithLifecycle()
    val trashCount = state.trashCount
    val sendUsage = state.sendUsage
    val pendingReports = state.pendingReports
    val account = state.account
    val credits = state.credits
    OnResumeEffect(onResume = viewModel::loadCredits)
    OnResumeEffect(onResume = viewModel::loadTrashCount)
    OnResumeEffect(onResume = viewModel::loadPendingReports)
    OnResumeEffect(onResume = viewModel::loadBackupSettings)
    val backupSettings = state.backupSettings
    var stoppingBackup by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val failedMessage = stringResource(R.string.snack_export_failed)
    val actionFailedMessage = stringResource(ThemeR.string.snack_action_failed)
    val notAllHereMessage = stringResource(R.string.settings_backup_not_all_here)
    val tryAgainLabel = stringResource(ThemeR.string.action_try_again)
    val shareLabel = stringResource(R.string.action_share)
    val noMailMessage = stringResource(R.string.settings_feedback_no_mail, AppLinks.FEEDBACK_EMAIL)
    val exportStrings = buildExportStrings(context)

    LaunchedEffect(Unit) {
        viewModel.userMessages.collect {
            snackbarHostState.showSnackbar(if (it == UserMessage.BackupNotAllHere) notAllHereMessage else actionFailedMessage)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.exports.collect { outcome ->
            val again = tellExport(context, outcome, snackbarHostState, failedMessage, tryAgainLabel, shareLabel)
            if (again) viewModel.export(outcome.destination, buildExportStrings(context))
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) viewModel.export(uri.toString(), exportStrings)
    }

    SettingsScreenContent(
        account = account,
        credits = credits,
        onAccountClick = onAccountClick,
        versionName = versionName(context),
        themeChoice = themeChoice,
        onThemeChoiceChange = onThemeChoiceChange,
        colour = colour,
        onColourChoose = viewModel::chooseColour,
        languageTag = languageTag,
        onLanguageTagChange = onLanguageTagChange,
        trashCount = trashCount,
        pendingReports = pendingReports,
        onBack = onBack,
        onTrashClick = onTrashClick,
        onHiddenClick = onHiddenClick,
        onModerationClick = onModerationClick,
        onExportClick = { createDocumentLauncher.launch(defaultExportFileName(context)) },
        onNotificationsClick = onNotificationsClick,
        notificationsAllowed = push.allowed,
        backupSettings = backupSettings,
        onBackUpChange = { on ->
            if (on) viewModel.startBackingUp() else stoppingBackup = true
        },
        onPicturesOnWifiOnlyChange = viewModel::setPicturesOnWifiOnly,
        sendUsage = sendUsage,
        onSendUsageChange = viewModel::setSendUsage,
        snackbarHostState = snackbarHostState,
        onRateClick = { rateTheApp(context) },
        onShareClick = { shareTheApp(context) },
        onFeedbackClick = {
            if (!writeToUs(context, appVersion(context))) {
                coroutineScope.launch { snackbarHostState.showSnackbar(noMailMessage) }
            }
        },
    )

    if (stoppingBackup) {
        StopBackingUpDialog(
            onConfirm = {
                stoppingBackup = false
                viewModel.stopBackingUp()
            },
            onDismiss = { stoppingBackup = false },
        )
    }
}

/**
 * When the account was last known to be up to date, said in words, and only
 * when it is long enough ago to be worth saying at all.
 */
@Composable
private fun stuckSince(settings: BackupSettings): String? {
    val since = settings.stuckSince(System.currentTimeMillis()) ?: return null
    return DateUtils.getRelativeTimeSpanString(
        since,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
}

/** Says how the export ended; true when the person asked to try it again. */
private suspend fun tellExport(
    context: Context,
    outcome: ExportOutcome,
    snackbarHostState: SnackbarHostState,
    failedMessage: String,
    tryAgainLabel: String,
    shareLabel: String,
): Boolean {
    snackbarHostState.currentSnackbarData?.dismiss()
    return when (outcome) {
        is ExportOutcome.Written -> {
            val message = context.resources.getQuantityString(R.plurals.snack_export_done, outcome.listCount, outcome.listCount)
            val result = snackbarHostState.showSnackbar(message = message, actionLabel = shareLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) shareExportedFile(context, outcome.destination.toUri())
            false
        }
        is ExportOutcome.Failed -> {
            val result = snackbarHostState.showSnackbar(message = failedMessage, actionLabel = tryAgainLabel, duration = SnackbarDuration.Short)
            result == SnackbarResult.ActionPerformed
        }
    }
}

private fun shareExportedFile(context: Context, uri: Uri) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(sendIntent, null))
}

private fun defaultExportFileName(context: Context): String {
    val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    return context.getString(R.string.export_filename, isoDate)
}

private fun buildExportStrings(context: Context): TierListsExportStrings {
    val exportedOnFormat = context.getString(R.string.export_file_date)
    // The app's language, which may not be the device's: the file is written in its words.
    val localizedDate = DateFormat.getDateInstance(DateFormat.LONG, context.resources.configuration.locales[0]).format(Date())
    return TierListsExportStrings(
        header = context.getString(R.string.export_file_header),
        exportedOn = String.format(exportedOnFormat, localizedDate),
        listCountText = { count -> context.resources.getQuantityString(ThemeR.plurals.tier_lists_count, count, count) },
        rankedCountText = { count ->
            context.resources.getQuantityString(ThemeR.plurals.tier_lists_ranked_count, count, count)
        },
        unrankedCountText = { count -> context.resources.getQuantityString(R.plurals.unranked_count, count, count) },
        tierWithCaptionFormat = context.getString(R.string.export_tier_with_caption),
        tierPlainFormat = context.getString(R.string.export_tier_plain),
        tierEmptyLabel = context.getString(R.string.export_tier_empty),
        unrankedHeading = context.getString(R.string.export_unranked_heading),
    )
}

@Composable
fun SettingsScreenContent(
    account: Account,
    credits: Int?,
    onAccountClick: () -> Unit,
    versionName: String,
    themeChoice: ThemeChoice,
    onThemeChoiceChange: (ThemeChoice) -> Unit,
    languageTag: String?,
    onLanguageTagChange: (String?) -> Unit,
    trashCount: Int,
    pendingReports: Int? = null,
    onBack: () -> Unit,
    onTrashClick: () -> Unit,
    onHiddenClick: () -> Unit,
    onModerationClick: () -> Unit,
    onExportClick: () -> Unit,
    onNotificationsClick: () -> Unit = {},
    /** The system lets the app notify at all: without it the row says Off. */
    notificationsAllowed: Boolean = true,
    backupSettings: BackupSettings? = null,
    onBackUpChange: (Boolean) -> Unit = {},
    onPicturesOnWifiOnlyChange: (Boolean) -> Unit = {},
    sendUsage: Boolean = true,
    onSendUsageChange: (Boolean) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onRateClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onFeedbackClick: () -> Unit = {},
    colour: ColourSetting? = null,
    /** A null hue keeps the last own one. */
    onColourChoose: (name: String, hue: Int?) -> Unit = { _, _ -> },
) {
    var choosingOwn by rememberSaveable { mutableStateOf(false) }
    if (choosingOwn) {
        YourColourSheet(
            startHue = startHueOf(colour),
            onDone = { hue ->
                choosingOwn = false
                onColourChoose(ReadyColours.CUSTOM, hue)
            },
            onCancel = { choosingOwn = false },
        )
    }
    var showingHow by rememberSaveable { mutableStateOf(false) }
    val tipMemory = LocalTipMemory.current
    val tipsAgainMessage = stringResource(R.string.how_again_done)
    val scope = rememberCoroutineScope()
    if (showingHow) {
        HowItWorksSheet(
            onDismiss = { showingHow = false },
            onTipsAgain = {
                tipMemory.showAgain()
                showingHow = false
                scope.launch { snackbarHostState.showSnackbar(tipsAgainMessage) }
            },
        )
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.fillMaxSize()) {
            CenteredContent(max = ContentWidth.Reading, modifier = Modifier.fillMaxSize()) {
                BarredScreen(
                    bar = {
                        SettingsTopBar(onBack = onBack)
                    },
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Column(
                            Modifier
                                .verticalScroll(rememberScrollState())
                                // The bar at the top already keeps clear of the status
                                // bar; the bottom of a scrolling column has to keep
                                // clear of the navigation bar the same way, or the last
                                // row ends underneath it.
                                .navigationBarsPadding()
                                .padding(bottom = 32.dp),
                        ) {
                            SettingsGroup(
                                title = stringResource(R.string.settings_account),
                                outlined = account is Account.Guest,
                            ) {
                                AccountRow(account = account, credits = credits, onClick = onAccountClick)
                                // Under the account because that is what it is about:
                                // no account, no copy, nothing to switch.
                                if (backupSettings != null) {
                                    SettingsGroupDivider(icons = false)
                                    BackupSection(
                                        settings = backupSettings,
                                        stuckSince = stuckSince(backupSettings),
                                        onBackUpChange = onBackUpChange,
                                        onPicturesOnWifiOnlyChange = onPicturesOnWifiOnlyChange,
                                    )
                                }
                            }
                            SettingsGroup(title = stringResource(R.string.settings_group_appearance)) {
                                ThemeSection(themeChoice = themeChoice, onThemeChoiceChange = onThemeChoiceChange)
                                SettingsGroupDivider(icons = false)
                                ColourSection(
                                    setting = colour,
                                    onChoose = { name -> onColourChoose(name, null) },
                                    onOwnColour = { choosingOwn = true },
                                )
                                SettingsGroupDivider(icons = false)
                                LanguageRow(languageTag = languageTag, onLanguageTagChange = onLanguageTagChange)
                                SettingsGroupDivider()
                                NotificationsRow(allowed = notificationsAllowed, onClick = onNotificationsClick)
                            }
                            SettingsGroup(title = stringResource(R.string.settings_group_data)) {
                                TrashRow(trashCount = trashCount, onClick = onTrashClick)
                                SettingsGroupDivider()
                                HiddenRow(onClick = onHiddenClick)
                                SettingsGroupDivider()
                                ExportRow(onClick = onExportClick)
                                SettingsGroupDivider(icons = false)
                                SwitchRow(
                                    label = stringResource(R.string.settings_send_usage),
                                    supporting = stringResource(R.string.settings_send_usage_sub),
                                    checked = sendUsage,
                                    testTag = SettingsTestTags.SEND_USAGE,
                                    onCheckedChange = onSendUsageChange,
                                )
                                if (pendingReports != null) {
                                    SettingsGroupDivider(icons = false)
                                    ModerationRow(waiting = pendingReports, onClick = onModerationClick)
                                }
                            }
                            SettingsGroup(title = stringResource(R.string.settings_group_about)) {
                                AboutRows(
                                    onHowItWorks = { showingHow = true },
                                    onRate = onRateClick,
                                    onShare = onShareClick,
                                    onFeedback = onFeedbackClick,
                                )
                            }
                            VersionLine(versionName)
                        }
                    }
                }
            }

            DeletedItemSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 88.dp),
            )
        }
    }
}

@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
    val backDescription = stringResource(R.string.cd_settings_back)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(topBarHeight())
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A place on the rail, not a step further in: nothing to go back to
        // where the rail says where you are.
        if (currentWindowShape.hasRail) {
            Spacer(Modifier.width(12.dp))
        } else {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = backDescription }
                    .testTag(SettingsTestTags.BACK),
            ) { BackIcon() }
        }
        Text(
            text = stringResource(R.string.settings_title),
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            style = topBarTitleStyle(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun VersionLine(versionName: String) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(top = 32.dp)) {
        Text(
            text = String.format(stringResource(R.string.settings_version), versionName),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
        )
        // Where the store listing points too, so the two can never disagree.
        TextButton(
            onClick = { openPrivacyPolicy(context) },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .testTag(SettingsTestTags.PRIVACY),
        ) {
            Text(
                text = stringResource(R.string.settings_privacy),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.height(12.dp))
        TmdbNotice(Modifier.fillMaxWidth().padding(horizontal = 32.dp))
        IgdbNotice(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 8.dp))
    }
}

private fun versionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull().orEmpty()

@Composable
private fun TrashRow(trashCount: Int, onClick: () -> Unit) {
    val subtitle = if (trashCount == 0) {
        stringResource(R.string.settings_trash_empty)
    } else {
        pluralStringResource(ThemeR.plurals.trash_entry_count, trashCount, trashCount)
    }
    SettingsRow(
        icon = { DeleteOutlineIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.settings_trash),
        subtitle = subtitle,
        onClick = onClick,
        testTag = SettingsTestTags.TRASH_ROW,
    )
}

@Composable
private fun NotificationsRow(allowed: Boolean, onClick: () -> Unit) {
    SettingsRow(
        icon = { BellIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.settings_notifications),
        subtitle = if (allowed) "" else stringResource(R.string.settings_notifications_off),
        onClick = onClick,
        testTag = SettingsTestTags.NOTIFICATIONS_ROW,
    )
}

@Composable
private fun HiddenRow(onClick: () -> Unit) {
    SettingsRow(
        icon = { HideIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.settings_hidden),
        subtitle = stringResource(R.string.settings_hidden_sub),
        onClick = onClick,
        testTag = SettingsTestTags.HIDDEN_ROW,
    )
}

@Composable
private fun ModerationRow(waiting: Int, onClick: () -> Unit) {
    SettingsRow(
        icon = { FlagIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.settings_moderation),
        subtitle = if (waiting == 0) stringResource(R.string.settings_moderation_queues) else waitingText(waiting),
        onClick = onClick,
        testTag = SettingsTestTags.MODERATION_ROW,
        badge = { WaitingBadge(waiting) },
    )
}

@Composable
private fun ExportRow(onClick: () -> Unit) {
    SettingsRow(
        icon = { FileDownloadIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant) },
        title = stringResource(R.string.settings_export),
        subtitle = stringResource(R.string.settings_export_sub),
        onClick = onClick,
        testTag = SettingsTestTags.EXPORT_ROW,
    )
}

@Composable
internal fun SettingsRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    leadsTo: LeadsTo = LeadsTo.Screen,
    /** Before the row's end mark: what waits behind it. */
    badge: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = TierYourLifeType.current.supportingLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        badge()
        when (leadsTo) {
            LeadsTo.Screen -> ChevronRightIcon(20.dp, MaterialTheme.colorScheme.outline)
            LeadsTo.Outside -> OpenOutsideIcon(20.dp, MaterialTheme.colorScheme.outline)
            LeadsTo.Nowhere -> Unit
        }
    }
}

/** What the mark at a row's end promises: a screen in here, another app, or nothing to go to (artboard 51). */
internal enum class LeadsTo { Screen, Outside, Nowhere }

@TierYourLifeDevicePreviews
@Composable
private fun SettingsScreenLightPreview() = TierYourLifeTheme(false) {
    SettingsScreenContent(
        account = Account.Guest,
        credits = null,
        onAccountClick = {},
        versionName = "1.0",
        themeChoice = ThemeChoice.SYSTEM,
        onThemeChoiceChange = {},
        languageTag = null,
        onLanguageTagChange = {},
        trashCount = 3,
        onBack = {},
        onTrashClick = {},
        onHiddenClick = {},
        onModerationClick = {},
        onExportClick = {},
    )
}

@TierYourLifeDevicePreviews
@Composable
private fun SettingsScreenDarkPreview() = TierYourLifeTheme(true) {
    SettingsScreenContent(
        account = Account.Guest,
        credits = null,
        onAccountClick = {},
        versionName = "1.0",
        themeChoice = ThemeChoice.SYSTEM,
        onThemeChoiceChange = {},
        languageTag = null,
        onLanguageTagChange = {},
        trashCount = 3,
        onBack = {},
        onTrashClick = {},
        onHiddenClick = {},
        onModerationClick = {},
        onExportClick = {},
    )
}

/** The same page the store listing names, so nobody has to keep two in step. */
private fun openPrivacyPolicy(context: Context) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, PRIVACY_POLICY.toUri()))
    }.onFailure { Timber.w(it, "No browser to open the privacy policy") }
}

private const val PRIVACY_POLICY = "https://tieryourlife.com/privacy.html"
