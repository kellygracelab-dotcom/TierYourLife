package com.artiuillab.tieryourlife.feature.settings.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.artiuillab.tieryourlife.core.settings.ThemeChoice
import com.artiuillab.tieryourlife.feature.settings.presentation.SettingsScreen
import com.artiuillab.tieryourlife.feature.settings.presentation.hidden.HiddenScreen
import com.artiuillab.tieryourlife.feature.settings.presentation.notifications.NotificationsScreen

fun NavGraphBuilder.settingsScreen(
    onBack: () -> Unit,
    onTrashClick: () -> Unit,
    onHiddenClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onModerationClick: () -> Unit,
    onAccountClick: () -> Unit,
    themeChoice: ThemeChoice,
    onThemeChoiceChange: (ThemeChoice) -> Unit,
    languageTag: String?,
    onLanguageTagChange: (String?) -> Unit,
) {
    composable<SettingsRoute.Settings> {
        SettingsScreen(
            onBack = onBack,
            onTrashClick = onTrashClick,
            onHiddenClick = onHiddenClick,
            onNotificationsClick = onNotificationsClick,
            onModerationClick = onModerationClick,
            onAccountClick = onAccountClick,
            themeChoice = themeChoice,
            onThemeChoiceChange = onThemeChoiceChange,
            languageTag = languageTag,
            onLanguageTagChange = onLanguageTagChange,
        )
    }
}

fun NavController.navigateToSettings() {
    navigate(SettingsRoute.Settings)
}

fun NavGraphBuilder.hiddenScreen(onBack: () -> Unit) {
    composable<SettingsRoute.Hidden> {
        HiddenScreen(onBack = onBack)
    }
}

fun NavController.navigateToHidden() {
    navigate(SettingsRoute.Hidden)
}

fun NavGraphBuilder.notificationsScreen(onBack: () -> Unit) {
    composable<SettingsRoute.Notifications> {
        NotificationsScreen(onBack = onBack)
    }
}

fun NavController.navigateToNotifications() {
    navigate(SettingsRoute.Notifications)
}
