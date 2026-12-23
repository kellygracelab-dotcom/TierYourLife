package com.artiuillab.tieryourlife.feature.account.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.artiuillab.tieryourlife.feature.account.presentation.account.AccountScreen
import kotlinx.serialization.Serializable

/** [atOnce]: from a window that has said what the account is for, so Google's sheet opens straight away and leads back to it. */
@Serializable
data class AccountRoute(val atOnce: Boolean = false)

fun NavController.navigateToAccount(atOnce: Boolean = false) {
    navigate(AccountRoute(atOnce))
}

fun NavGraphBuilder.accountScreen(onClose: () -> Unit) {
    composable<AccountRoute> { entry ->
        AccountScreen(onClose = onClose, atOnce = entry.toRoute<AccountRoute>().atOnce)
    }
}
